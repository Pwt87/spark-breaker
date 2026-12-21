package com.yourstudio.neonricochet.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.google.firebase.Timestamp
import com.yourstudio.neonricochet.auth.attemptAutoSignIn
import com.yourstudio.neonricochet.auth.onGoogleSignInClicked
import com.yourstudio.neonricochet.data.GameRunRecord
import com.yourstudio.neonricochet.data.PlayerProfile
import com.yourstudio.neonricochet.model.GameSkin
import com.yourstudio.neonricochet.model.ScoreShareFormatter
import com.yourstudio.neonricochet.model.SkinPricing
import java.text.SimpleDateFormat
import java.util.Locale

private val BgDeep = Color(0xFF060918)
private val BgMid = Color(0xFF101632)
private val CardSurface = Color(0xFF121A34)
private val NeonCyan = Color(0xFF00F5FF)
private val NeonMagenta = Color(0xFFD500F9)
private val GoldAmber = Color(0xFFFBBF24)
private val EmeraldGreen = Color(0xFF10B981)
private val TextMuted = Color(0xFF94A3B8)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onPlayAsGuest: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var isCheckingAutoSignIn by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "hero_pulse")
    val heroPulse by pulseTransition.animateFloat(
        initialValue = 0.86f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_scale",
    )

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingAutoSignIn = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingAutoSignIn = false
            },
            scope = scope,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF030510), Color(0xFF0C122B), BgDeep),
                ),
            )
            .drawBehind {
                val w = size.width
                val h = size.height

                // Atmospheric neon radial glows
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonCyan.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.30f),
                        radius = w * 0.68f * heroPulse,
                    ),
                    radius = w * 0.68f * heroPulse,
                    center = Offset(w * 0.5f, h * 0.30f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(NeonMagenta.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(w * 0.85f, h * 0.66f),
                        radius = w * 0.55f,
                    ),
                    radius = w * 0.55f,
                    center = Offset(w * 0.85f, h * 0.66f),
                )

                // Subtle glowing arcade brick silhouettes & ricochet beam lines
                val brickW = w * 0.14f
                val brickH = brickW * 0.62f
                val corner = CornerRadius(12f, 12f)
                val bricks = listOf(
                    Triple(Offset(w * 0.10f, h * 0.13f), NeonCyan, 0.24f),
                    Triple(Offset(w * 0.74f, h * 0.15f), NeonMagenta, 0.22f),
                    Triple(Offset(w * 0.18f, h * 0.21f), Color(0xFF38BDF8), 0.16f),
                    Triple(Offset(w * 0.68f, h * 0.23f), GoldAmber, 0.16f),
                )
                for ((topLeft, tint, alpha) in bricks) {
                    drawRoundRect(
                        color = tint.copy(alpha = alpha * 0.32f),
                        topLeft = topLeft,
                        size = Size(brickW, brickH),
                        cornerRadius = corner,
                    )
                    drawRoundRect(
                        color = tint.copy(alpha = alpha),
                        topLeft = topLeft,
                        size = Size(brickW, brickH),
                        cornerRadius = corner,
                        style = Stroke(width = 2.2f),
                    )
                }

                // Subtle ricochet trajectory path with impact glow dot
                val startPt = Offset(w * 0.50f, h * 0.54f)
                val bouncePt = Offset(w * 0.16f, h * 0.34f)
                val endPt = Offset(w * 0.82f, h * 0.18f)
                drawLine(
                    color = NeonCyan.copy(alpha = 0.14f),
                    start = startPt,
                    end = bouncePt,
                    strokeWidth = 3f,
                )
                drawLine(
                    color = NeonMagenta.copy(alpha = 0.16f),
                    start = bouncePt,
                    end = endPt,
                    strokeWidth = 3f,
                )
                drawCircle(
                    color = NeonCyan.copy(alpha = 0.45f),
                    radius = 6f,
                    center = bouncePt,
                )
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // Clean Hero Emblem & Title
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Box(
                    modifier = Modifier.size(132.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    // Outer orbital glow ring
                    Box(
                        modifier = Modifier
                            .size((118 * heroPulse).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        NeonCyan.copy(alpha = 0.26f),
                                        NeonMagenta.copy(alpha = 0.12f),
                                        Color.Transparent,
                                    ),
                                ),
                            ),
                    )
                    // Inner crisp glowing ring
                    Surface(
                        modifier = Modifier.size(96.dp),
                        shape = CircleShape,
                        color = Color.Transparent,
                        border = BorderStroke(2.dp, NeonCyan.copy(alpha = 0.65f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(Color.White, NeonCyan, NeonMagenta),
                                    ),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.SportsEsports,
                                contentDescription = stringResource(R.string.app_name),
                                tint = Color(0xFF040714),
                                modifier = Modifier.size(44.dp),
                            )
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SPARK BREAKER",
                        color = Color.White,
                        fontSize = 33.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.4.sp,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .width(88.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(NeonCyan, NeonMagenta),
                                ),
                            ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "AIM  •  RICOCHET  •  PULSE",
                        color = NeonCyan.copy(alpha = 0.82f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            // Clean Action Controls
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFF3F121D),
                        border = BorderStroke(1.dp, Color(0xFFF43F5E)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = Color(0xFFFECDD3),
                            fontSize = 13.sp,
                            modifier = Modifier.padding(12.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            },
                        )
                    },
                    enabled = !isLoading && !isCheckingAutoSignIn,
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonCyan,
                        contentColor = Color(0xFF040714),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("google_sign_in_button"),
                ) {
                    if (isLoading || isCheckingAutoSignIn) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color(0xFF040714),
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (isCheckingAutoSignIn) "Checking account…" else "Signing in…",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.sign_in_with_google),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onPlayAsGuest,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.3.dp, NeonCyan.copy(alpha = 0.35f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = CardSurface.copy(alpha = 0.78f),
                        contentColor = Color.White,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("play_as_guest_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.SportsEsports,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.play_as_guest),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@Composable
fun PlayerProfileOverlay(
    displayName: String,
    email: String?,
    countryCode: String,
    profileState: UiState<PlayerProfile?>,
    runsState: UiState<List<GameRunRecord>>,
    onClose: () -> Unit,
    onRestorePurchases: () -> Unit,
    onSignOut: () -> Unit,
) {
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val priceLabel = SkinPricing.paidTierPriceLabel(countryCode)
    val regionLabel = "Premium Skins • $priceLabel / skin"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9040714))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.5.dp, NeonCyan.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
            ) {
                // Header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(NeonCyan.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = GoldAmber,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!email.isNullOrBlank()) {
                            Text(
                                text = email,
                                color = TextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            text = regionLabel,
                            color = GoldAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("profile_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close profile",
                            tint = Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Cloud career stats grid
                when (profileState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = NeonCyan)
                        }
                    }
                    is UiState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF3F121D),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = profileState.message,
                                color = Color(0xFFFECDD3),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    is UiState.Success -> {
                        val profile = profileState.data ?: PlayerProfile()
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StatTile(
                                    label = "BEST SCORE",
                                    value = ScoreShareFormatter.formatScore(profile.bestScore.toInt()),
                                    accent = NeonCyan,
                                    modifier = Modifier.weight(1f),
                                )
                                StatTile(
                                    label = "BEST WAVE",
                                    value = profile.bestWave.toString(),
                                    accent = GoldAmber,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                StatTile(
                                    label = "GAMES PLAYED",
                                    value = profile.gamesPlayed.toString(),
                                    accent = EmeraldGreen,
                                    modifier = Modifier.weight(1f),
                                )
                                StatTile(
                                    label = "AVG SCORE",
                                    value = ScoreShareFormatter.formatScore(profile.averageScore.toInt()),
                                    accent = NeonMagenta,
                                    modifier = Modifier.weight(1f),
                                )
                                StatTile(
                                    label = "OWNED SKINS",
                                    value = "${profile.ownedSkins.size}/${GameSkin.entries.size}",
                                    accent = Color(0xFF38BDF8),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "RECENT RUN HISTORY",
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Box(modifier = Modifier.weight(1f)) {
                    when (runsState) {
                        is UiState.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = NeonCyan, modifier = Modifier.size(28.dp))
                            }
                        }
                        is UiState.Error -> {
                            Text(
                                text = runsState.message,
                                color = Color(0xFFFCA5A5),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                        is UiState.Success -> {
                            val runs = runsState.data
                            if (runs.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Finish a game run to see your cloud performance log here.",
                                        color = TextMuted,
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 24.dp),
                                    )
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(runs, key = { it.id.ifEmpty { it.hashCode().toString() } }) { run ->
                                        val skin = GameSkin.fromStorageKey(run.skinKey)
                                        val ts = run.createdAt ?: Timestamp.now()
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = Color(0xFF0C1226),
                                            border = BorderStroke(1.dp, Color(skin.accentColor).copy(alpha = 0.3f)),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${ScoreShareFormatter.formatScore(run.score.toInt())} PTS",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 15.sp,
                                                    )
                                                    Text(
                                                        text = "Wave ${run.wave}  •  ${skin.shortLabel}  •  ${dateFormatter.format(ts.toDate())}",
                                                        color = TextMuted,
                                                        fontSize = 12.sp,
                                                    )
                                                }
                                                if (run.usedContinue) {
                                                    Icon(
                                                        imageVector = Icons.Default.Verified,
                                                        contentDescription = "Used continue",
                                                        tint = EmeraldGreen,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                Spacer(modifier = Modifier.height(12.dp))

                // Bottom actions: Restore Purchases & Sign Out
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onRestorePurchases,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, GoldAmber.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldAmber),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("restore_purchases_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Restore",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, Color(0xFFF43F5E).copy(alpha = 0.75f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFDA4AF)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sign Out",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0B1124),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
            )
        }
    }
}

data class GuestRunEntry(
    val id: Long,
    val score: Int,
    val wave: Int,
    val skinKey: String,
    val usedContinue: Boolean,
    val timestampMillis: Long,
)

@Composable
fun GuestProfileOverlay(
    countryCode: String,
    localBestScore: Int,
    localBestWave: Int,
    ownedSkinsCount: Int,
    recentRuns: List<GuestRunEntry>,
    onClose: () -> Unit,
    onRestorePurchases: () -> Unit,
    onSwitchToLoginScreen: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val dateFormatter = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
    val priceLabel = SkinPricing.paidTierPriceLabel(countryCode)
    val regionLabel = "Premium Skins • $priceLabel / skin"

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD9040714))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Card(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = CardSurface),
            border = BorderStroke(1.5.dp, NeonCyan.copy(alpha = 0.45f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(NeonCyan.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.SportsEsports,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guest Player",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "Local device stats only (cloud sync off)",
                            color = TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = regionLabel,
                            color = GoldAmber,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("guest_profile_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close profile",
                            tint = Color.White,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatTile(
                            label = "BEST SCORE",
                            value = ScoreShareFormatter.formatScore(localBestScore),
                            accent = NeonCyan,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = "BEST WAVE",
                            value = localBestWave.toString(),
                            accent = GoldAmber,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StatTile(
                            label = "SESSION RUNS",
                            value = recentRuns.size.toString(),
                            accent = EmeraldGreen,
                            modifier = Modifier.weight(1f),
                        )
                        StatTile(
                            label = "OWNED SKINS",
                            value = "$ownedSkinsCount/${GameSkin.entries.size}",
                            accent = Color(0xFF38BDF8),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Cloud Upgrade CTA inside Guest Profile
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFF0B132B),
                    border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Sign in with Google to back up your scores, run history, and purchased skins.",
                            color = Color(0xFFE2E8F0),
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                        )
                        if (authError != null) {
                            Text(
                                text = authError ?: "",
                                color = Color(0xFFFCA5A5),
                                fontSize = 12.sp,
                            )
                        }
                        Button(
                            onClick = {
                                authError = null
                                isSigningIn = true
                                onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onClose()
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        authError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        isSigningIn = false
                                    },
                                )
                            },
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonCyan,
                                contentColor = Color(0xFF040714),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("guest_sign_in_button"),
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color(0xFF040714),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Signing in…", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.sign_in_with_google),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "RECENT SESSION RUNS",
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Box(modifier = Modifier.weight(1f)) {
                    if (recentRuns.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Finish a game run to see your local session scores here.",
                                color = TextMuted,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 24.dp),
                            )
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(recentRuns, key = { it.id }) { run ->
                                val skin = GameSkin.fromStorageKey(run.skinKey)
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = Color(0xFF0C1226),
                                    border = BorderStroke(1.dp, Color(skin.accentColor).copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${ScoreShareFormatter.formatScore(run.score)} PTS",
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                            )
                                            Text(
                                                text = "Wave ${run.wave}  •  ${skin.shortLabel}  •  ${dateFormatter.format(java.util.Date(run.timestampMillis))}",
                                                color = TextMuted,
                                                fontSize = 12.sp,
                                            )
                                        }
                                        if (run.usedContinue) {
                                            Icon(
                                                imageVector = Icons.Default.Verified,
                                                contentDescription = "Used continue",
                                                tint = EmeraldGreen,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.1f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onRestorePurchases,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, GoldAmber.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldAmber),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("guest_restore_purchases_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Restore",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    OutlinedButton(
                        onClick = onSwitchToLoginScreen,
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = NeonCyan),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("guest_back_to_login_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Login Screen",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
