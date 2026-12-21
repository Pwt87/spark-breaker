package com.yourstudio.neonricochet

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.yourstudio.neonricochet.auth.authStateFlow
import com.yourstudio.neonricochet.auth.signOutFromGoogle
import com.yourstudio.neonricochet.billing.SkinBillingManager
import com.yourstudio.neonricochet.data.PlayerPerformanceRepository
import com.yourstudio.neonricochet.engine.GameView
import com.yourstudio.neonricochet.engine.RewardedAdManager
import com.yourstudio.neonricochet.model.ScoreShareFormatter
import com.yourstudio.neonricochet.model.SkinPricing
import com.yourstudio.neonricochet.ui.AuthScreen
import com.yourstudio.neonricochet.ui.GuestProfileOverlay
import com.yourstudio.neonricochet.ui.GuestRunEntry
import com.yourstudio.neonricochet.ui.PlayerProfileOverlay
import com.yourstudio.neonricochet.ui.PlayerPerformanceViewModel
import com.yourstudio.neonricochet.ui.UiState

private val NeonRicochetDarkScheme = darkColorScheme(
    primary = Color(0xFF00F5FF),
    onPrimary = Color(0xFF040714),
    secondary = Color(0xFFD500F9),
    tertiary = Color(0xFFFBBF24),
    background = Color(0xFF060918),
    surface = Color(0xFF121A34),
)

class MainActivity : AppCompatActivity() {

    private lateinit var rewardedAdManager: RewardedAdManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Immersive fullscreen for gameplay
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        rewardedAdManager = RewardedAdManager(this)

        setContent {
            MaterialTheme(colorScheme = NeonRicochetDarkScheme) {
                AppContent()
            }
        }
    }

    @Composable
    private fun AppContent() {
        val currentUser by Firebase.auth.authStateFlow()
            .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
        val countryCode = remember { SkinPricing.detectCountryCode(applicationContext) }
        var isGuestMode by rememberSaveable { mutableStateOf(false) }

        LaunchedEffect(currentUser) {
            if (currentUser != null) {
                isGuestMode = false
            }
        }

        when {
            currentUser != null -> {
                val uid = currentUser!!.uid
                val displayName = currentUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: currentUser?.email?.substringBefore("@")
                    ?: "Player"
                val email = currentUser?.email

                key(uid) {
                    AuthenticatedGameSession(
                        uid = uid,
                        displayName = displayName,
                        email = email,
                        countryCode = countryCode,
                    )
                }
            }
            isGuestMode -> {
                GuestGameSession(
                    countryCode = countryCode,
                    onExitGuestToAuth = { isGuestMode = false },
                )
            }
            else -> {
                AuthScreen(
                    onAuthSuccess = {
                        isGuestMode = false
                    },
                    onPlayAsGuest = {
                        isGuestMode = true
                    },
                )
            }
        }
    }

    @Composable
    private fun GuestGameSession(
        countryCode: String,
        onExitGuestToAuth: () -> Unit,
    ) {
        val lifecycleOwner = LocalLifecycleOwner.current
        var showProfileOverlay by remember { mutableStateOf(false) }
        val sessionRuns = remember { mutableStateListOf<GuestRunEntry>() }
        var runCounter by remember { mutableStateOf(0L) }

        val gameView = remember {
            GameView(this).apply {
                setSignedInPlayerName("GUEST")
            }
        }

        val billingManager = remember {
            SkinBillingManager(
                context = this,
                onPurchasesOwned = { ownedSkins ->
                    runOnUiThread {
                        gameView.grantPurchasedSkins(ownedSkins, equipFirst = true)
                    }
                },
                onPricesLoaded = { prices ->
                    runOnUiThread {
                        gameView.applyStorePrices(prices)
                    }
                },
                onMessage = { message ->
                    runOnUiThread {
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }

        DisposableEffect(gameView, billingManager) {
            gameView.setRewardedAdStatus(rewardedAdManager.status)
            rewardedAdManager.onStatusChanged = { status ->
                gameView.setRewardedAdStatus(status)
            }
            gameView.onShareScore = { score, wave, bestScore, isNewBest ->
                shareScoreToSocialMedia(score, wave, bestScore, isNewBest)
            }
            gameView.onGameOverDismissed = {
                rewardedAdManager.cancelPendingShow()
            }
            gameView.onWatchAdToContinue = {
                rewardedAdManager.showContinueAd(
                    activity = this@MainActivity,
                    onRewardEarned = {
                        gameView.continueAfterRewardedAd()
                    },
                    onDismissedWithoutReward = {
                        Toast.makeText(
                            this@MainActivity,
                            getString(R.string.rewarded_ad_closed_early),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onUnavailable = { wasLoading ->
                        val msgRes = if (wasLoading) {
                            R.string.rewarded_ad_loading
                        } else {
                            R.string.rewarded_ad_unavailable
                        }
                        Toast.makeText(this@MainActivity, getString(msgRes), Toast.LENGTH_SHORT).show()
                    },
                )
            }
            gameView.onBuyPaidSkin = { skin ->
                billingManager.launchPurchase(this@MainActivity, skin)
            }
            gameView.onRestorePurchases = {
                billingManager.restorePurchases()
            }
            gameView.onOpenProfile = {
                showProfileOverlay = true
            }
            gameView.onSkinSelectionChanged = null
            gameView.onRunCompleted = { score, wave, _, skin, usedContinue, _ ->
                runCounter += 1L
                sessionRuns.add(
                    0,
                    GuestRunEntry(
                        id = runCounter,
                        score = score,
                        wave = wave,
                        skinKey = skin.storageKey,
                        usedContinue = usedContinue,
                        timestampMillis = System.currentTimeMillis(),
                    ),
                )
                if (sessionRuns.size > 20) {
                    sessionRuns.removeAt(sessionRuns.lastIndex)
                }
            }
            gameView.onExitApp = {
                finish()
            }

            billingManager.startConnection()

            onDispose {
                rewardedAdManager.cancelPendingShow()
                rewardedAdManager.onStatusChanged = null
                billingManager.endConnection()
                gameView.pauseLoop()
            }
        }

        DisposableEffect(lifecycleOwner, gameView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> gameView.resumeLoop()
                    Lifecycle.Event.ON_PAUSE -> {
                        rewardedAdManager.cancelPendingShow()
                        gameView.pauseLoop()
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        BackHandler(enabled = showProfileOverlay) {
            showProfileOverlay = false
        }
        BackHandler(enabled = !showProfileOverlay) {
            if (!gameView.handleBackNavigation()) {
                finish()
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { gameView },
                modifier = Modifier.fillMaxSize(),
            )

            if (showProfileOverlay) {
                GuestProfileOverlay(
                    countryCode = countryCode,
                    localBestScore = gameView.getLocalBestScore(),
                    localBestWave = gameView.getLocalBestWave(),
                    ownedSkinsCount = gameView.getOwnedSkinKeys().size,
                    recentRuns = sessionRuns.toList(),
                    onClose = { showProfileOverlay = false },
                    onRestorePurchases = { billingManager.restorePurchases() },
                    onSwitchToLoginScreen = {
                        showProfileOverlay = false
                        onExitGuestToAuth()
                    },
                )
            }
        }
    }

    @Composable
    private fun AuthenticatedGameSession(
        uid: String,
        displayName: String,
        email: String?,
        countryCode: String,
    ) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }

        val viewModel: PlayerPerformanceViewModel = viewModel(
            key = uid,
            factory = viewModelFactory {
                initializer {
                    val databaseId = context.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(FirebaseApp.getInstance(), databaseId)
                    val repo = PlayerPerformanceRepository(db, Firebase.auth)
                    PlayerPerformanceViewModel(
                        repository = repo,
                        currentUserId = uid,
                        displayName = displayName,
                        countryCode = countryCode,
                    )
                }
            },
        )

        val profileState by viewModel.profileState.collectAsStateWithLifecycle()
        val runsState by viewModel.recentRunsState.collectAsStateWithLifecycle()
        val syncMessage by viewModel.syncMessage.collectAsStateWithLifecycle()

        var showProfileOverlay by remember { mutableStateOf(false) }

        val gameView = remember(uid) {
            GameView(this).apply {
                setSignedInPlayerName(displayName)
            }
        }

        val billingManager = remember(uid) {
            SkinBillingManager(
                context = this,
                onPurchasesOwned = { ownedSkins ->
                    runOnUiThread {
                        gameView.grantPurchasedSkins(ownedSkins, equipFirst = true)
                    }
                },
                onPricesLoaded = { prices ->
                    runOnUiThread {
                        gameView.applyStorePrices(prices)
                    }
                },
                onMessage = { message ->
                    runOnUiThread {
                        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                    }
                },
            )
        }

        // Wire callbacks + Play Billing + Rewarded Ad lifecycle
        DisposableEffect(uid, gameView, billingManager) {
            gameView.setRewardedAdStatus(rewardedAdManager.status)
            rewardedAdManager.onStatusChanged = { status ->
                gameView.setRewardedAdStatus(status)
            }
            gameView.onShareScore = { score, wave, bestScore, isNewBest ->
                shareScoreToSocialMedia(score, wave, bestScore, isNewBest)
            }
            gameView.onGameOverDismissed = {
                rewardedAdManager.cancelPendingShow()
            }
            gameView.onWatchAdToContinue = {
                rewardedAdManager.showContinueAd(
                    activity = this@MainActivity,
                    onRewardEarned = {
                        gameView.continueAfterRewardedAd()
                    },
                    onDismissedWithoutReward = {
                        Toast.makeText(
                            this@MainActivity,
                            getString(R.string.rewarded_ad_closed_early),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onUnavailable = { wasLoading ->
                        val msgRes = if (wasLoading) {
                            R.string.rewarded_ad_loading
                        } else {
                            R.string.rewarded_ad_unavailable
                        }
                        Toast.makeText(this@MainActivity, getString(msgRes), Toast.LENGTH_SHORT).show()
                    },
                )
            }
            gameView.onBuyPaidSkin = { skin ->
                billingManager.launchPurchase(this@MainActivity, skin)
            }
            gameView.onRestorePurchases = {
                billingManager.restorePurchases()
            }
            gameView.onOpenProfile = {
                showProfileOverlay = true
            }
            gameView.onSkinSelectionChanged = { selectedSkin, ownedKeys ->
                viewModel.syncSkins(selectedSkin.storageKey, ownedKeys)
            }
            gameView.onRunCompleted = { score, wave, maxBalls, skin, usedContinue, ownedKeys ->
                viewModel.recordRun(
                    score = score,
                    wave = wave,
                    maxBalls = maxBalls,
                    skinKey = skin.storageKey,
                    usedContinue = usedContinue,
                    ownedSkinKeys = ownedKeys,
                )
            }
            gameView.onExitApp = {
                finish()
            }

            billingManager.startConnection()

            onDispose {
                rewardedAdManager.cancelPendingShow()
                rewardedAdManager.onStatusChanged = null
                billingManager.endConnection()
                gameView.pauseLoop()
            }
        }

        // Pause/Resume GameView Choreographer loop with Activity lifecycle
        DisposableEffect(lifecycleOwner, gameView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> gameView.resumeLoop()
                    Lifecycle.Event.ON_PAUSE -> {
                        rewardedAdManager.cancelPendingShow()
                        gameView.pauseLoop()
                    }
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }

        // Initialize or merge user's Firestore profile once signed in
        LaunchedEffect(uid) {
            viewModel.initializeProfile(
                localBestScore = gameView.getLocalBestScore(),
                localBestWave = gameView.getLocalBestWave(),
                selectedSkinKey = gameView.getSelectedSkinKey(),
                ownedSkinKeys = gameView.getOwnedSkinKeys(),
            )
        }

        // Apply cloud performance & owned skins to GameView whenever Firestore updates
        LaunchedEffect(profileState) {
            val profile = (profileState as? UiState.Success)?.data ?: return@LaunchedEffect
            gameView.applyCloudProfile(
                cloudBestScore = profile.bestScore.toInt(),
                cloudBestWave = profile.bestWave.toInt(),
                cloudOwnedSkinKeys = profile.ownedSkins,
                cloudSelectedSkinKey = profile.selectedSkin,
                cloudDisplayName = profile.displayName,
            )
        }

        // Show subtle cloud sync messages if any
        LaunchedEffect(syncMessage) {
            val msg = syncMessage ?: return@LaunchedEffect
            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearSyncMessage()
        }

        // Back button closes Profile overlay first, otherwise delegates to GameView
        BackHandler(enabled = showProfileOverlay) {
            showProfileOverlay = false
        }
        BackHandler(enabled = !showProfileOverlay) {
            if (!gameView.handleBackNavigation()) {
                finish()
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { gameView },
                modifier = Modifier.fillMaxSize(),
            )

            if (showProfileOverlay) {
                PlayerProfileOverlay(
                    displayName = displayName,
                    email = email,
                    countryCode = countryCode,
                    profileState = profileState,
                    runsState = runsState,
                    onClose = { showProfileOverlay = false },
                    onRestorePurchases = { billingManager.restorePurchases() },
                    onSignOut = {
                        showProfileOverlay = false
                        gameView.resetAccountSession()
                        signOutFromGoogle(
                            credentialManager = credentialManager,
                            scope = scope,
                        )
                    },
                )
            }
        }
    }

    private fun shareScoreToSocialMedia(
        score: Int,
        wave: Int,
        bestScore: Int,
        isNewBest: Boolean,
    ) {
        val shareText = ScoreShareFormatter.buildShareText(
            score = score,
            wave = wave,
            bestScore = bestScore,
            isNewBest = isNewBest,
        )
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.share_score_subject))
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(
            sendIntent,
            getString(R.string.share_score_chooser_title),
        )
        try {
            startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, getString(R.string.share_score_no_app), Toast.LENGTH_SHORT).show()
        }
    }
}
