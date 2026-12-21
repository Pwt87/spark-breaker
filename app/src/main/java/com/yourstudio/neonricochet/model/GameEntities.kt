package com.yourstudio.neonricochet.model

import android.graphics.Color
import android.graphics.RectF

enum class GameState {
    HOME,
    SKIN_VAULT,
    AIMING,
    SHOOTING,
    PAUSED,
    CHOOSING_UPGRADE,
    GAME_OVER
}

data class Vec2(var x: Float = 0f, var y: Float = 0f)

class Ball(
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    val radius: Float = 16f,
    var active: Boolean = false,
    var returned: Boolean = false,
    var bounces: Int = 0,
    val isMini: Boolean = false, // Mini-balls from Splitter vanish on floor hit
    var isFireball: Boolean = false, // Destroys all blocks in its path without bouncing off them
    var isRushing: Boolean = false // Rushes directly to bottom floor on double-tap recall
)

class Brick(
    val rect: RectF,
    var hp: Int,
    val maxHp: Int,
    var hitFlash: Float = 0f, // 1.0f on hit, decays to 0f for visual punch
    val isPrismatic: Boolean = false,
    var colorPhase: Float = 0f,
    var detonated: Boolean = false
) {
    val isAlive: Boolean get() = hp > 0

    fun getNeonColor(): Int {
        if (isPrismatic) {
            val hue = (colorPhase * 175f) % 360f
            return Color.HSVToColor(floatArrayOf(if (hue < 0f) hue + 360f else hue, 0.95f, 1.0f))
        }
        // Shifts hue from Cyan -> Magenta -> Orange -> Red based on HP
        val hue = (190f + (hp * 9f)) % 360f
        return Color.HSVToColor(floatArrayOf(hue, 0.9f, 1.0f))
    }

    fun getSecondaryNeonColor(): Int {
        val hue = ((colorPhase * 175f) + 115f) % 360f
        return Color.HSVToColor(floatArrayOf(if (hue < 0f) hue + 360f else hue, 0.95f, 1.0f))
    }
}

class Particle(
    var x: Float = 0f,
    var y: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 0.4f,
    var color: Int = Color.CYAN,
    var size: Float = 6f
) {
    val isAlive: Boolean get() = life > 0f
}
