package com.yourstudio.neonricochet.model

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.telephony.TelephonyManager
import java.util.Locale

/**
 * Playable visual + audio skins for Neon Ricochet.
 *
 * Free Tier (3 skins, always unlocked):
 *   - NEON (default), WOOD, AIR_BALLOON
 *
 * Paid Tier (8 skins, one-time Google Play in-app purchase):
 *   - ₹49 in India (IN) / $1.50 in all other countries:
 *     GLASS, WATER_BALLOON, HOT_LAVA, DIAMOND, CHARCOAL, PLANT_LEAF, FIRE, CHURCH_BELL
 */
enum class GameSkin(
    val storageKey: String,
    val displayName: String,
    val shortLabel: String,
    val soundTag: String,
    val isFree: Boolean,
    val playProductId: String?,
    val accentColor: Int,
    val secondaryColor: Int,
    val bgTop: Int,
    val bgMid1: Int,
    val bgMid2: Int,
    val bgBottom: Int,
    val nebulaPrimary: Int,
    val nebulaSecondary: Int,
    val railColor: Int,
    val gridRayColor: Int,
    val gridRowColor: Int,
    val aimColor: Int,
    val playBtnStart: Int,
    val playBtnMid: Int,
    val playBtnEnd: Int,
) {
    NEON(
        storageKey = "neon",
        displayName = "CLASSIC NEON",
        shortLabel = "NEON",
        soundTag = "ARCADE SFX",
        isFree = true,
        playProductId = null,
        accentColor = Color.parseColor("#00F5FF"),
        secondaryColor = Color.parseColor("#D500F9"),
        bgTop = Color.parseColor("#040611"),
        bgMid1 = Color.parseColor("#0A1026"),
        bgMid2 = Color.parseColor("#110A24"),
        bgBottom = Color.parseColor("#060814"),
        nebulaPrimary = Color.argb(40, 0, 229, 255),
        nebulaSecondary = Color.argb(34, 213, 0, 249),
        railColor = Color.parseColor("#00F5FF"),
        gridRayColor = Color.argb(36, 0, 229, 255),
        gridRowColor = Color.rgb(160, 80, 255),
        aimColor = Color.parseColor("#00F5FF"),
        playBtnStart = Color.parseColor("#00B8D4"),
        playBtnMid = Color.parseColor("#7C3AED"),
        playBtnEnd = Color.parseColor("#E11D48"),
    ),
    WOOD(
        storageKey = "wood",
        displayName = "WOODEN",
        shortLabel = "WOOD",
        soundTag = "WOOD SFX",
        isFree = true,
        playProductId = null,
        accentColor = Color.parseColor("#E6A15C"),
        secondaryColor = Color.parseColor("#A4642C"),
        bgTop = Color.parseColor("#180E08"),
        bgMid1 = Color.parseColor("#28170C"),
        bgMid2 = Color.parseColor("#1E1109"),
        bgBottom = Color.parseColor("#120A05"),
        nebulaPrimary = Color.argb(46, 217, 130, 56),
        nebulaSecondary = Color.argb(34, 146, 78, 30),
        railColor = Color.parseColor("#D9914C"),
        gridRayColor = Color.argb(36, 217, 145, 76),
        gridRowColor = Color.rgb(180, 112, 54),
        aimColor = Color.parseColor("#F5C07A"),
        playBtnStart = Color.parseColor("#92400E"),
        playBtnMid = Color.parseColor("#B45309"),
        playBtnEnd = Color.parseColor("#D97706"),
    ),
    AIR_BALLOON(
        storageKey = "air_balloon",
        displayName = "AIR BALLOON",
        shortLabel = "AIR",
        soundTag = "POP SFX",
        isFree = true,
        playProductId = null,
        accentColor = Color.parseColor("#F472B6"),
        secondaryColor = Color.parseColor("#FACC15"),
        bgTop = Color.parseColor("#0B1633"),
        bgMid1 = Color.parseColor("#152954"),
        bgMid2 = Color.parseColor("#1D1B4B"),
        bgBottom = Color.parseColor("#0B132B"),
        nebulaPrimary = Color.argb(46, 244, 114, 182),
        nebulaSecondary = Color.argb(38, 250, 204, 21),
        railColor = Color.parseColor("#F472B6"),
        gridRayColor = Color.argb(36, 244, 114, 182),
        gridRowColor = Color.rgb(129, 140, 248),
        aimColor = Color.parseColor("#FDE047"),
        playBtnStart = Color.parseColor("#DB2777"),
        playBtnMid = Color.parseColor("#F97316"),
        playBtnEnd = Color.parseColor("#EAB308"),
    ),
    GLASS(
        storageKey = "glass",
        displayName = "CRYSTAL GLASS",
        shortLabel = "GLASS",
        soundTag = "SHATTER SFX",
        isFree = false,
        playProductId = "skin_glass",
        accentColor = Color.parseColor("#BAE6FD"),
        secondaryColor = Color.parseColor("#7DD3FC"),
        bgTop = Color.parseColor("#07131E"),
        bgMid1 = Color.parseColor("#0F2438"),
        bgMid2 = Color.parseColor("#102A43"),
        bgBottom = Color.parseColor("#061019"),
        nebulaPrimary = Color.argb(42, 186, 230, 253),
        nebulaSecondary = Color.argb(34, 125, 211, 252),
        railColor = Color.parseColor("#E0F2FE"),
        gridRayColor = Color.argb(40, 186, 230, 253),
        gridRowColor = Color.rgb(125, 211, 252),
        aimColor = Color.parseColor("#E0F2FE"),
        playBtnStart = Color.parseColor("#0284C7"),
        playBtnMid = Color.parseColor("#38BDF8"),
        playBtnEnd = Color.parseColor("#A5F3FC"),
    ),
    WATER_BALLOON(
        storageKey = "water_balloon",
        displayName = "WATER BALLOON",
        shortLabel = "WATER",
        soundTag = "SPLASH SFX",
        isFree = false,
        playProductId = "skin_water_balloon",
        accentColor = Color.parseColor("#38BDF8"),
        secondaryColor = Color.parseColor("#2DD4BF"),
        bgTop = Color.parseColor("#031525"),
        bgMid1 = Color.parseColor("#062942"),
        bgMid2 = Color.parseColor("#073654"),
        bgBottom = Color.parseColor("#031320"),
        nebulaPrimary = Color.argb(48, 56, 189, 248),
        nebulaSecondary = Color.argb(40, 45, 212, 191),
        railColor = Color.parseColor("#38BDF8"),
        gridRayColor = Color.argb(38, 56, 189, 248),
        gridRowColor = Color.rgb(45, 212, 191),
        aimColor = Color.parseColor("#7DD3FC"),
        playBtnStart = Color.parseColor("#0369A1"),
        playBtnMid = Color.parseColor("#0284C7"),
        playBtnEnd = Color.parseColor("#14B8A6"),
    ),
    HOT_LAVA(
        storageKey = "hot_lava",
        displayName = "HOT LAVA",
        shortLabel = "LAVA",
        soundTag = "MAGMA SFX",
        isFree = false,
        playProductId = "skin_hot_lava",
        accentColor = Color.parseColor("#FF6D00"),
        secondaryColor = Color.parseColor("#FFD600"),
        bgTop = Color.parseColor("#140604"),
        bgMid1 = Color.parseColor("#2A0B06"),
        bgMid2 = Color.parseColor("#380F06"),
        bgBottom = Color.parseColor("#120503"),
        nebulaPrimary = Color.argb(54, 255, 87, 34),
        nebulaSecondary = Color.argb(42, 255, 193, 7),
        railColor = Color.parseColor("#FF6D00"),
        gridRayColor = Color.argb(38, 255, 87, 34),
        gridRowColor = Color.rgb(249, 115, 22),
        aimColor = Color.parseColor("#FFD54F"),
        playBtnStart = Color.parseColor("#B91C1C"),
        playBtnMid = Color.parseColor("#EA580C"),
        playBtnEnd = Color.parseColor("#F59E0B"),
    ),
    DIAMOND(
        storageKey = "diamond",
        displayName = "DIAMOND",
        shortLabel = "DIAMOND",
        soundTag = "CRYSTAL SFX",
        isFree = false,
        playProductId = "skin_diamond",
        accentColor = Color.parseColor("#A5F3FC"),
        secondaryColor = Color.parseColor("#E879F9"),
        bgTop = Color.parseColor("#060A18"),
        bgMid1 = Color.parseColor("#111B3B"),
        bgMid2 = Color.parseColor("#191744"),
        bgBottom = Color.parseColor("#070A19"),
        nebulaPrimary = Color.argb(48, 165, 243, 252),
        nebulaSecondary = Color.argb(40, 232, 121, 249),
        railColor = Color.parseColor("#E0F2FE"),
        gridRayColor = Color.argb(40, 165, 243, 252),
        gridRowColor = Color.rgb(192, 132, 252),
        aimColor = Color.parseColor("#F0F9FF"),
        playBtnStart = Color.parseColor("#0891B2"),
        playBtnMid = Color.parseColor("#38BDF8"),
        playBtnEnd = Color.parseColor("#C084FC"),
    ),
    CHARCOAL(
        storageKey = "charcoal",
        displayName = "CHARCOAL",
        shortLabel = "CHARCOAL",
        soundTag = "CRUNCH SFX",
        isFree = false,
        playProductId = "skin_charcoal",
        accentColor = Color.parseColor("#FB923C"),
        secondaryColor = Color.parseColor("#78716C"),
        bgTop = Color.parseColor("#0B0A0B"),
        bgMid1 = Color.parseColor("#191718"),
        bgMid2 = Color.parseColor("#211C1B"),
        bgBottom = Color.parseColor("#0A090A"),
        nebulaPrimary = Color.argb(38, 234, 88, 12),
        nebulaSecondary = Color.argb(28, 120, 113, 108),
        railColor = Color.parseColor("#F97316"),
        gridRayColor = Color.argb(34, 168, 162, 158),
        gridRowColor = Color.rgb(120, 113, 108),
        aimColor = Color.parseColor("#FDBA74"),
        playBtnStart = Color.parseColor("#44403C"),
        playBtnMid = Color.parseColor("#78716C"),
        playBtnEnd = Color.parseColor("#C2410C"),
    ),
    PLANT_LEAF(
        storageKey = "plant_leaf",
        displayName = "PLANT LEAF",
        shortLabel = "LEAF",
        soundTag = "RUSTLE SFX",
        isFree = false,
        playProductId = "skin_plant_leaf",
        accentColor = Color.parseColor("#4ADE80"),
        secondaryColor = Color.parseColor("#A3E635"),
        bgTop = Color.parseColor("#04140B"),
        bgMid1 = Color.parseColor("#0A2917"),
        bgMid2 = Color.parseColor("#0E351D"),
        bgBottom = Color.parseColor("#04120A"),
        nebulaPrimary = Color.argb(46, 34, 197, 94),
        nebulaSecondary = Color.argb(36, 163, 230, 53),
        railColor = Color.parseColor("#4ADE80"),
        gridRayColor = Color.argb(36, 74, 222, 128),
        gridRowColor = Color.rgb(132, 204, 22),
        aimColor = Color.parseColor("#BEF264"),
        playBtnStart = Color.parseColor("#15803D"),
        playBtnMid = Color.parseColor("#22C55E"),
        playBtnEnd = Color.parseColor("#84CC16"),
    ),
    FIRE(
        storageKey = "fire",
        displayName = "BLAZING FIRE",
        shortLabel = "FIRE",
        soundTag = "FLAME SFX",
        isFree = false,
        playProductId = "skin_fire",
        accentColor = Color.parseColor("#FF9100"),
        secondaryColor = Color.parseColor("#FFEA00"),
        bgTop = Color.parseColor("#170502"),
        bgMid1 = Color.parseColor("#330E03"),
        bgMid2 = Color.parseColor("#451303"),
        bgBottom = Color.parseColor("#140402"),
        nebulaPrimary = Color.argb(56, 255, 145, 0),
        nebulaSecondary = Color.argb(44, 255, 61, 0),
        railColor = Color.parseColor("#FFAB00"),
        gridRayColor = Color.argb(40, 255, 171, 0),
        gridRowColor = Color.rgb(255, 87, 34),
        aimColor = Color.parseColor("#FFEE58"),
        playBtnStart = Color.parseColor("#DC2626"),
        playBtnMid = Color.parseColor("#F97316"),
        playBtnEnd = Color.parseColor("#FACC15"),
    ),
    CHURCH_BELL(
        storageKey = "church_bell",
        displayName = "CHURCH BELL",
        shortLabel = "BELL",
        soundTag = "TOLL SFX",
        isFree = false,
        playProductId = "skin_church_bell",
        accentColor = Color.parseColor("#FCD34D"),
        secondaryColor = Color.parseColor("#D97706"),
        bgTop = Color.parseColor("#120D07"),
        bgMid1 = Color.parseColor("#23180C"),
        bgMid2 = Color.parseColor("#2B1C0E"),
        bgBottom = Color.parseColor("#0F0A05"),
        nebulaPrimary = Color.argb(48, 245, 158, 11),
        nebulaSecondary = Color.argb(38, 252, 211, 77),
        railColor = Color.parseColor("#FBBF24"),
        gridRayColor = Color.argb(38, 252, 211, 77),
        gridRowColor = Color.rgb(217, 119, 6),
        aimColor = Color.parseColor("#FEF08A"),
        playBtnStart = Color.parseColor("#92400E"),
        playBtnMid = Color.parseColor("#D97706"),
        playBtnEnd = Color.parseColor("#FBBF24"),
    );

    val isPaid: Boolean get() = !isFree

    fun starPalette(): IntArray = when (this) {
        NEON -> intArrayOf(
            Color.WHITE,
            Color.parseColor("#00F5FF"),
            Color.parseColor("#D500F9"),
            Color.parseColor("#FFD600"),
            Color.parseColor("#A5F3FC"),
        )
        WOOD -> intArrayOf(
            Color.parseColor("#FEF3C7"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#D97706"),
            Color.parseColor("#FDE68A"),
            Color.parseColor("#B45309"),
        )
        GLASS -> intArrayOf(
            Color.WHITE,
            Color.parseColor("#E0F2FE"),
            Color.parseColor("#7DD3FC"),
            Color.parseColor("#C4B5FD"),
            Color.parseColor("#A5F3FC"),
        )
        WATER_BALLOON -> intArrayOf(
            Color.parseColor("#E0F2FE"),
            Color.parseColor("#38BDF8"),
            Color.parseColor("#22D3EE"),
            Color.parseColor("#5EEAD4"),
            Color.parseColor("#7DD3FC"),
        )
        AIR_BALLOON -> intArrayOf(
            Color.parseColor("#F472B6"),
            Color.parseColor("#FACC15"),
            Color.parseColor("#38BDF8"),
            Color.parseColor("#34D399"),
            Color.parseColor("#FB923C"),
        )
        HOT_LAVA -> intArrayOf(
            Color.parseColor("#FFF59D"),
            Color.parseColor("#FFC107"),
            Color.parseColor("#FF6D00"),
            Color.parseColor("#FF3D00"),
            Color.parseColor("#FFAB40"),
        )
        DIAMOND -> intArrayOf(
            Color.WHITE,
            Color.parseColor("#E0F2FE"),
            Color.parseColor("#A5F3FC"),
            Color.parseColor("#F5D0FE"),
            Color.parseColor("#BAE6FD"),
        )
        CHARCOAL -> intArrayOf(
            Color.parseColor("#A8A29E"),
            Color.parseColor("#78716C"),
            Color.parseColor("#FB923C"),
            Color.parseColor("#EA580C"),
            Color.parseColor("#D6D3D1"),
        )
        PLANT_LEAF -> intArrayOf(
            Color.parseColor("#DCFCE7"),
            Color.parseColor("#4ADE80"),
            Color.parseColor("#22C55E"),
            Color.parseColor("#A3E635"),
            Color.parseColor("#86EFAC"),
        )
        FIRE -> intArrayOf(
            Color.parseColor("#FFFDE7"),
            Color.parseColor("#FFEE58"),
            Color.parseColor("#FF9100"),
            Color.parseColor("#FF3D00"),
            Color.parseColor("#FFD54F"),
        )
        CHURCH_BELL -> intArrayOf(
            Color.parseColor("#FEF9C3"),
            Color.parseColor("#FDE047"),
            Color.parseColor("#F59E0B"),
            Color.parseColor("#FBBF24"),
            Color.parseColor("#D97706"),
        )
    }

    fun brickColorForHp(hp: Int, maxHp: Int): Int {
        val ratio = (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
        return when (this) {
            NEON -> when {
                ratio > 0.72f -> Color.parseColor("#00E5FF")
                ratio > 0.44f -> Color.parseColor("#7C4DFF")
                ratio > 0.22f -> Color.parseColor("#FF00DC")
                else -> Color.parseColor("#FF3D00")
            }
            WOOD -> when {
                ratio > 0.72f -> Color.parseColor("#8D5524")
                ratio > 0.44f -> Color.parseColor("#A4642C")
                ratio > 0.22f -> Color.parseColor("#C17D3C")
                else -> Color.parseColor("#D89B5B")
            }
            GLASS -> when {
                ratio > 0.72f -> Color.parseColor("#38BDF8")
                ratio > 0.44f -> Color.parseColor("#7DD3FC")
                ratio > 0.22f -> Color.parseColor("#A5B4FC")
                else -> Color.parseColor("#E0F2FE")
            }
            WATER_BALLOON -> when {
                ratio > 0.72f -> Color.parseColor("#0284C7")
                ratio > 0.44f -> Color.parseColor("#0EA5E9")
                ratio > 0.22f -> Color.parseColor("#06B6D4")
                else -> Color.parseColor("#2DD4BF")
            }
            AIR_BALLOON -> when {
                ratio > 0.72f -> Color.parseColor("#EC4899")
                ratio > 0.44f -> Color.parseColor("#F97316")
                ratio > 0.22f -> Color.parseColor("#10B981")
                else -> Color.parseColor("#EAB308")
            }
            HOT_LAVA -> when {
                ratio > 0.65f -> Color.parseColor("#4A1D1A")
                ratio > 0.35f -> Color.parseColor("#B91C1C")
                else -> Color.parseColor("#EA580C")
            }
            DIAMOND -> when {
                ratio > 0.72f -> Color.parseColor("#67E8F9")
                ratio > 0.44f -> Color.parseColor("#C4B5FD")
                ratio > 0.22f -> Color.parseColor("#E879F9")
                else -> Color.parseColor("#F8FAFC")
            }
            CHARCOAL -> when {
                ratio > 0.65f -> Color.parseColor("#3F3A3A")
                ratio > 0.35f -> Color.parseColor("#57433E")
                else -> Color.parseColor("#EA580C")
            }
            PLANT_LEAF -> when {
                ratio > 0.72f -> Color.parseColor("#15803D")
                ratio > 0.44f -> Color.parseColor("#16A34A")
                ratio > 0.22f -> Color.parseColor("#22C55E")
                else -> Color.parseColor("#65A30D")
            }
            FIRE -> when {
                ratio > 0.68f -> Color.parseColor("#DC2626")
                ratio > 0.36f -> Color.parseColor("#F97316")
                else -> Color.parseColor("#FACC15")
            }
            CHURCH_BELL -> when {
                ratio > 0.68f -> Color.parseColor("#B45309")
                ratio > 0.36f -> Color.parseColor("#D97706")
                else -> Color.parseColor("#F59E0B")
            }
        }
    }

    companion object {
        val DEFAULT: GameSkin = NEON
        val FREE_SKINS: List<GameSkin> = entries.filter { it.isFree }
        val PAID_SKINS: List<GameSkin> = entries.filter { it.isPaid }

        fun fromStorageKey(key: String?): GameSkin =
            entries.firstOrNull { it.storageKey == key } ?: DEFAULT

        fun fromProductId(productId: String?): GameSkin? =
            entries.firstOrNull { it.playProductId != null && it.playProductId == productId }
    }
}

/**
 * Regional pricing calculator for paid skins:
 *   - India (IN): ₹49
 *   - All other countries: $1.50
 * Uses live Google Play Billing localized price when returned by Play Store,
 * falling back to the regional India/International tier price.
 */
object SkinPricing {
    const val INDIA_COUNTRY_CODE = "IN"
    const val DEFAULT_PRICE_LABEL = "Rs. 49"
    const val INDIA_PRICE_LABEL = "Rs. 49"

    fun detectCountryCode(context: Context): String {
        val tm = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        }.getOrNull()
        val networkIso = tm?.networkCountryIso?.trim().orEmpty()
        if (networkIso.length == 2) return networkIso.uppercase(Locale.US)
        val simIso = tm?.simCountryIso?.trim().orEmpty()
        if (simIso.length == 2) return simIso.uppercase(Locale.US)
        val localeCountry = Locale.getDefault().country.trim()
        return if (localeCountry.length == 2) localeCountry.uppercase(Locale.US) else "IN"
    }

    fun isIndia(countryCode: String): Boolean =
        countryCode.trim().equals(INDIA_COUNTRY_CODE, ignoreCase = true)

    fun paidTierPriceLabel(countryCode: String): String = DEFAULT_PRICE_LABEL

    fun priceLabelForSkin(
        skin: GameSkin,
        countryCode: String,
        storeLocalizedPrice: String? = null,
    ): String {
        if (skin.isFree) return "FREE"
        val live = storeLocalizedPrice?.trim()
        return if (!live.isNullOrEmpty()) live else paidTierPriceLabel(countryCode)
    }
}

/**
 * Tracks owned skins across sessions and syncs purchased entitlements with
 * Google Play Billing and the player's cloud Firestore profile.
 */
class SkinUnlockManager(private val prefs: SharedPreferences? = null) {

    private val purchasedPaidKeys = mutableSetOf<String>()

    init {
        val saved = prefs?.getStringSet(KEY_PURCHASED_SKINS, emptySet()) ?: emptySet()
        purchasedPaidKeys.addAll(saved.filter { key ->
            val skin = GameSkin.entries.firstOrNull { it.storageKey == key }
            skin != null && skin.isPaid
        })
    }

    fun isUnlocked(skin: GameSkin): Boolean =
        skin.isFree || purchasedPaidKeys.contains(skin.storageKey)

    fun markPurchased(skin: GameSkin): Boolean {
        if (skin.isFree) return false
        val added = purchasedPaidKeys.add(skin.storageKey)
        if (added) {
            persist()
        }
        return added
    }

    fun syncOwnedFromExternal(ownedStorageKeys: Collection<String>): Boolean {
        var changed = false
        for (key in ownedStorageKeys) {
            val skin = GameSkin.entries.firstOrNull { it.storageKey == key }
            if (skin != null && skin.isPaid && purchasedPaidKeys.add(skin.storageKey)) {
                changed = true
            }
        }
        if (changed) persist()
        return changed
    }

    fun resetPurchasedForAccountSwitch() {
        purchasedPaidKeys.clear()
        persist()
    }

    fun allOwnedStorageKeys(): List<String> {
        val result = mutableListOf<String>()
        for (skin in GameSkin.FREE_SKINS) result.add(skin.storageKey)
        for (skin in GameSkin.PAID_SKINS) {
            if (purchasedPaidKeys.contains(skin.storageKey)) {
                result.add(skin.storageKey)
            }
        }
        return result
    }

    fun unlockedCount(): Int =
        GameSkin.entries.count { isUnlocked(it) }

    private fun persist() {
        prefs?.edit()?.putStringSet(KEY_PURCHASED_SKINS, HashSet(purchasedPaidKeys))?.apply()
    }

    companion object {
        private const val KEY_PURCHASED_SKINS = "purchased_paid_skin_keys"
    }
}
