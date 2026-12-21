package com.yourstudio.neonricochet.engine

import android.graphics.*
import com.yourstudio.neonricochet.model.BallColorCycle
import com.yourstudio.neonricochet.model.Brick
import com.yourstudio.neonricochet.model.GameSkin
import com.yourstudio.neonricochet.model.Particle
import kotlin.math.*

/**
 * Zero-allocation themed 3D canvas renderer for all selectable arena skins:
 * Wooden, Crystal Glass, Water Balloon, Air Balloon, Hot Lava, and Classic Neon.
 */
class SkinRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 9f }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    private val tempRect = RectF()
    private val clipPath = Path()
    private val bottomPath = Path()
    private val sidePath = Path()
    private val detailPath = Path()

    fun brickParticleColor(brick: Brick, skin: GameSkin): Int {
        if (brick.isPrismatic) return brick.getNeonColor()
        return when (skin) {
            GameSkin.NEON -> brick.getNeonColor()
            GameSkin.WOOD -> Color.parseColor("#E09F3E")
            GameSkin.GLASS -> Color.parseColor("#E0F2FE")
            GameSkin.WATER_BALLOON -> Color.parseColor("#38BDF8")
            GameSkin.AIR_BALLOON -> skin.brickColorForHp(brick.hp, brick.maxHp)
            GameSkin.HOT_LAVA -> Color.parseColor("#FF6D00")
            GameSkin.DIAMOND -> Color.parseColor("#A5F3FC")
            GameSkin.CHARCOAL -> Color.parseColor("#78716C")
            GameSkin.PLANT_LEAF -> Color.parseColor("#4ADE80")
            GameSkin.FIRE -> Color.parseColor("#FFAB00")
            GameSkin.CHURCH_BELL -> Color.parseColor("#FCD34D")
        }
    }

    fun trailColor(skin: GameSkin, cycledBallCore: Int, isRushing: Boolean, isMini: Boolean): Int {
        val alpha = when {
            isRushing -> 195
            isMini -> 130
            else -> 125
        }
        val base = when (skin) {
            GameSkin.NEON -> cycledBallCore
            GameSkin.WOOD -> Color.parseColor("#F59E0B")
            GameSkin.GLASS -> Color.parseColor("#BAE6FD")
            GameSkin.WATER_BALLOON -> Color.parseColor("#38BDF8")
            GameSkin.AIR_BALLOON -> cycledBallCore
            GameSkin.HOT_LAVA -> Color.parseColor("#FF6D00")
            GameSkin.DIAMOND -> Color.parseColor("#E0F2FE")
            GameSkin.CHARCOAL -> Color.parseColor("#FB923C")
            GameSkin.PLANT_LEAF -> Color.parseColor("#4ADE80")
            GameSkin.FIRE -> Color.parseColor("#FF9100")
            GameSkin.CHURCH_BELL -> Color.parseColor("#FBBF24")
        }
        return Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base))
    }

    fun drawThemedBrick(
        canvas: Canvas,
        brick: Brick,
        skin: GameSkin,
        viewWidth: Float,
        elapsedTime: Float,
        brickTextPaint: Paint,
    ) {
        if (skin == GameSkin.NEON || brick.isPrismatic) {
            drawNeonOrPrismaticBrick(canvas, brick, viewWidth, elapsedTime, brickTextPaint)
            return
        }
        when (skin) {
            GameSkin.NEON -> drawNeonOrPrismaticBrick(canvas, brick, viewWidth, elapsedTime, brickTextPaint)
            GameSkin.WOOD -> drawWoodenBrick(canvas, brick, viewWidth, brickTextPaint)
            GameSkin.GLASS -> drawGlassBrick(canvas, brick, viewWidth, brickTextPaint)
            GameSkin.WATER_BALLOON -> drawWaterBalloonBrick(canvas, brick, elapsedTime, brickTextPaint)
            GameSkin.AIR_BALLOON -> drawAirBalloonBrick(canvas, brick, elapsedTime, brickTextPaint)
            GameSkin.HOT_LAVA -> drawHotLavaBrick(canvas, brick, viewWidth, elapsedTime, brickTextPaint)
            GameSkin.DIAMOND -> drawDiamondBrick(canvas, brick, viewWidth, elapsedTime, brickTextPaint)
            GameSkin.CHARCOAL -> drawCharcoalBrick(canvas, brick, viewWidth, elapsedTime, brickTextPaint)
            GameSkin.PLANT_LEAF -> drawPlantLeafBrick(canvas, brick, elapsedTime, brickTextPaint)
            GameSkin.FIRE -> drawFireBrick(canvas, brick, viewWidth, elapsedTime, brickTextPaint)
            GameSkin.CHURCH_BELL -> drawChurchBellBrick(canvas, brick, viewWidth, elapsedTime, brickTextPaint)
        }
    }

    // =========================================================================
    // 1. WOODEN BRICK (carved hardwood planks with grain lines & brass pegs)
    // =========================================================================
    private fun drawWoodenBrick(canvas: Canvas, brick: Brick, viewWidth: Float, textPaint: Paint) {
        val r = brick.rect
        val base = GameSkin.WOOD.brickColorForHp(brick.hp, brick.maxHp)
        val red = Color.red(base)
        val green = Color.green(base)
        val blue = Color.blue(base)

        val recoil = 1f - brick.hitFlash * 0.42f
        val normX = ((r.centerX() - viewWidth * 0.5f) / (viewWidth * 0.5f).coerceAtLeast(1f))
        val dx = -normX * 10f * recoil
        val dy = 11f * recoil

        // Drop shadow
        tempRect.set(r.left + dx * 1.4f, r.top + dy * 1.45f, r.right + dx * 1.4f, r.bottom + dy * 1.45f)
        shadowPaint.color = Color.argb(145, 10, 5, 2)
        canvas.drawRoundRect(tempRect, 12f, 12f, shadowPaint)

        // 3D dark oak extruded bottom & side
        drawExtrudedSides(
            canvas, r, dx, dy,
            bottomColor = Color.rgb((red * 0.45f).toInt(), (green * 0.42f).toInt(), (blue * 0.36f).toInt()),
            sideColor = Color.rgb((red * 0.58f).toInt(), (green * 0.54f).toInt(), (blue * 0.46f).toInt()),
        )

        // Main timber face with warm vertical wood gradient
        val topTone = Color.rgb((red * 1.18f).toInt().coerceAtMost(255), (green * 1.14f).toInt().coerceAtMost(255), (blue * 1.05f).toInt().coerceAtMost(255))
        val botTone = Color.rgb((red * 0.72f).toInt(), (green * 0.68f).toInt(), (blue * 0.62f).toInt())
        fillPaint.shader = LinearGradient(r.left, r.top, r.left, r.bottom, topTone, botTone, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(r, 12f, 12f, fillPaint)
        fillPaint.shader = null

        // Clipped procedural wood grain lines & growth knot arc
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(r, 12f, 12f, Path.Direction.CW)
        canvas.clipPath(clipPath)

        val grainSeed = ((r.left * 0.13f + brick.maxHp * 1.7f) % 6f)
        strokePaint.color = Color.argb(65, 42, 20, 8)
        strokePaint.strokeWidth = 2.4f
        for (line in 0..4) {
            val gy = r.top + r.height() * (0.16f + line * 0.17f)
            detailPath.reset()
            detailPath.moveTo(r.left - 4f, gy)
            val bend = sin(grainSeed + line * 1.3f) * 6f
            detailPath.quadTo(r.centerX(), gy + bend, r.right + 4f, gy - bend * 0.5f)
            canvas.drawPath(detailPath, strokePaint)
        }
        // Subtle lighter wood highlight fiber
        strokePaint.color = Color.argb(42, 255, 224, 178)
        strokePaint.strokeWidth = 1.6f
        canvas.drawLine(r.left + 8f, r.top + 8f, r.right - 8f, r.top + 8f, strokePaint)

        // Hit flash warm highlight
        if (brick.hitFlash > 0f) {
            fillPaint.color = Color.argb((145 * brick.hitFlash).toInt(), 255, 243, 205)
            canvas.drawRect(r, fillPaint)
        }
        canvas.restore()

        // Carved bevel frame & corner brass pins
        strokePaint.color = Color.parseColor("#5C3317")
        strokePaint.strokeWidth = 3.5f
        canvas.drawRoundRect(r, 12f, 12f, strokePaint)

        fillPaint.color = Color.argb(180, 245, 198, 108)
        val inset = 9f
        canvas.drawCircle(r.left + inset, r.top + inset, 2.4f, fillPaint)
        canvas.drawCircle(r.right - inset, r.top + inset, 2.4f, fillPaint)
        canvas.drawCircle(r.left + inset, r.bottom - inset, 2.4f, fillPaint)
        canvas.drawCircle(r.right - inset, r.bottom - inset, 2.4f, fillPaint)

        drawEmbossedBrickLabel(canvas, r, brick.hp.toString(), Color.parseColor("#FFF8E1"), textPaint)
    }

    // =========================================================================
    // 2. GLASS BRICK (translucent crystal tile with glare + progressive cracks)
    // =========================================================================
    private fun drawGlassBrick(canvas: Canvas, brick: Brick, viewWidth: Float, textPaint: Paint) {
        val r = brick.rect
        val base = GameSkin.GLASS.brickColorForHp(brick.hp, brick.maxHp)
        val red = Color.red(base)
        val green = Color.green(base)
        val blue = Color.blue(base)

        val recoil = 1f - brick.hitFlash * 0.42f
        val normX = ((r.centerX() - viewWidth * 0.5f) / (viewWidth * 0.5f).coerceAtLeast(1f))
        val dx = -normX * 10f * recoil
        val dy = 10f * recoil

        // Cool refractive drop shadow
        tempRect.set(r.left + dx * 1.35f, r.top + dy * 1.4f, r.right + dx * 1.35f, r.bottom + dy * 1.4f)
        shadowPaint.color = Color.argb(105, 4, 18, 38)
        canvas.drawRoundRect(tempRect, 14f, 14f, shadowPaint)

        // Translucent crystal side faces
        drawExtrudedSides(
            canvas, r, dx, dy,
            bottomColor = Color.argb(155, (red * 0.55f).toInt(), (green * 0.65f).toInt(), (blue * 0.85f).toInt()),
            sideColor = Color.argb(180, (red * 0.72f).toInt(), (green * 0.80f).toInt(), (blue * 0.95f).toInt()),
        )

        // Frosted crystalline translucent body
        fillPaint.shader = LinearGradient(
            r.left, r.top, r.right, r.bottom,
            intArrayOf(
                Color.argb(128, 240, 250, 255),
                Color.argb(92, red, green, blue),
                Color.argb(135, (red * 0.7f).toInt(), (green * 0.85f).toInt(), 255),
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(r, 14f, 14f, fillPaint)
        fillPaint.shader = null

        // Clipped diagonal glass reflection streaks & damage fracture lines
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(r, 14f, 14f, Path.Direction.CW)
        canvas.clipPath(clipPath)

        // Diagonal crystalline sheen bands
        detailPath.reset()
        detailPath.moveTo(r.left - 8f, r.top + r.height() * 0.48f)
        detailPath.lineTo(r.left + r.width() * 0.48f, r.top - 8f)
        detailPath.lineTo(r.left + r.width() * 0.70f, r.top - 8f)
        detailPath.lineTo(r.left - 8f, r.top + r.height() * 0.70f)
        detailPath.close()
        fillPaint.color = Color.argb(85, 255, 255, 255)
        canvas.drawPath(detailPath, fillPaint)

        detailPath.reset()
        detailPath.moveTo(r.left + r.width() * 0.76f, r.top - 8f)
        detailPath.lineTo(r.left + r.width() * 0.86f, r.top - 8f)
        detailPath.lineTo(r.left - 8f, r.top + r.height() * 0.86f)
        detailPath.lineTo(r.left - 8f, r.top + r.height() * 0.76f)
        detailPath.close()
        fillPaint.color = Color.argb(52, 255, 255, 255)
        canvas.drawPath(detailPath, fillPaint)

        // Progressive glass fracture cracks as HP drops!
        val hpRatio = (brick.hp.toFloat() / brick.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        if (hpRatio < 0.72f || brick.hitFlash > 0.1f) {
            val crackAlpha = ((1f - hpRatio) * 210f + brick.hitFlash * 95f).toInt().coerceIn(85, 245)
            strokePaint.color = Color.argb(crackAlpha, 240, 252, 255)
            strokePaint.strokeWidth = 2.0f
            val cx = r.centerX()
            val cy = r.centerY()
            canvas.drawLine(cx - 4f, cy - 2f, r.left + 10f, r.top + 12f, strokePaint)
            canvas.drawLine(cx - 4f, cy - 2f, r.right - 12f, r.top + 16f, strokePaint)
            if (hpRatio < 0.45f) {
                canvas.drawLine(cx, cy + 2f, r.left + 14f, r.bottom - 10f, strokePaint)
                canvas.drawLine(cx, cy + 2f, r.right - 8f, r.bottom - 14f, strokePaint)
                canvas.drawLine(r.left + r.width() * 0.30f, r.top + r.height() * 0.28f, r.left + 8f, r.centerY(), strokePaint)
            }
        }

        if (brick.hitFlash > 0f) {
            fillPaint.color = Color.argb((170 * brick.hitFlash).toInt(), 255, 255, 255)
            canvas.drawRect(r, fillPaint)
        }
        canvas.restore()

        // Crisp glowing crystal edges
        glowPaint.color = Color.argb(85, red, green, blue)
        canvas.drawRoundRect(r, 14f, 14f, glowPaint)
        strokePaint.color = Color.argb(235, 224, 242, 254)
        strokePaint.strokeWidth = 3.2f
        canvas.drawRoundRect(r, 14f, 14f, strokePaint)

        drawEmbossedBrickLabel(canvas, r, brick.hp.toString(), Color.WHITE, textPaint)
    }

    // =========================================================================
    // 3. WATER BALLOON BRICK (plump translucent water-filled cushion + slosh)
    // =========================================================================
    private fun drawWaterBalloonBrick(canvas: Canvas, brick: Brick, elapsedTime: Float, textPaint: Paint) {
        val r = brick.rect
        val base = GameSkin.WATER_BALLOON.brickColorForHp(brick.hp, brick.maxHp)
        val red = Color.red(base)
        val green = Color.green(base)
        val blue = Color.blue(base)

        // Elastic water jiggle on hit + subtle gentle wave breathing
        val wobble = sin(elapsedTime * 18f) * brick.hitFlash * 5.5f
        val left = r.left - wobble * 0.6f
        val right = r.right + wobble * 0.6f
        val top = r.top + wobble * 0.5f
        val bottom = r.bottom - wobble * 0.3f
        val cornerR = (r.width() * 0.38f).coerceAtLeast(22f)

        // Soft watery shadow
        tempRect.set(left + 4f, top + 9f, right + 4f, bottom + 9f)
        shadowPaint.color = Color.argb(120, 2, 18, 34)
        canvas.drawRoundRect(tempRect, cornerR, cornerR, shadowPaint)

        // Tiny tied water-balloon knot nub at the top center
        val knotX = (left + right) * 0.5f
        detailPath.reset()
        detailPath.moveTo(knotX - 7f, top + 2f)
        detailPath.lineTo(knotX + 7f, top + 2f)
        detailPath.lineTo(knotX + 10f, top - 7f)
        detailPath.lineTo(knotX - 10f, top - 7f)
        detailPath.close()
        fillPaint.color = Color.argb(225, (red * 0.85f).toInt(), (green * 0.92f).toInt(), blue)
        canvas.drawPath(detailPath, fillPaint)

        // Plump translucent balloon shell
        tempRect.set(left, top, right, bottom)
        fillPaint.shader = RadialGradient(
            left + (right - left) * 0.34f,
            top + (bottom - top) * 0.30f,
            (right - left) * 0.95f,
            intArrayOf(
                Color.argb(225, 186, 242, 255),
                Color.argb(205, red, green, blue),
                Color.argb(235, (red * 0.42f).toInt(), (green * 0.58f).toInt(), (blue * 0.78f).toInt()),
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(tempRect, cornerR, cornerR, fillPaint)
        fillPaint.shader = null

        // Clipped animated sloshing water wave inside the balloon
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(tempRect, cornerR, cornerR, Path.Direction.CW)
        canvas.clipPath(clipPath)

        val waveY = top + (bottom - top) * 0.56f
        val wavePhase = elapsedTime * 4.2f + r.left * 0.03f
        detailPath.reset()
        detailPath.moveTo(left - 6f, bottom + 6f)
        detailPath.lineTo(left - 6f, waveY + sin(wavePhase) * 5f)
        detailPath.quadTo(
            knotX,
            waveY + cos(wavePhase) * 9f,
            right + 6f,
            waveY - sin(wavePhase) * 5f,
        )
        detailPath.lineTo(right + 6f, bottom + 6f)
        detailPath.close()
        fillPaint.color = Color.argb(95, 103, 232, 249)
        canvas.drawPath(detailPath, fillPaint)

        // Bright water caustic arc near bottom rim
        strokePaint.color = Color.argb(125, 207, 250, 254)
        strokePaint.strokeWidth = 4f
        canvas.drawLine(left + 18f, bottom - 8f, right - 18f, bottom - 8f, strokePaint)

        if (brick.hitFlash > 0f) {
            fillPaint.color = Color.argb((145 * brick.hitFlash).toInt(), 224, 249, 255)
            canvas.drawRect(tempRect, fillPaint)
        }
        canvas.restore()

        // Wet glossy upper-left specular reflection drop
        fillPaint.color = Color.argb(185, 255, 255, 255)
        val sheenRect = RectF(left + 12f, top + 10f, left + (right - left) * 0.40f, top + (bottom - top) * 0.28f)
        canvas.drawOval(sheenRect, fillPaint)

        // Soft glossy membrane outline
        strokePaint.color = Color.argb(200, 165, 243, 252)
        strokePaint.strokeWidth = 2.8f
        canvas.drawRoundRect(tempRect, cornerR, cornerR, strokePaint)

        drawEmbossedBrickLabel(canvas, tempRect, brick.hp.toString(), Color.WHITE, textPaint)
    }

    // =========================================================================
    // 4. AIR BALLOON BRICK (glossy inflated latex balloon + knot & gentle bob)
    // =========================================================================
    private fun drawAirBalloonBrick(canvas: Canvas, brick: Brick, elapsedTime: Float, textPaint: Paint) {
        val r = brick.rect
        val base = GameSkin.AIR_BALLOON.brickColorForHp(brick.hp, brick.maxHp)
        val red = Color.red(base)
        val green = Color.green(base)
        val blue = Color.blue(base)

        val bob = sin(elapsedTime * 3.1f + r.left * 0.025f + r.top * 0.015f) * 3.2f
        val squish = brick.hitFlash * 5.5f
        val left = r.left - squish * 0.5f
        val right = r.right + squish * 0.5f
        val top = r.top + bob + squish * 0.4f
        val bottom = r.bottom + bob - squish * 0.3f - 5f
        val cx = (left + right) * 0.5f
        val cornerR = (r.width() * 0.46f).coerceAtLeast(24f)

        // Elevated soft shadow
        tempRect.set(left + 5f, top + 10f, right + 5f, bottom + 10f)
        shadowPaint.color = Color.argb(105, 8, 6, 26)
        canvas.drawRoundRect(tempRect, cornerR, cornerR, shadowPaint)

        // Pinched triangular latex tie-knot at bottom center + tiny curled string
        detailPath.reset()
        detailPath.moveTo(cx, bottom - 2f)
        detailPath.lineTo(cx - 8f, bottom + 9f)
        detailPath.lineTo(cx + 8f, bottom + 9f)
        detailPath.close()
        fillPaint.color = Color.rgb((red * 0.72f).toInt(), (green * 0.72f).toInt(), (blue * 0.72f).toInt())
        canvas.drawPath(detailPath, fillPaint)

        strokePaint.color = Color.argb(150, 241, 245, 249)
        strokePaint.strokeWidth = 2.0f
        val sway = sin(elapsedTime * 4.5f + r.left * 0.04f) * 4f
        detailPath.reset()
        detailPath.moveTo(cx, bottom + 9f)
        detailPath.quadTo(cx + sway, bottom + 15f, cx - sway * 0.6f, bottom + 21f)
        canvas.drawPath(detailPath, strokePaint)

        // Glossy inflated balloon body
        tempRect.set(left, top, right, bottom)
        val highlight = Color.rgb(
            (red + (255 - red) * 0.58f).toInt(),
            (green + (255 - green) * 0.58f).toInt(),
            (blue + (255 - blue) * 0.58f).toInt(),
        )
        val darkShade = Color.rgb((red * 0.52f).toInt(), (green * 0.52f).toInt(), (blue * 0.52f).toInt())
        fillPaint.shader = RadialGradient(
            left + (right - left) * 0.33f,
            top + (bottom - top) * 0.28f,
            (right - left) * 0.92f,
            intArrayOf(highlight, base, darkShade),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(tempRect, cornerR, cornerR, fillPaint)
        fillPaint.shader = null

        if (brick.hitFlash > 0f) {
            fillPaint.color = Color.argb((150 * brick.hitFlash).toInt(), 255, 255, 255)
            canvas.drawRoundRect(tempRect, cornerR, cornerR, fillPaint)
        }

        // Signature curved glossy latex window reflection
        fillPaint.color = Color.argb(175, 255, 255, 255)
        canvas.save()
        canvas.rotate(-22f, left + (right - left) * 0.28f, top + (bottom - top) * 0.26f)
        val glossRect = RectF(
            left + (right - left) * 0.16f,
            top + (bottom - top) * 0.17f,
            left + (right - left) * 0.42f,
            top + (bottom - top) * 0.34f,
        )
        canvas.drawOval(glossRect, fillPaint)
        canvas.restore()

        // Bright bouncy rim highlight
        strokePaint.color = Color.argb(145, 255, 255, 255)
        strokePaint.strokeWidth = 2.4f
        canvas.drawRoundRect(tempRect, cornerR, cornerR, strokePaint)

        drawEmbossedBrickLabel(canvas, tempRect, brick.hp.toString(), Color.WHITE, textPaint)
    }

    // =========================================================================
    // 5. HOT LAVA BRICK (charred volcanic basalt with pulsing molten cracks)
    // =========================================================================
    private fun drawHotLavaBrick(
        canvas: Canvas,
        brick: Brick,
        viewWidth: Float,
        elapsedTime: Float,
        textPaint: Paint,
    ) {
        val r = brick.rect
        val magmaColor = GameSkin.HOT_LAVA.brickColorForHp(brick.hp, brick.maxHp)
        val mR = Color.red(magmaColor)
        val mG = Color.green(magmaColor)
        val mB = Color.blue(magmaColor)

        val pulse = 0.72f + 0.28f * sin(elapsedTime * 5.2f + r.left * 0.02f + r.top * 0.015f)
        val recoil = 1f - brick.hitFlash * 0.42f
        val normX = ((r.centerX() - viewWidth * 0.5f) / (viewWidth * 0.5f).coerceAtLeast(1f))
        val dx = -normX * 10f * recoil
        val dy = 11f * recoil

        // Scorching magma glow halo beneath block
        glowPaint.color = Color.argb((115 * pulse + brick.hitFlash * 110f).toInt().coerceAtMost(245), mR, mG, mB)
        canvas.drawRoundRect(r, 12f, 12f, glowPaint)

        // Glowing volcanic extruded underside
        drawExtrudedSides(
            canvas, r, dx, dy,
            bottomColor = Color.rgb((mR * 0.65f).toInt(), (mG * 0.28f).toInt(), 8),
            sideColor = Color.rgb((mR * 0.80f).toInt(), (mG * 0.36f).toInt(), 10),
        )

        // Dark obsidian basalt rock surface
        fillPaint.shader = LinearGradient(
            r.left, r.top, r.right, r.bottom,
            intArrayOf(
                Color.parseColor("#2D1614"),
                Color.parseColor("#1A0A09"),
                Color.parseColor("#381510"),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(r, 12f, 12f, fillPaint)
        fillPaint.shader = null

        // Clipped glowing molten lava veins/fissures pulsing inside rock
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(r, 12f, 12f, Path.Direction.CW)
        canvas.clipPath(clipPath)

        val hpRatio = (brick.hp.toFloat() / brick.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        val heatBoost = ((1f - hpRatio) * 0.5f + brick.hitFlash * 0.7f).coerceIn(0f, 1f)

        // Wide molten orange aura along fissures
        strokePaint.color = Color.argb((165 + 85 * pulse).toInt().coerceAtMost(255), 255, 87, 34)
        strokePaint.strokeWidth = 6.5f + heatBoost * 3.5f
        drawLavaCrackPattern(canvas, r, strokePaint)

        // White-yellow incandescent core along fissures
        strokePaint.color = Color.argb((195 + 60 * pulse).toInt().coerceAtMost(255), 255, 224, 102)
        strokePaint.strokeWidth = 2.4f + heatBoost * 1.6f
        drawLavaCrackPattern(canvas, r, strokePaint)

        if (brick.hitFlash > 0f) {
            fillPaint.color = Color.argb((160 * brick.hitFlash).toInt(), 255, 214, 0)
            canvas.drawRect(r, fillPaint)
        }
        canvas.restore()

        // Glowing fiery crust rim
        strokePaint.color = Color.argb((205 + 50 * pulse).toInt().coerceAtMost(255), mR, mG, mB)
        strokePaint.strokeWidth = 3.2f
        canvas.drawRoundRect(r, 12f, 12f, strokePaint)

        drawEmbossedBrickLabel(canvas, r, brick.hp.toString(), Color.parseColor("#FFF9C4"), textPaint)
    }

    private fun drawLavaCrackPattern(canvas: Canvas, r: RectF, paint: Paint) {
        val cx = r.centerX()
        val cy = r.centerY()
        val w = r.width()
        val h = r.height()
        detailPath.reset()
        detailPath.moveTo(r.left + w * 0.12f, r.top)
        detailPath.lineTo(r.left + w * 0.34f, r.top + h * 0.38f)
        detailPath.lineTo(cx + w * 0.08f, cy + h * 0.14f)
        detailPath.lineTo(r.right - w * 0.10f, r.bottom)

        detailPath.moveTo(r.right, r.top + h * 0.28f)
        detailPath.lineTo(r.left + w * 0.62f, r.top + h * 0.45f)
        detailPath.lineTo(cx + w * 0.08f, cy + h * 0.14f)

        detailPath.moveTo(r.left, r.bottom - h * 0.24f)
        detailPath.lineTo(r.left + w * 0.34f, r.bottom - h * 0.30f)
        detailPath.lineTo(cx - w * 0.05f, cy + h * 0.10f)
        canvas.drawPath(detailPath, paint)
    }

    // =========================================================================
    // 6. DIAMOND BRICK (faceted brilliant-cut gemstone with rainbow dispersion)
    // =========================================================================
    private fun drawDiamondBrick(
        canvas: Canvas,
        brick: Brick,
        viewWidth: Float,
        elapsedTime: Float,
        textPaint: Paint,
    ) {
        val r = brick.rect
        val base = GameSkin.DIAMOND.brickColorForHp(brick.hp, brick.maxHp)
        val red = Color.red(base)
        val green = Color.green(base)
        val blue = Color.blue(base)
        val shimmer = 0.65f + 0.35f * sin(elapsedTime * 5.8f + r.left * 0.03f)

        val recoil = 1f - brick.hitFlash * 0.42f
        val normX = ((r.centerX() - viewWidth * 0.5f) / (viewWidth * 0.5f).coerceAtLeast(1f))
        val dx = -normX * 10f * recoil
        val dy = 10f * recoil

        tempRect.set(r.left + dx * 1.35f, r.top + dy * 1.4f, r.right + dx * 1.35f, r.bottom + dy * 1.4f)
        shadowPaint.color = Color.argb(120, 6, 12, 34)
        canvas.drawRoundRect(tempRect, 14f, 14f, shadowPaint)

        drawExtrudedSides(
            canvas, r, dx, dy,
            bottomColor = Color.argb(190, (red * 0.55f).toInt(), (green * 0.65f).toInt(), 245),
            sideColor = Color.argb(215, (red * 0.75f).toInt(), (green * 0.80f).toInt(), 255),
        )

        // Brilliant cut diamond gradient face
        fillPaint.shader = LinearGradient(
            r.left, r.top, r.right, r.bottom,
            intArrayOf(
                Color.argb(225, 240, 250, 255),
                Color.argb(175, red, green, blue),
                Color.argb(205, 192, 132, 252),
            ),
            floatArrayOf(0f, 0.50f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(r, 14f, 14f, fillPaint)
        fillPaint.shader = null

        // Crisp internal octahedral gemstone facet lines
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(r, 14f, 14f, Path.Direction.CW)
        canvas.clipPath(clipPath)

        val insetX = r.width() * 0.22f
        val insetY = r.height() * 0.22f
        // Upper bright table facet
        detailPath.reset()
        detailPath.moveTo(r.left, r.top)
        detailPath.lineTo(r.right, r.top)
        detailPath.lineTo(r.right - insetX, r.top + insetY)
        detailPath.lineTo(r.left + insetX, r.top + insetY)
        detailPath.close()
        fillPaint.color = Color.argb(115, 255, 255, 255)
        canvas.drawPath(detailPath, fillPaint)

        // Left crown dispersion facet
        detailPath.reset()
        detailPath.moveTo(r.left, r.top)
        detailPath.lineTo(r.left + insetX, r.top + insetY)
        detailPath.lineTo(r.left + insetX, r.bottom - insetY)
        detailPath.lineTo(r.left, r.bottom)
        detailPath.close()
        fillPaint.color = Color.argb(72, 165, 243, 252)
        canvas.drawPath(detailPath, fillPaint)

        // Facet wireframe lines
        strokePaint.color = Color.argb(190, 255, 255, 255)
        strokePaint.strokeWidth = 2.0f
        canvas.drawRect(r.left + insetX, r.top + insetY, r.right - insetX, r.bottom - insetY, strokePaint)
        canvas.drawLine(r.left, r.top, r.left + insetX, r.top + insetY, strokePaint)
        canvas.drawLine(r.right, r.top, r.right - insetX, r.top + insetY, strokePaint)
        canvas.drawLine(r.left, r.bottom, r.left + insetX, r.bottom - insetY, strokePaint)
        canvas.drawLine(r.right, r.bottom, r.right - insetX, r.bottom - insetY, strokePaint)

        if (brick.hitFlash > 0f) {
            fillPaint.color = Color.argb((175 * brick.hitFlash).toInt(), 255, 255, 255)
            canvas.drawRect(r, fillPaint)
        }
        canvas.restore()

        // Dazzling rim & animated corner sparkle star
        glowPaint.color = Color.argb((110 * shimmer).toInt(), 165, 243, 252)
        canvas.drawRoundRect(r, 14f, 14f, glowPaint)
        strokePaint.color = Color.WHITE
        strokePaint.strokeWidth = 3.0f
        canvas.drawRoundRect(r, 14f, 14f, strokePaint)

        val sx = r.right - 13f
        val sy = r.top + 13f
        val flare = 5f + 5f * shimmer
        strokePaint.color = Color.argb((225 * shimmer).toInt(), 255, 255, 255)
        strokePaint.strokeWidth = 2.2f
        canvas.drawLine(sx - flare, sy, sx + flare, sy, strokePaint)
        canvas.drawLine(sx, sy - flare, sx, sy + flare, strokePaint)

        drawEmbossedBrickLabel(canvas, r, brick.hp.toString(), Color.WHITE, textPaint)
    }

    // =========================================================================
    // 7. CHARCOAL BRICK (matte dark briquette with chalky texture & ember edge)
    // =========================================================================
    private fun drawCharcoalBrick(
        canvas: Canvas,
        brick: Brick,
        viewWidth: Float,
        elapsedTime: Float,
        textPaint: Paint,
    ) {
        val r = brick.rect
        val hpRatio = (brick.hp.toFloat() / brick.maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        val smolder = (0.55f + 0.45f * sin(elapsedTime * 3.8f + r.left * 0.04f)) * ((1f - hpRatio) * 0.7f + 0.3f)

        val recoil = 1f - brick.hitFlash * 0.42f
        val normX = ((r.centerX() - viewWidth * 0.5f) / (viewWidth * 0.5f).coerceAtLeast(1f))
        val dx = -normX * 10f * recoil
        val dy = 11f * recoil

        tempRect.set(r.left + dx * 1.4f, r.top + dy * 1.45f, r.right + dx * 1.4f, r.bottom + dy * 1.45f)
        shadowPaint.color = Color.argb(165, 4, 3, 4)
        canvas.drawRoundRect(tempRect, 10f, 10f, shadowPaint)

        drawExtrudedSides(
            canvas, r, dx, dy,
            bottomColor = Color.parseColor("#141213"),
            sideColor = Color.parseColor("#211E1F"),
        )

        // Matte raw carbon charcoal face
        fillPaint.shader = LinearGradient(
            r.left, r.top, r.right, r.bottom,
            intArrayOf(
                Color.parseColor("#3B3738"),
                Color.parseColor("#221F21"),
                Color.parseColor("#161416"),
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(r, 10f, 10f, fillPaint)
        fillPaint.shader = null

        // Clipped rough charcoal grain flecks + smoldering orange coal edge
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(r, 10f, 10f, Path.Direction.CW)
        canvas.clipPath(clipPath)

        // Chalky matte charcoal mineral flecks
        fillPaint.color = Color.argb(55, 168, 162, 158)
        for (i in 0..5) {
            val fx = r.left + r.width() * (0.15f + ((i * 29 + brick.maxHp * 7) % 70) / 100f)
            val fy = r.top + r.height() * (0.18f + ((i * 41 + brick.maxHp * 11) % 64) / 100f)
            canvas.drawCircle(fx, fy, 3.2f, fillPaint)
        }

        // Smoldering glowing coal fissure along bottom right
        val emberAlpha = ((95 + 150 * smolder + brick.hitFlash * 100f)).toInt().coerceIn(50, 250)
        strokePaint.color = Color.argb(emberAlpha, 234, 88, 12)
        strokePaint.strokeWidth = 4.2f
        canvas.drawLine(r.left + 12f, r.bottom - 10f, r.right - 16f, r.bottom - 14f, strokePaint)
        strokePaint.color = Color.argb((emberAlpha * 0.85f).toInt(), 253, 186, 116)
        strokePaint.strokeWidth = 1.8f
        canvas.drawLine(r.left + 16f, r.bottom - 10f, r.right - 20f, r.bottom - 14f, strokePaint)

        if (brick.hitFlash > 0f) {
            fillPaint.color = Color.argb((140 * brick.hitFlash).toInt(), 251, 146, 60)
            canvas.drawRect(r, fillPaint)
        }
        canvas.restore()

        strokePaint.color = Color.argb(215, 87, 83, 78)
        strokePaint.strokeWidth = 3.0f
        canvas.drawRoundRect(r, 10f, 10f, strokePaint)

        drawEmbossedBrickLabel(canvas, r, brick.hp.toString(), Color.parseColor("#F5F5F4"), textPaint)
    }

    // =========================================================================
    // 8. PLANT LEAF BRICK (lush organic leaf with veins & glistening dewdrop)
    // =========================================================================
    private fun drawPlantLeafBrick(
        canvas: Canvas,
        brick: Brick,
        elapsedTime: Float,
        textPaint: Paint,
    ) {
        val r = brick.rect
        val base = GameSkin.PLANT_LEAF.brickColorForHp(brick.hp, brick.maxHp)
        val red = Color.red(base)
        val green = Color.green(base)
        val blue = Color.blue(base)
        val sway = sin(elapsedTime * 3.0f + r.left * 0.03f) * 2.2f

        // Asymmetric leaf-shaped rounded rect path (pointed top-right & bottom-left)
        val bigR = (r.width() * 0.42f).coerceAtLeast(20f)
        val tipR = 7f
        val radii = floatArrayOf(bigR, bigR, tipR, tipR, bigR, bigR, tipR, tipR)

        tempRect.set(r.left + 5f + sway * 0.4f, r.top + 9f, r.right + 5f + sway * 0.4f, r.bottom + 9f)
        detailPath.reset()
        detailPath.addRoundRect(tempRect, radii, Path.Direction.CW)
        shadowPaint.color = Color.argb(125, 4, 22, 10)
        canvas.drawPath(detailPath, shadowPaint)

        tempRect.set(r.left + sway * 0.35f, r.top, r.right + sway * 0.35f, r.bottom)
        clipPath.reset()
        clipPath.addRoundRect(tempRect, radii, Path.Direction.CW)

        // Lush botanical gradient
        fillPaint.shader = LinearGradient(
            tempRect.left, tempRect.bottom, tempRect.right, tempRect.top,
            intArrayOf(
                Color.rgb((red * 0.58f).toInt(), (green * 0.65f).toInt(), (blue * 0.58f).toInt()),
                base,
                Color.rgb((red * 1.25f).toInt().coerceAtMost(255), (green * 1.22f).toInt().coerceAtMost(255), (blue * 1.1f).toInt().coerceAtMost(255)),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawPath(clipPath, fillPaint)
        fillPaint.shader = null

        // Clipped leaf midrib stem & lateral veins
        canvas.save()
        canvas.clipPath(clipPath)
        strokePaint.color = Color.argb(115, 217, 249, 157)
        strokePaint.strokeWidth = 2.6f
        canvas.drawLine(tempRect.left + 6f, tempRect.bottom - 6f, tempRect.right - 8f, tempRect.top + 8f, strokePaint)

        strokePaint.strokeWidth = 1.8f
        val cx = tempRect.centerX()
        val cy = tempRect.centerY()
        canvas.drawLine(cx - 10f, cy + 10f, cx - 24f, cy - 10f, strokePaint)
        canvas.drawLine(cx - 10f, cy + 10f, cx + 12f, cy + 24f, strokePaint)
        canvas.drawLine(cx + 8f, cy - 8f, cx - 10f, cy - 24f, strokePaint)
        canvas.drawLine(cx + 8f, cy - 8f, cx + 26f, cy + 8f, strokePaint)

        // Tiny morning dewdrop highlight
        fillPaint.color = Color.argb(180, 236, 253, 245)
        canvas.drawCircle(tempRect.left + tempRect.width() * 0.28f, tempRect.top + tempRect.height() * 0.28f, 5.5f, fillPaint)

        if (brick.hitFlash > 0f) {
            fillPaint.color = Color.argb((145 * brick.hitFlash).toInt(), 236, 252, 203)
            canvas.drawRect(tempRect, fillPaint)
        }
        canvas.restore()

        strokePaint.color = Color.parseColor("#86EFAC")
        strokePaint.strokeWidth = 2.6f
        canvas.drawPath(clipPath, strokePaint)

        drawEmbossedBrickLabel(canvas, tempRect, brick.hp.toString(), Color.WHITE, textPaint)
    }

    // =========================================================================
    // 9. FIRE BRICK (roaring animated dancing flames & solar blaze core)
    // =========================================================================
    private fun drawFireBrick(
        canvas: Canvas,
        brick: Brick,
        viewWidth: Float,
        elapsedTime: Float,
        textPaint: Paint,
    ) {
        val r = brick.rect
        val flicker = 0.75f + 0.25f * sin(elapsedTime * 16f + r.left * 0.05f)
        val recoil = 1f - brick.hitFlash * 0.42f
        val normX = ((r.centerX() - viewWidth * 0.5f) / (viewWidth * 0.5f).coerceAtLeast(1f))
        val dx = -normX * 9f * recoil
        val dy = 10f * recoil

        // Outer blazing flame aura
        glowPaint.color = Color.argb((125 * flicker + brick.hitFlash * 100f).toInt().coerceAtMost(245), 255, 111, 0)
        canvas.drawRoundRect(r, 14f, 14f, glowPaint)

        drawExtrudedSides(
            canvas, r, dx, dy,
            bottomColor = Color.parseColor("#991B1B"),
            sideColor = Color.parseColor("#C2410C"),
        )

        // Fiery crimson-to-gold vertical blaze body
        fillPaint.shader = LinearGradient(
            r.left, r.bottom, r.left, r.top,
            intArrayOf(
                Color.parseColor("#7F1D1D"),
                Color.parseColor("#EA580C"),
                Color.parseColor("#FACC15"),
            ),
            floatArrayOf(0f, 0.58f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(r, 14f, 14f, fillPaint)
        fillPaint.shader = null

        // Clipped animated dancing golden-white flame tongues inside
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(r, 14f, 14f, Path.Direction.CW)
        canvas.clipPath(clipPath)

        val w = r.width()
        val t1 = sin(elapsedTime * 12f + r.left * 0.04f) * 7f
        val t2 = cos(elapsedTime * 15f + r.top * 0.03f) * 8f
        detailPath.reset()
        detailPath.moveTo(r.left - 4f, r.bottom + 4f)
        detailPath.lineTo(r.left + w * 0.16f, r.top + r.height() * 0.42f + t1)
        detailPath.lineTo(r.left + w * 0.34f, r.top + r.height() * 0.64f)
        detailPath.lineTo(r.left + w * 0.52f, r.top + r.height() * 0.24f + t2)
        detailPath.lineTo(r.left + w * 0.70f, r.top + r.height() * 0.60f)
        detailPath.lineTo(r.left + w * 0.86f, r.top + r.height() * 0.38f - t1)
        detailPath.lineTo(r.right + 4f, r.bottom + 4f)
        detailPath.close()
        fillPaint.color = Color.argb(145, 255, 241, 118)
        canvas.drawPath(detailPath, fillPaint)

        if (brick.hitFlash > 0f) {
            fillPaint.color = Color.argb((170 * brick.hitFlash).toInt(), 255, 255, 224)
            canvas.drawRect(r, fillPaint)
        }
        canvas.restore()

        strokePaint.color = Color.parseColor("#FDE047")
        strokePaint.strokeWidth = 3.0f
        canvas.drawRoundRect(r, 14f, 14f, strokePaint)

        drawEmbossedBrickLabel(canvas, r, brick.hp.toString(), Color.WHITE, textPaint)
    }

    // =========================================================================
    // 10. CHURCH BELL BRICK (burnished gilded bronze + embossed cathedral bell)
    // =========================================================================
    private fun drawChurchBellBrick(
        canvas: Canvas,
        brick: Brick,
        viewWidth: Float,
        elapsedTime: Float,
        textPaint: Paint,
    ) {
        val r = brick.rect
        val base = GameSkin.CHURCH_BELL.brickColorForHp(brick.hp, brick.maxHp)
        val red = Color.red(base)
        val green = Color.green(base)
        val blue = Color.blue(base)
        val gleam = 0.65f + 0.35f * sin(elapsedTime * 4.2f + r.left * 0.02f)

        val recoil = 1f - brick.hitFlash * 0.42f
        val normX = ((r.centerX() - viewWidth * 0.5f) / (viewWidth * 0.5f).coerceAtLeast(1f))
        val dx = -normX * 10f * recoil
        val dy = 11f * recoil

        tempRect.set(r.left + dx * 1.4f, r.top + dy * 1.45f, r.right + dx * 1.4f, r.bottom + dy * 1.45f)
        shadowPaint.color = Color.argb(145, 16, 10, 4)
        canvas.drawRoundRect(tempRect, 14f, 14f, shadowPaint)

        drawExtrudedSides(
            canvas, r, dx, dy,
            bottomColor = Color.rgb((red * 0.45f).toInt(), (green * 0.38f).toInt(), (blue * 0.20f).toInt()),
            sideColor = Color.rgb((red * 0.62f).toInt(), (green * 0.52f).toInt(), (blue * 0.28f).toInt()),
        )

        // Brushed metallic gilded bronze sheen
        fillPaint.shader = LinearGradient(
            r.left, r.top, r.right, r.bottom,
            intArrayOf(
                Color.parseColor("#FEF3C7"),
                base,
                Color.parseColor("#78350F"),
                Color.parseColor("#D97706"),
            ),
            floatArrayOf(0f, 0.36f, 0.78f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(r, 14f, 14f, fillPaint)
        fillPaint.shader = null

        // Embossed cathedral bell silhouette relief inside face
        canvas.save()
        clipPath.reset()
        clipPath.addRoundRect(r, 14f, 14f, Path.Direction.CW)
        canvas.clipPath(clipPath)

        val cx = r.centerX()
        val bTop = r.top + r.height() * 0.14f
        val bBot = r.bottom - r.height() * 0.16f
        val bw = r.width() * 0.34f
        detailPath.reset()
        detailPath.moveTo(cx, bTop)
        detailPath.cubicTo(cx + bw * 0.75f, bTop + 4f, cx + bw * 0.72f, bBot - 10f, cx + bw, bBot)
        detailPath.lineTo(cx - bw, bBot)
        detailPath.cubicTo(cx - bw * 0.72f, bBot - 10f, cx - bw * 0.75f, bTop + 4f, cx, bTop)
        detailPath.close()
        strokePaint.color = Color.argb(120, 254, 249, 195)
        strokePaint.strokeWidth = 2.4f
        canvas.drawPath(detailPath, strokePaint)
        // Tiny bell clapper dot
        fillPaint.color = Color.argb(130, 254, 249, 195)
        canvas.drawCircle(cx, bBot + 4f, 3.6f, fillPaint)

        // Sonic golden ripple rings expanding on hit!
        if (brick.hitFlash > 0.05f) {
            strokePaint.color = Color.argb((215 * brick.hitFlash).toInt(), 254, 240, 138)
            strokePaint.strokeWidth = 3.2f
            canvas.drawCircle(cx, r.centerY(), r.width() * (0.25f + (1f - brick.hitFlash) * 0.45f), strokePaint)
        }
        canvas.restore()

        glowPaint.color = Color.argb((85 * gleam + brick.hitFlash * 110f).toInt().coerceAtMost(235), 251, 191, 36)
        canvas.drawRoundRect(r, 14f, 14f, glowPaint)
        strokePaint.color = Color.parseColor("#FDE68A")
        strokePaint.strokeWidth = 3.2f
        canvas.drawRoundRect(r, 14f, 14f, strokePaint)

        drawEmbossedBrickLabel(canvas, r, brick.hp.toString(), Color.parseColor("#FFFBEB"), textPaint)
    }

    // =========================================================================
    // 11. CLASSIC NEON & PRISMATIC BRICK
    // =========================================================================
    private fun drawNeonOrPrismaticBrick(
        canvas: Canvas,
        brick: Brick,
        viewWidth: Float,
        elapsedTime: Float,
        textPaint: Paint,
    ) {
        val r = brick.rect
        val baseColor = brick.getNeonColor()
        val red = Color.red(baseColor)
        val green = Color.green(baseColor)
        val blue = Color.blue(baseColor)
        val extrudeBaseColor = if (brick.isPrismatic) brick.getSecondaryNeonColor() else baseColor
        val eRed = Color.red(extrudeBaseColor)
        val eGreen = Color.green(extrudeBaseColor)
        val eBlue = Color.blue(extrudeBaseColor)

        val recoil = 1f - brick.hitFlash * 0.42f
        val normOffsetX = ((r.centerX() - viewWidth * 0.5f) / (viewWidth * 0.5f).coerceAtLeast(1f))
        val dx = -normOffsetX * 11f * recoil
        val dy = 11f * recoil

        tempRect.set(r.left + dx * 1.4f, r.top + dy * 1.45f, r.right + dx * 1.4f, r.bottom + dy * 1.45f)
        shadowPaint.color = Color.argb(125, 2, 4, 12)
        canvas.drawRoundRect(tempRect, 14f, 14f, shadowPaint)

        drawExtrudedSides(
            canvas, r, dx, dy,
            bottomColor = Color.argb(195, (eRed * 0.42f).toInt(), (eGreen * 0.42f).toInt(), (eBlue * 0.42f).toInt()),
            sideColor = Color.argb(210, (eRed * 0.56f).toInt(), (eGreen * 0.56f).toInt(), (eBlue * 0.56f).toInt()),
        )

        if (brick.isPrismatic && brick.hitFlash <= 0f) {
            fillPaint.shader = LinearGradient(
                r.left, r.top, r.right, r.bottom,
                intArrayOf(
                    Color.argb(145, red, green, blue),
                    Color.argb(145, eRed, eGreen, eBlue),
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(r, 14f, 14f, fillPaint)
            fillPaint.shader = null
        } else {
            fillPaint.color = if (brick.hitFlash > 0f) {
                Color.argb((135 + 120 * brick.hitFlash).toInt(), 255, 255, 255)
            } else {
                Color.argb(72, red, green, blue)
            }
            canvas.drawRoundRect(r, 14f, 14f, fillPaint)
        }

        tempRect.set(r.left + 7f, r.top + 5f, r.right - 7f, r.top + r.height() * 0.30f)
        fillPaint.color = Color.argb(
            (if (brick.isPrismatic) 105 else 68 + (brick.hitFlash * 130).toInt()).coerceAtMost(245),
            255, 255, 255,
        )
        canvas.drawRoundRect(tempRect, 9f, 9f, fillPaint)

        if (brick.isPrismatic) {
            val pulse = 0.65f + 0.35f * sin(elapsedTime * 7f + brick.colorPhase)
            glowPaint.color = Color.argb((150 * pulse).toInt(), red, green, blue)
            strokePaint.color = Color.WHITE
            strokePaint.strokeWidth = 4f
            canvas.drawRoundRect(r, 14f, 14f, glowPaint)
            canvas.drawRoundRect(r, 14f, 14f, strokePaint)

            val sx = r.right - 14f
            val sy = r.top + 14f
            val flare = 7f + 5f * pulse
            strokePaint.color = Color.argb((210 * pulse).toInt(), 255, 255, 255)
            strokePaint.strokeWidth = 2.2f
            canvas.drawLine(sx - flare, sy, sx + flare, sy, strokePaint)
            canvas.drawLine(sx, sy - flare, sx, sy + flare, strokePaint)
        } else {
            glowPaint.color = Color.argb(95, red, green, blue)
            strokePaint.color = baseColor
            strokePaint.strokeWidth = 4f
            canvas.drawRoundRect(r, 14f, 14f, glowPaint)
            canvas.drawRoundRect(r, 14f, 14f, strokePaint)
        }

        val label = if (brick.isPrismatic) "▼3" else brick.hp.toString()
        drawEmbossedBrickLabel(canvas, r, label, Color.WHITE, textPaint)
    }

    private fun drawExtrudedSides(
        canvas: Canvas,
        r: RectF,
        dx: Float,
        dy: Float,
        bottomColor: Int,
        sideColor: Int,
    ) {
        bottomPath.reset()
        bottomPath.moveTo(r.left + 6f, r.bottom)
        bottomPath.lineTo(r.right - 6f, r.bottom)
        bottomPath.lineTo(r.right - 6f + dx, r.bottom + dy)
        bottomPath.lineTo(r.left + 6f + dx, r.bottom + dy)
        bottomPath.close()
        fillPaint.color = bottomColor
        canvas.drawPath(bottomPath, fillPaint)

        sidePath.reset()
        if (dx >= 0f) {
            sidePath.moveTo(r.right, r.top + 6f)
            sidePath.lineTo(r.right + dx, r.top + 6f + dy)
            sidePath.lineTo(r.right + dx, r.bottom - 6f + dy)
            sidePath.lineTo(r.right, r.bottom - 6f)
        } else {
            sidePath.moveTo(r.left, r.top + 6f)
            sidePath.lineTo(r.left + dx, r.top + 6f + dy)
            sidePath.lineTo(r.left + dx, r.bottom - 6f + dy)
            sidePath.lineTo(r.left, r.bottom - 6f)
        }
        sidePath.close()
        fillPaint.color = sideColor
        canvas.drawPath(sidePath, fillPaint)
    }

    private fun drawEmbossedBrickLabel(canvas: Canvas, r: RectF, label: String, color: Int, textPaint: Paint) {
        val textY = r.centerY() - (textPaint.descent() + textPaint.ascent()) / 2f
        textPaint.color = Color.argb(175, 0, 0, 0)
        canvas.drawText(label, r.centerX() + 2.5f, textY + 3f, textPaint)
        textPaint.color = color
        canvas.drawText(label, r.centerX(), textY, textPaint)
    }

    // =========================================================================
    // THEMED 3D BALLS (Launcher sphere, active volley balls, and Home emblem)
    // =========================================================================
    fun drawThemedBall(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        vx: Float,
        vy: Float,
        isMini: Boolean,
        skin: GameSkin,
        elapsedTime: Float,
        cycledCore: Int,
        cycledEdge: Int,
    ) {
        // Elevated drop shadow
        shadowPaint.color = Color.argb(115, 2, 4, 14)
        canvas.drawCircle(x + radius * 0.35f, y + radius * 0.48f, radius * 0.96f, shadowPaint)

        when (skin) {
            GameSkin.WOOD -> {
                fillPaint.color = Color.argb(72, 245, 158, 11)
                canvas.drawCircle(x, y, radius * 1.48f, fillPaint)

                fillPaint.shader = RadialGradient(
                    x - radius * 0.32f, y - radius * 0.32f, radius * 1.38f,
                    intArrayOf(
                        Color.parseColor("#FDE68A"),
                        Color.parseColor("#C68642"),
                        Color.parseColor("#6B3A18"),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                // Curved lacquered wood-grain rings
                canvas.save()
                clipPath.reset()
                clipPath.addCircle(x, y, radius * 0.96f, Path.Direction.CW)
                canvas.clipPath(clipPath)
                strokePaint.color = Color.argb(75, 58, 28, 10)
                strokePaint.strokeWidth = (radius * 0.11f).coerceAtLeast(1.4f)
                tempRect.set(x - radius * 1.1f, y - radius * 0.55f, x + radius * 1.1f, y + radius * 0.95f)
                canvas.drawArc(tempRect, 200f, 140f, false, strokePaint)
                tempRect.set(x - radius * 0.9f, y - radius * 0.1f, x + radius * 0.9f, y + radius * 1.1f)
                canvas.drawArc(tempRect, 210f, 120f, false, strokePaint)
                canvas.restore()

                fillPaint.color = Color.argb(210, 255, 248, 225)
                canvas.drawCircle(x - radius * 0.30f, y - radius * 0.32f, radius * 0.24f, fillPaint)
            }
            GameSkin.GLASS -> {
                fillPaint.color = Color.argb(82, 125, 211, 252)
                canvas.drawCircle(x, y, radius * 1.62f, fillPaint)

                // Clear crystal glass marble with bright caustic edge
                fillPaint.shader = RadialGradient(
                    x - radius * 0.28f, y - radius * 0.28f, radius * 1.32f,
                    intArrayOf(
                        Color.argb(245, 255, 255, 255),
                        Color.argb(145, 186, 230, 253),
                        Color.argb(220, 56, 189, 248),
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                strokePaint.color = Color.argb(235, 240, 252, 255)
                strokePaint.strokeWidth = (radius * 0.14f).coerceAtLeast(1.8f)
                canvas.drawCircle(x, y, radius * 0.96f, strokePaint)

                // Twin crisp specular crystal catchlights
                fillPaint.color = Color.WHITE
                canvas.drawCircle(x - radius * 0.32f, y - radius * 0.34f, radius * 0.26f, fillPaint)
                fillPaint.color = Color.argb(180, 224, 242, 254)
                canvas.drawCircle(x + radius * 0.28f, y + radius * 0.30f, radius * 0.14f, fillPaint)
            }
            GameSkin.WATER_BALLOON -> {
                // Tiny pinched water-balloon knot opposite flight direction
                val speed = hypot(vx, vy)
                val backX = if (speed > 10f) -vx / speed else 0f
                val backY = if (speed > 10f) -vy / speed else 1f
                val perpX = -backY
                val perpY = backX
                val kx = x + backX * (radius * 0.92f)
                val ky = y + backY * (radius * 0.92f)
                detailPath.reset()
                detailPath.moveTo(kx + perpX * radius * 0.25f, ky + perpY * radius * 0.25f)
                detailPath.lineTo(kx - perpX * radius * 0.25f, ky - perpY * radius * 0.25f)
                detailPath.lineTo(kx + backX * radius * 0.42f - perpX * radius * 0.34f, ky + backY * radius * 0.42f - perpY * radius * 0.34f)
                detailPath.lineTo(kx + backX * radius * 0.42f + perpX * radius * 0.34f, ky + backY * radius * 0.42f + perpY * radius * 0.34f)
                detailPath.close()
                fillPaint.color = Color.parseColor("#0284C7")
                canvas.drawPath(detailPath, fillPaint)

                // Translucent aqua water-filled balloon orb
                fillPaint.color = Color.argb(92, 34, 211, 238)
                canvas.drawCircle(x, y, radius * 1.55f, fillPaint)

                fillPaint.shader = RadialGradient(
                    x - radius * 0.26f, y - radius * 0.28f, radius * 1.32f,
                    intArrayOf(
                        Color.parseColor("#E0F2FE"),
                        Color.parseColor("#22D3EE"),
                        Color.parseColor("#0369A1"),
                    ),
                    floatArrayOf(0f, 0.56f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                // Inner sloshing water crescent
                strokePaint.color = Color.argb(175, 207, 250, 254)
                strokePaint.strokeWidth = (radius * 0.14f).coerceAtLeast(1.8f)
                tempRect.set(x - radius * 0.65f, y - radius * 0.65f, x + radius * 0.65f, y + radius * 0.65f)
                canvas.drawArc(tempRect, 35f + sin(elapsedTime * 6f) * 14f, 110f, false, strokePaint)

                fillPaint.color = Color.argb(235, 255, 255, 255)
                canvas.drawCircle(x - radius * 0.32f, y - radius * 0.34f, radius * 0.27f, fillPaint)
            }
            GameSkin.AIR_BALLOON -> {
                // Pinched knot + fluttering mini string opposite velocity
                val speed = hypot(vx, vy)
                val backX = if (speed > 10f) -vx / speed else 0f
                val backY = if (speed > 10f) -vy / speed else 1f
                val perpX = -backY
                val perpY = backX
                val tipX = x + backX * (radius * 0.96f)
                val tipY = y + backY * (radius * 0.96f)

                detailPath.reset()
                detailPath.moveTo(tipX, tipY)
                detailPath.lineTo(tipX + backX * radius * 0.38f + perpX * radius * 0.28f, tipY + backY * radius * 0.38f + perpY * radius * 0.28f)
                detailPath.lineTo(tipX + backX * radius * 0.38f - perpX * radius * 0.28f, tipY + backY * radius * 0.38f - perpY * radius * 0.28f)
                detailPath.close()
                fillPaint.color = cycledEdge
                canvas.drawPath(detailPath, fillPaint)

                strokePaint.color = Color.argb(185, 248, 250, 252)
                strokePaint.strokeWidth = (radius * 0.10f).coerceAtLeast(1.5f)
                val wave = sin(elapsedTime * 11f) * radius * 0.25f
                detailPath.reset()
                detailPath.moveTo(tipX + backX * radius * 0.36f, tipY + backY * radius * 0.36f)
                detailPath.quadTo(
                    tipX + backX * radius * 0.85f + perpX * wave,
                    tipY + backY * radius * 0.85f + perpY * wave,
                    tipX + backX * radius * 1.35f - perpX * wave * 0.6f,
                    tipY + backY * radius * 1.35f - perpY * wave * 0.6f,
                )
                canvas.drawPath(detailPath, strokePaint)

                // Glossy inflated balloon body tinted with smooth color cycle
                fillPaint.color = Color.argb(82, Color.red(cycledCore), Color.green(cycledCore), Color.blue(cycledCore))
                canvas.drawCircle(x, y, radius * 1.52f, fillPaint)

                fillPaint.shader = RadialGradient(
                    x - radius * 0.32f, y - radius * 0.32f, radius * 1.35f,
                    intArrayOf(Color.WHITE, cycledCore, cycledEdge),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                // Signature curved latex shine
                fillPaint.color = Color.argb(230, 255, 255, 255)
                canvas.drawCircle(x - radius * 0.32f, y - radius * 0.34f, radius * 0.28f, fillPaint)
            }
            GameSkin.HOT_LAVA -> {
                val flicker = 0.88f + 0.16f * sin(elapsedTime * 22f)
                // Glowing fiery corona
                fillPaint.shader = RadialGradient(
                    x, y, radius * 2.15f * flicker,
                    intArrayOf(
                        Color.argb(175, 255, 193, 7),
                        Color.argb(95, 255, 61, 0),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.52f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius * 2.15f * flicker, fillPaint)
                fillPaint.shader = null

                // Incandescent molten lava sphere
                fillPaint.shader = RadialGradient(
                    x - radius * 0.22f, y - radius * 0.24f, radius * 1.32f,
                    intArrayOf(
                        Color.parseColor("#FFFDE7"),
                        Color.parseColor("#FFC107"),
                        Color.parseColor("#FF5722"),
                        Color.parseColor("#4E120B"),
                    ),
                    floatArrayOf(0f, 0.36f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                // Dark floating volcanic basalt crust spots
                fillPaint.color = Color.argb(155, 42, 12, 8)
                canvas.drawCircle(x + radius * 0.34f, y + radius * 0.26f, radius * 0.24f, fillPaint)
                canvas.drawCircle(x - radius * 0.38f, y + radius * 0.32f, radius * 0.17f, fillPaint)

                // White-hot glint
                fillPaint.color = Color.argb(240, 255, 255, 235)
                canvas.drawCircle(x - radius * 0.26f, y - radius * 0.28f, radius * 0.24f, fillPaint)
            }
            GameSkin.DIAMOND -> {
                val shimmer = 0.75f + 0.25f * sin(elapsedTime * 8f)
                fillPaint.color = Color.argb((95 * shimmer).toInt(), 165, 243, 252)
                canvas.drawCircle(x, y, radius * 1.72f, fillPaint)

                // Faceted octagonal diamond orb
                detailPath.reset()
                for (i in 0 until 8) {
                    val a = i * (PI.toFloat() / 4f) - PI.toFloat() / 8f
                    val px = x + cos(a) * radius * 1.04f
                    val py = y + sin(a) * radius * 1.04f
                    if (i == 0) detailPath.moveTo(px, py) else detailPath.lineTo(px, py)
                }
                detailPath.close()
                fillPaint.shader = RadialGradient(
                    x - radius * 0.28f, y - radius * 0.28f, radius * 1.35f,
                    intArrayOf(
                        Color.WHITE,
                        Color.parseColor("#A5F3FC"),
                        Color.parseColor("#818CF8"),
                        Color.parseColor("#E879F9"),
                    ),
                    floatArrayOf(0f, 0.42f, 0.76f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawPath(detailPath, fillPaint)
                fillPaint.shader = null

                strokePaint.color = Color.WHITE
                strokePaint.strokeWidth = (radius * 0.12f).coerceAtLeast(1.8f)
                canvas.drawPath(detailPath, strokePaint)

                // Inner crown diamond table
                strokePaint.color = Color.argb(195, 255, 255, 255)
                strokePaint.strokeWidth = (radius * 0.08f).coerceAtLeast(1.2f)
                canvas.drawLine(x - radius * 0.52f, y, x + radius * 0.52f, y, strokePaint)
                canvas.drawLine(x, y - radius * 0.52f, x, y + radius * 0.52f, strokePaint)

                fillPaint.color = Color.WHITE
                canvas.drawCircle(x - radius * 0.28f, y - radius * 0.30f, radius * 0.24f, fillPaint)
            }
            GameSkin.CHARCOAL -> {
                fillPaint.color = Color.argb(65, 234, 88, 12)
                canvas.drawCircle(x, y, radius * 1.42f, fillPaint)

                fillPaint.shader = RadialGradient(
                    x - radius * 0.28f, y - radius * 0.30f, radius * 1.32f,
                    intArrayOf(
                        Color.parseColor("#78716C"),
                        Color.parseColor("#292524"),
                        Color.parseColor("#0C0A09"),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                // Faint glowing ember ring along lower crust
                strokePaint.color = Color.argb(185, 251, 146, 60)
                strokePaint.strokeWidth = (radius * 0.13f).coerceAtLeast(1.8f)
                tempRect.set(x - radius * 0.72f, y - radius * 0.72f, x + radius * 0.72f, y + radius * 0.72f)
                canvas.drawArc(tempRect, 20f, 115f, false, strokePaint)

                fillPaint.color = Color.argb(150, 214, 211, 209)
                canvas.drawCircle(x - radius * 0.30f, y - radius * 0.32f, radius * 0.20f, fillPaint)
            }
            GameSkin.PLANT_LEAF -> {
                fillPaint.color = Color.argb(82, 74, 222, 128)
                canvas.drawCircle(x, y, radius * 1.56f, fillPaint)

                fillPaint.shader = RadialGradient(
                    x - radius * 0.30f, y - radius * 0.30f, radius * 1.35f,
                    intArrayOf(
                        Color.parseColor("#DCFCE7"),
                        Color.parseColor("#22C55E"),
                        Color.parseColor("#14532D"),
                    ),
                    floatArrayOf(0f, 0.54f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                // Leaf midrib & tiny sprout leaf nub on top
                strokePaint.color = Color.argb(200, 190, 242, 100)
                strokePaint.strokeWidth = (radius * 0.12f).coerceAtLeast(1.6f)
                canvas.drawLine(x - radius * 0.48f, y + radius * 0.42f, x + radius * 0.45f, y - radius * 0.44f, strokePaint)
                canvas.drawLine(x, y, x - radius * 0.36f, y - radius * 0.18f, strokePaint)
                canvas.drawLine(x, y, x + radius * 0.32f, y + radius * 0.24f, strokePaint)

                fillPaint.color = Color.argb(225, 255, 255, 255)
                canvas.drawCircle(x - radius * 0.30f, y - radius * 0.32f, radius * 0.24f, fillPaint)
            }
            GameSkin.FIRE -> {
                val flicker = 0.85f + 0.18f * sin(elapsedTime * 28f)
                fillPaint.shader = RadialGradient(
                    x, y, radius * 2.15f * flicker,
                    intArrayOf(
                        Color.argb(190, 255, 234, 0),
                        Color.argb(115, 255, 87, 34),
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.50f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius * 2.15f * flicker, fillPaint)
                fillPaint.shader = null

                fillPaint.shader = RadialGradient(
                    x - radius * 0.24f, y - radius * 0.24f, radius * 1.35f,
                    intArrayOf(
                        Color.WHITE,
                        Color.parseColor("#FFEE58"),
                        Color.parseColor("#FF6D00"),
                        Color.parseColor("#DC2626"),
                    ),
                    floatArrayOf(0f, 0.36f, 0.72f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                fillPaint.color = Color.WHITE
                canvas.drawCircle(x - radius * 0.26f, y - radius * 0.28f, radius * 0.26f, fillPaint)
            }
            GameSkin.CHURCH_BELL -> {
                fillPaint.color = Color.argb(85, 252, 211, 77)
                canvas.drawCircle(x, y, radius * 1.56f, fillPaint)

                // Polished gilded cathedral bronze orb + subtle bell arch crest
                fillPaint.shader = RadialGradient(
                    x - radius * 0.32f, y - radius * 0.32f, radius * 1.38f,
                    intArrayOf(
                        Color.parseColor("#FEF9C3"),
                        Color.parseColor("#F59E0B"),
                        Color.parseColor("#78350F"),
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                strokePaint.color = Color.argb(215, 254, 243, 199)
                strokePaint.strokeWidth = (radius * 0.12f).coerceAtLeast(1.6f)
                canvas.drawCircle(x, y, radius * 0.72f, strokePaint)

                fillPaint.color = Color.parseColor("#FFFBEB")
                canvas.drawCircle(x - radius * 0.30f, y - radius * 0.32f, radius * 0.24f, fillPaint)
            }
            GameSkin.NEON -> {
                fillPaint.color = Color.argb(
                    if (isMini) 128 else 102,
                    Color.red(cycledCore),
                    Color.green(cycledCore),
                    Color.blue(cycledCore),
                )
                canvas.drawCircle(x, y, radius * 1.75f, fillPaint)

                fillPaint.shader = RadialGradient(
                    x - radius * 0.32f, y - radius * 0.32f, radius * 1.35f,
                    intArrayOf(Color.WHITE, cycledCore, cycledEdge),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawCircle(x, y, radius, fillPaint)
                fillPaint.shader = null

                fillPaint.color = Color.argb(235, 255, 255, 255)
                canvas.drawCircle(x - radius * 0.32f, y - radius * 0.32f, radius * 0.26f, fillPaint)
            }
        }
    }

    // =========================================================================
    // THEMED PARTICLES (splinters, glass shards, water drops, confetti, embers,
    // diamond glints, charcoal ash, fluttering leaves, fire sparks, golden chimes)
    // =========================================================================
    fun drawThemedParticle(canvas: Canvas, p: Particle, skin: GameSkin) {
        val ratio = (p.life / p.maxLife).coerceIn(0f, 1f)
        val alpha = (ratio * 255).toInt()
        val r = p.size * ratio
        val cR = Color.red(p.color)
        val cG = Color.green(p.color)
        val cB = Color.blue(p.color)

        when (skin) {
            GameSkin.WOOD -> {
                val angle = atan2(p.vy, p.vx)
                val len = r * 2.1f
                strokePaint.color = Color.argb(alpha, cR, cG, cB)
                strokePaint.strokeWidth = (r * 0.72f).coerceAtLeast(1.8f)
                canvas.drawLine(p.x - cos(angle) * len, p.y - sin(angle) * len, p.x + cos(angle) * len, p.y + sin(angle) * len, strokePaint)
            }
            GameSkin.GLASS, GameSkin.DIAMOND -> {
                detailPath.reset()
                detailPath.moveTo(p.x, p.y - r * 1.85f)
                detailPath.lineTo(p.x + r * 1.15f, p.y)
                detailPath.lineTo(p.x, p.y + r * 1.85f)
                detailPath.lineTo(p.x - r * 1.15f, p.y)
                detailPath.close()
                fillPaint.color = Color.argb(alpha, 240, 252, 255)
                canvas.drawPath(detailPath, fillPaint)
                strokePaint.color = Color.argb(alpha, cR, cG, cB)
                strokePaint.strokeWidth = 1.6f
                canvas.drawPath(detailPath, strokePaint)
            }
            GameSkin.WATER_BALLOON -> {
                fillPaint.color = Color.argb((alpha * 0.85f).toInt(), cR, cG, cB)
                canvas.drawCircle(p.x, p.y, r * 1.15f, fillPaint)
                strokePaint.color = Color.argb(alpha, 224, 249, 255)
                strokePaint.strokeWidth = 1.6f
                canvas.drawCircle(p.x, p.y, r * 1.45f, strokePaint)
            }
            GameSkin.AIR_BALLOON -> {
                fillPaint.color = Color.argb(alpha, cR, cG, cB)
                canvas.drawRect(p.x - r, p.y - r * 0.65f, p.x + r, p.y + r * 0.65f, fillPaint)
            }
            GameSkin.CHARCOAL -> {
                // Dark charcoal ash chips with occasional ember glint
                fillPaint.color = Color.argb(alpha, 48, 44, 44)
                canvas.drawCircle(p.x, p.y, r * 1.25f, fillPaint)
                fillPaint.color = Color.argb((alpha * 0.85f).toInt(), 251, 146, 60)
                canvas.drawCircle(p.x, p.y, r * 0.55f, fillPaint)
            }
            GameSkin.PLANT_LEAF -> {
                // Fluttering spinning leaf petals
                val angle = atan2(p.vy, p.vx)
                canvas.save()
                canvas.rotate(Math.toDegrees(angle.toDouble()).toFloat(), p.x, p.y)
                tempRect.set(p.x - r * 1.7f, p.y - r * 0.8f, p.x + r * 1.7f, p.y + r * 0.8f)
                fillPaint.color = Color.argb(alpha, cR, cG, cB)
                canvas.drawOval(tempRect, fillPaint)
                canvas.restore()
            }
            GameSkin.HOT_LAVA, GameSkin.FIRE -> {
                fillPaint.color = Color.argb((alpha * 0.55f).toInt(), 255, 87, 34)
                canvas.drawCircle(p.x, p.y, r * 1.95f, fillPaint)
                fillPaint.color = Color.argb(alpha, 255, 241, 118)
                canvas.drawCircle(p.x, p.y, r * 0.88f, fillPaint)
            }
            GameSkin.CHURCH_BELL -> {
                // Radiant golden chime rings & sparks
                strokePaint.color = Color.argb(alpha, 254, 240, 138)
                strokePaint.strokeWidth = 2.0f
                canvas.drawCircle(p.x, p.y, r * 1.65f, strokePaint)
                fillPaint.color = Color.argb(alpha, 255, 251, 235)
                canvas.drawCircle(p.x, p.y, r * 0.65f, fillPaint)
            }
            GameSkin.NEON -> {
                fillPaint.color = Color.argb(alpha, cR, cG, cB)
                canvas.drawCircle(p.x, p.y, r, fillPaint)
                if (r > 2.4f) {
                    strokePaint.color = Color.argb(alpha, 255, 255, 255)
                    strokePaint.strokeWidth = 1.8f
                    val arm = r * 2.1f
                    canvas.drawLine(p.x - arm, p.y, p.x + arm, p.y, strokePaint)
                    canvas.drawLine(p.x, p.y - arm, p.x, p.y + arm, strokePaint)
                }
            }
        }
    }

    // =========================================================================
    // HOME SCREEN & SKIN VAULT TACTILE SKIN CARD
    // =========================================================================
    fun drawSkinPreviewCard(
        canvas: Canvas,
        rect: RectF,
        skin: GameSkin,
        isSelected: Boolean,
        elapsedTime: Float,
        isUnlocked: Boolean = true,
        isFocusedLocked: Boolean = false,
        priceLabel: String = "FREE",
    ) {
        val radius = 22f
        val pulse = 0.65f + 0.35f * sin(elapsedTime * 5.2f)
        val aR = Color.red(skin.accentColor)
        val aG = Color.green(skin.accentColor)
        val aB = Color.blue(skin.accentColor)

        // 1. Elevated shadow + active glow halo
        tempRect.set(rect.left + 4f, rect.top + 8f, rect.right + 4f, rect.bottom + 8f)
        shadowPaint.color = Color.argb(140, 2, 4, 12)
        canvas.drawRoundRect(tempRect, radius, radius, shadowPaint)

        if (isSelected || isFocusedLocked) {
            glowPaint.color = Color.argb((95 + 80 * pulse).toInt(), aR, aG, aB)
            glowPaint.strokeWidth = 10f
            canvas.drawRoundRect(rect, radius, radius, glowPaint)
        }

        // 2. Skin-tinted dark glass card surface
        fillPaint.shader = LinearGradient(
            rect.left, rect.top, rect.left, rect.bottom,
            intArrayOf(
                when {
                    isSelected || isFocusedLocked -> Color.argb(
                        235,
                        (aR * 0.24f + 14).toInt(),
                        (aG * 0.24f + 16).toInt(),
                        (aB * 0.24f + 26).toInt(),
                    )
                    !isUnlocked -> Color.argb(185, 11, 14, 24)
                    else -> Color.argb(205, 13, 18, 34)
                },
                Color.argb(228, 8, 12, 24),
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        fillPaint.shader = null

        tempRect.set(rect.left + 10f, rect.top + 4f, rect.right - 10f, rect.top + rect.height() * 0.24f)
        fillPaint.color = Color.argb(if (isSelected) 48 else 22, 255, 255, 255)
        canvas.drawRoundRect(tempRect, 12f, 12f, fillPaint)

        // 3. Miniature live skin icon swatch centered in top half of card
        val iconCx = rect.centerX()
        val iconCy = rect.top + rect.height() * 0.36f
        val iconR = (min(rect.width(), rect.height()) * 0.19f).coerceIn(16f, 28f)
        val previewCore = if (skin == GameSkin.AIR_BALLOON || skin == GameSkin.NEON) {
            BallColorCycle.coreColorAt(elapsedTime)
        } else {
            skin.accentColor
        }
        val previewEdge = if (skin == GameSkin.AIR_BALLOON || skin == GameSkin.NEON) {
            BallColorCycle.edgeColorAt(elapsedTime)
        } else {
            skin.secondaryColor
        }
        drawThemedBall(
            canvas = canvas,
            x = iconCx,
            y = iconCy,
            radius = iconR,
            vx = 0f,
            vy = -200f,
            isMini = false,
            skin = skin,
            elapsedTime = elapsedTime,
            cycledCore = previewCore,
            cycledEdge = previewEdge,
        )

        // 4. Skin short name + sound or regional paid price subtitle
        val titleSize = (rect.width() * 0.130f).coerceIn(20f, 28f)
        labelPaint.textSize = titleSize
        labelPaint.color = when {
            isSelected -> Color.WHITE
            !isUnlocked -> Color.parseColor("#CBD5E1")
            else -> Color.parseColor("#E2E8F0")
        }
        val titleY = rect.top + rect.height() * 0.72f
        canvas.drawText(skin.shortLabel, rect.centerX(), titleY, labelPaint)

        val subSize = (rect.width() * 0.088f).coerceIn(14f, 19f)
        labelPaint.textSize = subSize
        val subText = if (isUnlocked) {
            skin.soundTag
        } else {
            "🔒 $priceLabel"
        }
        labelPaint.color = when {
            !isUnlocked -> Color.parseColor("#FBBF24")
            isSelected -> skin.accentColor
            else -> Color.parseColor("#94A3B8")
        }
        val subY = rect.top + rect.height() * 0.89f
        canvas.drawText(subText, rect.centerX(), subY, labelPaint)

        // 5. Crisp border + FREE/OWNED tag + active checkmark or lock badge
        strokePaint.strokeWidth = if (isSelected || isFocusedLocked) 3.6f else 2.0f
        strokePaint.color = when {
            isSelected || isFocusedLocked -> Color.argb((210 + 45 * pulse).toInt().coerceAtMost(255), aR, aG, aB)
            !isUnlocked -> Color.argb(95, 251, 191, 36)
            else -> Color.argb(115, aR, aG, aB)
        }
        canvas.drawRoundRect(rect, radius, radius, strokePaint)

        // Top-left tier badge ("FREE" for free tier, "PAID" when owned paid skin)
        if (skin.isFree) {
            val pillW = (rect.width() * 0.34f).coerceIn(50f, 66f)
            val pillH = 20f
            tempRect.set(rect.left + 10f, rect.top + 10f, rect.left + 10f + pillW, rect.top + 10f + pillH)
            fillPaint.color = Color.argb(215, 6, 78, 59)
            canvas.drawRoundRect(tempRect, 10f, 10f, fillPaint)
            strokePaint.color = Color.parseColor("#10B981")
            strokePaint.strokeWidth = 1.5f
            canvas.drawRoundRect(tempRect, 10f, 10f, strokePaint)
            labelPaint.textSize = 12f
            labelPaint.color = Color.parseColor("#A7F3D0")
            val ty = tempRect.centerY() - (labelPaint.descent() + labelPaint.ascent()) / 2f
            canvas.drawText("FREE", tempRect.centerX(), ty, labelPaint)
        } else if (isUnlocked) {
            val pillW = (rect.width() * 0.38f).coerceIn(58f, 76f)
            val pillH = 20f
            tempRect.set(rect.left + 10f, rect.top + 10f, rect.left + 10f + pillW, rect.top + 10f + pillH)
            fillPaint.color = Color.argb(215, 69, 26, 3)
            canvas.drawRoundRect(tempRect, 10f, 10f, fillPaint)
            strokePaint.color = Color.parseColor("#FBBF24")
            strokePaint.strokeWidth = 1.5f
            canvas.drawRoundRect(tempRect, 10f, 10f, strokePaint)
            labelPaint.textSize = 11.5f
            labelPaint.color = Color.parseColor("#FDE68A")
            val ty = tempRect.centerY() - (labelPaint.descent() + labelPaint.ascent()) / 2f
            canvas.drawText("OWNED", tempRect.centerX(), ty, labelPaint)
        }

        if (isSelected && isUnlocked) {
            val badgeR = 12f
            val bx = rect.right - 18f
            val by = rect.top + 18f
            fillPaint.color = skin.accentColor
            canvas.drawCircle(bx, by, badgeR, fillPaint)
            strokePaint.color = Color.parseColor("#080B14")
            strokePaint.strokeWidth = 3.0f
            canvas.drawLine(bx - 4.5f, by, bx - 1.2f, by + 3.6f, strokePaint)
            canvas.drawLine(bx - 1.2f, by + 3.6f, bx + 5.0f, by - 3.6f, strokePaint)
        } else if (!isUnlocked) {
            // Sleek golden padlock badge in top-right corner
            val bx = rect.right - 18f
            val by = rect.top + 18f
            fillPaint.color = Color.argb(225, 24, 28, 46)
            canvas.drawCircle(bx, by, 13f, fillPaint)
            strokePaint.color = Color.parseColor("#FBBF24")
            strokePaint.strokeWidth = 2.0f
            canvas.drawCircle(bx, by, 13f, strokePaint)
            // Padlock shackle + body
            tempRect.set(bx - 4f, by - 7f, bx + 4f, by - 0.5f)
            canvas.drawArc(tempRect, 180f, 180f, false, strokePaint)
            fillPaint.color = Color.parseColor("#FBBF24")
            tempRect.set(bx - 5.2f, by - 1.5f, bx + 5.2f, by + 6f)
            canvas.drawRoundRect(tempRect, 2.2f, 2.2f, fillPaint)
        }
    }
}
