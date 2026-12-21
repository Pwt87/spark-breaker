package com.yourstudio.neonricochet.model

import android.graphics.Color

enum class UpgradeType(
    val title: String,
    val description: String,
    val accentColor: Int
) {
    PLASMA(
        "PLASMA BURN",
        "Hits deal splash damage to nearby bricks",
        Color.parseColor("#FF5722")
    ),
    FROST(
        "CRYO FREEZE",
        "25% chance per wave to freeze bricks from dropping",
        Color.parseColor("#00E5FF")
    ),
    SPLITTER(
        "PRISM SPLIT",
        "Every 5th bounce spawns 2 temporary mini-balls",
        Color.parseColor("#D500F9")
    ),
    OVERCHARGE(
        "OVERCHARGE",
        "+15% ball speed & 20% chance for 2x crit damage",
        Color.parseColor("#FFD600")
    )
}

class UpgradeManager {
    companion object {
        const val PERK_WAVE_INTERVAL = 10
    }

    private val levels = mutableMapOf<UpgradeType, Int>()
    var pendingPerkPoints: Int = 0
        private set

    val hasPendingPerk: Boolean
        get() = pendingPerkPoints > 0

    fun reset() {
        levels.clear()
        pendingPerkPoints = 0
    }

    fun getLevel(type: UpgradeType): Int = levels[type] ?: 0

    fun onWaveReached(wave: Int): Boolean {
        if (wave > 0 && wave % PERK_WAVE_INTERVAL == 0) {
            pendingPerkPoints++
            return true
        }
        return false
    }

    fun claimUpgrade(type: UpgradeType): Boolean {
        if (pendingPerkPoints <= 0) return false
        pendingPerkPoints--
        applyUpgrade(type)
        return true
    }

    fun applyUpgrade(type: UpgradeType) {
        levels[type] = getLevel(type) + 1
    }

    fun rollThreeChoices(): List<UpgradeType> {
        return UpgradeType.entries.shuffled().take(3)
    }
}
