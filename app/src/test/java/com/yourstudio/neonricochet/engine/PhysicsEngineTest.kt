package com.yourstudio.neonricochet.engine

import android.graphics.RectF
import com.yourstudio.neonricochet.model.Ball
import com.yourstudio.neonricochet.model.Brick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhysicsEngineTest {

    @Test
    fun `stepBall reflects off walls and marks ball returned at bottom floor`() {
        val engine = PhysicsEngine()
        var returnedBall: Ball? = null
        engine.listener = object : PhysicsEngine.CollisionListener {
            override fun onBrickHit(brick: Brick, hitX: Float, hitY: Float, destroyed: Boolean) = Unit
            override fun onBallReturned(ball: Ball) {
                returnedBall = ball
            }
        }

        val ball = Ball(x = 30f, y = 1780f, vx = -600f, vy = 600f, radius = 16f, active = true)
        engine.stepBall(
            ball = ball,
            bricks = emptyList(),
            dt = 0.1f,
            leftBound = 18f,
            rightBound = 1062f,
            topBound = 100f,
            bottomBound = 1800f,
        )

        assertFalse("Ball should deactivate on floor contact", ball.active)
        assertTrue("Ball should be marked returned", ball.returned)
        assertEquals(ball, returnedBall)
    }

    @Test
    fun `sub-stepped stepBall hits brick without tunneling and invokes listener`() {
        val engine = PhysicsEngine()
        var hitCount = 0
        var destroyedFlag = false
        engine.listener = object : PhysicsEngine.CollisionListener {
            override fun onBrickHit(brick: Brick, hitX: Float, hitY: Float, destroyed: Boolean) {
                hitCount++
                destroyedFlag = destroyed
            }
            override fun onBallReturned(ball: Ball) = Unit
        }

        val brick = Brick(rect = RectF(460f, 700f, 620f, 740f), hp = 1, maxHp = 1)
        val fastBall = Ball(x = 540f, y = 770f, vx = 0f, vy = -3600f, radius = 16f, active = true)

        engine.stepBall(
            ball = fastBall,
            bricks = listOf(brick),
            dt = 1f / 60f,
            leftBound = 18f,
            rightBound = 1062f,
            topBound = 100f,
            bottomBound = 1800f,
        )

        assertEquals(1, hitCount)
        assertTrue("Brick should be destroyed", destroyedFlag)
        assertFalse("Brick should no longer be alive", brick.isAlive)
        assertTrue("Ball should bounce downward after bottom collision", fastBall.vy > 0f)
    }

    @Test
    fun `triggerMagneticPulse curves active ball toward nearest brick and boosts speed`() {
        val engine = PhysicsEngine()
        val brick = Brick(rect = RectF(700f, 400f, 820f, 480f), hp = 4, maxHp = 4)
        val ball = Ball(x = 400f, y = 440f, vx = 0f, vy = -1000f, radius = 16f, active = true)

        val initialSpeed = hypot(ball.vx, ball.vy)
        engine.triggerMagneticPulse(balls = listOf(ball), bricks = listOf(brick), maxSpeed = 1800f)

        val boostedSpeed = hypot(ball.vx, ball.vy)
        assertTrue("Ball should curve rightward toward target brick", ball.vx > 0f)
        assertTrue("Ball speed should increase after Magnetic Pulse", boostedSpeed > initialSpeed)
        assertTrue("Ball speed should respect maxSpeed clamp", boostedSpeed <= 1800.1f)
    }

    @Test
    fun `upgradeManager tracks levels, resets cleanly, and rolls three distinct choices`() {
        val manager = com.yourstudio.neonricochet.model.UpgradeManager()
        assertEquals(0, manager.getLevel(com.yourstudio.neonricochet.model.UpgradeType.PLASMA))

        manager.applyUpgrade(com.yourstudio.neonricochet.model.UpgradeType.PLASMA)
        manager.applyUpgrade(com.yourstudio.neonricochet.model.UpgradeType.PLASMA)
        assertEquals(2, manager.getLevel(com.yourstudio.neonricochet.model.UpgradeType.PLASMA))

        val choices = manager.rollThreeChoices()
        assertEquals(3, choices.size)
        assertEquals(3, choices.toSet().size)

        manager.reset()
        assertEquals(0, manager.getLevel(com.yourstudio.neonricochet.model.UpgradeType.PLASMA))
    }

    @Test
    fun `stepBall increments bounceCount and notifies onBallBounce callback`() {
        val engine = PhysicsEngine()
        var bounces = 0
        engine.onBallBounce = { bounces++ }

        val brick = Brick(rect = RectF(460f, 700f, 620f, 740f), hp = 2, maxHp = 2)
        val ball = Ball(x = 540f, y = 760f, vx = 0f, vy = -1200f, radius = 16f, active = true)

        engine.stepBall(
            ball = ball,
            bricks = listOf(brick),
            dt = 1f / 60f,
            leftBound = 0f,
            rightBound = 1080f,
            topBound = 100f,
            bottomBound = 1800f,
        )

        assertTrue("Bounce count should increment on brick reflection", ball.bounces >= 1)
        assertEquals(ball.bounces, bounces)
    }

    @Test
    fun `prismatic brick shifts neon color continuously over colorPhase`() {
        val brick = Brick(rect = RectF(0f, 0f, 100f, 100f), hp = 1, maxHp = 1, isPrismatic = true, colorPhase = 0f)
        val initialColor = brick.getNeonColor()
        brick.colorPhase = 0.7f
        val shiftedColor = brick.getNeonColor()
        assertFalse("Prismatic brick color should change as colorPhase advances", initialColor == shiftedColor)
    }

    @Test
    fun `explodeWavesBelow destroys prismatic brick and exactly three waves below it`() {
        val engine = PhysicsEngine()
        val rowPitch = 120f
        fun makeRowBrick(col: Int, row: Int, hp: Int = 10, prismatic: Boolean = false): Brick {
            val left = col * 120f
            val top = 200f + row * rowPitch
            return Brick(RectF(left, top, left + 100f, top + 100f), hp = hp, maxHp = hp, isPrismatic = prismatic)
        }

        val aboveBrick = makeRowBrick(col = 1, row = 0)
        val sameRowBrick = makeRowBrick(col = 2, row = 1)
        val prismBrick = makeRowBrick(col = 1, row = 1, hp = 1, prismatic = true)
        val wave1BelowA = makeRowBrick(col = 0, row = 2)
        val wave1BelowB = makeRowBrick(col = 3, row = 2)
        val wave2Below = makeRowBrick(col = 2, row = 3)
        val wave3Below = makeRowBrick(col = 4, row = 4)
        val wave4Below = makeRowBrick(col = 1, row = 5)

        val allBricks = listOf(
            aboveBrick, sameRowBrick, prismBrick,
            wave1BelowA, wave1BelowB, wave2Below, wave3Below, wave4Below
        )

        val exploded = engine.explodeWavesBelow(prismBrick, allBricks, rowPitch, wavesBelow = 3)

        assertEquals(5, exploded.size)
        assertFalse("Source prismatic brick should explode", prismBrick.isAlive)
        assertFalse("1st wave below should explode", wave1BelowA.isAlive)
        assertFalse("All bricks in 1st wave below should explode", wave1BelowB.isAlive)
        assertFalse("2nd wave below should explode", wave2Below.isAlive)
        assertFalse("3rd wave below should explode", wave3Below.isAlive)
        assertTrue("Row above should survive", aboveBrick.isAlive)
        assertTrue("Same row brick should survive", sameRowBrick.isAlive)
        assertTrue("4th wave below should survive", wave4Below.isAlive)
    }

    @Test
    fun `explodeWavesBelow chains when another prismatic brick is within three waves below`() {
        val engine = PhysicsEngine()
        val rowPitch = 120f
        fun makeRowBrick(row: Int, prismatic: Boolean = false): Brick {
            val top = 100f + row * rowPitch
            return Brick(RectF(100f, top, 200f, top + 100f), hp = 5, maxHp = 5, isPrismatic = prismatic)
        }

        val firstPrism = makeRowBrick(row = 0, prismatic = true)
        val secondPrism = makeRowBrick(row = 2, prismatic = true)
        val fifthWaveBrick = makeRowBrick(row = 5, prismatic = false) // 3 waves below secondPrism
        val sixthWaveBrick = makeRowBrick(row = 6, prismatic = false) // 4 waves below secondPrism

        val allBricks = listOf(firstPrism, secondPrism, fifthWaveBrick, sixthWaveBrick)
        val exploded = engine.explodeWavesBelow(firstPrism, allBricks, rowPitch, wavesBelow = 3)

        assertEquals(3, exploded.size)
        assertFalse("Chained 5th wave brick should explode", fifthWaveBrick.isAlive)
        assertTrue("Brick 4 waves below second prism should survive", sixthWaveBrick.isAlive)
    }

    @Test
    fun `fireball destroys all high-HP blocks along its path without reflecting off them`() {
        val engine = PhysicsEngine()
        val destroyedBricks = mutableListOf<Brick>()
        engine.listener = object : PhysicsEngine.CollisionListener {
            override fun onBrickHit(brick: Brick, hitX: Float, hitY: Float, destroyed: Boolean) {
                if (destroyed) destroyedBricks.add(brick)
            }
            override fun onBallReturned(ball: Ball) = Unit
        }

        val brick1 = Brick(rect = RectF(460f, 650f, 560f, 750f), hp = 99, maxHp = 99)
        val brick2 = Brick(rect = RectF(460f, 520f, 560f, 620f), hp = 250, maxHp = 250)
        val offPathBrick = Brick(rect = RectF(100f, 520f, 200f, 620f), hp = 50, maxHp = 50)

        val fireball = Ball(
            x = 510f,
            y = 780f,
            vx = 0f,
            vy = -1800f,
            radius = 20f,
            active = true,
            isFireball = true,
        )

        engine.stepBall(
            ball = fireball,
            bricks = listOf(brick1, brick2, offPathBrick),
            dt = 0.2f,
            leftBound = 0f,
            rightBound = 1080f,
            topBound = 100f,
            bottomBound = 1800f,
        )

        assertFalse("First high-HP block in path should be destroyed", brick1.isAlive)
        assertFalse("Second high-HP block in path should also be destroyed", brick2.isAlive)
        assertTrue("Block outside fireball path should survive", offPathBrick.isAlive)
        assertEquals(2, destroyedBricks.size)
        assertTrue("Fireball should continue moving upward along its path", fireball.vy < 0f)
    }

    @Test
    fun `voidDrainEvent decreases ball count each wave while active and respects safe floor`() {
        val manager = com.yourstudio.neonricochet.model.VoidDrainEventManager(
            minBallCount = 2,
            minWaveToTrigger = 3,
            triggerChance = 1.0f, // Deterministic trigger for testing
        )
        val rng = kotlin.random.Random(42)

        // Before minWaveToTrigger, normal +1 ball growth
        val wave2 = manager.onWaveCompleted(nextWave = 2, currentBallCount = 8, random = rng)
        assertEquals(9, wave2.newBallCount)
        assertEquals(1, wave2.ballDelta)
        assertEquals(com.yourstudio.neonricochet.model.VoidDrainUpdate.NONE, wave2.eventUpdate)

        // Wave 3 triggers Void Drain: ball count immediately decreases by 1
        val wave3 = manager.onWaveCompleted(nextWave = 3, currentBallCount = wave2.newBallCount, random = rng)
        assertEquals(8, wave3.newBallCount)
        assertEquals(-1, wave3.ballDelta)
        assertEquals(com.yourstudio.neonricochet.model.VoidDrainUpdate.STARTED, wave3.eventUpdate)
        assertTrue("Void Drain should remain active after triggering", manager.isActive)

        // Subsequent waves keep decreasing balls until anomaly ends
        var balls = wave3.newBallCount
        var w = 4
        while (manager.isActive) {
            val res = manager.onWaveCompleted(nextWave = w++, currentBallCount = balls, random = rng)
            assertEquals("Ball count should decrease by 1 each drain wave", balls - 1, res.newBallCount)
            balls = res.newBallCount
        }

        // After anomaly ends, normal +1 ball growth resumes during cooldown
        val recovery = manager.onWaveCompleted(nextWave = w, currentBallCount = balls, random = rng)
        assertEquals(balls + 1, recovery.newBallCount)
        assertEquals(com.yourstudio.neonricochet.model.VoidDrainUpdate.NONE, recovery.eventUpdate)
    }

    @Test
    fun `voidDrainEvent never drops balls below minBallCount and can be purged early`() {
        val manager = com.yourstudio.neonricochet.model.VoidDrainEventManager(
            minBallCount = 2,
            minWaveToTrigger = 3,
            triggerChance = 1.0f,
        )
        val rng = kotlin.random.Random(7)

        // Trigger with 5 balls
        manager.onWaveCompleted(nextWave = 3, currentBallCount = 5, random = rng)
        assertTrue(manager.isActive)

        // Even if currentBallCount is already at minBallCount, never drops below 2
        val clamped = manager.onWaveCompleted(nextWave = 4, currentBallCount = 2, random = rng)
        assertEquals(2, clamped.newBallCount)

        // Early purge clears active state
        assertTrue(manager.purgeEarly(rng))
        assertFalse(manager.isActive)
    }

    @Test
    fun `triggerMagneticPulse ignores zero-speed balls without producing NaN`() {
        val engine = PhysicsEngine()
        val brick = Brick(rect = RectF(500f, 300f, 600f, 400f), hp = 5, maxHp = 5)
        val stationaryBall = Ball(x = 200f, y = 600f, vx = 0f, vy = 0f, active = true)

        engine.triggerMagneticPulse(balls = listOf(stationaryBall), bricks = listOf(brick), maxSpeed = 2000f)

        assertFalse("Ball vx must not become NaN", stationaryBall.vx.isNaN())
        assertFalse("Ball vy must not become NaN", stationaryBall.vy.isNaN())
    }

    @Test
    fun `computeTrajectoryPath stops at brick impact and reflects bounce segment`() {
        val engine = PhysicsEngine()
        val brick = Brick(rect = RectF(460f, 500f, 620f, 580f), hp = 10, maxHp = 10)

        val path = engine.computeTrajectoryPath(
            startX = 540f,
            startY = 1500f,
            dirX = 0f,
            dirY = -1f,
            ballRadius = 16f,
            bricks = listOf(brick),
            leftBound = 0f,
            rightBound = 1080f,
            topBound = 180f,
            bottomBound = 1600f,
        )

        assertEquals(3, path.size)
        assertEquals(540f, path[1].x, 1f)
        // Impact should be at brick bottom + ballRadius = 580 + 16 = 596
        assertEquals(596f, path[1].y, 1f)
        assertTrue("Reflected segment should bounce downward from brick bottom", path[2].y > path[1].y)
    }

    @Test
    fun `computeTrajectoryPath reflects off side wall toward arena center`() {
        val engine = PhysicsEngine()
        val path = engine.computeTrajectoryPath(
            startX = 200f,
            startY = 1200f,
            dirX = -0.707f,
            dirY = -0.707f,
            ballRadius = 16f,
            bricks = emptyList(),
            leftBound = 0f,
            rightBound = 1080f,
            topBound = 180f,
            bottomBound = 1600f,
        )

        assertEquals(3, path.size)
        assertEquals(16f, path[1].x, 1f)
        assertTrue("Bounce segment should reflect rightward off left wall", path[2].x > path[1].x)
        assertTrue("Bounce segment should continue upward", path[2].y < path[1].y)
    }

    @Test
    fun `pulseChargeManager recharges to full after earning 10 percent of total score`() {
        val manager = com.yourstudio.neonricochet.model.PulseChargeManager()
        assertTrue("Pulse should start ready on a new game", manager.isReady)
        assertEquals(1f, manager.chargeRatio, 0.001f)

        // Consume pulse at total score = 1000 -> requires 10% = 100 points to refill
        assertTrue(manager.consumePulse(currentTotalScore = 1000))
        assertFalse("Pulse should be empty right after use", manager.isReady)
        assertEquals(100, manager.requiredScore)
        assertEquals(0f, manager.chargeRatio, 0.001f)

        // Earning 40 points -> 40% charged, not ready yet
        assertFalse(manager.onScoreAdded(40))
        assertEquals(0.40f, manager.chargeRatio, 0.001f)
        assertEquals(60, manager.remainingScore)

        // Earning remaining 60 points -> hits 100% FULL and signals completion
        assertTrue(manager.onScoreAdded(60))
        assertTrue(manager.isReady)
        assertEquals(1f, manager.chargeRatio, 0.001f)
        assertEquals(0, manager.remainingScore)

        // Consuming again at score 2500 requires 10% = 250 points
        assertTrue(manager.consumePulse(currentTotalScore = 2500))
        assertEquals(250, manager.requiredScore)
    }

    @Test
    fun `rushBallsToBottom pulls active balls straight to floor past bricks`() {
        val engine = PhysicsEngine()
        val blockingBrick = Brick(rect = RectF(460f, 1100f, 620f, 1200f), hp = 99, maxHp = 99)
        val ball = Ball(x = 540f, y = 900f, vx = 1500f, vy = 10f, radius = 16f, active = true)

        engine.rushBallsToBottom(balls = listOf(ball), targetX = 540f, bottomBound = 1600f, rushSpeed = 3800f)
        assertTrue("Ball should enter rushing state", ball.isRushing)
        assertTrue("Rushing ball should head rapidly downward", ball.vy > 3000f)

        engine.stepBall(
            ball = ball,
            bricks = listOf(blockingBrick),
            dt = 0.25f,
            leftBound = 0f,
            rightBound = 1080f,
            topBound = 180f,
            bottomBound = 1600f,
        )

        assertFalse("Rushing ball should have reached the bottom floor", ball.active)
        assertTrue("Rushing ball should be marked returned", ball.returned)
        assertEquals("Brick should not block rushing recall", 99, blockingBrick.hp)
    }

    @Test
    fun `side wall bounce prevents flat horizontal infinite loops`() {
        val engine = PhysicsEngine()
        val flatBall = Ball(x = 25f, y = 900f, vx = -1600f, vy = 0f, radius = 16f, active = true)

        engine.stepBall(
            ball = flatBall,
            bricks = emptyList(),
            dt = 0.02f,
            leftBound = 0f,
            rightBound = 1080f,
            topBound = 180f,
            bottomBound = 1600f,
        )

        assertTrue("Ball should reflect off left wall", flatBall.vx > 0f)
        assertTrue("Ball should gain downward vertical speed instead of looping flat", flatBall.vy > 150f)
    }

    @Test
    fun `upgradeManager banks perk points every 10 waves and consumes them only when claimed`() {
        val manager = com.yourstudio.neonricochet.model.UpgradeManager()
        assertFalse("Should start with no pending perk points", manager.hasPendingPerk)

        // Wave 5 should no longer trigger a perk
        assertFalse(manager.onWaveReached(5))
        assertEquals(0, manager.pendingPerkPoints)

        // Wave 10 and Wave 20 should bank 2 perk points without losing either
        assertTrue(manager.onWaveReached(10))
        assertTrue(manager.onWaveReached(20))
        assertTrue(manager.hasPendingPerk)
        assertEquals(2, manager.pendingPerkPoints)

        // Claiming one consumes 1 point and leaves 1 banked
        assertTrue(manager.claimUpgrade(com.yourstudio.neonricochet.model.UpgradeType.FROST))
        assertEquals(1, manager.getLevel(com.yourstudio.neonricochet.model.UpgradeType.FROST))
        assertEquals(1, manager.pendingPerkPoints)

        // Claiming second consumes final point; further claims fail safely
        assertTrue(manager.claimUpgrade(com.yourstudio.neonricochet.model.UpgradeType.OVERCHARGE))
        assertFalse(manager.hasPendingPerk)
        assertFalse(manager.claimUpgrade(com.yourstudio.neonricochet.model.UpgradeType.PLASMA))
        assertEquals(0, manager.getLevel(com.yourstudio.neonricochet.model.UpgradeType.PLASMA))

        // Reset clears both levels and pending points
        manager.onWaveReached(30)
        manager.reset()
        assertEquals(0, manager.pendingPerkPoints)
        assertEquals(0, manager.getLevel(com.yourstudio.neonricochet.model.UpgradeType.FROST))
    }

    @Test
    fun `scoreShareFormatter formats commas and builds social share caption with best badge`() {
        assertEquals("8,515", com.yourstudio.neonricochet.model.ScoreShareFormatter.formatScore(8515))
        assertEquals("0", com.yourstudio.neonricochet.model.ScoreShareFormatter.formatScore(-10))

        val newBestMsg = com.yourstudio.neonricochet.model.ScoreShareFormatter.buildShareText(
            score = 12450,
            wave = 32,
            bestScore = 12450,
            isNewBest = true,
        )
        assertTrue(newBestMsg.contains("12,450"))
        assertTrue(newBestMsg.contains("NEW BEST!"))
        assertTrue(newBestMsg.contains("Wave 32"))
        assertTrue(newBestMsg.contains("#SparkBreaker"))

        val regularMsg = com.yourstudio.neonricochet.model.ScoreShareFormatter.buildShareText(
            score = 4200,
            wave = 14,
            bestScore = 12450,
            isNewBest = false,
        )
        assertTrue(regularMsg.contains("4,200"))
        assertTrue(regularMsg.contains("Personal Best: 12,450"))
        assertFalse(regularMsg.contains("NEW BEST!"))
    }

    @Test
    fun `ballColorCycle transitions gradually from blue to green to orange to purple and back to blue`() {
        val blue = com.yourstudio.neonricochet.model.BallColorCycle.coreColorAtProgress(0.0f)
        val blueToGreenMid = com.yourstudio.neonricochet.model.BallColorCycle.coreColorAtProgress(0.125f)
        val green = com.yourstudio.neonricochet.model.BallColorCycle.coreColorAtProgress(0.25f)
        val orange = com.yourstudio.neonricochet.model.BallColorCycle.coreColorAtProgress(0.50f)
        val purple = com.yourstudio.neonricochet.model.BallColorCycle.coreColorAtProgress(0.75f)
        val wrappedBlue = com.yourstudio.neonricochet.model.BallColorCycle.coreColorAtProgress(1.0f)

        // Exact loop closure back to blue
        assertEquals(blue, wrappedBlue)

        // Verify distinct dominant channels at each stop
        assertTrue("Blue stop should be strongly blue", android.graphics.Color.blue(blue) > 200)
        assertTrue("Green stop should be strongly green", android.graphics.Color.green(green) > 200 && android.graphics.Color.red(green) < 50)
        assertTrue("Orange stop should be strongly red/amber", android.graphics.Color.red(orange) > 220 && android.graphics.Color.blue(orange) < 40)
        assertTrue("Purple stop should be strongly red + blue", android.graphics.Color.red(purple) > 150 && android.graphics.Color.blue(purple) > 200)

        // Midpoint between blue and green should blend smoothly between the two stops
        assertFalse(blueToGreenMid == blue)
        assertFalse(blueToGreenMid == green)
        assertTrue(android.graphics.Color.blue(blueToGreenMid) in android.graphics.Color.blue(green)..android.graphics.Color.blue(blue))
    }

    @Test
    fun `gameSkin classifies Neon, Wood, and Air as Free and all other 8 skins as Paid with Play product IDs`() {
        val skins = com.yourstudio.neonricochet.model.GameSkin.entries
        assertEquals(11, skins.size)
        assertEquals(com.yourstudio.neonricochet.model.GameSkin.NEON, com.yourstudio.neonricochet.model.GameSkin.DEFAULT)
        assertEquals(com.yourstudio.neonricochet.model.GameSkin.NEON, skins.first())

        assertEquals(
            listOf(
                com.yourstudio.neonricochet.model.GameSkin.NEON,
                com.yourstudio.neonricochet.model.GameSkin.WOOD,
                com.yourstudio.neonricochet.model.GameSkin.AIR_BALLOON,
            ),
            com.yourstudio.neonricochet.model.GameSkin.FREE_SKINS,
        )
        assertEquals(8, com.yourstudio.neonricochet.model.GameSkin.PAID_SKINS.size)

        for (skin in skins) {
            assertEquals(skin, com.yourstudio.neonricochet.model.GameSkin.fromStorageKey(skin.storageKey))
            assertTrue("Star palette must be non-empty for $skin", skin.starPalette().isNotEmpty())
            if (skin.isFree) {
                assertFalse("Free skin must not be marked paid", skin.isPaid)
                assertEquals(null, skin.playProductId)
            } else {
                assertTrue("Paid skin must have a Play Billing product ID", !skin.playProductId.isNullOrBlank())
                assertEquals(skin, com.yourstudio.neonricochet.model.GameSkin.fromProductId(skin.playProductId))
            }
        }
        assertEquals(
            com.yourstudio.neonricochet.model.GameSkin.NEON,
            com.yourstudio.neonricochet.model.GameSkin.fromStorageKey("unknown_skin"),
        )
        assertFalse(
            "Wood and Glass skins should have distinct brick tones",
            com.yourstudio.neonricochet.model.GameSkin.WOOD.brickColorForHp(10, 10) ==
                com.yourstudio.neonricochet.model.GameSkin.GLASS.brickColorForHp(10, 10),
        )
        assertFalse(
            "Diamond and Church Bell skins should have distinct brick tones",
            com.yourstudio.neonricochet.model.GameSkin.DIAMOND.brickColorForHp(10, 10) ==
                com.yourstudio.neonricochet.model.GameSkin.CHURCH_BELL.brickColorForHp(10, 10),
        )
    }

    @Test
    fun `skinPricing returns Rs 49 by default and respects live store price override`() {
        assertTrue(com.yourstudio.neonricochet.model.SkinPricing.isIndia("IN"))
        assertTrue(com.yourstudio.neonricochet.model.SkinPricing.isIndia("in"))
        assertFalse(com.yourstudio.neonricochet.model.SkinPricing.isIndia("US"))
        assertFalse(com.yourstudio.neonricochet.model.SkinPricing.isIndia("GB"))

        assertEquals("Rs. 49", com.yourstudio.neonricochet.model.SkinPricing.paidTierPriceLabel("IN"))
        assertEquals("Rs. 49", com.yourstudio.neonricochet.model.SkinPricing.paidTierPriceLabel("US"))
        assertEquals("Rs. 49", com.yourstudio.neonricochet.model.SkinPricing.paidTierPriceLabel("JP"))

        assertEquals(
            "FREE",
            com.yourstudio.neonricochet.model.SkinPricing.priceLabelForSkin(
                skin = com.yourstudio.neonricochet.model.GameSkin.WOOD,
                countryCode = "IN",
            ),
        )
        assertEquals(
            "Rs. 49",
            com.yourstudio.neonricochet.model.SkinPricing.priceLabelForSkin(
                skin = com.yourstudio.neonricochet.model.GameSkin.DIAMOND,
                countryCode = "IN",
            ),
        )
        assertEquals(
            "Rs. 49",
            com.yourstudio.neonricochet.model.SkinPricing.priceLabelForSkin(
                skin = com.yourstudio.neonricochet.model.GameSkin.DIAMOND,
                countryCode = "US",
            ),
        )
        assertEquals(
            "€1.49",
            com.yourstudio.neonricochet.model.SkinPricing.priceLabelForSkin(
                skin = com.yourstudio.neonricochet.model.GameSkin.DIAMOND,
                countryCode = "DE",
                storeLocalizedPrice = "€1.49",
            ),
        )
    }

    @Test
    fun `skinUnlockManager unlocks 3 Free skins by default and tracks Paid skin purchases and cloud sync`() {
        val manager = com.yourstudio.neonricochet.model.SkinUnlockManager(prefs = null)
        // Only the 3 free skins (Neon, Wood, Air Balloon) are unlocked by default
        assertEquals(3, manager.unlockedCount())
        assertTrue(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.NEON))
        assertTrue(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.WOOD))
        assertTrue(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.AIR_BALLOON))
        assertFalse(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.GLASS))
        assertFalse(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.WATER_BALLOON))
        assertFalse(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.HOT_LAVA))
        assertFalse(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.DIAMOND))

        // Purchasing a paid skin unlocks it
        assertTrue(manager.markPurchased(com.yourstudio.neonricochet.model.GameSkin.DIAMOND))
        assertTrue(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.DIAMOND))
        assertEquals(4, manager.unlockedCount())

        // Syncing cloud-owned skin keys unlocks them locally too
        manager.syncOwnedFromExternal(listOf("glass", "church_bell", "unknown_ignored"))
        assertTrue(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.GLASS))
        assertTrue(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.CHURCH_BELL))
        assertEquals(6, manager.unlockedCount())

        // Account switch resets paid skins back to the 3 free skins
        manager.resetPurchasedForAccountSwitch()
        assertEquals(3, manager.unlockedCount())
        assertFalse(manager.isUnlocked(com.yourstudio.neonricochet.model.GameSkin.DIAMOND))
    }

    @Test
    fun `skinSoundSynthesizer produces valid non-silent PCM WAV files for all ten custom skins`() {
        val customSkins = com.yourstudio.neonricochet.model.GameSkin.entries.filter {
            it != com.yourstudio.neonricochet.model.GameSkin.NEON
        }
        assertEquals(10, customSkins.size)
        val breakHashes = mutableSetOf<Int>()
        for (skin in customSkins) {
            for (kind in SkinSoundSynthesizer.SoundKind.entries) {
                val wav = SkinSoundSynthesizer.synthesizeWavBytes(skin, kind)
                assertTrue("WAV must contain header + PCM payload for $skin/$kind", wav.size > 2000)
                // Verify RIFF....WAVE magic header
                assertEquals('R'.code.toByte(), wav[0])
                assertEquals('I'.code.toByte(), wav[1])
                assertEquals('F'.code.toByte(), wav[2])
                assertEquals('F'.code.toByte(), wav[3])
                assertEquals('W'.code.toByte(), wav[8])
                assertEquals('A'.code.toByte(), wav[9])
                assertEquals('V'.code.toByte(), wav[10])
                assertEquals('E'.code.toByte(), wav[11])
                // Ensure payload is non-silent
                var hasNonZero = false
                for (i in 44 until wav.size) {
                    if (wav[i].toInt() != 0) {
                        hasNonZero = true
                        break
                    }
                }
                assertTrue("Synthesized audio for $skin/$kind must not be silent", hasNonZero)
                if (kind == SkinSoundSynthesizer.SoundKind.BREAK) {
                    breakHashes.add(wav.contentHashCode())
                }
            }
        }
        assertEquals("Every custom skin should generate a unique break sound", customSkins.size, breakHashes.size)
    }
}
