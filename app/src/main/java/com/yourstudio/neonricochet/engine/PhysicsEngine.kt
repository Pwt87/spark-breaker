package com.yourstudio.neonricochet.engine

import com.yourstudio.neonricochet.model.Ball
import com.yourstudio.neonricochet.model.Brick
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sign

class PhysicsEngine {

    interface CollisionListener {
        fun onBrickHit(brick: Brick, hitX: Float, hitY: Float, destroyed: Boolean)
        fun onBallReturned(ball: Ball)
    }

    var listener: CollisionListener? = null
    var onBallBounce: ((Ball) -> Unit)? = null

    fun stepBall(
        ball: Ball,
        bricks: List<Brick>,
        dt: Float,
        leftBound: Float,
        rightBound: Float,
        topBound: Float,
        bottomBound: Float
    ) {
        if (!ball.active) return

        val totalDx = ball.vx * dt
        val totalDy = ball.vy * dt
        val dist = hypot(totalDx, totalDy)

        // Sub-step to guarantee zero tunneling at any ball speed
        val maxStep = ball.radius * 0.5f
        val steps = (dist / maxStep).toInt().coerceAtLeast(1)
        val stepDt = dt / steps

        for (i in 0 until steps) {
            ball.x += ball.vx * stepDt
            ball.y += ball.vy * stepDt

            // Fast-path when rushing straight back to the bottom floor
            if (ball.isRushing) {
                ball.x = ball.x.coerceIn(leftBound + ball.radius, rightBound - ball.radius)
                if (ball.y + ball.radius >= bottomBound) {
                    ball.y = bottomBound - ball.radius
                    ball.vx = 0f
                    ball.vy = 0f
                    ball.active = false
                    ball.returned = true
                    ball.isRushing = false
                    listener?.onBallReturned(ball)
                    return
                }
                continue
            }

            // 1. Arena wall collisions
            if (ball.x - ball.radius < leftBound) {
                ball.x = leftBound + ball.radius
                ball.vx = abs(ball.vx)
                ensureMinVerticalAngle(ball)
                ball.bounces++
                onBallBounce?.invoke(ball)
            } else if (ball.x + ball.radius > rightBound) {
                ball.x = rightBound - ball.radius
                ball.vx = -abs(ball.vx)
                ensureMinVerticalAngle(ball)
                ball.bounces++
                onBallBounce?.invoke(ball)
            }

            if (ball.y - ball.radius < topBound) {
                ball.y = topBound + ball.radius
                ball.vy = abs(ball.vy)
                ball.bounces++
                onBallBounce?.invoke(ball)
            }

            // 2. Floor return check
            if (ball.y + ball.radius >= bottomBound && ball.vy > 0f) {
                ball.y = bottomBound - ball.radius
                ball.vx = 0f
                ball.vy = 0f
                ball.active = false
                ball.returned = true
                listener?.onBallReturned(ball)
                return
            }

            // 3. Brick collisions (Circle vs AABB)
            for (brick in bricks) {
                if (!brick.isAlive) continue

                val closestX = ball.x.coerceIn(brick.rect.left, brick.rect.right)
                val closestY = ball.y.coerceIn(brick.rect.top, brick.rect.bottom)

                val dx = ball.x - closestX
                val dy = ball.y - closestY
                val distSq = dx * dx + dy * dy

                if (distSq < ball.radius * ball.radius) {
                    if (ball.isFireball) {
                        // FIREBALL: Instantly destroys every block in front of its path
                        brick.hp = 0
                        brick.hitFlash = 1f
                        listener?.onBrickHit(brick, closestX, closestY, true)
                        continue
                    }

                    val distance = hypot(dx, dy)
                    val nx: Float
                    val ny: Float

                    if (distance > 0.0001f) {
                        nx = dx / distance
                        ny = dy / distance
                        // Push ball out of overlap
                        val overlap = ball.radius - distance
                        ball.x += nx * overlap
                        ball.y += ny * overlap
                    } else {
                        // Fallback if center is somehow inside rect
                        nx = 0f
                        ny = -sign(ball.vy).let { if (it == 0f) 1f else it }
                    }

                    // Vector reflection: v' = v - 2(v·n)n
                    val dot = ball.vx * nx + ball.vy * ny
                    if (dot < 0f) {
                        ball.vx -= 2f * dot * nx
                        ball.vy -= 2f * dot * ny
                    }

                    // Prevent infinite flat horizontal bouncing
                    val speed = hypot(ball.vx, ball.vy)
                    val minVy = speed * 0.12f
                    if (abs(ball.vy) < minVy) {
                        ball.vy = (if (ball.vy >= 0f) 1f else -1f) * minVy
                        val newSpeed = hypot(ball.vx, ball.vy)
                        ball.vx = (ball.vx / newSpeed) * speed
                        ball.vy = (ball.vy / newSpeed) * speed
                    }

                    // Apply damage
                    brick.hp -= 1
                    brick.hitFlash = 1f
                    ball.bounces++
                    onBallBounce?.invoke(ball)
                    listener?.onBrickHit(brick, closestX, closestY, !brick.isAlive)
                    break // Resolve one brick per sub-step for crisp corners
                }
            }
        }
    }

    /**
     * UNIQUE MECHANIC: Active Magnetic Pulse
     * Curves active balls slightly toward the nearest brick and grants a short speed burst.
     */
    fun triggerMagneticPulse(balls: List<Ball>, bricks: List<Brick>, maxSpeed: Float) {
        val aliveBricks = bricks.filter { it.isAlive }
        if (aliveBricks.isEmpty()) return

        for (ball in balls) {
            if (!ball.active) continue

            var nearest: Brick? = null
            var minDistSq = Float.MAX_VALUE

            for (brick in aliveBricks) {
                val cx = brick.rect.centerX()
                val cy = brick.rect.centerY()
                val dSq = (cx - ball.x) * (cx - ball.x) + (cy - ball.y) * (cy - ball.y)
                if (dSq < minDistSq) {
                    minDistSq = dSq
                    nearest = brick
                }
            }

            nearest?.let { target ->
                val toX = target.rect.centerX() - ball.x
                val toY = target.rect.centerY() - ball.y
                val len = hypot(toX, toY).coerceAtLeast(1f)

                val currentSpeed = hypot(ball.vx, ball.vy)
                if (currentSpeed < 0.001f) continue
                val boostedSpeed = (currentSpeed * 1.15f).coerceAtMost(maxSpeed)

                // Blend 35% toward target brick so it curves smoothly without breaking momentum
                val dirX = (ball.vx / currentSpeed) * 0.65f + (toX / len) * 0.35f
                val dirY = (ball.vy / currentSpeed) * 0.65f + (toY / len) * 0.35f
                val norm = hypot(dirX, dirY).coerceAtLeast(0.001f)

                ball.vx = (dirX / norm) * boostedSpeed
                ball.vy = (dirY / norm) * boostedSpeed
            }
        }
    }

    /** Prevents balls from looping horizontally forever between side walls. */
    private fun ensureMinVerticalAngle(ball: Ball) {
        val speed = hypot(ball.vx, ball.vy)
        if (speed < 0.001f) return
        val minVy = speed * 0.14f
        if (abs(ball.vy) < minVy) {
            // Nudge gently downward so stuck horizontal loops naturally descend
            ball.vy = if (ball.vy < -0.001f) -minVy else minVy
            val newSpeed = hypot(ball.vx, ball.vy).coerceAtLeast(0.001f)
            ball.vx = (ball.vx / newSpeed) * speed
            ball.vy = (ball.vy / newSpeed) * speed
        }
    }

    /**
     * Recalls all active balls directly toward the bottom launcher point at high speed,
     * phasing past bricks so long volleys finish immediately on double-tap.
     */
    fun rushBallsToBottom(
        balls: List<Ball>,
        targetX: Float,
        bottomBound: Float,
        rushSpeed: Float = 3800f
    ) {
        for (ball in balls) {
            if (!ball.active) continue
            ball.isRushing = true
            val toX = targetX - ball.x
            val toY = (bottomBound - ball.y).coerceAtLeast(40f)
            val dist = hypot(toX, toY).coerceAtLeast(1f)
            ball.vx = (toX / dist) * rushSpeed
            ball.vy = (toY / dist) * rushSpeed
        }
    }

    /**
     * Detonates a color-changing prismatic block and explodes all bricks located
     * in the [wavesBelow] rows directly underneath it, chaining if another
     * prismatic block is caught in the blast.
     */
    fun explodeWavesBelow(
        sourceBrick: Brick,
        bricks: List<Brick>,
        rowPitch: Float,
        wavesBelow: Int = 3
    ): List<Brick> {
        if (rowPitch <= 0f || wavesBelow <= 0 || sourceBrick.detonated) return emptyList()

        val exploded = linkedSetOf<Brick>()
        val queue = ArrayDeque<Brick>()

        sourceBrick.detonated = true
        sourceBrick.hp = 0
        sourceBrick.hitFlash = 1f
        exploded.add(sourceBrick)
        queue.addLast(sourceBrick)

        while (queue.isNotEmpty()) {
            val origin = queue.removeFirst()
            val originY = origin.rect.centerY()

            for (other in bricks) {
                if (!other.isAlive || other in exploded) continue
                val rowDelta = ((other.rect.centerY() - originY) / rowPitch).roundToInt()
                if (rowDelta in 1..wavesBelow) {
                    other.hp = 0
                    other.hitFlash = 1f
                    exploded.add(other)
                    if (other.isPrismatic && !other.detonated) {
                        other.detonated = true
                        queue.addLast(other)
                    }
                }
            }
        }

        return exploded.toList()
    }

    /**
     * Computes the predicted launching trajectory waypoints from (startX, startY)
     * along (dirX, dirY), accurately colliding with arena walls and alive bricks
     * using ball-radius-expanded AABB raycasting, plus a reflected bounce segment.
     */
    fun computeTrajectoryPath(
        startX: Float,
        startY: Float,
        dirX: Float,
        dirY: Float,
        ballRadius: Float,
        bricks: List<Brick>,
        leftBound: Float,
        rightBound: Float,
        topBound: Float,
        bottomBound: Float,
        maxPrimaryLength: Float = 1600f,
        maxBounceLength: Float = 380f
    ): List<com.yourstudio.neonricochet.model.Vec2> {
        val norm = hypot(dirX, dirY)
        if (norm < 0.0001f) return emptyList()

        val points = mutableListOf(com.yourstudio.neonricochet.model.Vec2(startX, startY))
        var px = startX
        var py = startY
        var dx = dirX / norm
        var dy = dirY / norm

        val segmentLimits = floatArrayOf(maxPrimaryLength, maxBounceLength)

        for (segIdx in segmentLimits.indices) {
            val maxDist = segmentLimits[segIdx]
            var bestT = maxDist
            var hitNx = 0f
            var hitNy = 0f
            var hitSomething = false
            var hitFloor = false

            // 1. Arena walls (inset by ballRadius)
            val minX = leftBound + ballRadius
            val maxX = rightBound - ballRadius
            val minY = topBound + ballRadius
            val maxY = bottomBound - ballRadius

            if (dx < -0.0001f) {
                val t = (minX - px) / dx
                if (t in 0.5f..bestT) {
                    bestT = t; hitNx = 1f; hitNy = 0f; hitSomething = true; hitFloor = false
                }
            } else if (dx > 0.0001f) {
                val t = (maxX - px) / dx
                if (t in 0.5f..bestT) {
                    bestT = t; hitNx = -1f; hitNy = 0f; hitSomething = true; hitFloor = false
                }
            }

            if (dy < -0.0001f) {
                val t = (minY - py) / dy
                if (t in 0.5f..bestT) {
                    bestT = t; hitNx = 0f; hitNy = 1f; hitSomething = true; hitFloor = false
                }
            } else if (dy > 0.0001f) {
                val t = (maxY - py) / dy
                if (t in 0.5f..bestT) {
                    bestT = t; hitNx = 0f; hitNy = -1f; hitSomething = true; hitFloor = true
                }
            }

            // 2. Alive bricks (ray vs ball-radius-expanded AABB)
            for (brick in bricks) {
                if (!brick.isAlive) continue
                val expLeft = brick.rect.left - ballRadius
                val expRight = brick.rect.right + ballRadius
                val expTop = brick.rect.top - ballRadius
                val expBottom = brick.rect.bottom + ballRadius

                val tMinX: Float
                val tMaxX: Float
                if (abs(dx) < 0.00001f) {
                    if (px < expLeft || px > expRight) continue
                    tMinX = Float.NEGATIVE_INFINITY
                    tMaxX = Float.POSITIVE_INFINITY
                } else {
                    val tx1 = (expLeft - px) / dx
                    val tx2 = (expRight - px) / dx
                    tMinX = minOf(tx1, tx2)
                    tMaxX = maxOf(tx1, tx2)
                }

                val tMinY: Float
                val tMaxY: Float
                if (abs(dy) < 0.00001f) {
                    if (py < expTop || py > expBottom) continue
                    tMinY = Float.NEGATIVE_INFINITY
                    tMaxY = Float.POSITIVE_INFINITY
                } else {
                    val ty1 = (expTop - py) / dy
                    val ty2 = (expBottom - py) / dy
                    tMinY = minOf(ty1, ty2)
                    tMaxY = maxOf(ty1, ty2)
                }

                val tEnter = maxOf(tMinX, tMinY)
                val tExit = minOf(tMaxX, tMaxY)

                if (tExit >= maxOf(tEnter, 0.5f) && tEnter in 0.5f..bestT) {
                    bestT = tEnter
                    hitSomething = true
                    hitFloor = false
                    if (tMinX > tMinY) {
                        hitNx = if (dx > 0f) -1f else 1f
                        hitNy = 0f
                    } else {
                        hitNx = 0f
                        hitNy = if (dy > 0f) -1f else 1f
                    }
                }
            }

            px += dx * bestT
            py += dy * bestT
            points.add(com.yourstudio.neonricochet.model.Vec2(px, py))

            if (!hitSomething || hitFloor) break

            // Reflect direction for next bounce preview segment
            val dot = dx * hitNx + dy * hitNy
            if (dot < 0f) {
                dx -= 2f * dot * hitNx
                dy -= 2f * dot * hitNy
                val rNorm = hypot(dx, dy).coerceAtLeast(0.0001f)
                dx /= rNorm
                dy /= rNorm
            }
        }

        return points
    }
}
