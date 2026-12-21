package com.yourstudio.neonricochet.engine

import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.MotionEvent
import android.view.View
import com.yourstudio.neonricochet.model.*
import kotlin.math.*
import kotlin.random.Random

class GameView(context: Context) : View(context) {

    private var running = false
    private var lastFrameTimeNanos = 0L
    private var frameAccumulator = 0f
    private val fixedDt = 1f / 120f
    private val stateLock = Any()

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running) return
            val frameTime = if (lastFrameTimeNanos == 0L) {
                0f
            } else {
                ((frameTimeNanos - lastFrameTimeNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
            }
            lastFrameTimeNanos = frameTimeNanos
            frameAccumulator += frameTime

            synchronized(stateLock) {
                while (frameAccumulator >= fixedDt) {
                    updateLocked(fixedDt)
                    frameAccumulator -= fixedDt
                }
            }

            invalidate()
            if (running) {
                Choreographer.getInstance().postFrameCallback(this)
            }
        }
    }

    private val physics = PhysicsEngine()
    private val upgradeManager = UpgradeManager()
    private val voidDrainEvent = VoidDrainEventManager()
    private val pulseChargeManager = PulseChargeManager()
    private val audioHaptics = AudioHapticsManager(context)
    private val skinRenderer = SkinRenderer()
    private val prefs = context.getSharedPreferences("neon_ricochet_prefs", Context.MODE_PRIVATE)
    private val skinUnlockManager = SkinUnlockManager(prefs)
    var onShareScore: ((score: Int, wave: Int, bestScore: Int, isNewBest: Boolean) -> Unit)? = null
    var onGameOverDismissed: (() -> Unit)? = null
    var onWatchAdToContinue: (() -> Unit)? = null
    var onBuyPaidSkin: ((GameSkin) -> Unit)? = null
    var onRestorePurchases: (() -> Unit)? = null
    var onOpenProfile: (() -> Unit)? = null
    var onSkinSelectionChanged: ((selectedSkin: GameSkin, ownedKeys: List<String>) -> Unit)? = null
    var onRunCompleted: ((score: Int, wave: Int, maxBalls: Int, skin: GameSkin, usedContinue: Boolean, ownedKeys: List<String>) -> Unit)? = null
    var onExitApp: (() -> Unit)? = null

    private var bestScore = prefs.getInt("best_score", 0)
    private var bestWave = prefs.getInt("best_wave", 0)
    private var activeSkin: GameSkin = GameSkin.fromStorageKey(
        prefs.getString("selected_skin", GameSkin.DEFAULT.storageKey),
    )
    private var focusedLockedSkin: GameSkin? = null
    private var rewardedAdStatus: RewardedAdStatus = RewardedAdStatus.IDLE
    private var hasUsedContinueThisRun = false
    private var countryCode: String = SkinPricing.detectCountryCode(context)
    private var storePriceOverrides: Map<GameSkin, String> = emptyMap()
    private var signedInPlayerName: String = "PLAYER"

    private var currentUpgradeChoices = listOf<UpgradeType>()
    private val upgradeCardRects = mutableListOf<RectF>()
    private val topPauseRect = RectF()
    private val topPauseHitRect = RectF()
    private val topHomeRect = RectF()
    private val topHomeHitRect = RectF()
    private val perkButtonRect = RectF()
    private val perkButtonHitRect = RectF()
    private val perkDismissRect = RectF()
    private val pauseCardRect = RectF()
    private val pausePlayRect = RectF()
    private val pauseRestartRect = RectF()
    private val pauseHomeRect = RectF()
    private val gameOverCardRect = RectF()
    private val gameOverContinueAdRect = RectF()
    private val gameOverShareRect = RectF()
    private val gameOverRestartRect = RectF()
    private val gameOverHomeRect = RectF()
    private val homeProfileBtnRect = RectF()
    private val homeProfileHitRect = RectF()
    private val homeSkinCardRects = Array(GameSkin.FREE_SKINS.size) { RectF() }
    private val homeMoreSkinsBtnRect = RectF()
    private val homePrimaryBtnRect = RectF()
    private val homeSecondaryBtnRect = RectF()
    private val homeExitBtnRect = RectF()
    private val homeExitFullBtnRect = RectF()
    private val vaultSkinCardRects = Array(GameSkin.entries.size) { RectF() }
    private val vaultCloseRect = RectF()
    private val vaultCloseHitRect = RectF()
    private val vaultUnlockPanelRect = RectF()
    private val vaultBuyBtnRect = RectF()
    private val vaultPreviewSoundBtnRect = RectF()
    private val vaultRestoreBtnRect = RectF()
    private val playIconPath = Path()
    private var perkReadyFlash = 0f
    private var isNewBestScore = false
    private var gameOverElapsed = 0f
    private var hasPausedGame = false
    private var pausedFromState = GameState.AIMING
    private val pendingMiniBalls = mutableListOf<Ball>()
    private val balls = mutableListOf<Ball>()
    private val bricks = mutableListOf<Brick>()
    private val particles = Array(340) { Particle() } // Object pool (zero GC lag)
    private var particleCursor = 0

    // Pooled 3D downward chromatic blast wave effects for prismatic 3-wave explosions
    private class PrismBlastWave(
        var active: Boolean = false,
        var originX: Float = 0f,
        var originY: Float = 0f,
        var topY: Float = 0f,
        var bottomY: Float = 0f,
        var progress: Float = 0f,
        var startHue: Float = 0f,
    )
    private val prismBlasts = Array(6) { PrismBlastWave() }
    private var prismBlastCursor = 0

    // 3D Parallax sparkling starfield pool
    private class SparkleStar(
        var x: Float = 0f,
        var y: Float = 0f,
        var depth: Float = 0.5f,
        var size: Float = 3f,
        var phase: Float = 0f,
        var twinkleSpeed: Float = 3f,
        var color: Int = Color.WHITE,
        var isDiamond: Boolean = false,
    )
    private val stars = Array(95) { SparkleStar() }
    private var starsInitialized = false
    private var elapsedTime = 0f
    private var screenShake = 0f
    private var cachedBgHeight = -1f
    private var cachedBgSkin: GameSkin? = null
    private var cachedBgShader: LinearGradient? = null
    private val tempRect = RectF()
    private val sidePath = Path()
    private val bottomPath = Path()

    // Arena dimensions
    private var viewWidth = 0f
    private var viewHeight = 0f
    private var playTop = 180f
    private var playBottom = 0f
    private val columns = 7
    private var cellSize = 0f
    private val brickGap = 10f

    // Game state
    private var state = GameState.HOME
    private var wave = 1
    private var score = 0
    private var displayedScore = 0f
    private var scoreZoom = 1f
    private var scoreZoomGlow = 0f
    private var ballCount = 8
    private var launchX = 0f
    private var nextLaunchX: Float? = null

    // Upgrade draft & active effects
    private var bannerText: String = ""
    private var bannerColor: Int = Color.CYAN
    private var bannerTimer: Float = 0f
    private var cryoTintAlpha: Int = 0
    private var voidDrainFlashAlpha: Int = 0

    // Firing queue & Fireball cycle (randomly turns 1 ball into a Fireball after 15-20 attempts)
    private var fireDirX = 0f
    private var fireDirY = -1f
    private var ballsToLaunch = 0
    private var launchCooldown = 0f
    private val baseBallSpeed = 1650f
    private val maxBallSpeed = 2400f
    private var shotAttempts = 0
    private var nextFireballAttempt = Random.nextInt(15, 21)
    private var fireballBallIndex = -1
    private var volleyLaunchedCount = 0
    private var steppingFireball = false
    private var fireballEmberTimer = 0f

    // Aiming & Magnetic Pulse (recharges to 100% after every 10% of total score)
    private var isDragging = false
    private var aimAngle = -PI.toFloat() / 2f
    private var pulseCooldown = 0f
    private var pulseRingRadius = 0f
    private var pulseRingAlpha = 0
    private var displayedPulseCharge = 1f
    private var pulseFullFlash = 0f
    private var pulseGainFlash = 0f
    private val pulseBarPath = Path()
    private val pulseBarRect = RectF()

    // Volley time limit & double-tap rush-to-bottom recall
    private var volleyElapsed = 0f
    private val rushUnlockTimeSec = 6.0f
    private val autoRushTimeSec = 20.0f
    private var isRushingToBottom = false
    private var lastShootTapTimeMs = 0L

    // Reusable Paints (allocated once, never inside draw())
    private val bgPaint = Paint().apply { color = Color.parseColor("#080B14") }
    private val hudPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 44f
        typeface = Typeface.DEFAULT_BOLD
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 26f
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    private val brickGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
    }
    private val brickBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val brickFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val brickTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 36f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val ballGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(95, 0, 229, 255)
        style = Paint.Style.FILL
    }
    private val miniBallGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(135, 213, 0, 249)
        style = Paint.Style.FILL
    }
    private val aimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 0, 229, 255)
        strokeWidth = 6f
        pathEffect = DashPathEffect(floatArrayOf(18f, 18f), 0f)
    }
    private val pulseRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 8f
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint().apply {
        color = Color.parseColor("#1E293B")
        strokeWidth = 4f
    }
    private val scrimPaint = Paint().apply {
        color = Color.argb(198, 6, 9, 20)
    }
    private val cardFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val cardTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 38f
        typeface = Typeface.DEFAULT_BOLD
    }
    private val cardDescPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#CBD5E1")
        textSize = 28f
    }
    private val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 44f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val depthGridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
    }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val extrudePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val trailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    init {
        isFocusable = true
        if (!skinUnlockManager.isUnlocked(activeSkin)) {
            activeSkin = GameSkin.DEFAULT
        }
        audioHaptics.activeSkin = activeSkin

        physics.listener = object : PhysicsEngine.CollisionListener {
            override fun onBrickHit(brick: Brick, hitX: Float, hitY: Float, destroyed: Boolean) {
                // COLOR-CHANGING PRISM BLOCK: explodes 3 waves below on ball hit!
                if (brick.isPrismatic && !brick.detonated) {
                    val rowPitch = cellSize + brickGap
                    val blasted = physics.explodeWavesBelow(brick, bricks, rowPitch, wavesBelow = 3)
                    val belowCount = (blasted.size - 1).coerceAtLeast(0)
                    addScore(35 + belowCount * 30)
                    screenShake = max(screenShake, 22f)
                    audioHaptics.playPrismExplosion()

                    val startHue = (brick.colorPhase * 175f) % 360f
                    spawnPrismBlastWave(
                        originX = brick.rect.centerX(),
                        originY = brick.rect.centerY(),
                        topY = brick.rect.top,
                        bottomY = (brick.rect.bottom + rowPitch * 3f).coerceAtMost(playBottom),
                        startHue = startHue,
                    )

                    // Rainbow firework burst at source + explosions across all blasted bricks below
                    for (i in 0 until 3) {
                        val burstColor = Color.HSVToColor(floatArrayOf((startHue + i * 120f) % 360f, 0.95f, 1.0f))
                        spawnParticles(brick.rect.centerX(), brick.rect.centerY(), burstColor, 12)
                    }
                    for (target in blasted) {
                        if (target !== brick) {
                            spawnParticles(target.rect.centerX(), target.rect.centerY(), target.getNeonColor(), 14)
                        }
                    }

                    val purgedVoidDrain = voidDrainEvent.purgeEarly()
                    val msg = when {
                        purgedVoidDrain -> "✦ PRISM BLAST PURGED VOID DRAIN! ✦"
                        belowCount > 0 -> "✦ PRISM BLAST! 3 WAVES EXPLODED ($belowCount) ✦"
                        else -> "✦ PRISM NOVA DETONATED! ✦"
                    }
                    showBanner(msg, brick.getNeonColor())
                    return
                }

                // OVERCHARGE PERK: 20% chance per level (capped at 60%) for 2x crit damage
                var wasDestroyed = destroyed
                val overchargeLvl = upgradeManager.getLevel(UpgradeType.OVERCHARGE)
                if (!wasDestroyed && !steppingFireball && overchargeLvl > 0) {
                    val critChance = (overchargeLvl * 0.20f).coerceAtMost(0.60f)
                    if (Random.nextFloat() < critChance) {
                        brick.hp = (brick.hp - 1).coerceAtLeast(0)
                        wasDestroyed = !brick.isAlive
                        spawnParticles(hitX, hitY, UpgradeType.OVERCHARGE.accentColor, 8)
                    }
                }

                addScore(if (wasDestroyed) 25 else 5)
                val themedParticleColor = skinRenderer.brickParticleColor(brick, activeSkin)
                if (steppingFireball) {
                    screenShake = max(screenShake, 12f)
                    spawnParticles(hitX, hitY, Color.parseColor("#FF6D00"), 12)
                    spawnParticles(hitX, hitY, Color.parseColor("#FFD600"), 8)
                    spawnParticles(hitX, hitY, themedParticleColor, 8)
                } else {
                    if (wasDestroyed) screenShake = max(screenShake, 9f)
                    spawnParticles(hitX, hitY, themedParticleColor, if (wasDestroyed) 16 else 5)
                }
                audioHaptics.playBrickHit(wasDestroyed)

                // PLASMA PERK: splash damage to bricks within 1.5 cellSize
                val plasmaLvl = upgradeManager.getLevel(UpgradeType.PLASMA)
                if (plasmaLvl > 0) {
                    val splashRadius = cellSize * 1.45f
                    for (other in bricks) {
                        if (other !== brick && other.isAlive && !other.isPrismatic) {
                            val dist = hypot(
                                other.rect.centerX() - brick.rect.centerX(),
                                other.rect.centerY() - brick.rect.centerY()
                            )
                            if (dist <= splashRadius) {
                                other.hp = (other.hp - plasmaLvl).coerceAtLeast(0)
                                other.hitFlash = 0.6f
                                if (!other.isAlive) {
                                    addScore(25)
                                    screenShake = max(screenShake, 8f)
                                    spawnParticles(
                                        other.rect.centerX(),
                                        other.rect.centerY(),
                                        skinRenderer.brickParticleColor(other, activeSkin),
                                        14,
                                    )
                                    audioHaptics.playBrickHit(true)
                                }
                            }
                        }
                    }
                }
            }

            override fun onBallReturned(ball: Ball) {
                if (!ball.isMini && nextLaunchX == null) {
                    nextLaunchX = ball.x.coerceIn(60f, viewWidth - 60f)
                }
            }
        }

        // PRISM SPLIT: Every 5th bounce spawns 2 temporary mini-balls
        physics.onBallBounce = { ball ->
            val splitLvl = upgradeManager.getLevel(UpgradeType.SPLITTER)
            if (splitLvl > 0 && !ball.isMini) {
                val interval = (5 - (splitLvl - 1)).coerceAtLeast(3)
                if (ball.bounces > 0 && ball.bounces % interval == 0 && (balls.size + pendingMiniBalls.size) < 60) {
                    spawnMiniSplitBalls(ball)
                }
            }
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w <= 0 || h <= 0) return
        synchronized(stateLock) {
            viewWidth = w.toFloat()
            viewHeight = h.toFloat()
            playTop = viewHeight * 0.14f
            playBottom = viewHeight * 0.87f
            cellSize = (viewWidth - brickGap * (columns + 1)) / columns
            cachedBgHeight = -1f
            initStarsLocked()
            layoutUpgradeCards()

            if (launchX == 0f) {
                launchX = viewWidth / 2f
                state = GameState.HOME
                hasPausedGame = false
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        resumeLoop()
    }

    override fun onDetachedFromWindow() {
        pauseLoop()
        audioHaptics.release()
        super.onDetachedFromWindow()
    }

    fun resumeLoop() {
        if (!running && isAttachedToWindow) {
            running = true
            lastFrameTimeNanos = 0L
            frameAccumulator = 0f
            Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    fun pauseLoop() {
        if (running) {
            running = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            lastFrameTimeNanos = 0L
            frameAccumulator = 0f
        }
    }

    fun handleBackNavigation(): Boolean {
        synchronized(stateLock) {
            return when (state) {
                GameState.PAUSED -> {
                    resumeFromPauseLocked()
                    true
                }
                GameState.CHOOSING_UPGRADE -> {
                    state = GameState.AIMING
                    true
                }
                GameState.AIMING, GameState.SHOOTING -> {
                    pauseGameLocked()
                    true
                }
                GameState.GAME_OVER -> {
                    goHomeLocked(pauseActiveRun = false)
                    true
                }
                GameState.SKIN_VAULT -> {
                    focusedLockedSkin = null
                    state = GameState.HOME
                    true
                }
                GameState.HOME -> false
            }
        }
    }

    private fun pauseGameLocked() {
        if (state != GameState.AIMING && state != GameState.SHOOTING) return
        isDragging = false
        pausedFromState = state
        hasPausedGame = true
        state = GameState.PAUSED
    }

    private fun resumeFromPauseLocked() {
        if (state != GameState.PAUSED) return
        hasPausedGame = false
        state = pausedFromState
    }

    fun setRewardedAdStatus(status: RewardedAdStatus) {
        synchronized(stateLock) {
            rewardedAdStatus = status
        }
        postInvalidate()
    }

    fun continueAfterRewardedAd() {
        synchronized(stateLock) {
            if (state != GameState.GAME_OVER || hasUsedContinueThisRun) return
            hasUsedContinueThisRun = true
            isDragging = false
            balls.clear()
            pendingMiniBalls.clear()
            ballsToLaunch = 0
            volleyElapsed = 0f
            isRushingToBottom = false
            lastShootTapTimeMs = 0L

            // Clear the bottom 3 danger rows so the player gets a fair second chance
            val rowPitch = (cellSize + brickGap).coerceAtLeast(60f)
            val dangerTopY = playBottom - rowPitch * 3.6f
            val toClear = bricks.filter { it.rect.bottom >= dangerTopY }
            val cleared = if (toClear.isNotEmpty()) {
                toClear
            } else {
                // Fallback: clear the lowest row(s) of remaining bricks
                val maxBottom = bricks.maxOfOrNull { it.rect.bottom } ?: 0f
                bricks.filter { it.rect.bottom >= maxBottom - rowPitch * 2.1f }
            }
            for (brick in cleared) {
                brick.hp = 0
                spawnParticles(
                    brick.rect.centerX(),
                    brick.rect.centerY(),
                    skinRenderer.brickParticleColor(brick, activeSkin),
                    14,
                )
            }
            bricks.removeAll { !it.isAlive }

            // Refill Magnetic Pulse to 100% READY and return to aiming
            pulseChargeManager.reset()
            displayedPulseCharge = 1f
            pulseFullFlash = 1f
            pulseCooldown = 0f
            screenShake = max(screenShake, 18f)
            audioHaptics.resetCombo()
            audioHaptics.playPrismExplosion()
            state = GameState.AIMING
            hasPausedGame = false
            showBanner("★ SECOND CHANCE! DANGER ZONE CLEARED ★", Color.parseColor("#00E676"))
        }
        postInvalidate()
    }

    fun setSignedInPlayerName(name: String) {
        synchronized(stateLock) {
            signedInPlayerName = name.trim().ifEmpty { "PLAYER" }
        }
        postInvalidate()
    }

    fun applyStorePrices(prices: Map<GameSkin, String>) {
        synchronized(stateLock) {
            storePriceOverrides = prices.toMap()
        }
        postInvalidate()
    }

    fun grantPurchasedSkins(skins: List<GameSkin>, equipFirst: Boolean = false) {
        var changedSelection: Pair<GameSkin, List<String>>? = null
        synchronized(stateLock) {
            var anyNew = false
            for (skin in skins) {
                if (skinUnlockManager.markPurchased(skin)) {
                    anyNew = true
                }
            }
            if (equipFirst && skins.isNotEmpty()) {
                val target = skins.first()
                focusedLockedSkin = null
                val idx = GameSkin.entries.indexOf(target)
                val rect = if (idx in vaultSkinCardRects.indices) vaultSkinCardRects[idx] else null
                val px = if (rect != null && rect.width() > 0f) rect.centerX() else viewWidth * 0.5f
                val py = if (rect != null && rect.height() > 0f) rect.centerY() else viewHeight * 0.45f
                selectSkinLocked(target, px, py)
                spawnParticles(px, py, Color.parseColor("#FFD600"), 22)
                changedSelection = activeSkin to skinUnlockManager.allOwnedStorageKeys()
            } else if (anyNew) {
                changedSelection = activeSkin to skinUnlockManager.allOwnedStorageKeys()
            }
        }
        changedSelection?.let { (skin, owned) ->
            post { onSkinSelectionChanged?.invoke(skin, owned) }
        }
        postInvalidate()
    }

    fun applyCloudProfile(
        cloudBestScore: Int,
        cloudBestWave: Int,
        cloudOwnedSkinKeys: Collection<String>,
        cloudSelectedSkinKey: String?,
        cloudDisplayName: String?,
    ) {
        synchronized(stateLock) {
            if (!cloudDisplayName.isNullOrBlank()) {
                signedInPlayerName = cloudDisplayName.trim()
            }
            val editor = prefs.edit()
            var dirty = false
            if (cloudBestScore > bestScore) {
                bestScore = cloudBestScore
                editor.putInt("best_score", bestScore)
                dirty = true
            }
            if (cloudBestWave > bestWave) {
                bestWave = cloudBestWave
                editor.putInt("best_wave", bestWave)
                dirty = true
            }
            if (dirty) editor.apply()

            skinUnlockManager.syncOwnedFromExternal(cloudOwnedSkinKeys)
            val cloudSkin = GameSkin.fromStorageKey(cloudSelectedSkinKey)
            if (skinUnlockManager.isUnlocked(cloudSkin) && activeSkin == GameSkin.DEFAULT && cloudSkin != GameSkin.DEFAULT) {
                activeSkin = cloudSkin
                audioHaptics.activeSkin = cloudSkin
                cachedBgSkin = null
                prefs.edit().putString("selected_skin", cloudSkin.storageKey).apply()
                refreshStarColorsLocked()
            }
            if (!skinUnlockManager.isUnlocked(activeSkin)) {
                activeSkin = GameSkin.DEFAULT
                audioHaptics.activeSkin = activeSkin
            }
        }
        postInvalidate()
    }

    fun getLocalBestScore(): Int = synchronized(stateLock) { bestScore }

    fun getLocalBestWave(): Int = synchronized(stateLock) { bestWave }

    fun getSelectedSkinKey(): String = synchronized(stateLock) { activeSkin.storageKey }

    fun getOwnedSkinKeys(): List<String> = synchronized(stateLock) {
        skinUnlockManager.allOwnedStorageKeys()
    }

    fun resetAccountSession() {
        synchronized(stateLock) {
            skinUnlockManager.resetPurchasedForAccountSwitch()
            bestScore = 0
            bestWave = 0
            signedInPlayerName = "PLAYER"
            activeSkin = GameSkin.DEFAULT
            audioHaptics.activeSkin = activeSkin
            cachedBgSkin = null
            focusedLockedSkin = null
            hasPausedGame = false
            state = GameState.HOME
            prefs.edit()
                .remove("best_score")
                .remove("best_wave")
                .putString("selected_skin", GameSkin.DEFAULT.storageKey)
                .apply()
            refreshStarColorsLocked()
        }
        postInvalidate()
    }

    private fun selectSkinLocked(skin: GameSkin, previewX: Float, previewY: Float) {
        activeSkin = skin
        audioHaptics.activeSkin = skin
        cachedBgSkin = null
        prefs.edit().putString("selected_skin", skin.storageKey).apply()
        refreshStarColorsLocked()
        audioHaptics.playSkinPreview(skin)
        spawnParticles(previewX, previewY, skin.accentColor, 18)
        spawnParticles(previewX, previewY, skin.secondaryColor, 10)
    }

    private fun refreshStarColorsLocked() {
        val palette = activeSkin.starPalette()
        for (i in stars.indices) {
            stars[i].color = palette[i % palette.size]
        }
    }

    private fun goHomeLocked(
        pauseActiveRun: Boolean,
        overridePausedState: GameState? = null,
    ) {
        val wasGameOver = (state == GameState.GAME_OVER)
        isDragging = false
        if (pauseActiveRun) {
            pausedFromState = overridePausedState ?: when (state) {
                GameState.PAUSED -> pausedFromState
                GameState.SHOOTING -> GameState.SHOOTING
                else -> GameState.AIMING
            }
            hasPausedGame = true
        } else {
            hasPausedGame = false
        }
        state = GameState.HOME
        if (wasGameOver) {
            post { onGameOverDismissed?.invoke() }
        }
    }

    private fun layoutUpgradeCards() {
        if (viewWidth <= 0f || viewHeight <= 0f) return
        val cardW = viewWidth * 0.84f
        val cardH = (viewHeight * 0.115f).coerceIn(160f, 225f)
        val gap = 26f
        val totalCardsH = cardH * 3f + gap * 2f
        val startX = (viewWidth - cardW) / 2f
        var startY = (viewHeight - totalCardsH) * 0.48f

        upgradeCardRects.clear()
        for (i in 0 until 3) {
            upgradeCardRects.add(RectF(startX, startY, startX + cardW, startY + cardH))
            startY += cardH + gap
        }

        // "Save for Later" pill directly below the 3 perk cards
        val dismissW = (cardW * 0.68f).coerceAtLeast(360f)
        val dismissH = 82f
        val dismissTop = startY + 14f
        perkDismissRect.set(
            (viewWidth - dismissW) * 0.5f,
            dismissTop,
            (viewWidth + dismissW) * 0.5f,
            dismissTop + dismissH,
        )

        // Top navigation bar (Pause/Play on top-left, Home on top-right, Perk pill centered between them)
        val navBtnH = if (playTop >= 240f) 54f else 44f
        val navBtnW = if (playTop >= 240f) 154f else 128f
        val navBottom = (playTop - 108f).coerceAtLeast(viewHeight * 0.045f + navBtnH)
        val navTop = (navBottom - navBtnH).coerceAtLeast(20f)
        topPauseRect.set(36f, navTop, 36f + navBtnW, navTop + navBtnH)
        topHomeRect.set(viewWidth - 36f - navBtnW, navTop, viewWidth - 36f, navTop + navBtnH)

        topPauseHitRect.set(
            0f,
            (topPauseRect.top - 24f).coerceAtLeast(0f),
            (topPauseRect.right + 28f).coerceAtMost(viewWidth * 0.35f),
            (topPauseRect.bottom + 24f).coerceAtMost(playTop - 4f),
        )
        topHomeHitRect.set(
            (topHomeRect.left - 28f).coerceAtLeast(viewWidth * 0.65f),
            (topHomeRect.top - 24f).coerceAtLeast(0f),
            viewWidth,
            (topHomeRect.bottom + 24f).coerceAtMost(playTop - 4f),
        )

        // Optional non-interrupting top-HUD perk claim pill centered between Pause and Home
        val centerAvailW = (topHomeRect.left - topPauseRect.right - 24f).coerceAtLeast(180f)
        val perkW = (viewWidth * 0.44f).coerceIn(180f, centerAvailW)
        perkButtonRect.set(
            (viewWidth - perkW) * 0.5f,
            navTop,
            (viewWidth + perkW) * 0.5f,
            navTop + navBtnH,
        )
        perkButtonHitRect.set(
            (perkButtonRect.left - 16f).coerceAtLeast(topPauseHitRect.right + 4f),
            (perkButtonRect.top - 24f).coerceAtLeast(0f),
            (perkButtonRect.right + 16f).coerceAtMost(topHomeHitRect.left - 4f),
            (perkButtonRect.bottom + 24f).coerceAtMost(playTop - 4f),
        )

        // Pause overlay card + Play, Restart, Home buttons
        val pCardW = (viewWidth * 0.84f).coerceAtMost(860f)
        val pCardH = (viewHeight * 0.36f).coerceIn(520f, 700f)
        val pLeft = (viewWidth - pCardW) * 0.5f
        val pTop = (viewHeight - pCardH) * 0.48f
        pauseCardRect.set(pLeft, pTop, pLeft + pCardW, pTop + pCardH)

        val pBtnW = pCardW - 76f
        val pBtnLeft = (viewWidth - pBtnW) * 0.5f
        val pBtnGap = 18f
        val pHomeH = (pCardH * 0.14f).coerceIn(76f, 92f)
        val pRestartH = (pCardH * 0.145f).coerceIn(80f, 96f)
        val pPlayH = (pCardH * 0.16f).coerceIn(88f, 106f)

        val pHomeBottom = pauseCardRect.bottom - 34f
        val pHomeTop = pHomeBottom - pHomeH
        val pRestartBottom = pHomeTop - pBtnGap
        val pRestartTop = pRestartBottom - pRestartH
        val pPlayBottom = pRestartTop - pBtnGap
        val pPlayTop = pPlayBottom - pPlayH

        pausePlayRect.set(pBtnLeft, pPlayTop, pBtnLeft + pBtnW, pPlayBottom)
        pauseRestartRect.set(pBtnLeft, pRestartTop, pBtnLeft + pBtnW, pRestartBottom)
        pauseHomeRect.set(pBtnLeft, pHomeTop, pBtnLeft + pBtnW, pHomeBottom)

        // Game Over summary card + Watch Ad Continue, Share Score, Play Again, and Home buttons
        val goCardW = (viewWidth * 0.86f).coerceAtMost(920f)
        val goCardH = (viewHeight * 0.60f).coerceIn(790f, 1140f)
        val goLeft = (viewWidth - goCardW) * 0.5f
        val goTop = (viewHeight - goCardH) * 0.49f
        gameOverCardRect.set(goLeft, goTop, goLeft + goCardW, goTop + goCardH)

        val goBtnW = goCardW - 72f
        val goBtnLeft = (viewWidth - goBtnW) * 0.5f
        val navRowH = (goCardH * 0.080f).coerceIn(70f, 88f)
        val restartBtnH = (goCardH * 0.085f).coerceIn(74f, 92f)
        val shareBtnH = (goCardH * 0.088f).coerceIn(78f, 96f)
        val continueAdBtnH = (goCardH * 0.100f).coerceIn(86f, 108f)
        val rowGap = 15f

        val navRowBottom = gameOverCardRect.bottom - 30f
        val navRowTop = navRowBottom - navRowH
        gameOverHomeRect.set(goBtnLeft, navRowTop, goBtnLeft + goBtnW, navRowBottom)

        val restartBottom = navRowTop - rowGap
        val restartTop = restartBottom - restartBtnH
        gameOverRestartRect.set(goBtnLeft, restartTop, goBtnLeft + goBtnW, restartBottom)

        val shareBottom = restartTop - rowGap
        val shareTop = shareBottom - shareBtnH
        gameOverShareRect.set(goBtnLeft, shareTop, goBtnLeft + goBtnW, shareBottom)

        val continueAdBottom = shareTop - rowGap
        val continueAdTop = continueAdBottom - continueAdBtnH
        gameOverContinueAdRect.set(goBtnLeft, continueAdTop, goBtnLeft + goBtnW, continueAdBottom)

        // Home screen top-right Profile / Stats pill
        val profilePillW = (viewWidth * 0.36f).coerceIn(220f, 340f)
        val profilePillH = 54f
        val profileTop = (viewHeight * 0.042f).coerceAtLeast(36f)
        homeProfileBtnRect.set(
            viewWidth - 32f - profilePillW,
            profileTop,
            viewWidth - 32f,
            profileTop + profilePillH,
        )
        homeProfileHitRect.set(
            homeProfileBtnRect.left - 24f,
            (homeProfileBtnRect.top - 24f).coerceAtLeast(0f),
            viewWidth,
            homeProfileBtnRect.bottom + 24f,
        )

        // Home screen 3-card Free Skin row (Neon, Wood, Air Balloon) + Premium Skins Store + Play / New Game / Exit
        val skinGridW = (viewWidth * 0.90f).coerceAtMost(880f)
        val skinGridLeft = (viewWidth - skinGridW) * 0.5f
        val skinColGap = 16f
        val skinCardW = (skinGridW - skinColGap * 2f) / 3f
        val skinCardH = (viewHeight * 0.145f).coerceIn(172f, 240f)
        val skinGridTop = viewHeight * 0.378f
        for (idx in homeSkinCardRects.indices) {
            val left = skinGridLeft + idx * (skinCardW + skinColGap)
            homeSkinCardRects[idx].set(left, skinGridTop, left + skinCardW, skinGridTop + skinCardH)
        }
        val skinGridBottom = skinGridTop + skinCardH

        val homeBtnW = (viewWidth * 0.86f).coerceAtMost(840f)
        val homeBtnLeft = (viewWidth - homeBtnW) * 0.5f
        val moreSkinsH = (viewHeight * 0.052f).coerceIn(82f, 104f)
        val homePrimaryH = (viewHeight * 0.056f).coerceIn(88f, 112f)
        val homeSecondaryH = (viewHeight * 0.044f).coerceIn(74f, 92f)
        val maxMoreTop = viewHeight - moreSkinsH - homePrimaryH - homeSecondaryH - 110f
        val moreSkinsTop = (skinGridBottom + 28f).coerceAtMost(maxMoreTop)
        homeMoreSkinsBtnRect.set(homeBtnLeft, moreSkinsTop, homeBtnLeft + homeBtnW, moreSkinsTop + moreSkinsH)

        val homePrimaryTop = homeMoreSkinsBtnRect.bottom + 24f
        homePrimaryBtnRect.set(homeBtnLeft, homePrimaryTop, homeBtnLeft + homeBtnW, homePrimaryTop + homePrimaryH)

        val homeSubTop = homePrimaryBtnRect.bottom + 18f
        val splitGap = 18f
        val splitW = (homeBtnW - splitGap) * 0.5f
        homeSecondaryBtnRect.set(homeBtnLeft, homeSubTop, homeBtnLeft + splitW, homeSubTop + homeSecondaryH)
        homeExitBtnRect.set(homeBtnLeft + splitW + splitGap, homeSubTop, homeBtnLeft + homeBtnW, homeSubTop + homeSecondaryH)
        homeExitFullBtnRect.set(homeBtnLeft, homeSubTop, homeBtnLeft + homeBtnW, homeSubTop + homeSecondaryH)

        // Skin Vault full-screen layout (11 skins in 3x4 grid + bottom Purchase / Equipped Action Panel)
        vaultCloseRect.set(topHomeRect)
        vaultCloseHitRect.set(topHomeHitRect)

        val vPanelW = (viewWidth * 0.90f).coerceAtMost(880f)
        val vPanelLeft = (viewWidth - vPanelW) * 0.5f
        val vPanelH = (viewHeight * 0.175f).coerceIn(220f, 330f)
        val vPanelBottom = viewHeight - (viewHeight * 0.030f).coerceAtLeast(34f)
        val vPanelTop = vPanelBottom - vPanelH
        vaultUnlockPanelRect.set(vPanelLeft, vPanelTop, vPanelLeft + vPanelW, vPanelBottom)

        val vBtnH = (vPanelH * 0.30f).coerceIn(66f, 84f)
        val vBtnBottom = vaultUnlockPanelRect.bottom - 20f
        val vBtnTop = vBtnBottom - vBtnH
        val vInnerPad = 24f
        val vBtnGap = 14f
        val vInnerW = vPanelW - vInnerPad * 2f
        val vBuyBtnW = vInnerW * 0.67f
        vaultBuyBtnRect.set(
            vPanelLeft + vInnerPad,
            vBtnTop,
            vPanelLeft + vInnerPad + vBuyBtnW,
            vBtnBottom,
        )
        vaultPreviewSoundBtnRect.set(
            vaultBuyBtnRect.right + vBtnGap,
            vBtnTop,
            vPanelLeft + vPanelW - vInnerPad,
            vBtnBottom,
        )
        vaultRestoreBtnRect.set(
            vPanelLeft + vInnerPad,
            vBtnTop,
            vPanelLeft + vPanelW - vInnerPad,
            vBtnBottom,
        )

        val vGridTop = (vaultCloseRect.bottom + 54f).coerceAtLeast(viewHeight * 0.145f)
        val vGridAvailH = (vPanelTop - 20f - vGridTop).coerceAtLeast(360f)
        val vColGap = 14f
        val vRowGap = 13f
        val vCardW = (vPanelW - vColGap * 2f) / 3f
        val vCardH = ((vGridAvailH - vRowGap * 3f) / 4f).coerceIn(96f, 198f)
        val row3StartX = (viewWidth - (vCardW * 2f + vColGap)) * 0.5f
        for (idx in vaultSkinCardRects.indices) {
            val row = idx / 3
            val col = idx % 3
            val top = vGridTop + row * (vCardH + vRowGap)
            val left = if (row == 3) {
                row3StartX + col * (vCardW + vColGap)
            } else {
                vPanelLeft + col * (vCardW + vColGap)
            }
            vaultSkinCardRects[idx].set(left, top, left + vCardW, top + vCardH)
        }
    }

    private fun initStarsLocked() {
        if (viewWidth <= 0f || viewHeight <= 0f) return
        val palette = activeSkin.starPalette()
        for (i in stars.indices) {
            val s = stars[i]
            val depth = 0.22f + Random.nextFloat() * 0.78f
            s.x = Random.nextFloat() * viewWidth
            s.y = Random.nextFloat() * viewHeight
            s.depth = depth
            s.size = 1.6f + depth * 4.2f
            s.phase = Random.nextFloat() * (2f * PI.toFloat())
            s.twinkleSpeed = 2.0f + Random.nextFloat() * 4.5f
            s.color = palette[i % palette.size]
            s.isDiamond = depth > 0.62f && (i % 3 == 0)
        }
        starsInitialized = true
    }

    private fun resetGameLocked() {
        bricks.clear()
        balls.clear()
        pendingMiniBalls.clear()
        for (blast in prismBlasts) blast.active = false
        upgradeManager.reset()
        voidDrainEvent.reset()
        pulseChargeManager.reset()
        displayedPulseCharge = 1f
        pulseFullFlash = 0f
        pulseGainFlash = 0f
        pulseCooldown = 0f
        volleyElapsed = 0f
        isRushingToBottom = false
        lastShootTapTimeMs = 0L
        audioHaptics.resetCombo()
        currentUpgradeChoices = emptyList()
        perkReadyFlash = 0f
        wave = 1
        score = 0
        displayedScore = 0f
        scoreZoom = 1f
        scoreZoomGlow = 0f
        ballCount = 8
        launchX = viewWidth / 2f
        nextLaunchX = null
        aimAngle = -PI.toFloat() / 2f
        shotAttempts = 0
        nextFireballAttempt = Random.nextInt(15, 21)
        fireballBallIndex = -1
        volleyLaunchedCount = 0
        fireballEmberTimer = 0f
        bannerTimer = 0f
        cryoTintAlpha = 0
        voidDrainFlashAlpha = 0
        isNewBestScore = false
        hasUsedContinueThisRun = false
        gameOverElapsed = 0f
        val wasGameOver = (state == GameState.GAME_OVER)
        hasPausedGame = false
        state = GameState.AIMING
        spawnWaveRow()
        if (wasGameOver) {
            post { onGameOverDismissed?.invoke() }
        }
    }

    private fun onGameOverTriggeredLocked() {
        if (state == GameState.GAME_OVER) return
        state = GameState.GAME_OVER
        hasPausedGame = false
        gameOverElapsed = 0f
        displayedScore = score.toFloat()
        val editor = prefs.edit()
        var prefsDirty = false
        if (score > bestScore) {
            bestScore = score
            isNewBestScore = true
            editor.putInt("best_score", bestScore)
            prefsDirty = true
        } else {
            isNewBestScore = false
        }
        if (wave > bestWave) {
            bestWave = wave
            editor.putInt("best_wave", bestWave)
            prefsDirty = true
        }
        if (prefsDirty) editor.apply()
        audioHaptics.playVoidDrainAlert()

        val completedScore = score
        val completedWave = wave
        val completedBalls = ballCount
        val completedSkin = activeSkin
        val completedContinue = hasUsedContinueThisRun
        val ownedKeysSnapshot = skinUnlockManager.allOwnedStorageKeys()
        post {
            onRunCompleted?.invoke(
                completedScore,
                completedWave,
                completedBalls,
                completedSkin,
                completedContinue,
                ownedKeysSnapshot,
            )
        }
    }

    private fun spawnWaveRow() {
        // Shift existing bricks down one row
        val stepDown = cellSize + brickGap
        var reachedFloor = false
        for (brick in bricks) {
            brick.rect.offset(0f, stepDown)
            if (brick.rect.bottom >= playBottom - cellSize * 0.5f) {
                reachedFloor = true
            }
        }
        if (reachedFloor) {
            onGameOverTriggeredLocked()
            return
        }

        // Spawn new neon bricks at top row
        val topY = playTop + brickGap
        val rowBricks = mutableListOf<Brick>()
        for (col in 0 until columns) {
            if (Random.nextFloat() < 0.58f) {
                val left = brickGap + col * (cellSize + brickGap)
                val rect = RectF(left, topY, left + cellSize, topY + cellSize)
                val hp = (wave * 2) + Random.nextInt(1, wave + 3)
                rowBricks.add(Brick(rect, hp, hp))
            }
        }
        if (rowBricks.isEmpty()) {
            val col = Random.nextInt(columns)
            val left = brickGap + col * (cellSize + brickGap)
            val rect = RectF(left, topY, left + cellSize, topY + cellSize)
            rowBricks.add(Brick(rect, wave * 2, wave * 2))
        }

        // Randomly spawn a color-changing prismatic block in the new wave row
        val alivePrismaticCount = bricks.count { it.isAlive && it.isPrismatic }
        if (alivePrismaticCount < 2 && Random.nextFloat() < 0.35f) {
            val idx = Random.nextInt(rowBricks.size)
            val targetRect = rowBricks[idx].rect
            rowBricks[idx] = Brick(
                rect = targetRect,
                hp = 1,
                maxHp = 1,
                isPrismatic = true,
                colorPhase = Random.nextFloat() * 2f,
            )
        }

        bricks.addAll(rowBricks)
    }

    private fun spawnPrismBlastWave(
        originX: Float,
        originY: Float,
        topY: Float,
        bottomY: Float,
        startHue: Float,
    ) {
        val blast = prismBlasts[prismBlastCursor]
        prismBlastCursor = (prismBlastCursor + 1) % prismBlasts.size
        blast.active = true
        blast.originX = originX
        blast.originY = originY
        blast.topY = topY
        blast.bottomY = bottomY
        blast.progress = 0f
        blast.startHue = startHue
    }

    private fun spawnMiniSplitBalls(parent: Ball) {
        val speed = hypot(parent.vx, parent.vy).coerceAtLeast(effectiveBallSpeed())
        val baseAngle = atan2(parent.vy, parent.vx)
        val spread = 0.45f
        val minVy = speed * 0.18f
        for (delta in floatArrayOf(-spread, spread)) {
            val a = baseAngle + delta
            var vx = cos(a) * speed
            var vy = sin(a) * speed
            if (abs(vy) < minVy) {
                vy = if (vy < 0f) -minVy else minVy
                val norm = hypot(vx, vy).coerceAtLeast(0.001f)
                vx = (vx / norm) * speed
                vy = (vy / norm) * speed
            }
            pendingMiniBalls.add(
                Ball(
                    x = parent.x,
                    y = parent.y,
                    vx = vx,
                    vy = vy,
                    radius = 10f,
                    active = true,
                    returned = false,
                    isMini = true,
                )
            )
        }
        spawnParticles(parent.x, parent.y, UpgradeType.SPLITTER.accentColor, 10)
    }

    private fun triggerRushToBottomLocked() {
        if (isRushingToBottom) return
        isRushingToBottom = true
        ballsToLaunch = 0
        pendingMiniBalls.clear()
        val targetX = nextLaunchX ?: launchX
        physics.rushBallsToBottom(balls, targetX, playBottom, rushSpeed = 3900f)
        audioHaptics.playWindchime(volume = 0.8f, rate = 1.68f)
        showBanner("⏬ RUSHING BALLS TO BOTTOM ⏬", Color.parseColor("#00F5FF"))
    }

    private fun effectiveBallSpeed(): Float {
        val overchargeLvl = upgradeManager.getLevel(UpgradeType.OVERCHARGE)
        return baseBallSpeed * (1f + 0.15f * overchargeLvl)
    }

    private fun effectiveMaxBallSpeed(): Float {
        val overchargeLvl = upgradeManager.getLevel(UpgradeType.OVERCHARGE)
        return maxBallSpeed * (1f + 0.15f * overchargeLvl)
    }

    private fun showBanner(text: String, color: Int) {
        bannerText = text
        bannerColor = color
        bannerTimer = 1.6f
    }

    private fun updateLocked(dt: Float) {
        if (state == GameState.PAUSED) {
            elapsedTime += dt * 0.35f
            return
        }
        elapsedTime += dt
        if (state == GameState.GAME_OVER) {
            gameOverElapsed += dt
        }
        screenShake = (screenShake - dt * 42f).coerceAtLeast(0f)
        if (pulseCooldown > 0f) pulseCooldown = (pulseCooldown - dt).coerceAtLeast(0f)
        if (bannerTimer > 0f) bannerTimer = (bannerTimer - dt).coerceAtLeast(0f)
        if (perkReadyFlash > 0f) perkReadyFlash = (perkReadyFlash - dt * 1.35f).coerceAtLeast(0f)
        if (cryoTintAlpha > 0) cryoTintAlpha = (cryoTintAlpha - (220f * dt).toInt()).coerceAtLeast(0)
        if (voidDrainFlashAlpha > 0) voidDrainFlashAlpha = (voidDrainFlashAlpha - (240f * dt).toInt()).coerceAtLeast(0)

        // Score rolling increment & springy zoom settle
        if (displayedScore < score.toFloat()) {
            val diff = score.toFloat() - displayedScore
            displayedScore = (displayedScore + max(diff * 16f, 65f) * dt).coerceAtMost(score.toFloat())
        } else {
            displayedScore = score.toFloat()
        }
        if (scoreZoom > 1f) {
            scoreZoom = 1f + (scoreZoom - 1f) * (1f - (dt * 11f).coerceAtMost(1f))
            if (scoreZoom < 1.003f) scoreZoom = 1f
        }
        if (scoreZoomGlow > 0f) {
            scoreZoomGlow = (scoreZoomGlow - dt * 3.8f).coerceAtLeast(0f)
        }

        // Smooth Magnetic Pulse recharge bar fill & flash animations
        val targetPulseCharge = pulseChargeManager.chargeRatio
        if (abs(displayedPulseCharge - targetPulseCharge) > 0.001f) {
            val speed = if (targetPulseCharge > displayedPulseCharge) 7.5f else 14f
            displayedPulseCharge += (targetPulseCharge - displayedPulseCharge) * (dt * speed).coerceAtMost(1f)
            if (abs(displayedPulseCharge - targetPulseCharge) < 0.002f) {
                displayedPulseCharge = targetPulseCharge
            }
        }
        if (pulseFullFlash > 0f) {
            pulseFullFlash = (pulseFullFlash - dt * 1.45f).coerceAtLeast(0f)
        }
        if (pulseGainFlash > 0f) {
            pulseGainFlash = (pulseGainFlash - dt * 3.2f).coerceAtLeast(0f)
        }

        if (pulseRingAlpha > 0) {
            pulseRingRadius += 1400f * dt
            pulseRingAlpha = (pulseRingAlpha - (500f * dt).toInt()).coerceAtLeast(0)
        }

        // Parallax drift for sparkling 3D starfield
        if (starsInitialized && viewHeight > 0f) {
            val driftScale = if (state == GameState.SHOOTING) 1.55f else 1.0f
            for (s in stars) {
                s.y += (18f + s.depth * 62f) * driftScale * dt
                if (s.y > viewHeight + 16f) {
                    s.y = -12f
                    s.x = Random.nextFloat() * viewWidth
                }
            }
        }

        for (brick in bricks) {
            if (brick.hitFlash > 0f) {
                brick.hitFlash = (brick.hitFlash - dt * 6f).coerceAtLeast(0f)
            }
            if (brick.isPrismatic) {
                brick.colorPhase += dt
            }
        }

        for (blast in prismBlasts) {
            if (blast.active) {
                blast.progress += dt / 0.58f
                if (blast.progress >= 1f) {
                    blast.active = false
                }
            }
        }

        for (p in particles) {
            if (p.isAlive) {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.life -= dt
            }
        }

        if (state == GameState.SHOOTING) {
            volleyElapsed += dt
            if (!isRushingToBottom && volleyElapsed >= autoRushTimeSec) {
                triggerRushToBottomLocked()
            }

            if (ballsToLaunch > 0 && !isRushingToBottom) {
                launchCooldown -= dt
                if (launchCooldown <= 0f) {
                    val spd = effectiveBallSpeed()
                    val isFireball = (volleyLaunchedCount == fireballBallIndex)
                    val ball = Ball(
                        x = launchX,
                        y = playBottom - 18f,
                        vx = fireDirX * spd,
                        vy = fireDirY * spd,
                        radius = if (isFireball) 20f else 16f,
                        active = true,
                        isFireball = isFireball
                    )
                    balls.add(ball)
                    volleyLaunchedCount++
                    ballsToLaunch--
                    launchCooldown = 0.055f

                    if (isFireball) {
                        screenShake = max(screenShake, 12f)
                        audioHaptics.playFireballIgnite()
                        spawnParticles(launchX, playBottom - 18f, Color.parseColor("#FF6D00"), 18)
                        spawnParticles(launchX, playBottom - 18f, Color.parseColor("#FFD600"), 12)
                        showBanner("🔥 FIREBALL UNLEASHED! 🔥", Color.parseColor("#FF6D00"))
                    }
                }
            }

            fireballEmberTimer -= dt
            val emitEmbers = fireballEmberTimer <= 0f
            if (emitEmbers) fireballEmberTimer = 0.018f

            var anyActive = ballsToLaunch > 0
            for (ball in balls) {
                if (ball.active) {
                    steppingFireball = ball.isFireball
                    physics.stepBall(ball, bricks, dt, 0f, viewWidth, playTop, playBottom)
                    steppingFireball = false
                    if (ball.active) {
                        anyActive = true
                        if (ball.isFireball && emitEmbers) {
                            val emberColor = if (Random.nextBoolean()) {
                                Color.parseColor("#FF6D00")
                            } else {
                                Color.parseColor("#FFD600")
                            }
                            spawnParticles(ball.x, ball.y, emberColor, 2)
                        }
                    }
                }
            }

            if (pendingMiniBalls.isNotEmpty()) {
                balls.addAll(pendingMiniBalls)
                pendingMiniBalls.clear()
                anyActive = true
            }

            bricks.removeAll { !it.isAlive }

            if (!anyActive) {
                balls.clear()
                pendingMiniBalls.clear()
                volleyElapsed = 0f
                isRushingToBottom = false
                lastShootTapTimeMs = 0L
                audioHaptics.resetCombo()
                launchX = nextLaunchX ?: launchX
                nextLaunchX = null
                wave++
                val drainTransition = voidDrainEvent.onWaveCompleted(wave, ballCount)
                ballCount = drainTransition.newBallCount

                // FROST PERK: chance to skip dropping bricks this wave
                val frostChance = (upgradeManager.getLevel(UpgradeType.FROST) * 0.25f).coerceAtMost(0.75f)
                val frozen = Random.nextFloat() < frostChance

                // Bank an Overdrive Perk every 10 waves without ever interrupting gameplay
                val earnedPerk = upgradeManager.onWaveReached(wave)
                if (earnedPerk) {
                    if (currentUpgradeChoices.isEmpty()) {
                        currentUpgradeChoices = upgradeManager.rollThreeChoices()
                    }
                    perkReadyFlash = 1f
                    audioHaptics.playWindchime(volume = 0.78f, rate = 1.18f)
                    if (perkButtonRect.width() > 0f) {
                        spawnParticles(perkButtonRect.centerX(), perkButtonRect.centerY(), Color.parseColor("#FFD600"), 14)
                        spawnParticles(perkButtonRect.centerX(), perkButtonRect.centerY(), Color.parseColor("#00F5FF"), 10)
                    }
                }

                state = GameState.AIMING
                if (!earnedPerk &&
                    (drainTransition.eventUpdate == VoidDrainUpdate.NONE ||
                        drainTransition.eventUpdate == VoidDrainUpdate.ENDED)
                ) {
                    audioHaptics.playWindchime(volume = 0.65f, rate = 1.0f)
                }

                when (drainTransition.eventUpdate) {
                    VoidDrainUpdate.STARTED -> {
                        voidDrainFlashAlpha = 185
                        screenShake = max(screenShake, 14f)
                        audioHaptics.playVoidDrainAlert()
                        spawnParticles(launchX, playBottom - 18f, Color.parseColor("#FF1744"), 20)
                        spawnParticles(launchX, playBottom - 18f, Color.parseColor("#D500F9"), 12)
                        showBanner("⚠ VOID DRAIN! BALLS DECREASING (-1) ⚠", Color.parseColor("#FF1744"))
                    }
                    VoidDrainUpdate.DRAINING -> {
                        voidDrainFlashAlpha = 115
                        audioHaptics.playVoidDrainAlert()
                        spawnParticles(launchX, playBottom - 18f, Color.parseColor("#FF1744"), 14)
                        showBanner(
                            "⚠ VOID DRAIN: -1 BALL (${drainTransition.wavesRemaining}W LEFT) ⚠",
                            Color.parseColor("#FF1744"),
                        )
                    }
                    VoidDrainUpdate.ENDED -> {
                        showBanner("✦ VOID DRAIN ENDED! BALLS RESTORED ✦", Color.parseColor("#00E5FF"))
                    }
                    VoidDrainUpdate.NONE -> Unit
                }

                if (frozen) {
                    if (drainTransition.eventUpdate == VoidDrainUpdate.NONE) {
                        showBanner("❄ CRYO FREEZE! BRICKS LOCKED ❄", UpgradeType.FROST.accentColor)
                    }
                    audioHaptics.playWindchime(volume = 0.85f, rate = 1.26f)
                    cryoTintAlpha = 140
                    for (brick in bricks) {
                        brick.hitFlash = 0.7f
                    }
                } else {
                    if (earnedPerk && drainTransition.eventUpdate == VoidDrainUpdate.NONE) {
                        showBanner("⚡ OVERDRIVE PERK READY! TAP TOP BUTTON ⚡", Color.parseColor("#FFD600"))
                    }
                    spawnWaveRow()
                }
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (viewWidth <= 0f || viewHeight <= 0f) return
        synchronized(stateLock) {
            drawSceneLocked(canvas)
        }
    }

    private fun drawSceneLocked(canvas: Canvas) {
        // 1. Sparkling 3D cosmic background + perspective neon depth grid
        drawSparklingBackground(canvas)

        if (state == GameState.HOME) {
            drawHomeScreen(canvas)
            return
        }
        if (state == GameState.SKIN_VAULT) {
            drawSkinVaultScreen(canvas)
            return
        }

        canvas.save()
        if (screenShake > 0.25f) {
            val sx = (Random.nextFloat() * 2f - 1f) * screenShake
            val sy = (Random.nextFloat() * 2f - 1f) * screenShake
            canvas.translate(sx, sy)
        }

        // Luminous 3D arena top/bottom rails (shift crimson during Void Drain anomaly, otherwise match active skin)
        val railAccent = activeSkin.railColor
        val railGlow = if (voidDrainEvent.isActive) {
            Color.argb(95, 255, 23, 68)
        } else {
            Color.argb(65, Color.red(railAccent), Color.green(railAccent), Color.blue(railAccent))
        }
        val railCore = if (voidDrainEvent.isActive) {
            Color.argb(235, 255, 23, 68)
        } else {
            Color.argb(220, Color.red(railAccent), Color.green(railAccent), Color.blue(railAccent))
        }
        linePaint.color = railGlow
        linePaint.strokeWidth = 10f
        canvas.drawLine(0f, playTop, viewWidth, playTop, linePaint)
        canvas.drawLine(0f, playBottom, viewWidth, playBottom, linePaint)
        linePaint.color = railCore
        linePaint.strokeWidth = 3f
        canvas.drawLine(0f, playTop, viewWidth, playTop, linePaint)
        canvas.drawLine(0f, playBottom, viewWidth, playBottom, linePaint)

        // 2. Top Navigation Bar (Pause/Play & Home), HUD (wave + zooming score), upgrade pills, & Void Drain badge
        if (state != GameState.GAME_OVER && state != GameState.CHOOSING_UPGRADE && state != GameState.PAUSED) {
            drawTopNavButtons(canvas, isPaused = false, showPause = true, showHome = true)
        }
        canvas.drawText("WAVE $wave", 36f, playTop - 52f, hudPaint)
        drawAnimatedScoreHud(canvas)
        drawActiveUpgradeBadges(canvas)
        if (voidDrainEvent.isActive) {
            drawVoidDrainBadge(canvas)
        }
        if (upgradeManager.hasPendingPerk &&
            state != GameState.GAME_OVER &&
            state != GameState.CHOOSING_UPGRADE &&
            state != GameState.PAUSED
        ) {
            drawPerkReadyButton(canvas)
        }

        // 3. 3D foreshortened Magnetic Pulse shockwave ellipses
        if (pulseRingAlpha > 0) {
            val cx = viewWidth / 2f
            val cy = viewHeight / 2f
            pulseRingPaint.color = Color.argb(
                pulseRingAlpha,
                Color.red(activeSkin.secondaryColor),
                Color.green(activeSkin.secondaryColor),
                Color.blue(activeSkin.secondaryColor),
            )
            pulseRingPaint.strokeWidth = 9f
            tempRect.set(cx - pulseRingRadius, cy - pulseRingRadius * 0.62f, cx + pulseRingRadius, cy + pulseRingRadius * 0.62f)
            canvas.drawOval(tempRect, pulseRingPaint)

            val innerR = pulseRingRadius * 0.78f
            pulseRingPaint.color = Color.argb(
                (pulseRingAlpha * 0.78f).toInt(),
                Color.red(activeSkin.accentColor),
                Color.green(activeSkin.accentColor),
                Color.blue(activeSkin.accentColor),
            )
            pulseRingPaint.strokeWidth = 4f
            tempRect.set(cx - innerR, cy - innerR * 0.62f, cx + innerR, cy + innerR * 0.62f)
            canvas.drawOval(tempRect, pulseRingPaint)
        }

        // 4. Themed 3D Bricks (Wood, Glass, Water Balloon, Air Balloon, Hot Lava, or Classic Neon)
        for (brick in bricks) {
            skinRenderer.drawThemedBrick(canvas, brick, activeSkin, viewWidth, elapsedTime, brickTextPaint)
        }

        // 4b. 3D Downward Chromatic 3-Wave Prism Blast Shockwaves
        drawPrismBlastWaves(canvas)

        // 5. Themed 3D Particles (wood splinters, glass shards, water droplets, confetti, magma embers, or neon sparks)
        for (p in particles) {
            if (p.isAlive) {
                skinRenderer.drawThemedParticle(canvas, p, activeSkin)
            }
        }

        // 6. Initial & active launching trajectory path + themed 3D launcher sphere
        val cycledBallCore = BallColorCycle.coreColorAt(elapsedTime)
        val cycledBallEdge = BallColorCycle.edgeColorAt(elapsedTime)

        if (state == GameState.AIMING) {
            drawAimPreview(canvas)
            skinRenderer.drawThemedBall(
                canvas = canvas,
                x = launchX,
                y = playBottom - 18f,
                radius = 15f,
                vx = cos(aimAngle) * 100f,
                vy = sin(aimAngle) * 100f,
                isMini = false,
                skin = activeSkin,
                elapsedTime = elapsedTime,
                cycledCore = cycledBallCore,
                cycledEdge = cycledBallEdge,
            )
        }

        // 7. Active Themed 3D Balls & Blazing Fireballs with ribbon trails
        for (ball in balls) {
            if (ball.active) {
                if (ball.isFireball) {
                    draw3DFireball(canvas, ball)
                } else {
                    val speed = hypot(ball.vx, ball.vy).coerceAtLeast(1f)
                    val tailLen = if (ball.isRushing) 95f else (ball.radius * 2.8f).coerceAtMost(48f)
                    trailPaint.color = skinRenderer.trailColor(activeSkin, cycledBallCore, ball.isRushing, ball.isMini)
                    trailPaint.strokeWidth = if (ball.isRushing) ball.radius * 1.35f else ball.radius * 1.15f
                    canvas.drawLine(
                        ball.x,
                        ball.y,
                        ball.x - (ball.vx / speed) * tailLen,
                        ball.y - (ball.vy / speed) * tailLen,
                        trailPaint,
                    )
                    skinRenderer.drawThemedBall(
                        canvas = canvas,
                        x = ball.x,
                        y = ball.y,
                        radius = ball.radius,
                        vx = ball.vx,
                        vy = ball.vy,
                        isMini = ball.isMini,
                        skin = activeSkin,
                        elapsedTime = elapsedTime,
                        cycledCore = cycledBallCore,
                        cycledEdge = cycledBallEdge,
                    )
                }
            }
        }

        canvas.restore()

        // 8. Cryo freeze frost overlay, Void Drain crimson haze, & transient event banner
        if (cryoTintAlpha > 0) {
            cardFillPaint.color = Color.argb(cryoTintAlpha / 3, 0, 229, 255)
            canvas.drawRect(0f, playTop, viewWidth, playBottom, cardFillPaint)
        }
        if (voidDrainEvent.isActive || voidDrainFlashAlpha > 0) {
            val ambientPulse = if (voidDrainEvent.isActive) {
                (18 + (16 * (0.5f + 0.5f * sin(elapsedTime * 5.2f)))).toInt()
            } else {
                0
            }
            val hazeAlpha = (ambientPulse + voidDrainFlashAlpha / 3).coerceIn(0, 110)
            cardFillPaint.color = Color.argb(hazeAlpha, 255, 23, 68)
            canvas.drawRect(0f, playTop, viewWidth, playBottom, cardFillPaint)
        }
        if (bannerTimer > 0f) {
            val alpha = ((bannerTimer / 1.6f).coerceIn(0f, 1f) * 255).toInt()
            bannerPaint.color = Color.argb(alpha, Color.red(bannerColor), Color.green(bannerColor), Color.blue(bannerColor))
            canvas.drawText(bannerText, viewWidth / 2f, playTop + 68f, bannerPaint)
        }

        // 8b. Double-tap rush-to-bottom instruction pill when a volley takes long
        if (state == GameState.SHOOTING && !isRushingToBottom && volleyElapsed >= rushUnlockTimeSec) {
            drawRushToBottomHint(canvas)
        }

        // 9. Animated Magnetic Pulse Recharge Bar & Bottom status prompt
        val bottomSpace = (viewHeight - playBottom).coerceAtLeast(120f)
        drawPulseRechargeBar(canvas, bottomSpace)

        val footerText = when (state) {
            GameState.HOME, GameState.SKIN_VAULT -> ""
            GameState.AIMING -> if (voidDrainEvent.isActive) {
                "⚠ VOID DRAIN • x$ballCount BALLS (-1/W)"
            } else {
                "DRAG TO AIM • x$ballCount BALLS"
            }
            GameState.SHOOTING -> when {
                isRushingToBottom -> "⏬ RUSHING BALLS TO BOTTOM..."
                volleyElapsed >= rushUnlockTimeSec -> "⏬ DOUBLE TAP TO RUSH BALLS TO BOTTOM ⏬"
                pulseChargeManager.isReady -> "⚡ TAP ANYWHERE FOR MAGNETIC PULSE ⚡"
                else -> "EARN +${pulseChargeManager.remainingScore} PTS TO RECHARGE PULSE"
            }
            GameState.PAUSED -> "GAME PAUSED • TAP PLAY TO RESUME"
            GameState.CHOOSING_UPGRADE -> "TAP A PERK OR SAVE FOR LATER"
            GameState.GAME_OVER -> "SHARE YOUR SCORE OR PLAY AGAIN"
        }
        hudPaint.color = when {
            state == GameState.AIMING && voidDrainEvent.isActive -> Color.parseColor("#FF5252")
            state == GameState.SHOOTING && volleyElapsed >= rushUnlockTimeSec && !isRushingToBottom ->
                Color.parseColor("#FFD600")
            state == GameState.SHOOTING && pulseChargeManager.isReady -> Color.parseColor("#00F5FF")
            state == GameState.PAUSED -> Color.parseColor("#00E676")
            else -> Color.WHITE
        }
        val prevTextSize = hudPaint.textSize
        hudPaint.textSize = 36f
        val fw = hudPaint.measureText(footerText)
        canvas.drawText(footerText, (viewWidth - fw) / 2f, playBottom + bottomSpace * 0.78f, hudPaint)
        hudPaint.textSize = prevTextSize
        hudPaint.color = Color.WHITE

        // 10. Roguelike Upgrade Draft Overlay
        if (state == GameState.CHOOSING_UPGRADE) {
            drawUpgradeOverlay(canvas)
        }

        // 10b. Pause Overlay with Play / Restart / Home controls
        if (state == GameState.PAUSED) {
            drawPauseOverlay(canvas)
        }

        // 11. Game Over Score Summary & Social Share Overlay
        if (state == GameState.GAME_OVER) {
            drawGameOverOverlay(canvas)
        }
    }

    private fun drawSparklingBackground(canvas: Canvas) {
        if (cachedBgHeight != viewHeight || cachedBgSkin != activeSkin || cachedBgShader == null) {
            cachedBgHeight = viewHeight
            cachedBgSkin = activeSkin
            cachedBgShader = LinearGradient(
                0f, 0f, 0f, viewHeight,
                intArrayOf(
                    activeSkin.bgTop,
                    activeSkin.bgMid1,
                    activeSkin.bgMid2,
                    activeSkin.bgBottom,
                ),
                floatArrayOf(0f, 0.38f, 0.72f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        bgPaint.shader = cachedBgShader
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, bgPaint)
        bgPaint.shader = null

        // Subtle drifting themed ambient glows
        val nebX1 = viewWidth * (0.28f + 0.08f * sin(elapsedTime * 0.35f))
        val nebY1 = viewHeight * 0.32f
        val nebR = viewWidth * 0.55f
        sheenPaint.shader = RadialGradient(
            nebX1, nebY1, nebR,
            intArrayOf(activeSkin.nebulaPrimary, Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(nebX1, nebY1, nebR, sheenPaint)

        val nebX2 = viewWidth * (0.74f + 0.08f * cos(elapsedTime * 0.28f))
        val nebY2 = viewHeight * 0.70f
        sheenPaint.shader = RadialGradient(
            nebX2, nebY2, nebR * 0.85f,
            intArrayOf(activeSkin.nebulaSecondary, Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(nebX2, nebY2, nebR * 0.85f, sheenPaint)
        sheenPaint.shader = null

        // 3D Perspective Depth Grid inside play area
        val vpX = viewWidth * 0.5f
        val vpY = playTop - viewHeight * 0.14f
        val gridHeight = (playBottom - playTop).coerceAtLeast(1f)
        depthGridPaint.color = activeSkin.gridRayColor
        depthGridPaint.strokeWidth = 1.5f

        val rayCount = 8
        for (i in 0..rayCount) {
            val t = i.toFloat() / rayCount
            val bottomX = (t - 0.5f) * viewWidth * 1.55f + vpX
            val topX = vpX + (bottomX - vpX) * 0.36f
            canvas.drawLine(topX, playTop, bottomX, playBottom, depthGridPaint)
        }

        val depthRows = 9
        val scroll = (elapsedTime * 0.42f) % 1f
        val gR = Color.red(activeSkin.gridRowColor)
        val gG = Color.green(activeSkin.gridRowColor)
        val gB = Color.blue(activeSkin.gridRowColor)
        for (i in 0 until depthRows) {
            val u = (i + scroll) / depthRows
            val persp = u * u // Perspective foreshortening
            val y = playTop + persp * gridHeight
            depthGridPaint.color = Color.argb((14 + persp * 42).toInt(), gR, gG, gB)
            canvas.drawLine(0f, y, viewWidth, y, depthGridPaint)
        }

        // Sparkling multi-layer parallax starfield
        for (s in stars) {
            val twinkle = 0.30f + 0.70f * (0.5f + 0.5f * sin(elapsedTime * s.twinkleSpeed + s.phase))
            val alpha = (twinkle * (95f + s.depth * 160f)).toInt().coerceIn(25, 255)
            val r = s.size * (0.75f + 0.35f * twinkle)

            // Outer soft star halo
            particlePaint.color = Color.argb((alpha * 0.35f).toInt(), Color.red(s.color), Color.green(s.color), Color.blue(s.color))
            canvas.drawCircle(s.x, s.y, r * 2.2f, particlePaint)

            // Crisp bright core
            particlePaint.color = Color.argb(alpha, 255, 255, 255)
            canvas.drawCircle(s.x, s.y, r * 0.65f, particlePaint)

            // 4-point diamond sparkle flare for foreground stars
            if (s.isDiamond && twinkle > 0.52f) {
                val flareLen = r * (2.6f + twinkle * 2.4f)
                sparklePaint.color = Color.argb(alpha, Color.red(s.color), Color.green(s.color), Color.blue(s.color))
                sparklePaint.strokeWidth = 2.0f
                canvas.drawLine(s.x - flareLen, s.y, s.x + flareLen, s.y, sparklePaint)
                canvas.drawLine(s.x, s.y - flareLen, s.x, s.y + flareLen, sparklePaint)

                val diag = flareLen * 0.45f
                sparklePaint.color = Color.argb((alpha * 0.75f).toInt(), 255, 255, 255)
                sparklePaint.strokeWidth = 1.2f
                canvas.drawLine(s.x - diag, s.y - diag, s.x + diag, s.y + diag, sparklePaint)
                canvas.drawLine(s.x - diag, s.y + diag, s.x + diag, s.y - diag, sparklePaint)
            }
        }
    }

    private fun drawPrismBlastWaves(canvas: Canvas) {
        for (blast in prismBlasts) {
            if (!blast.active) continue
            val p = blast.progress.coerceIn(0f, 1f)
            val fade = (1f - p)
            val zoneHeight = (blast.bottomY - blast.topY).coerceAtLeast(1f)
            val sweepY = blast.topY + zoneHeight * (1f - (1f - p) * (1f - p))
            val hue = (blast.startHue + p * 260f) % 360f
            val waveColor = Color.HSVToColor(floatArrayOf(hue, 0.95f, 1.0f))
            val altColor = Color.HSVToColor(floatArrayOf((hue + 110f) % 360f, 0.95f, 1.0f))

            // 1. Chromatic translucent blast zone wash across the 3 exploded rows
            val washAlpha = (fade * 105f).toInt().coerceIn(0, 255)
            sheenPaint.shader = LinearGradient(
                0f, blast.topY, 0f, sweepY.coerceAtLeast(blast.topY + 1f),
                intArrayOf(
                    Color.argb(washAlpha / 3, Color.red(waveColor), Color.green(waveColor), Color.blue(waveColor)),
                    Color.argb(washAlpha, Color.red(altColor), Color.green(altColor), Color.blue(altColor)),
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(0f, blast.topY, viewWidth, sweepY, sheenPaint)
            sheenPaint.shader = null

            // 2. Luminous downward sweeping laser shockwave front
            val beamAlpha = (fade * 245f).toInt().coerceIn(0, 255)
            pulseRingPaint.color = Color.argb(beamAlpha / 2, Color.red(waveColor), Color.green(waveColor), Color.blue(waveColor))
            pulseRingPaint.strokeWidth = 22f * fade + 6f
            canvas.drawLine(0f, sweepY, viewWidth, sweepY, pulseRingPaint)

            pulseRingPaint.color = Color.argb(beamAlpha, 255, 255, 255)
            pulseRingPaint.strokeWidth = 5f * fade + 2f
            canvas.drawLine(0f, sweepY, viewWidth, sweepY, pulseRingPaint)

            // 3. 3D foreshortened chromatic ring expanding from the detonated prismatic brick
            val ringR = 32f + p * viewWidth * 0.72f
            pulseRingPaint.color = Color.argb(beamAlpha, Color.red(altColor), Color.green(altColor), Color.blue(altColor))
            pulseRingPaint.strokeWidth = 8f * fade + 2f
            tempRect.set(
                blast.originX - ringR,
                blast.originY - ringR * 0.56f,
                blast.originX + ringR,
                blast.originY + ringR * 0.56f,
            )
            canvas.drawOval(tempRect, pulseRingPaint)
        }
    }

    private fun draw3DBrick(canvas: Canvas, brick: Brick) {
        val r = brick.rect
        val baseColor = brick.getNeonColor()
        val red = Color.red(baseColor)
        val green = Color.green(baseColor)
        val blue = Color.blue(baseColor)
        val extrudeBaseColor = if (brick.isPrismatic) brick.getSecondaryNeonColor() else baseColor
        val eRed = Color.red(extrudeBaseColor)
        val eGreen = Color.green(extrudeBaseColor)
        val eBlue = Color.blue(extrudeBaseColor)

        // Perspective 3D extrusion vector pointing away from screen center, compressing slightly on hit!
        val recoil = 1f - brick.hitFlash * 0.42f
        val normOffsetX = ((r.centerX() - viewWidth * 0.5f) / (viewWidth * 0.5f).coerceAtLeast(1f))
        val dx = -normOffsetX * 11f * recoil
        val dy = 11f * recoil

        // 1. Floating 3D drop shadow
        tempRect.set(r.left + dx * 1.4f, r.top + dy * 1.45f, r.right + dx * 1.4f, r.bottom + dy * 1.45f)
        shadowPaint.color = Color.argb(125, 2, 4, 12)
        canvas.drawRoundRect(tempRect, 14f, 14f, shadowPaint)

        // 2. 3D Bottom extruded face
        bottomPath.reset()
        bottomPath.moveTo(r.left + 6f, r.bottom)
        bottomPath.lineTo(r.right - 6f, r.bottom)
        bottomPath.lineTo(r.right - 6f + dx, r.bottom + dy)
        bottomPath.lineTo(r.left + 6f + dx, r.bottom + dy)
        bottomPath.close()
        extrudePaint.color = Color.argb(195, (eRed * 0.42f).toInt(), (eGreen * 0.42f).toInt(), (eBlue * 0.42f).toInt())
        canvas.drawPath(bottomPath, extrudePaint)

        // 3. 3D Side extruded face (left or right depending on perspective side)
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
        extrudePaint.color = Color.argb(210, (eRed * 0.56f).toInt(), (eGreen * 0.56f).toInt(), (eBlue * 0.56f).toInt())
        canvas.drawPath(sidePath, extrudePaint)

        // 4. Front translucent neon glass face (prismatic blocks shimmer with shifting rainbow gradients!)
        if (brick.isPrismatic && brick.hitFlash <= 0f) {
            brickFillPaint.shader = LinearGradient(
                r.left, r.top, r.right, r.bottom,
                intArrayOf(
                    Color.argb(145, red, green, blue),
                    Color.argb(145, eRed, eGreen, eBlue),
                ),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(r, 14f, 14f, brickFillPaint)
            brickFillPaint.shader = null
        } else {
            brickFillPaint.color = if (brick.hitFlash > 0f) {
                Color.argb((135 + 120 * brick.hitFlash).toInt(), 255, 255, 255)
            } else {
                Color.argb(72, red, green, blue)
            }
            canvas.drawRoundRect(r, 14f, 14f, brickFillPaint)
        }

        // 5. Top 3D bevel glass specular sheen
        tempRect.set(r.left + 7f, r.top + 5f, r.right - 7f, r.top + r.height() * 0.30f)
        sheenPaint.color = Color.argb(
            (if (brick.isPrismatic) 105 else 68 + (brick.hitFlash * 130).toInt()).coerceAtMost(245),
            255, 255, 255,
        )
        canvas.drawRoundRect(tempRect, 9f, 9f, sheenPaint)

        // 6. Outer neon glow + crisp border rim
        if (brick.isPrismatic) {
            val pulse = 0.65f + 0.35f * sin(elapsedTime * 7f + brick.colorPhase)
            brickGlowPaint.color = Color.argb((150 * pulse).toInt(), red, green, blue)
            brickBorderPaint.color = Color.WHITE
            canvas.drawRoundRect(r, 14f, 14f, brickGlowPaint)
            canvas.drawRoundRect(r, 14f, 14f, brickBorderPaint)

            // Twinkling prismatic corner star glint
            val sx = r.right - 14f
            val sy = r.top + 14f
            val flare = 7f + 5f * pulse
            sparklePaint.color = Color.argb((210 * pulse).toInt(), 255, 255, 255)
            sparklePaint.strokeWidth = 2.2f
            canvas.drawLine(sx - flare, sy, sx + flare, sy, sparklePaint)
            canvas.drawLine(sx, sy - flare, sx, sy + flare, sparklePaint)
        } else {
            brickGlowPaint.color = Color.argb(95, red, green, blue)
            brickBorderPaint.color = baseColor
            canvas.drawRoundRect(r, 14f, 14f, brickGlowPaint)
            canvas.drawRoundRect(r, 14f, 14f, brickBorderPaint)
        }

        // 7. Embossed 3D label ("▼3" for prismatic 3-wave bomb block, HP number for normal blocks)
        val label = if (brick.isPrismatic) "▼3" else brick.hp.toString()
        val textY = r.centerY() - (brickTextPaint.descent() + brickTextPaint.ascent()) / 2f
        brickTextPaint.color = Color.argb(165, 0, 0, 0)
        canvas.drawText(label, r.centerX() + 2.5f, textY + 3f, brickTextPaint)
        brickTextPaint.color = Color.WHITE
        canvas.drawText(label, r.centerX(), textY, brickTextPaint)
    }

    private fun draw3DSphere(
        canvas: Canvas,
        x: Float,
        y: Float,
        radius: Float,
        isMini: Boolean,
        coreColor: Int,
        darkEdge: Int,
    ) {
        // Elevated 3D drop shadow
        shadowPaint.color = Color.argb(110, 2, 4, 14)
        canvas.drawCircle(x + 7f, y + 9f, radius * 0.95f, shadowPaint)

        // Outer luminous neon aura synced with current cycled ball color
        val glow = if (isMini) miniBallGlowPaint else ballGlowPaint
        glow.color = Color.argb(
            if (isMini) 128 else 102,
            Color.red(coreColor),
            Color.green(coreColor),
            Color.blue(coreColor),
        )
        canvas.drawCircle(x, y, radius * 1.75f, glow)

        // Shaded 3D metallic-neon sphere body
        ballPaint.shader = RadialGradient(
            x - radius * 0.32f,
            y - radius * 0.32f,
            radius * 1.35f,
            intArrayOf(Color.WHITE, coreColor, darkEdge),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(x, y, radius, ballPaint)
        ballPaint.shader = null

        // Sharp upper-left 3D specular catchlight
        sheenPaint.color = Color.argb(235, 255, 255, 255)
        canvas.drawCircle(x - radius * 0.32f, y - radius * 0.32f, radius * 0.26f, sheenPaint)
    }

    private fun draw3DFireball(canvas: Canvas, ball: Ball) {
        val x = ball.x
        val y = ball.y
        val r = ball.radius
        val flicker = 0.88f + 0.18f * sin(elapsedTime * 36f)
        val speed = hypot(ball.vx, ball.vy).coerceAtLeast(1f)
        val dirX = ball.vx / speed
        val dirY = ball.vy / speed

        // 1. Blazing twin-layer comet flame tail
        val outerTail = r * 4.4f * flicker
        trailPaint.color = Color.argb(135, 255, 61, 0)
        trailPaint.strokeWidth = r * 1.85f
        canvas.drawLine(x, y, x - dirX * outerTail, y - dirY * outerTail, trailPaint)

        val innerTail = r * 2.8f * flicker
        trailPaint.color = Color.argb(215, 255, 214, 0)
        trailPaint.strokeWidth = r * 1.05f
        canvas.drawLine(x, y, x - dirX * innerTail, y - dirY * innerTail, trailPaint)

        // 2. Elevated 3D drop shadow
        shadowPaint.color = Color.argb(125, 20, 4, 2)
        canvas.drawCircle(x + 8f, y + 10f, r * 1.05f, shadowPaint)

        // 3. Outer blazing crimson & amber corona
        sheenPaint.shader = RadialGradient(
            x, y, r * 2.5f * flicker,
            intArrayOf(
                Color.argb(185, 255, 196, 0),
                Color.argb(110, 255, 61, 0),
                Color.TRANSPARENT,
            ),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(x, y, r * 2.5f * flicker, sheenPaint)
        sheenPaint.shader = null

        // 4. 3D molten incandescent sphere body
        ballPaint.shader = RadialGradient(
            x - r * 0.25f,
            y - r * 0.25f,
            r * 1.35f,
            intArrayOf(
                Color.WHITE,
                Color.parseColor("#FFEE58"),
                Color.parseColor("#FF6D00"),
                Color.parseColor("#B71C1C"),
            ),
            floatArrayOf(0f, 0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawCircle(x, y, r, ballPaint)
        ballPaint.shader = null

        // 5. White-hot flare glint
        sheenPaint.color = Color.argb(245, 255, 255, 255)
        canvas.drawCircle(x - r * 0.26f, y - r * 0.26f, r * 0.30f, sheenPaint)
    }

    private fun drawActiveUpgradeBadges(canvas: Canvas) {
        val active = UpgradeType.entries.filter { upgradeManager.getLevel(it) > 0 }
        if (active.isEmpty()) return

        val chipW = 112f
        val chipH = 34f
        val gap = 12f
        val startX = 36f
        val topY = playTop - 40f

        for ((idx, type) in active.withIndex()) {
            val lvl = upgradeManager.getLevel(type)
            val left = startX + idx * (chipW + gap)
            val rect = RectF(left, topY, left + chipW, topY + chipH)
            val c = type.accentColor
            cardFillPaint.color = Color.argb(55, Color.red(c), Color.green(c), Color.blue(c))
            cardBorderPaint.color = c
            cardBorderPaint.strokeWidth = 2.5f
            canvas.drawRoundRect(rect, 12f, 12f, cardFillPaint)
            canvas.drawRoundRect(rect, 12f, 12f, cardBorderPaint)

            badgePaint.color = Color.WHITE
            val shortTag = when (type) {
                UpgradeType.PLASMA -> "PLS"
                UpgradeType.FROST -> "CRY"
                UpgradeType.SPLITTER -> "SPL"
                UpgradeType.OVERCHARGE -> "OVC"
            }
            val ty = rect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
            canvas.drawText("$shortTag L$lvl", rect.centerX(), ty, badgePaint)
        }
    }

    private fun addScore(points: Int) {
        if (points <= 0) return
        score += points
        val boost = when {
            points >= 60 -> 0.56f
            points >= 25 -> 0.38f
            else -> 0.22f
        }
        scoreZoom = (scoreZoom + boost * 0.65f).coerceIn(1f + boost * 0.85f, 1.62f)
        scoreZoomGlow = 1f

        val wasCharging = !pulseChargeManager.isReady
        val justFull = pulseChargeManager.onScoreAdded(points)
        if (wasCharging) {
            pulseGainFlash = 1f
        }
        if (justFull) {
            pulseFullFlash = 1f
            audioHaptics.playWindchime(volume = 0.65f, rate = 1.498f)
            val barY = playBottom + (viewHeight - playBottom).coerceAtLeast(120f) * 0.28f
            spawnParticles(viewWidth * 0.5f, barY, Color.parseColor("#00F5FF"), 16)
            spawnParticles(viewWidth * 0.5f, barY, Color.parseColor("#FF00DC"), 12)
        }
    }

    private fun drawPulseRechargeBar(canvas: Canvas, bottomSpace: Float) {
        if (viewWidth <= 0f) return
        val barW = viewWidth * 0.74f
        val barH = (bottomSpace * 0.25f).coerceIn(32f, 44f)
        val left = (viewWidth - barW) * 0.5f
        val top = playBottom + bottomSpace * 0.14f
        val radius = barH * 0.5f
        pulseBarRect.set(left, top, left + barW, top + barH)

        val charge = displayedPulseCharge.coerceIn(0f, 1f)
        val isReady = pulseChargeManager.isReady
        val readyPulse = 0.65f + 0.35f * sin(elapsedTime * 6.5f)

        // 1. Elevated 3D shadow behind the capsule
        tempRect.set(left + 4f, top + 7f, left + barW + 4f, top + barH + 7f)
        shadowPaint.color = Color.argb(145, 2, 4, 14)
        canvas.drawRoundRect(tempRect, radius, radius, shadowPaint)

        // 2. Pulsing outer neon aura when FULL or surging on score gain
        if (isReady || pulseGainFlash > 0.05f) {
            val auraAlpha = if (isReady) {
                (110f * readyPulse + pulseFullFlash * 120f).toInt().coerceIn(0, 240)
            } else {
                (pulseGainFlash * 95f).toInt().coerceIn(0, 200)
            }
            brickGlowPaint.color = if (isReady) {
                Color.argb(auraAlpha, 255, 0, 220)
            } else {
                Color.argb(auraAlpha, 0, 229, 255)
            }
            canvas.drawRoundRect(pulseBarRect, radius, radius, brickGlowPaint)
        }

        // 3. Recessed dark translucent track
        cardFillPaint.color = Color.argb(215, 10, 15, 34)
        canvas.drawRoundRect(pulseBarRect, radius, radius, cardFillPaint)

        // 4. Clipped animated liquid-plasma recharge fill
        if (charge > 0.005f) {
            val fillRight = left + barW * charge
            canvas.save()
            pulseBarPath.reset()
            pulseBarPath.addRoundRect(pulseBarRect, radius, radius, Path.Direction.CW)
            canvas.clipPath(pulseBarPath)

            // Plasma gradient transitioning cyan -> violet -> magenta
            sheenPaint.shader = LinearGradient(
                left, top, left + barW, top,
                intArrayOf(
                    Color.parseColor("#00E5FF"),
                    Color.parseColor("#8B5CF6"),
                    Color.parseColor("#FF00DC"),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(left, top, fillRight, top + barH, sheenPaint)
            sheenPaint.shader = null

            // Continuously gliding luminous energy wave across the filled plasma
            val sweepSpan = barW + 160f
            val sweepX = left - 80f + ((elapsedTime * 220f) % sweepSpan)
            sheenPaint.shader = LinearGradient(
                sweepX - 55f, top, sweepX + 55f, top,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(if (isReady) 145 else 110, 255, 255, 255),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRect(left, top, fillRight, top + barH, sheenPaint)
            sheenPaint.shader = null

            // Glowing plasma spark at the leading edge while recharging
            if (!isReady && charge > 0.02f) {
                val sparkAlpha = (180 + (75 * pulseGainFlash)).toInt().coerceAtMost(255)
                particlePaint.color = Color.argb(sparkAlpha, 255, 255, 255)
                canvas.drawCircle(fillRight, top + barH * 0.5f, barH * 0.34f, particlePaint)
                sparklePaint.color = Color.argb(sparkAlpha, 255, 255, 255)
                sparklePaint.strokeWidth = 2.2f
                val flare = barH * 0.48f
                canvas.drawLine(fillRight - flare, top + barH * 0.5f, fillRight + flare, top + barH * 0.5f, sparklePaint)
                canvas.drawLine(fillRight, top + barH * 0.5f - flare, fillRight, top + barH * 0.5f + flare, sparklePaint)
            }

            // Full-charge bright flash wash
            if (pulseFullFlash > 0.02f) {
                cardFillPaint.color = Color.argb((pulseFullFlash * 175f).toInt().coerceIn(0, 255), 255, 255, 255)
                canvas.drawRect(left, top, left + barW, top + barH, cardFillPaint)
            }

            canvas.restore()
        }

        // 5. Subtle quarter-notch calibration lines (25%, 50%, 75%)
        depthGridPaint.color = Color.argb(75, 255, 255, 255)
        depthGridPaint.strokeWidth = 1.6f
        for (q in 1..3) {
            val qx = left + barW * (q * 0.25f)
            canvas.drawLine(qx, top + 4f, qx, top + barH - 4f, depthGridPaint)
        }

        // 6. Top 3D glass rim highlight & crisp capsule border
        tempRect.set(left + 12f, top + 3f, left + barW - 12f, top + barH * 0.36f)
        sheenPaint.color = Color.argb(55, 255, 255, 255)
        canvas.drawRoundRect(tempRect, radius * 0.5f, radius * 0.5f, sheenPaint)

        cardBorderPaint.strokeWidth = if (isReady) 3.2f else 2.2f
        cardBorderPaint.color = when {
            pulseFullFlash > 0.1f -> Color.WHITE
            isReady -> Color.argb((190 + 65 * readyPulse).toInt(), 0, 245, 255)
            pulseGainFlash > 0.1f -> Color.parseColor("#00F5FF")
            else -> Color.argb(140, 100, 180, 255)
        }
        canvas.drawRoundRect(pulseBarRect, radius, radius, cardBorderPaint)

        // 7. Expanding shockwave outline ring when pulse hits 100% FULL
        if (pulseFullFlash > 0.02f) {
            val expand = (1f - pulseFullFlash) * 26f
            tempRect.set(left - expand, top - expand * 0.6f, left + barW + expand, top + barH + expand * 0.6f)
            pulseRingPaint.color = Color.argb((pulseFullFlash * 220f).toInt().coerceIn(0, 255), 0, 245, 255)
            pulseRingPaint.strokeWidth = 4f * pulseFullFlash + 1.5f
            canvas.drawRoundRect(tempRect, radius + expand, radius + expand, pulseRingPaint)
        }

        // 8. Embossed percentage / status text inside the recharge bar
        val pct = (charge * 100f).roundToInt().coerceIn(0, 100)
        val barLabel = if (isReady) {
            "⚡ MAGNETIC PULSE READY • 100% ⚡"
        } else {
            "⚡ PULSE RECHARGE $pct%"
        }
        val ty = pulseBarRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        badgePaint.color = Color.argb(170, 0, 0, 0)
        canvas.drawText(barLabel, pulseBarRect.centerX() + 1.5f, ty + 2f, badgePaint)
        badgePaint.color = Color.WHITE
        canvas.drawText(barLabel, pulseBarRect.centerX(), ty, badgePaint)
    }

    private fun drawRushToBottomHint(canvas: Canvas) {
        val pulse = 0.65f + 0.35f * sin(elapsedTime * 7.5f)
        val pillW = (viewWidth * 0.78f).coerceAtMost(760f)
        val pillH = 54f
        val left = (viewWidth - pillW) * 0.5f
        val top = playBottom - 84f
        val radius = pillH * 0.5f
        tempRect.set(left, top, left + pillW, top + pillH)

        // Pulsing translucent dark neon pill with golden-cyan rim
        cardFillPaint.color = Color.argb(205, 10, 14, 32)
        canvas.drawRoundRect(tempRect, radius, radius, cardFillPaint)

        cardBorderPaint.strokeWidth = 3f
        cardBorderPaint.color = Color.argb((170 + 85 * pulse).toInt(), 255, 214, 0)
        canvas.drawRoundRect(tempRect, radius, radius, cardBorderPaint)

        val prevSize = badgePaint.textSize
        badgePaint.textSize = 27f
        badgePaint.color = Color.argb((205 + 50 * pulse).toInt(), 255, 245, 157)
        val ty = tempRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText("⏬ DOUBLE TAP TO RUSH TO BOTTOM ⏬", tempRect.centerX(), ty, badgePaint)
        badgePaint.textSize = prevSize
    }

    private fun drawAnimatedScoreHud(canvas: Canvas) {
        val scoreText = "SCORE ${displayedScore.roundToInt()}"
        val rightEdge = viewWidth - 36f
        val baselineY = playTop - 52f
        val textWidth = hudPaint.measureText(scoreText)
        val drawX = rightEdge - textWidth
        val pivotY = baselineY - 16f

        canvas.save()
        if (scoreZoom > 1.003f) {
            // Zoom around the right-center pivot so score pops boldly without clipping off-screen
            canvas.scale(scoreZoom, scoreZoom, rightEdge, pivotY)
        }

        if (scoreZoomGlow > 0.02f) {
            val glowAlpha = (scoreZoomGlow * 185f).toInt().coerceIn(0, 255)
            hudPaint.color = Color.argb(glowAlpha, 0, 245, 255)
            canvas.drawText(scoreText, drawX - 2f, baselineY + 2f, hudPaint)
            hudPaint.color = Color.argb(glowAlpha, 255, 214, 0)
            canvas.drawText(scoreText, drawX + 2f, baselineY - 2f, hudPaint)
        }

        val tintBlend = (scoreZoomGlow * 0.7f).coerceIn(0f, 1f)
        val blueChannel = (255f - tintBlend * 110f).toInt().coerceIn(145, 255)
        hudPaint.color = Color.rgb(255, 255, blueChannel)
        canvas.drawText(scoreText, drawX, baselineY, hudPaint)
        hudPaint.color = Color.WHITE
        canvas.restore()
    }

    private fun drawVoidDrainBadge(canvas: Canvas) {
        val pulse = 0.65f + 0.35f * sin(elapsedTime * 7.5f)
        val badgeW = 248f
        val badgeH = 36f
        val right = viewWidth - 36f
        val topY = playTop - 40f
        tempRect.set(right - badgeW, topY, right, topY + badgeH)

        cardFillPaint.color = Color.argb((125 * pulse).toInt(), 255, 23, 68)
        cardBorderPaint.color = Color.argb((235 * pulse).toInt(), 255, 82, 82)
        cardBorderPaint.strokeWidth = 2.5f
        canvas.drawRoundRect(tempRect, 12f, 12f, cardFillPaint)
        canvas.drawRoundRect(tempRect, 12f, 12f, cardBorderPaint)

        badgePaint.color = Color.WHITE
        val ty = tempRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(
            "⚠ DRAIN -1 (${voidDrainEvent.activeWavesRemaining}W)",
            tempRect.centerX(),
            ty,
            badgePaint,
        )
    }

    private fun drawPerkReadyButton(canvas: Canvas) {
        if (perkButtonRect.width() <= 0f) return
        val canTapNow = (state == GameState.AIMING)
        val pulse = 0.65f + 0.35f * sin(elapsedTime * 5.8f)
        val radius = perkButtonRect.height() * 0.5f

        if (canTapNow) {
            val auraAlpha = (75f * pulse + perkReadyFlash * 130f).toInt().coerceIn(0, 230)
            brickGlowPaint.color = Color.argb(auraAlpha, 255, 214, 0)
            canvas.drawRoundRect(perkButtonRect, radius, radius, brickGlowPaint)
        }

        cardFillPaint.color = if (canTapNow) {
            Color.argb(215, 20, 24, 48)
        } else {
            Color.argb(135, 14, 18, 36)
        }
        canvas.drawRoundRect(perkButtonRect, radius, radius, cardFillPaint)

        // Subtle top bevel sheen
        tempRect.set(
            perkButtonRect.left + 12f,
            perkButtonRect.top + 3f,
            perkButtonRect.right - 12f,
            perkButtonRect.top + perkButtonRect.height() * 0.38f,
        )
        sheenPaint.color = Color.argb(if (canTapNow) 48 else 24, 255, 255, 255)
        canvas.drawRoundRect(tempRect, radius * 0.5f, radius * 0.5f, sheenPaint)

        cardBorderPaint.strokeWidth = if (canTapNow) 3f else 2f
        cardBorderPaint.color = if (canTapNow) {
            Color.argb((185 + 70 * pulse).toInt(), 255, 214, 0)
        } else {
            Color.argb(120, 255, 214, 0)
        }
        canvas.drawRoundRect(perkButtonRect, radius, radius, cardBorderPaint)

        val pts = upgradeManager.pendingPerkPoints
        val label = if (perkButtonRect.width() >= 340f) {
            if (canTapNow) "⚡ CLAIM PERK (+$pts)" else "⚡ PERK READY (+$pts)"
        } else {
            "⚡ PERK +$pts"
        }
        val prevSize = badgePaint.textSize
        badgePaint.textSize = if (perkButtonRect.width() >= 340f) 24f else 22f
        badgePaint.color = if (canTapNow) Color.parseColor("#FFF59D") else Color.argb(175, 255, 245, 157)
        val ty = perkButtonRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(label, perkButtonRect.centerX(), ty, badgePaint)
        badgePaint.textSize = prevSize
    }

    private fun drawTopNavButtons(
        canvas: Canvas,
        isPaused: Boolean,
        showPause: Boolean,
        showHome: Boolean,
    ) {
        if (topPauseRect.width() <= 0f) return
        val prevSize = badgePaint.textSize
        val prevColor = badgePaint.color

        // Top-left PAUSE / PLAY toggle pill
        if (showPause) {
            drawCompactNavPill(
                canvas = canvas,
                rect = topPauseRect,
                label = if (isPaused) "PLAY" else "PAUSE",
                borderColor = if (isPaused) Color.parseColor("#00E676") else Color.argb(185, 0, 229, 255),
                iconType = if (isPaused) 1 else 0,
            )
        }

        // Top-right HOME button pill
        if (showHome) {
            drawCompactNavPill(
                canvas = canvas,
                rect = topHomeRect,
                label = "HOME",
                borderColor = Color.argb(185, 213, 0, 249),
                iconType = 2,
            )
        }

        badgePaint.textSize = prevSize
        badgePaint.color = prevColor
    }

    private fun drawCompactNavPill(
        canvas: Canvas,
        rect: RectF,
        label: String,
        borderColor: Int,
        iconType: Int, // 0 = Pause, 1 = Play, 2 = Home
    ) {
        val radius = rect.height() * 0.5f
        cardFillPaint.color = if (iconType == 1) Color.argb(215, 10, 34, 28) else Color.argb(190, 12, 18, 38)
        canvas.drawRoundRect(rect, radius, radius, cardFillPaint)

        tempRect.set(rect.left + 10f, rect.top + 3f, rect.right - 10f, rect.top + rect.height() * 0.38f)
        sheenPaint.color = Color.argb(34, 255, 255, 255)
        canvas.drawRoundRect(tempRect, radius * 0.5f, radius * 0.5f, sheenPaint)

        cardBorderPaint.strokeWidth = if (iconType == 1) 2.8f else 2.2f
        cardBorderPaint.color = borderColor
        canvas.drawRoundRect(rect, radius, radius, cardBorderPaint)

        badgePaint.textSize = if (rect.height() >= 50f) 22f else 19f
        val tintColor = if (iconType == 1) Color.parseColor("#A7F3D0") else Color.parseColor("#E2E8F0")
        badgePaint.color = tintColor
        val textW = badgePaint.measureText(label)
        val iconW = 20f
        val gap = 8f
        val groupLeft = rect.centerX() - (iconW + gap + textW) * 0.5f
        val iconCx = groupLeft + iconW * 0.5f
        when (iconType) {
            0 -> drawVectorPauseIcon(canvas, iconCx, rect.centerY(), 10f, tintColor)
            1 -> drawVectorPlayIcon(canvas, iconCx, rect.centerY(), 10f, tintColor)
            else -> drawVectorHomeIcon(canvas, iconCx, rect.centerY(), 10f, tintColor)
        }
        val ty = rect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(label, groupLeft + iconW + gap + textW * 0.5f, ty, badgePaint)
    }

    private fun drawHomeScreen(canvas: Canvas) {
        if (homePrimaryBtnRect.width() <= 0f) {
            layoutUpgradeCards()
        }

        val cx = viewWidth * 0.5f
        val pulse = 0.65f + 0.35f * sin(elapsedTime * 4.5f)
        val orbCore = BallColorCycle.coreColorAt(elapsedTime)
        val orbEdge = BallColorCycle.edgeColorAt(elapsedTime)
        val skinAccent = activeSkin.accentColor
        val saR = Color.red(skinAccent)
        val saG = Color.green(skinAccent)
        val saB = Color.blue(skinAccent)

        // 1. Live animated 3D hero emblem styled in the currently selected skin
        val orbY = viewHeight * 0.135f
        val ringR = 76f + 6f * sin(elapsedTime * 3.5f)
        pulseRingPaint.color = Color.argb(135, saR, saG, saB)
        pulseRingPaint.strokeWidth = 5.5f
        tempRect.set(cx - ringR, orbY - ringR * 0.42f, cx + ringR, orbY + ringR * 0.42f)
        canvas.drawOval(tempRect, pulseRingPaint)

        skinRenderer.drawThemedBall(
            canvas = canvas,
            x = cx,
            y = orbY,
            radius = 38f,
            vx = 0f,
            vy = -200f,
            isMini = false,
            skin = activeSkin,
            elapsedTime = elapsedTime,
            cycledCore = orbCore,
            cycledEdge = orbEdge,
        )

        // 2. Title & Active Skin / Sound Badge
        val prevHudSize = hudPaint.textSize
        val prevHudColor = hudPaint.color
        val prevBadgeSize = badgePaint.textSize
        val prevBadgeColor = badgePaint.color

        val title = "SPARK BREAKER"
        hudPaint.textSize = (viewWidth * 0.082f).coerceIn(56f, 84f)
        val titleW = hudPaint.measureText(title)
        val titleY = viewHeight * 0.228f
        hudPaint.color = Color.argb(145, saR, saG, saB)
        canvas.drawText(title, cx - titleW * 0.5f - 3f, titleY + 3f, hudPaint)
        hudPaint.color = Color.WHITE
        canvas.drawText(title, cx - titleW * 0.5f, titleY, hudPaint)

        badgePaint.textSize = 24f
        badgePaint.color = skinAccent
        canvas.drawText("${activeSkin.displayName}  •  ${activeSkin.soundTag}", cx, titleY + 38f, badgePaint)

        // 3. Best Score & Wave stats capsule
        val statsPillW = (viewWidth * 0.78f).coerceAtMost(760f)
        val statsPillH = 48f
        val statsTop = viewHeight * 0.278f
        tempRect.set(cx - statsPillW * 0.5f, statsTop, cx + statsPillW * 0.5f, statsTop + statsPillH)
        cardFillPaint.color = Color.argb(190, 12, 18, 38)
        canvas.drawRoundRect(tempRect, statsPillH * 0.5f, statsPillH * 0.5f, cardFillPaint)
        cardBorderPaint.strokeWidth = 2.0f
        cardBorderPaint.color = Color.argb(145, saR, saG, saB)
        canvas.drawRoundRect(tempRect, statsPillH * 0.5f, statsPillH * 0.5f, cardBorderPaint)

        val statsLabel = if (bestScore > 0 || bestWave > 0) {
            "★ BEST ${ScoreShareFormatter.formatScore(bestScore)}   •   BEST WAVE ${max(bestWave, 1)}"
        } else {
            "AIM  •  RICOCHET  •  MAGNETIC PULSE"
        }
        badgePaint.textSize = 24f
        badgePaint.color = if (bestScore > 0) Color.parseColor("#FFD600") else Color.parseColor("#CBD5E1")
        val statsTy = tempRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(statsLabel, cx, statsTy, badgePaint)

        // 0. Top-right Gamer Profile pill
        val profR = homeProfileBtnRect.height() * 0.5f
        cardFillPaint.color = Color.argb(210, 12, 20, 42)
        canvas.drawRoundRect(homeProfileBtnRect, profR, profR, cardFillPaint)
        cardBorderPaint.strokeWidth = 2.2f
        cardBorderPaint.color = Color.argb(185, 0, 245, 255)
        canvas.drawRoundRect(homeProfileBtnRect, profR, profR, cardBorderPaint)

        val shortPlayer = signedInPlayerName.substringBefore(" ").take(10).uppercase()
        val profLabel = "👤 $shortPlayer"
        badgePaint.textSize = 21f
        val maxProfW = homeProfileBtnRect.width() - 28f
        val rawProfW = badgePaint.measureText(profLabel)
        if (rawProfW > maxProfW && rawProfW > 1f) {
            badgePaint.textSize = (21f * (maxProfW / rawProfW)).coerceAtLeast(15f)
        }
        badgePaint.color = Color.parseColor("#E0F2FE")
        val profTy = homeProfileBtnRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(profLabel, homeProfileBtnRect.centerX(), profTy, badgePaint)

        // 4. Tactile 3-Card Skin Selector Row (Neon default, Wood, Air Balloon)
        val skinHeaderY = (homeSkinCardRects.firstOrNull()?.top ?: (viewHeight * 0.378f)) - 18f
        badgePaint.textSize = 21f
        badgePaint.color = Color.parseColor("#CBD5E1")
        canvas.drawText("SELECT SKIN", cx, skinHeaderY, badgePaint)

        val freeSkins = GameSkin.FREE_SKINS
        for (idx in freeSkins.indices) {
            val skin = freeSkins[idx]
            skinRenderer.drawSkinPreviewCard(
                canvas = canvas,
                rect = homeSkinCardRects[idx],
                skin = skin,
                isSelected = (skin == activeSkin),
                elapsedTime = elapsedTime,
                isUnlocked = true,
                priceLabel = "FREE",
            )
        }

        // 4b. "MORE SKINS" Vault Button (opens full 11-skin vault)
        val moreR = homeMoreSkinsBtnRect.height() * 0.5f
        val unlockedCount = skinUnlockManager.unlockedCount()
        val totalSkins = GameSkin.entries.size
        val hasLockedRemaining = unlockedCount < totalSkins
        val moreGlowColor = if (hasLockedRemaining) Color.parseColor("#FBBF24") else skinAccent
        brickGlowPaint.color = Color.argb(
            (65 + 50 * pulse).toInt(),
            Color.red(moreGlowColor),
            Color.green(moreGlowColor),
            Color.blue(moreGlowColor),
        )
        canvas.drawRoundRect(homeMoreSkinsBtnRect, moreR, moreR, brickGlowPaint)

        sheenPaint.shader = LinearGradient(
            homeMoreSkinsBtnRect.left, homeMoreSkinsBtnRect.top,
            homeMoreSkinsBtnRect.right, homeMoreSkinsBtnRect.bottom,
            intArrayOf(
                Color.argb(235, 36, 22, 62),
                Color.argb(235, 62, 38, 22),
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(homeMoreSkinsBtnRect, moreR, moreR, sheenPaint)
        sheenPaint.shader = null

        cardBorderPaint.strokeWidth = 2.8f
        cardBorderPaint.color = Color.argb(
            (180 + 75 * pulse).toInt().coerceAtMost(255),
            Color.red(moreGlowColor),
            Color.green(moreGlowColor),
            Color.blue(moreGlowColor),
        )
        canvas.drawRoundRect(homeMoreSkinsBtnRect, moreR, moreR, cardBorderPaint)

        val moreLabel = "✦  SKIN VAULT  ($unlockedCount/$totalSkins)  ›"
        badgePaint.textSize = 25f
        val maxMoreW = homeMoreSkinsBtnRect.width() - 44f
        val rawMoreW = badgePaint.measureText(moreLabel)
        if (rawMoreW > maxMoreW && rawMoreW > 1f) {
            badgePaint.textSize = (25f * (maxMoreW / rawMoreW)).coerceAtLeast(18f)
        }
        badgePaint.color = if (hasLockedRemaining) Color.parseColor("#FDE68A") else Color.WHITE
        val mTy = homeMoreSkinsBtnRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(moreLabel, homeMoreSkinsBtnRect.centerX(), mTy, badgePaint)

        // 5. Primary Button: PLAY GAME (or RESUME WAVE X), styled with active skin gradient
        val primaryR = homePrimaryBtnRect.height() * 0.5f
        brickGlowPaint.color = Color.argb((95 + 75 * pulse).toInt(), saR, saG, saB)
        canvas.drawRoundRect(homePrimaryBtnRect, primaryR, primaryR, brickGlowPaint)

        sheenPaint.shader = LinearGradient(
            homePrimaryBtnRect.left, homePrimaryBtnRect.top,
            homePrimaryBtnRect.right, homePrimaryBtnRect.bottom,
            intArrayOf(
                activeSkin.playBtnStart,
                activeSkin.playBtnMid,
                activeSkin.playBtnEnd,
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(homePrimaryBtnRect, primaryR, primaryR, sheenPaint)
        sheenPaint.shader = null

        tempRect.set(
            homePrimaryBtnRect.left + 16f,
            homePrimaryBtnRect.top + 5f,
            homePrimaryBtnRect.right - 16f,
            homePrimaryBtnRect.top + homePrimaryBtnRect.height() * 0.36f,
        )
        sheenPaint.color = Color.argb(58, 255, 255, 255)
        canvas.drawRoundRect(tempRect, primaryR * 0.5f, primaryR * 0.5f, sheenPaint)

        cardBorderPaint.strokeWidth = 3f
        cardBorderPaint.color = Color.argb((195 + 60 * pulse).toInt(), 255, 255, 255)
        canvas.drawRoundRect(homePrimaryBtnRect, primaryR, primaryR, cardBorderPaint)

        val primaryLabel = if (hasPausedGame) "▶  RESUME  (WAVE $wave)" else "▶  PLAY GAME"
        badgePaint.textSize = 35f
        badgePaint.color = Color.WHITE
        val pTy = homePrimaryBtnRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(primaryLabel, homePrimaryBtnRect.centerX(), pTy, badgePaint)

        // 6. Secondary Row: NEW GAME + EXIT GAME (side-by-side when paused, full-width EXIT when fresh)
        if (hasPausedGame) {
            val secR = homeSecondaryBtnRect.height() * 0.5f
            cardFillPaint.color = Color.argb(215, 16, 24, 46)
            canvas.drawRoundRect(homeSecondaryBtnRect, secR, secR, cardFillPaint)
            cardBorderPaint.strokeWidth = 2.6f
            cardBorderPaint.color = skinAccent
            canvas.drawRoundRect(homeSecondaryBtnRect, secR, secR, cardBorderPaint)

            badgePaint.textSize = 27f
            badgePaint.color = Color.parseColor("#E0F2FE")
            val sTy = homeSecondaryBtnRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
            canvas.drawText("↻  NEW GAME", homeSecondaryBtnRect.centerX(), sTy, badgePaint)
        }

        val exitRect = if (hasPausedGame) homeExitBtnRect else homeExitFullBtnRect
        val exitR = exitRect.height() * 0.5f
        cardFillPaint.color = Color.argb(185, 15, 20, 38)
        canvas.drawRoundRect(exitRect, exitR, exitR, cardFillPaint)
        cardBorderPaint.strokeWidth = 2.2f
        cardBorderPaint.color = Color.argb(150, 148, 163, 184)
        canvas.drawRoundRect(exitRect, exitR, exitR, cardBorderPaint)

        badgePaint.textSize = if (hasPausedGame) 27f else 29f
        badgePaint.color = Color.parseColor("#CBD5E1")
        val eTy = exitRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText("EXIT GAME", exitRect.centerX(), eTy, badgePaint)

        // Render live preview particle bursts on skin selection
        for (p in particles) {
            if (p.isAlive) {
                skinRenderer.drawThemedParticle(canvas, p, activeSkin)
            }
        }

        hudPaint.textSize = prevHudSize
        hudPaint.color = prevHudColor
        badgePaint.textSize = prevBadgeSize
        badgePaint.color = prevBadgeColor
    }

    private fun drawSkinVaultScreen(canvas: Canvas) {
        if (vaultUnlockPanelRect.width() <= 0f) {
            layoutUpgradeCards()
        }

        val cx = viewWidth * 0.5f
        val pulse = 0.65f + 0.35f * sin(elapsedTime * 5.0f)
        val prevHudSize = hudPaint.textSize
        val prevHudColor = hudPaint.color
        val prevBadgeSize = badgePaint.textSize
        val prevBadgeColor = badgePaint.color

        // 1. Top-right HOME button + Header Title & Unlock Progress
        drawCompactNavPill(
            canvas = canvas,
            rect = vaultCloseRect,
            label = "HOME",
            borderColor = Color.argb(195, 213, 0, 249),
            iconType = 2,
        )

        val headerLeft = 36f
        hudPaint.textSize = (viewWidth * 0.056f).coerceIn(42f, 58f)
        hudPaint.color = Color.WHITE
        val titleY = vaultCloseRect.centerY() + (hudPaint.textSize * 0.32f)
        canvas.drawText("SKIN VAULT", headerLeft, titleY, hudPaint)

        val unlockedCount = skinUnlockManager.unlockedCount()
        val totalSkins = GameSkin.entries.size
        val tierPrice = SkinPricing.paidTierPriceLabel(countryCode)
        badgePaint.textSize = 22f
        badgePaint.color = Color.parseColor("#FDE68A")
        val subY = vaultCloseRect.bottom + 32f
        canvas.drawText(
            "OWNED $unlockedCount/$totalSkins   •   3 FREE  •  8 PAID ($tierPrice)",
            cx,
            subY,
            badgePaint,
        )

        // 2. Full 11-Skin Grid (3 Free: Neon, Wood, Air + 8 Paid Skins)
        val allSkins = GameSkin.entries
        for (idx in allSkins.indices) {
            val skin = allSkins[idx]
            val unlocked = skinUnlockManager.isUnlocked(skin)
            val isSelected = unlocked && (skin == activeSkin)
            val isFocusedLocked = !unlocked && (skin == focusedLockedSkin)
            val priceLabel = SkinPricing.priceLabelForSkin(
                skin = skin,
                countryCode = countryCode,
                storeLocalizedPrice = storePriceOverrides[skin],
            )
            skinRenderer.drawSkinPreviewCard(
                canvas = canvas,
                rect = vaultSkinCardRects[idx],
                skin = skin,
                isSelected = isSelected,
                elapsedTime = elapsedTime,
                isUnlocked = unlocked,
                isFocusedLocked = isFocusedLocked,
                priceLabel = priceLabel,
            )
        }

        // 3. Bottom Purchase & Sound Preview Action Panel
        val panel = vaultUnlockPanelRect
        val panelR = 26f
        tempRect.set(panel.left + 6f, panel.top + 10f, panel.right + 6f, panel.bottom + 10f)
        shadowPaint.color = Color.argb(165, 2, 4, 14)
        canvas.drawRoundRect(tempRect, panelR, panelR, shadowPaint)

        val lockedTarget = focusedLockedSkin?.takeIf { !skinUnlockManager.isUnlocked(it) }
        val panelAccent = lockedTarget?.accentColor ?: activeSkin.accentColor
        val paR = Color.red(panelAccent)
        val paG = Color.green(panelAccent)
        val paB = Color.blue(panelAccent)

        cardFillPaint.color = Color.argb(238, 11, 16, 34)
        canvas.drawRoundRect(panel, panelR, panelR, cardFillPaint)

        tempRect.set(panel.left + 16f, panel.top + 6f, panel.right - 16f, panel.top + 22f)
        sheenPaint.color = Color.argb(34, 255, 255, 255)
        canvas.drawRoundRect(tempRect, 10f, 10f, sheenPaint)

        cardBorderPaint.strokeWidth = 3.0f
        cardBorderPaint.color = Color.argb((175 + 75 * pulse).toInt().coerceAtMost(255), paR, paG, paB)
        canvas.drawRoundRect(panel, panelR, panelR, cardBorderPaint)

        if (lockedTarget != null) {
            val targetPrice = SkinPricing.priceLabelForSkin(
                skin = lockedTarget,
                countryCode = countryCode,
                storeLocalizedPrice = storePriceOverrides[lockedTarget],
            )
            badgePaint.textSize = 27f
            badgePaint.color = Color.WHITE
            canvas.drawText(
                "🔒 ${lockedTarget.displayName}   •   ${lockedTarget.soundTag}",
                panel.centerX(),
                panel.top + panel.height() * 0.22f,
                badgePaint,
            )

            badgePaint.textSize = 21f
            badgePaint.color = Color.parseColor("#FDE68A")
            val pricingDetail = if (SkinPricing.isIndia(countryCode)) {
                "PREMIUM PAID SKIN  •  $targetPrice (ONE-TIME GOOGLE PLAY PURCHASE)"
            } else {
                "PREMIUM PAID SKIN  •  $targetPrice (ONE-TIME GOOGLE PLAY PURCHASE)"
            }
            val maxDetailW = panel.width() - 48f
            val rawDetailW = badgePaint.measureText(pricingDetail)
            if (rawDetailW > maxDetailW && rawDetailW > 1f) {
                badgePaint.textSize = (21f * (maxDetailW / rawDetailW)).coerceAtLeast(15f)
            }
            canvas.drawText(
                pricingDetail,
                panel.centerX(),
                panel.top + panel.height() * 0.41f,
                badgePaint,
            )

            // Buy Now button (Google Play Billing)
            val buyR = vaultBuyBtnRect.height() * 0.5f
            brickGlowPaint.color = Color.argb((85 + 70 * pulse).toInt(), 245, 158, 11)
            canvas.drawRoundRect(vaultBuyBtnRect, buyR, buyR, brickGlowPaint)

            sheenPaint.shader = LinearGradient(
                vaultBuyBtnRect.left, vaultBuyBtnRect.top,
                vaultBuyBtnRect.right, vaultBuyBtnRect.bottom,
                intArrayOf(
                    Color.parseColor("#D97706"),
                    Color.parseColor("#F59E0B"),
                    Color.parseColor("#FBBF24"),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(vaultBuyBtnRect, buyR, buyR, sheenPaint)
            sheenPaint.shader = null

            cardBorderPaint.strokeWidth = 2.6f
            cardBorderPaint.color = Color.argb((195 + 60 * pulse).toInt(), 255, 255, 255)
            canvas.drawRoundRect(vaultBuyBtnRect, buyR, buyR, cardBorderPaint)

            val buyText = "★  BUY NOW  •  $targetPrice"
            badgePaint.textSize = 25f
            val maxBuyW = vaultBuyBtnRect.width() - 36f
            val rawBuyW = badgePaint.measureText(buyText)
            if (rawBuyW > maxBuyW && rawBuyW > 1f) {
                badgePaint.textSize = (25f * (maxBuyW / rawBuyW)).coerceAtLeast(18f)
            }
            badgePaint.color = Color.parseColor("#0B0F1A")
            val buyTy = vaultBuyBtnRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
            canvas.drawText(buyText, vaultBuyBtnRect.centerX(), buyTy, badgePaint)

            // Sound Preview button
            val sndR = vaultPreviewSoundBtnRect.height() * 0.5f
            cardFillPaint.color = Color.argb(215, 20, 28, 52)
            canvas.drawRoundRect(vaultPreviewSoundBtnRect, sndR, sndR, cardFillPaint)
            cardBorderPaint.strokeWidth = 2.4f
            cardBorderPaint.color = lockedTarget.accentColor
            canvas.drawRoundRect(vaultPreviewSoundBtnRect, sndR, sndR, cardBorderPaint)

            badgePaint.textSize = 22f
            badgePaint.color = Color.WHITE
            val sndTy = vaultPreviewSoundBtnRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
            canvas.drawText("♪ SOUND", vaultPreviewSoundBtnRect.centerX(), sndTy, badgePaint)
        } else {
            // Active Equipped Skin Summary + Restore Purchases button
            val tierTag = if (activeSkin.isFree) "FREE" else "OWNED"
            badgePaint.textSize = 26f
            badgePaint.color = Color.WHITE
            canvas.drawText(
                "✓ EQUIPPED: ${activeSkin.displayName} ($tierTag)",
                panel.centerX(),
                panel.top + panel.height() * 0.24f,
                badgePaint,
            )
            badgePaint.textSize = 21f
            badgePaint.color = activeSkin.accentColor
            canvas.drawText(
                "${activeSkin.soundTag}  •  TAP ANY 🔒 SKIN TO BUY ($tierPrice)",
                panel.centerX(),
                panel.top + panel.height() * 0.43f,
                badgePaint,
            )

            // Restore Purchases button
            val restR = vaultRestoreBtnRect.height() * 0.5f
            cardFillPaint.color = Color.argb(210, 16, 26, 50)
            canvas.drawRoundRect(vaultRestoreBtnRect, restR, restR, cardFillPaint)
            cardBorderPaint.strokeWidth = 2.2f
            cardBorderPaint.color = Color.parseColor("#FBBF24")
            canvas.drawRoundRect(vaultRestoreBtnRect, restR, restR, cardBorderPaint)

            badgePaint.textSize = 23f
            badgePaint.color = Color.parseColor("#FDE68A")
            val rTy = vaultRestoreBtnRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
            canvas.drawText("↻  RESTORE PLAY PURCHASES", vaultRestoreBtnRect.centerX(), rTy, badgePaint)
        }

        // Render live preview particle bursts on skin selection / preview / unlock
        for (p in particles) {
            if (p.isAlive) {
                skinRenderer.drawThemedParticle(canvas, p, activeSkin)
            }
        }

        hudPaint.textSize = prevHudSize
        hudPaint.color = prevHudColor
        badgePaint.textSize = prevBadgeSize
        badgePaint.color = prevBadgeColor
    }

    private fun drawPauseOverlay(canvas: Canvas) {
        if (pauseCardRect.width() <= 0f) {
            layoutUpgradeCards()
        }
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, scrimPaint)
        // Top-left PLAY toggle & Top-right HOME remain tappable above the scrim
        drawTopNavButtons(canvas, isPaused = true, showPause = true, showHome = true)

        val card = pauseCardRect
        val cx = card.centerX()
        val pulse = 0.65f + 0.35f * sin(elapsedTime * 8f)

        // Elevated 3D card shadow & outer glow
        tempRect.set(card.left + 10f, card.top + 16f, card.right + 10f, card.bottom + 16f)
        shadowPaint.color = Color.argb(175, 2, 4, 14)
        canvas.drawRoundRect(tempRect, 30f, 30f, shadowPaint)

        brickGlowPaint.color = Color.argb((75 + 50 * pulse).toInt(), 0, 229, 255)
        canvas.drawRoundRect(card, 30f, 30f, brickGlowPaint)

        cardFillPaint.color = Color.argb(242, 11, 16, 34)
        canvas.drawRoundRect(card, 30f, 30f, cardFillPaint)

        tempRect.set(card.left + 18f, card.top + 8f, card.right - 18f, card.top + 28f)
        sheenPaint.color = Color.argb(40, 255, 255, 255)
        canvas.drawRoundRect(tempRect, 14f, 14f, sheenPaint)

        cardBorderPaint.strokeWidth = 3.2f
        cardBorderPaint.color = Color.parseColor("#00E5FF")
        canvas.drawRoundRect(card, 30f, 30f, cardBorderPaint)

        val prevHudSize = hudPaint.textSize
        val prevHudColor = hudPaint.color
        val prevBadgeSize = badgePaint.textSize
        val prevBadgeColor = badgePaint.color

        hudPaint.textSize = 56f
        hudPaint.color = Color.WHITE
        val header = "GAME PAUSED"
        val headerY = card.top + card.height() * 0.17f
        canvas.drawText(header, cx - hudPaint.measureText(header) * 0.5f, headerY, hudPaint)

        badgePaint.textSize = 28f
        badgePaint.color = Color.parseColor("#94A3B8")
        val sub = "WAVE $wave   •   SCORE ${ScoreShareFormatter.formatScore(score)}"
        canvas.drawText(sub, cx, card.top + card.height() * 0.275f, badgePaint)

        // 1. Primary PLAY button (resume immediately)
        val playR = pausePlayRect.height() * 0.5f
        brickGlowPaint.color = Color.argb((85 + 75 * pulse).toInt(), 0, 230, 118)
        canvas.drawRoundRect(pausePlayRect, playR, playR, brickGlowPaint)

        sheenPaint.shader = LinearGradient(
            pausePlayRect.left, pausePlayRect.top,
            pausePlayRect.right, pausePlayRect.bottom,
            intArrayOf(
                Color.parseColor("#00C853"),
                Color.parseColor("#00B8D4"),
            ),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(pausePlayRect, playR, playR, sheenPaint)
        sheenPaint.shader = null

        tempRect.set(
            pausePlayRect.left + 16f,
            pausePlayRect.top + 5f,
            pausePlayRect.right - 16f,
            pausePlayRect.top + pausePlayRect.height() * 0.36f,
        )
        sheenPaint.color = Color.argb(58, 255, 255, 255)
        canvas.drawRoundRect(tempRect, playR * 0.5f, playR * 0.5f, sheenPaint)

        cardBorderPaint.strokeWidth = 3f
        cardBorderPaint.color = Color.argb((190 + 65 * pulse).toInt(), 255, 255, 255)
        canvas.drawRoundRect(pausePlayRect, playR, playR, cardBorderPaint)

        val playLabel = "PLAY"
        badgePaint.textSize = 35f
        badgePaint.color = Color.WHITE
        val playW = badgePaint.measureText(playLabel)
        val playGroupLeft = pausePlayRect.centerX() - (28f + 16f + playW) * 0.5f
        drawVectorPlayIcon(canvas, playGroupLeft + 14f, pausePlayRect.centerY(), 14f, Color.WHITE)
        val playTy = pausePlayRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(playLabel, playGroupLeft + 28f + 16f + playW * 0.5f, playTy, badgePaint)

        // 2. Restart button
        val resR = pauseRestartRect.height() * 0.5f
        cardFillPaint.color = Color.argb(215, 18, 28, 52)
        canvas.drawRoundRect(pauseRestartRect, resR, resR, cardFillPaint)
        cardBorderPaint.strokeWidth = 2.6f
        cardBorderPaint.color = Color.parseColor("#00E5FF")
        canvas.drawRoundRect(pauseRestartRect, resR, resR, cardBorderPaint)

        badgePaint.textSize = 30f
        badgePaint.color = Color.parseColor("#E0F2FE")
        val resTy = pauseRestartRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText("↻  RESTART", pauseRestartRect.centerX(), resTy, badgePaint)

        // 3. Home button
        val homeR = pauseHomeRect.height() * 0.5f
        cardFillPaint.color = Color.argb(205, 16, 22, 42)
        canvas.drawRoundRect(pauseHomeRect, homeR, homeR, cardFillPaint)
        cardBorderPaint.strokeWidth = 2.4f
        cardBorderPaint.color = Color.argb(195, 213, 0, 249)
        canvas.drawRoundRect(pauseHomeRect, homeR, homeR, cardBorderPaint)

        val homeLabel = "HOME"
        badgePaint.textSize = 29f
        badgePaint.color = Color.parseColor("#F5D0FE")
        val homeW = badgePaint.measureText(homeLabel)
        val homeGroupLeft = pauseHomeRect.centerX() - (26f + 12f + homeW) * 0.5f
        drawVectorHomeIcon(canvas, homeGroupLeft + 13f, pauseHomeRect.centerY(), 11f, Color.parseColor("#F5D0FE"))
        val homeTy = pauseHomeRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(homeLabel, homeGroupLeft + 26f + 12f + homeW * 0.5f, homeTy, badgePaint)

        hudPaint.textSize = prevHudSize
        hudPaint.color = prevHudColor
        badgePaint.textSize = prevBadgeSize
        badgePaint.color = prevBadgeColor
    }

    private fun drawUpgradeOverlay(canvas: Canvas) {
        // Dim background (reuses pre-allocated Paint for zero GC inside draw)
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, scrimPaint)
        drawTopNavButtons(canvas, isPaused = false, showPause = false, showHome = true)

        if (upgradeCardRects.size < currentUpgradeChoices.size) {
            layoutUpgradeCards()
        }

        val firstTop = upgradeCardRects.firstOrNull()?.top ?: (viewHeight * 0.28f)
        val title = "CHOOSE AN OVERDRIVE PERK"
        canvas.drawText(title, (viewWidth - hudPaint.measureText(title)) / 2f, firstTop - 74f, hudPaint)

        val pts = upgradeManager.pendingPerkPoints
        val subtitle = if (pts == 1) "1 PERK POINT READY" else "$pts PERK POINTS READY"
        val prevBadgeSize = badgePaint.textSize
        badgePaint.textSize = 27f
        badgePaint.color = Color.parseColor("#FFD600")
        canvas.drawText(subtitle, viewWidth * 0.5f, firstTop - 30f, badgePaint)
        badgePaint.textSize = prevBadgeSize

        currentUpgradeChoices.forEachIndexed { index, perk ->
            if (index >= upgradeCardRects.size) return@forEachIndexed
            val rect = upgradeCardRects[index]
            val cardH = rect.height()

            // 3D elevated drop shadow behind card
            tempRect.set(rect.left + 8f, rect.top + 14f, rect.right + 8f, rect.bottom + 14f)
            shadowPaint.color = Color.argb(150, 2, 4, 12)
            canvas.drawRoundRect(tempRect, 22f, 22f, shadowPaint)

            brickFillPaint.color = Color.parseColor("#111827")
            brickBorderPaint.color = perk.accentColor
            canvas.drawRoundRect(rect, 22f, 22f, brickFillPaint)

            // Top glossy 3D card edge sheen
            tempRect.set(rect.left + 14f, rect.top + 6f, rect.right - 14f, rect.top + 24f)
            sheenPaint.color = Color.argb(38, 255, 255, 255)
            canvas.drawRoundRect(tempRect, 12f, 12f, sheenPaint)

            canvas.drawRoundRect(rect, 22f, 22f, brickBorderPaint)

            val lvl = upgradeManager.getLevel(perk)
            val label = if (lvl > 0) "${perk.title} (LV.${lvl + 1})" else perk.title
            canvas.drawText(label, rect.left + 32f, rect.top + cardH * 0.42f, hudPaint)

            val maxDescW = rect.width() - 64f
            val prevDescSize = cardDescPaint.textSize
            val rawDescW = cardDescPaint.measureText(perk.description)
            if (rawDescW > maxDescW && rawDescW > 1f) {
                cardDescPaint.textSize = (prevDescSize * (maxDescW / rawDescW)).coerceAtLeast(20f)
            }
            canvas.drawText(perk.description, rect.left + 32f, rect.top + cardH * 0.74f, cardDescPaint)
            cardDescPaint.textSize = prevDescSize
        }

        // "PLAY ON (SAVE FOR LATER)" dismiss pill
        val dismissR = perkDismissRect.height() * 0.5f
        cardFillPaint.color = Color.argb(215, 18, 24, 44)
        canvas.drawRoundRect(perkDismissRect, dismissR, dismissR, cardFillPaint)
        cardBorderPaint.strokeWidth = 2.5f
        cardBorderPaint.color = Color.argb(175, 148, 163, 184)
        canvas.drawRoundRect(perkDismissRect, dismissR, dismissR, cardBorderPaint)

        badgePaint.textSize = 28f
        badgePaint.color = Color.parseColor("#E2E8F0")
        val dismissTy = perkDismissRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText("PLAY ON (SAVE FOR LATER)", perkDismissRect.centerX(), dismissTy, badgePaint)
        badgePaint.textSize = prevBadgeSize
    }

    private fun drawGameOverOverlay(canvas: Canvas) {
        if (gameOverCardRect.width() <= 0f) {
            layoutUpgradeCards()
        }
        // Dim backdrop
        canvas.drawRect(0f, 0f, viewWidth, viewHeight, scrimPaint)

        val card = gameOverCardRect
        val cx = card.centerX()
        val pulse = 0.65f + 0.35f * sin(elapsedTime * 5.2f)

        // 1. Elevated 3D shadow + outer neon aura
        tempRect.set(card.left + 10f, card.top + 16f, card.right + 10f, card.bottom + 16f)
        shadowPaint.color = Color.argb(175, 2, 4, 14)
        canvas.drawRoundRect(tempRect, 30f, 30f, shadowPaint)

        brickGlowPaint.color = Color.argb((80 + 50 * pulse).toInt(), 255, 23, 68)
        canvas.drawRoundRect(card, 30f, 30f, brickGlowPaint)

        // 2. Dark obsidian glass panel + top highlight sheen + crisp border
        cardFillPaint.color = Color.argb(242, 11, 16, 34)
        canvas.drawRoundRect(card, 30f, 30f, cardFillPaint)

        tempRect.set(card.left + 18f, card.top + 8f, card.right - 18f, card.top + 30f)
        sheenPaint.color = Color.argb(40, 255, 255, 255)
        canvas.drawRoundRect(tempRect, 14f, 14f, sheenPaint)

        cardBorderPaint.strokeWidth = 3.5f
        cardBorderPaint.color = Color.parseColor("#FF5252")
        canvas.drawRoundRect(card, 30f, 30f, cardBorderPaint)

        // 3. Header: GAME OVER + optional NEW HIGH SCORE badge
        val prevHudSize = hudPaint.textSize
        val prevHudColor = hudPaint.color
        val prevBadgeSize = badgePaint.textSize
        val prevBadgeColor = badgePaint.color

        hudPaint.textSize = 56f
        hudPaint.color = Color.parseColor("#FF5252")
        val header = "GAME OVER"
        val headerY = card.top + card.height() * 0.105f
        canvas.drawText(header, cx - hudPaint.measureText(header) * 0.5f, headerY, hudPaint)

        if (isNewBestScore && score > 0) {
            badgePaint.textSize = 25f
            badgePaint.color = Color.parseColor("#FFD600")
            canvas.drawText("★ NEW HIGH SCORE ★", cx, headerY + 38f, badgePaint)
        }

        // 4. Final Score display
        badgePaint.textSize = 24f
        badgePaint.color = Color.parseColor("#94A3B8")
        val scoreLabelY = card.top + card.height() * 0.215f
        canvas.drawText("FINAL SCORE", cx, scoreLabelY, badgePaint)

        val formattedScore = ScoreShareFormatter.formatScore(score)
        hudPaint.textSize = 82f
        val maxScoreW = card.width() - 80f
        val rawScoreW = hudPaint.measureText(formattedScore)
        if (rawScoreW > maxScoreW && rawScoreW > 1f) {
            hudPaint.textSize = (82f * (maxScoreW / rawScoreW)).coerceAtLeast(46f)
        }
        hudPaint.color = Color.parseColor("#00F5FF")
        val scoreValY = card.top + card.height() * 0.322f
        canvas.drawText(formattedScore, cx - hudPaint.measureText(formattedScore) * 0.5f, scoreValY, hudPaint)

        // 5. Stats line: Wave & Personal Best
        val statsText = "WAVE $wave   •   BEST ${ScoreShareFormatter.formatScore(bestScore)}"
        badgePaint.textSize = 27f
        badgePaint.color = Color.parseColor("#E2E8F0")
        canvas.drawText(statsText, cx, card.top + card.height() * 0.402f, badgePaint)

        // 5b. Rewarded Video Ad Continuation Button (1 second chance per run)
        val adR = gameOverContinueAdRect.height() * 0.5f
        if (!hasUsedContinueThisRun) {
            val isAdReady = (rewardedAdStatus == RewardedAdStatus.READY || rewardedAdStatus == RewardedAdStatus.IDLE)
            val isAdLoading = (rewardedAdStatus == RewardedAdStatus.LOADING)
            brickGlowPaint.color = if (isAdReady) {
                Color.argb((105 + 80 * pulse).toInt(), 0, 230, 118)
            } else {
                Color.argb((75 + 45 * pulse).toInt(), 255, 193, 7)
            }
            canvas.drawRoundRect(gameOverContinueAdRect, adR, adR, brickGlowPaint)

            sheenPaint.shader = LinearGradient(
                gameOverContinueAdRect.left, gameOverContinueAdRect.top,
                gameOverContinueAdRect.right, gameOverContinueAdRect.bottom,
                if (isAdReady) {
                    intArrayOf(
                        Color.parseColor("#059669"),
                        Color.parseColor("#10B981"),
                        Color.parseColor("#F59E0B"),
                    )
                } else {
                    intArrayOf(
                        Color.parseColor("#B45309"),
                        Color.parseColor("#D97706"),
                        Color.parseColor("#EA580C"),
                    )
                },
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            canvas.drawRoundRect(gameOverContinueAdRect, adR, adR, sheenPaint)
            sheenPaint.shader = null

            tempRect.set(
                gameOverContinueAdRect.left + 16f,
                gameOverContinueAdRect.top + 5f,
                gameOverContinueAdRect.right - 16f,
                gameOverContinueAdRect.top + gameOverContinueAdRect.height() * 0.36f,
            )
            sheenPaint.color = Color.argb(62, 255, 255, 255)
            canvas.drawRoundRect(tempRect, adR * 0.5f, adR * 0.5f, sheenPaint)

            cardBorderPaint.strokeWidth = 3.2f
            cardBorderPaint.color = Color.argb((195 + 60 * pulse).toInt(), 255, 255, 255)
            canvas.drawRoundRect(gameOverContinueAdRect, adR, adR, cardBorderPaint)

            val adLabel = when {
                isAdReady -> "WATCH VIDEO AD • CONTINUE"
                isAdLoading -> "LOADING VIDEO AD..."
                else -> "WATCH VIDEO AD • RETRY"
            }
            badgePaint.textSize = 28f
            val maxAdTextW = gameOverContinueAdRect.width() - 96f
            val rawAdTextW = badgePaint.measureText(adLabel)
            if (rawAdTextW > maxAdTextW && rawAdTextW > 1f) {
                badgePaint.textSize = (28f * (maxAdTextW / rawAdTextW)).coerceAtLeast(20f)
            }
            badgePaint.color = Color.WHITE
            val adTextW = badgePaint.measureText(adLabel)
            val adIconW = 36f
            val adGap = 14f
            val adGroupLeft = gameOverContinueAdRect.centerX() - (adIconW + adGap + adTextW) * 0.5f
            drawVectorVideoAdIcon(canvas, adGroupLeft + adIconW * 0.5f, gameOverContinueAdRect.centerY(), 15f)
            val adTy = gameOverContinueAdRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
            canvas.drawText(adLabel, adGroupLeft + adIconW + adGap + adTextW * 0.5f, adTy, badgePaint)
        } else {
            cardFillPaint.color = Color.argb(145, 20, 26, 44)
            canvas.drawRoundRect(gameOverContinueAdRect, adR, adR, cardFillPaint)
            cardBorderPaint.strokeWidth = 2f
            cardBorderPaint.color = Color.argb(100, 148, 163, 184)
            canvas.drawRoundRect(gameOverContinueAdRect, adR, adR, cardBorderPaint)
            badgePaint.textSize = 25f
            badgePaint.color = Color.parseColor("#94A3B8")
            val usedTy = gameOverContinueAdRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
            canvas.drawText("✓  VIDEO CONTINUE USED THIS RUN", gameOverContinueAdRect.centerX(), usedTy, badgePaint)
        }

        // 6. Social Share Button (cyan -> magenta neon gradient + vector share icon)
        val shareR = gameOverShareRect.height() * 0.5f
        brickGlowPaint.color = Color.argb((80 + 60 * pulse).toInt(), 0, 229, 255)
        canvas.drawRoundRect(gameOverShareRect, shareR, shareR, brickGlowPaint)

        sheenPaint.shader = LinearGradient(
            gameOverShareRect.left, gameOverShareRect.top,
            gameOverShareRect.right, gameOverShareRect.bottom,
            intArrayOf(
                Color.parseColor("#00B8D4"),
                Color.parseColor("#7C3AED"),
                Color.parseColor("#E11D48"),
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(gameOverShareRect, shareR, shareR, sheenPaint)
        sheenPaint.shader = null

        tempRect.set(
            gameOverShareRect.left + 16f,
            gameOverShareRect.top + 5f,
            gameOverShareRect.right - 16f,
            gameOverShareRect.top + gameOverShareRect.height() * 0.36f,
        )
        sheenPaint.color = Color.argb(54, 255, 255, 255)
        canvas.drawRoundRect(tempRect, shareR * 0.5f, shareR * 0.5f, sheenPaint)

        cardBorderPaint.strokeWidth = 2.8f
        cardBorderPaint.color = Color.argb((180 + 60 * pulse).toInt(), 255, 255, 255)
        canvas.drawRoundRect(gameOverShareRect, shareR, shareR, cardBorderPaint)

        // Draw crisp vector 3-node Share Icon + centered label
        val shareLabel = "SHARE SCORE"
        badgePaint.textSize = 31f
        badgePaint.color = Color.WHITE
        val shareTextW = badgePaint.measureText(shareLabel)
        val iconWidth = 32f
        val iconGap = 16f
        val groupLeft = gameOverShareRect.centerX() - (iconWidth + iconGap + shareTextW) * 0.5f
        drawVectorShareIcon(canvas, groupLeft + iconWidth * 0.5f, gameOverShareRect.centerY(), 13f)

        val shareTextX = groupLeft + iconWidth + iconGap + shareTextW * 0.5f
        val shareTy = gameOverShareRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(shareLabel, shareTextX, shareTy, badgePaint)

        // 7. Secondary Play Again Button
        val restartR = gameOverRestartRect.height() * 0.5f
        cardFillPaint.color = Color.argb(220, 18, 28, 52)
        canvas.drawRoundRect(gameOverRestartRect, restartR, restartR, cardFillPaint)
        cardBorderPaint.strokeWidth = 2.6f
        cardBorderPaint.color = Color.parseColor("#00E5FF")
        canvas.drawRoundRect(gameOverRestartRect, restartR, restartR, cardBorderPaint)

        badgePaint.textSize = 29f
        badgePaint.color = Color.parseColor("#E0F2FE")
        val restartTy = gameOverRestartRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText("↻  PLAY AGAIN", gameOverRestartRect.centerX(), restartTy, badgePaint)

        // 8. Full-width HOME button
        val navR = gameOverHomeRect.height() * 0.5f
        cardFillPaint.color = Color.argb(205, 16, 22, 42)
        canvas.drawRoundRect(gameOverHomeRect, navR, navR, cardFillPaint)
        cardBorderPaint.strokeWidth = 2.4f
        cardBorderPaint.color = Color.argb(195, 213, 0, 249)
        canvas.drawRoundRect(gameOverHomeRect, navR, navR, cardBorderPaint)

        val homeLabel = "HOME"
        badgePaint.textSize = 28f
        badgePaint.color = Color.parseColor("#F5D0FE")
        val homeW = badgePaint.measureText(homeLabel)
        val homeGroupLeft = gameOverHomeRect.centerX() - (26f + 14f + homeW) * 0.5f
        drawVectorHomeIcon(canvas, homeGroupLeft + 13f, gameOverHomeRect.centerY(), 11f, Color.parseColor("#F5D0FE"))
        val homeTy = gameOverHomeRect.centerY() - (badgePaint.descent() + badgePaint.ascent()) / 2f
        canvas.drawText(homeLabel, homeGroupLeft + 26f + 14f + homeW * 0.5f, homeTy, badgePaint)

        // Restore shared Paint state
        hudPaint.textSize = prevHudSize
        hudPaint.color = prevHudColor
        badgePaint.textSize = prevBadgeSize
        badgePaint.color = prevBadgeColor
    }

    private fun drawVectorVideoAdIcon(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        tempRect.set(cx - r * 1.05f, cy - r * 0.74f, cx + r * 1.05f, cy + r * 0.74f)
        cardBorderPaint.strokeWidth = 3.0f
        cardBorderPaint.color = Color.WHITE
        canvas.drawRoundRect(tempRect, 5f, 5f, cardBorderPaint)
        drawVectorPlayIcon(canvas, cx + 1f, cy, r * 0.52f, Color.WHITE)
    }

    private fun drawVectorShareIcon(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val leftX = cx - r * 0.72f
        val rightX = cx + r * 0.72f
        val topY = cy - r * 0.72f
        val botY = cy + r * 0.72f

        sparklePaint.color = Color.WHITE
        sparklePaint.strokeWidth = 3.8f
        canvas.drawLine(leftX, cy, rightX, topY, sparklePaint)
        canvas.drawLine(leftX, cy, rightX, botY, sparklePaint)

        particlePaint.color = Color.WHITE
        val nodeR = r * 0.34f
        canvas.drawCircle(leftX, cy, nodeR, particlePaint)
        canvas.drawCircle(rightX, topY, nodeR, particlePaint)
        canvas.drawCircle(rightX, botY, nodeR, particlePaint)
    }

    private fun drawVectorPauseIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        sparklePaint.color = color
        sparklePaint.strokeWidth = r * 0.44f
        val offset = r * 0.44f
        val halfH = r * 0.72f
        canvas.drawLine(cx - offset, cy - halfH, cx - offset, cy + halfH, sparklePaint)
        canvas.drawLine(cx + offset, cy - halfH, cx + offset, cy + halfH, sparklePaint)
    }

    private fun drawVectorPlayIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        playIconPath.reset()
        playIconPath.moveTo(cx - r * 0.58f, cy - r * 0.82f)
        playIconPath.lineTo(cx + r * 0.88f, cy)
        playIconPath.lineTo(cx - r * 0.58f, cy + r * 0.82f)
        playIconPath.close()
        particlePaint.color = color
        canvas.drawPath(playIconPath, particlePaint)
    }

    private fun drawVectorHomeIcon(canvas: Canvas, cx: Float, cy: Float, r: Float, color: Int) {
        sparklePaint.color = color
        sparklePaint.strokeWidth = 3.4f
        val roofTopY = cy - r * 0.85f
        val eaveY = cy - r * 0.05f
        val baseY = cy + r * 0.82f
        val halfRoof = r * 0.95f
        val halfWall = r * 0.64f
        // Roof chevron
        canvas.drawLine(cx - halfRoof, eaveY, cx, roofTopY, sparklePaint)
        canvas.drawLine(cx, roofTopY, cx + halfRoof, eaveY, sparklePaint)
        // House walls + floor
        canvas.drawLine(cx - halfWall, eaveY, cx - halfWall, baseY, sparklePaint)
        canvas.drawLine(cx + halfWall, eaveY, cx + halfWall, baseY, sparklePaint)
        canvas.drawLine(cx - halfWall, baseY, cx + halfWall, baseY, sparklePaint)
    }

    private fun drawAimPreview(canvas: Canvas) {
        val startX = launchX
        val startY = playBottom - 18f
        val dx = cos(aimAngle)
        val dy = sin(aimAngle)

        val waypoints = physics.computeTrajectoryPath(
            startX = startX,
            startY = startY,
            dirX = dx,
            dirY = dy,
            ballRadius = 16f,
            bricks = bricks,
            leftBound = 0f,
            rightBound = viewWidth,
            topBound = playTop,
            bottomBound = playBottom,
            maxPrimaryLength = (viewHeight * 1.15f).coerceAtLeast(900f),
            maxBounceLength = 340f,
        )
        if (waypoints.size < 2) return

        // Brighter when actively dragging, gently pulsing as the initial launching guide before drag
        val idlePulse = 0.62f + 0.22f * sin(elapsedTime * 3.8f)
        val intensity = if (isDragging) 1.0f else idlePulse
        val spacing = 30f
        val marchOffset = (elapsedTime * 115f) % spacing

        val aimC = activeSkin.aimColor
        val aimR = Color.red(aimC)
        val aimG = Color.green(aimC)
        val aimB = Color.blue(aimC)

        for (seg in 0 until waypoints.size - 1) {
            val a = waypoints[seg]
            val b = waypoints[seg + 1]
            val segDx = b.x - a.x
            val segDy = b.y - a.y
            val segLen = hypot(segDx, segDy)
            if (segLen < 1f) continue

            val ux = segDx / segLen
            val uy = segDy / segLen
            val segFade = if (seg == 0) 1.0f else 0.58f

            // Soft continuous laser guide under the marching energy beads
            trailPaint.color = Color.argb((42 * intensity * segFade).toInt().coerceIn(0, 255), aimR, aimG, aimB)
            trailPaint.strokeWidth = if (seg == 0) 8f else 5f
            canvas.drawLine(a.x, a.y, b.x, b.y, trailPaint)

            // Animated marching trajectory beads flowing toward the target
            var d = marchOffset
            while (d < segLen) {
                val t = d / segLen
                val px = a.x + ux * d
                val py = a.y + uy * d
                val tailFade = if (seg == 0) (1f - t * 0.28f) else (1f - t * 0.78f)
                val alpha = (235f * intensity * segFade * tailFade).toInt().coerceIn(0, 255)
                val dotR = (if (seg == 0) 5.2f else 3.8f) * (0.85f + 0.15f * tailFade)

                particlePaint.color = Color.argb((alpha * 0.45f).toInt(), aimR, aimG, aimB)
                canvas.drawCircle(px, py, dotR * 2.1f, particlePaint)
                particlePaint.color = Color.argb(alpha, 245, 252, 255)
                canvas.drawCircle(px, py, dotR, particlePaint)

                d += spacing
            }
        }

        // Glowing target impact reticle at the first predicted wall/brick hit
        val impact = waypoints[1]
        val ringAlpha = (210f * intensity).toInt().coerceIn(0, 255)
        val reticleR = 13f + 3f * sin(elapsedTime * 6f)
        pulseRingPaint.color = Color.argb((ringAlpha * 0.45f).toInt(), aimR, aimG, aimB)
        pulseRingPaint.strokeWidth = 7f
        canvas.drawCircle(impact.x, impact.y, reticleR, pulseRingPaint)
        pulseRingPaint.color = Color.argb(ringAlpha, 255, 255, 255)
        pulseRingPaint.strokeWidth = 2.5f
        canvas.drawCircle(impact.x, impact.y, reticleR, pulseRingPaint)
    }

    private fun spawnParticles(x: Float, y: Float, color: Int, count: Int) {
        for (i in 0 until count) {
            val p = particles[particleCursor]
            particleCursor = (particleCursor + 1) % particles.size
            val angle = Random.nextFloat() * (2f * PI.toFloat())
            val speed = Random.nextFloat() * 350f + 100f
            p.x = x
            p.y = y
            p.vx = cos(angle) * speed
            p.vy = sin(angle) * speed
            p.maxLife = Random.nextFloat() * 0.25f + 0.2f
            p.life = p.maxLife
            p.color = color
            p.size = Random.nextFloat() * 6f + 4f
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action == MotionEvent.ACTION_UP) {
            performClick()
        }
        var sharePayload: QuadSharePayload? = null
        var watchAdRequested = false
        var buyPaidSkinTarget: GameSkin? = null
        var restorePurchasesRequested = false
        var openProfileRequested = false
        var skinChangedPayload: Pair<GameSkin, List<String>>? = null
        var exitAppRequested = false
        synchronized(stateLock) {
            when (state) {
                GameState.HOME -> {
                    if (event.action == MotionEvent.ACTION_DOWN) {
                        if (homeProfileHitRect.contains(event.x, event.y)) {
                            audioHaptics.playWindchime(volume = 0.65f, rate = 1.12f)
                            openProfileRequested = true
                        } else {
                            var tappedSkin = false
                            val freeSkins = GameSkin.FREE_SKINS
                            for (idx in homeSkinCardRects.indices) {
                                val rect = homeSkinCardRects[idx]
                                if (rect.contains(event.x, event.y)) {
                                    selectSkinLocked(freeSkins[idx], rect.centerX(), rect.centerY())
                                    skinChangedPayload = activeSkin to skinUnlockManager.allOwnedStorageKeys()
                                    tappedSkin = true
                                    break
                                }
                            }
                            if (!tappedSkin) {
                                val exitRect = if (hasPausedGame) homeExitBtnRect else homeExitFullBtnRect
                                when {
                                    homeMoreSkinsBtnRect.contains(event.x, event.y) -> {
                                        audioHaptics.playWindchime(volume = 0.72f, rate = 1.18f)
                                        focusedLockedSkin = GameSkin.PAID_SKINS.firstOrNull {
                                            !skinUnlockManager.isUnlocked(it)
                                        }
                                        state = GameState.SKIN_VAULT
                                    }
                                    homePrimaryBtnRect.contains(event.x, event.y) -> {
                                        audioHaptics.playWindchime(volume = 0.75f, rate = 1.15f)
                                        if (hasPausedGame) {
                                            hasPausedGame = false
                                            state = pausedFromState
                                        } else {
                                            resetGameLocked()
                                        }
                                    }
                                    hasPausedGame && homeSecondaryBtnRect.contains(event.x, event.y) -> {
                                        audioHaptics.playWindchime(volume = 0.7f, rate = 1.0f)
                                        resetGameLocked()
                                    }
                                    exitRect.contains(event.x, event.y) -> {
                                        exitAppRequested = true
                                    }
                                }
                            }
                        }
                    }
                }
                GameState.SKIN_VAULT -> {
                    if (event.action == MotionEvent.ACTION_DOWN) {
                        val lockedTarget = focusedLockedSkin?.takeIf { !skinUnlockManager.isUnlocked(it) }
                        when {
                            vaultCloseHitRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.65f, rate = 0.95f)
                                focusedLockedSkin = null
                                state = GameState.HOME
                            }
                            lockedTarget != null && vaultBuyBtnRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.75f, rate = 1.22f)
                                buyPaidSkinTarget = lockedTarget
                            }
                            lockedTarget != null && vaultPreviewSoundBtnRect.contains(event.x, event.y) -> {
                                audioHaptics.playSkinPreview(lockedTarget)
                                spawnParticles(
                                    vaultPreviewSoundBtnRect.centerX(),
                                    vaultPreviewSoundBtnRect.centerY(),
                                    lockedTarget.accentColor,
                                    14,
                                )
                            }
                            lockedTarget == null && vaultRestoreBtnRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.7f, rate = 1.10f)
                                restorePurchasesRequested = true
                            }
                            else -> {
                                val allSkins = GameSkin.entries
                                for (idx in vaultSkinCardRects.indices) {
                                    val rect = vaultSkinCardRects[idx]
                                    if (rect.contains(event.x, event.y)) {
                                        val tapped = allSkins[idx]
                                        if (skinUnlockManager.isUnlocked(tapped)) {
                                            focusedLockedSkin = null
                                            selectSkinLocked(tapped, rect.centerX(), rect.centerY())
                                            skinChangedPayload = activeSkin to skinUnlockManager.allOwnedStorageKeys()
                                        } else {
                                            focusedLockedSkin = tapped
                                            audioHaptics.playSkinPreview(tapped)
                                            spawnParticles(rect.centerX(), rect.centerY(), tapped.accentColor, 14)
                                        }
                                        break
                                    }
                                }
                            }
                        }
                    }
                }
                GameState.PAUSED -> {
                    if (event.action == MotionEvent.ACTION_DOWN) {
                        when {
                            pausePlayRect.contains(event.x, event.y) ||
                                topPauseHitRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.72f, rate = 1.15f)
                                resumeFromPauseLocked()
                            }
                            pauseRestartRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.7f, rate = 1.0f)
                                resetGameLocked()
                            }
                            pauseHomeRect.contains(event.x, event.y) ||
                                topHomeHitRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.65f, rate = 0.92f)
                                goHomeLocked(pauseActiveRun = true)
                            }
                        }
                    }
                }
                GameState.GAME_OVER -> {
                    if (event.action == MotionEvent.ACTION_DOWN && gameOverElapsed >= 0.35f) {
                        when {
                            !hasUsedContinueThisRun && gameOverContinueAdRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.75f, rate = 1.20f)
                                watchAdRequested = true
                            }
                            gameOverShareRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.75f, rate = 1.25f)
                                sharePayload = QuadSharePayload(score, wave, bestScore, isNewBestScore)
                            }
                            gameOverRestartRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.7f, rate = 1.0f)
                                resetGameLocked()
                            }
                            gameOverHomeRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.65f, rate = 0.92f)
                                goHomeLocked(pauseActiveRun = false)
                            }
                        }
                    }
                }
                GameState.CHOOSING_UPGRADE -> {
                    if (event.action == MotionEvent.ACTION_DOWN) {
                        if (topHomeHitRect.contains(event.x, event.y)) {
                            audioHaptics.playWindchime(volume = 0.65f, rate = 0.92f)
                            goHomeLocked(pauseActiveRun = true, overridePausedState = GameState.AIMING)
                        } else {
                            var selectedCard = false
                            upgradeCardRects.forEachIndexed { index, rect ->
                                if (!selectedCard && rect.contains(event.x, event.y) && index < currentUpgradeChoices.size) {
                                    val chosen = currentUpgradeChoices[index]
                                    if (upgradeManager.claimUpgrade(chosen)) {
                                        val newLvl = upgradeManager.getLevel(chosen)
                                        currentUpgradeChoices = if (upgradeManager.hasPendingPerk) {
                                            upgradeManager.rollThreeChoices()
                                        } else {
                                            emptyList()
                                        }
                                        audioHaptics.playMagneticPulse()
                                        spawnParticles(rect.centerX(), rect.centerY(), chosen.accentColor, 18)
                                        showBanner("⚡ ${chosen.title} LV.$newLvl ACTIVATED! ⚡", chosen.accentColor)
                                    }
                                    state = GameState.AIMING
                                    selectedCard = true
                                }
                            }
                            if (!selectedCard) {
                                // Tapping "Play On (Save for Later)" or outside cards dismisses cleanly
                                state = GameState.AIMING
                            }
                        }
                    }
                }
                GameState.SHOOTING -> {
                    if (event.action == MotionEvent.ACTION_DOWN) {
                        when {
                            topPauseHitRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.65f, rate = 0.92f)
                                pauseGameLocked()
                            }
                            topHomeHitRect.contains(event.x, event.y) -> {
                                audioHaptics.playWindchime(volume = 0.65f, rate = 0.92f)
                                goHomeLocked(pauseActiveRun = true)
                            }
                            else -> {
                                val nowMs = System.currentTimeMillis()
                                val isDoubleTap = (nowMs - lastShootTapTimeMs) <= 380L
                                if (isDoubleTap && volleyElapsed >= rushUnlockTimeSec && !isRushingToBottom) {
                                    lastShootTapTimeMs = 0L
                                    triggerRushToBottomLocked()
                                } else {
                                    lastShootTapTimeMs = nowMs
                                    if (!isRushingToBottom &&
                                        pulseCooldown <= 0f &&
                                        pulseChargeManager.consumePulse(score)
                                    ) {
                                        physics.triggerMagneticPulse(balls, bricks, effectiveMaxBallSpeed())
                                        audioHaptics.playMagneticPulse()
                                        screenShake = max(screenShake, 14f)
                                        pulseCooldown = 0.25f
                                        pulseFullFlash = 0f
                                        pulseRingRadius = 40f
                                        pulseRingAlpha = 220
                                    }
                                }
                            }
                        }
                    }
                }
                GameState.AIMING -> {
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            when {
                                topPauseHitRect.contains(event.x, event.y) -> {
                                    audioHaptics.playWindchime(volume = 0.65f, rate = 0.92f)
                                    pauseGameLocked()
                                }
                                topHomeHitRect.contains(event.x, event.y) -> {
                                    audioHaptics.playWindchime(volume = 0.65f, rate = 0.92f)
                                    goHomeLocked(pauseActiveRun = true)
                                }
                                upgradeManager.hasPendingPerk && perkButtonHitRect.contains(event.x, event.y) -> {
                                    isDragging = false
                                    if (currentUpgradeChoices.isEmpty()) {
                                        currentUpgradeChoices = upgradeManager.rollThreeChoices()
                                    }
                                    audioHaptics.playWindchime(volume = 0.7f, rate = 1.15f)
                                    state = GameState.CHOOSING_UPGRADE
                                }
                                else -> {
                                    val dx = event.x - launchX
                                    val dy = event.y - (playBottom - 18f)
                                    if (dy < -40f) {
                                        isDragging = true
                                        aimAngle = atan2(dy, dx).coerceIn(-PI.toFloat() + 0.18f, -0.18f)
                                    }
                                }
                            }
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.x - launchX
                            val dy = event.y - (playBottom - 18f)
                            if (dy < -40f) {
                                isDragging = true
                                aimAngle = atan2(dy, dx).coerceIn(-PI.toFloat() + 0.18f, -0.18f)
                            }
                        }
                        MotionEvent.ACTION_UP -> {
                            if (isDragging) {
                                isDragging = false
                                fireDirX = cos(aimAngle)
                                fireDirY = sin(aimAngle)
                                ballsToLaunch = ballCount
                                launchCooldown = 0f
                                volleyElapsed = 0f
                                isRushingToBottom = false
                                lastShootTapTimeMs = 0L
                                shotAttempts++
                                volleyLaunchedCount = 0
                                if (shotAttempts >= nextFireballAttempt) {
                                    fireballBallIndex = Random.nextInt(ballCount.coerceAtLeast(1))
                                    nextFireballAttempt = shotAttempts + Random.nextInt(15, 21)
                                } else {
                                    fireballBallIndex = -1
                                }
                                audioHaptics.resetCombo()
                                state = GameState.SHOOTING
                            }
                        }
                    }
                }
            }
        }
        if (exitAppRequested) {
            onExitApp?.invoke()
        }
        if (openProfileRequested) {
            onOpenProfile?.invoke()
        }
        if (watchAdRequested) {
            onWatchAdToContinue?.invoke()
        }
        buyPaidSkinTarget?.let { skin ->
            onBuyPaidSkin?.invoke(skin)
        }
        if (restorePurchasesRequested) {
            onRestorePurchases?.invoke()
        }
        skinChangedPayload?.let { (skin, ownedKeys) ->
            onSkinSelectionChanged?.invoke(skin, ownedKeys)
        }
        sharePayload?.let { payload ->
            onShareScore?.invoke(payload.score, payload.wave, payload.bestScore, payload.isNewBest)
        }
        return true
    }

    private class QuadSharePayload(
        val score: Int,
        val wave: Int,
        val bestScore: Int,
        val isNewBest: Boolean,
    )
}
