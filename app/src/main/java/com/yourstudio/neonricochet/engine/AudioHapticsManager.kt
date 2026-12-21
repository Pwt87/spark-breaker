package com.yourstudio.neonricochet.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.R
import com.yourstudio.neonricochet.model.GameSkin
import java.util.concurrent.ConcurrentHashMap

class AudioHapticsManager(context: Context) {

    var soundEnabled = true
    var hapticsEnabled = true
    @Volatile var activeSkin: GameSkin = GameSkin.NEON

    private val appContext = context.applicationContext
    private val poolLock = Any()
    @Volatile private var isReleased = false
    private val soundPool: SoundPool

    private var neonHitSoundId = 0
    private var neonBreakSoundId = 0
    private var neonPulseSoundId = 0
    private var windchimeSoundId = 0
    private val windchimeGain = 0.28f

    private val skinHitIds = ConcurrentHashMap<GameSkin, Int>()
    private val skinBreakIds = ConcurrentHashMap<GameSkin, Int>()
    private val skinPulseIds = ConcurrentHashMap<GameSkin, Int>()

    // Rising C-major pentatonic pitch multipliers
    private val pentatonicRates = floatArrayOf(
        1.00f, 1.122f, 1.260f, 1.498f, 1.682f, 2.00f
    )
    private var comboStep = 0
    private var lastHitTimeMs = 0L

    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        manager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(12)
            .setAudioAttributes(attrs)
            .build()

        neonHitSoundId = soundPool.load(context, R.raw.hit, 1)
        neonBreakSoundId = soundPool.load(context, R.raw.shatter, 1)
        neonPulseSoundId = soundPool.load(context, R.raw.pulse, 1)
        windchimeSoundId = soundPool.load(context, R.raw.windchime, 1)

        preloadSkinSoundsAsync()
    }

    private fun preloadSkinSoundsAsync() {
        val cacheDir = appContext.cacheDir
        Thread({
            for (skin in GameSkin.entries) {
                if (skin == GameSkin.NEON || isReleased) continue
                try {
                    val hitFile = SkinSoundSynthesizer.ensureWavFile(cacheDir, skin, SkinSoundSynthesizer.SoundKind.HIT)
                    val breakFile = SkinSoundSynthesizer.ensureWavFile(cacheDir, skin, SkinSoundSynthesizer.SoundKind.BREAK)
                    val pulseFile = SkinSoundSynthesizer.ensureWavFile(cacheDir, skin, SkinSoundSynthesizer.SoundKind.PULSE)
                    synchronized(poolLock) {
                        if (isReleased) return@Thread
                        if (hitFile != null) skinHitIds[skin] = soundPool.load(hitFile.absolutePath, 1)
                        if (breakFile != null) skinBreakIds[skin] = soundPool.load(breakFile.absolutePath, 1)
                        if (pulseFile != null) skinPulseIds[skin] = soundPool.load(pulseFile.absolutePath, 1)
                    }
                } catch (_: Exception) {
                    // Gracefully fall back to bundled default sounds if cache storage is unavailable
                }
            }
        }, "SkinSfxLoader").apply {
            isDaemon = true
            start()
        }
    }

    private fun currentHitId(skin: GameSkin = activeSkin): Int {
        if (skin == GameSkin.NEON) return neonHitSoundId
        return skinHitIds[skin] ?: neonHitSoundId
    }

    private fun currentBreakId(skin: GameSkin = activeSkin): Int {
        if (skin == GameSkin.NEON) return neonBreakSoundId
        return skinBreakIds[skin] ?: neonBreakSoundId
    }

    private fun currentPulseId(skin: GameSkin = activeSkin): Int {
        if (skin == GameSkin.NEON) return neonPulseSoundId
        return skinPulseIds[skin] ?: neonPulseSoundId
    }

    fun playSkinPreview(skin: GameSkin) {
        if (soundEnabled && !isReleased) {
            synchronized(poolLock) {
                if (isReleased) return
                when (skin) {
                    GameSkin.NEON -> {
                        if (windchimeSoundId != 0) {
                            val v = 0.80f * windchimeGain
                            soundPool.play(windchimeSoundId, v, v, 2, 0, 1.12f)
                        }
                        if (neonHitSoundId != 0) soundPool.play(neonHitSoundId, 0.55f, 0.55f, 1, 0, 1.0f)
                    }
                    GameSkin.GLASS, GameSkin.DIAMOND -> {
                        val brk = currentBreakId(skin)
                        val hit = currentHitId(skin)
                        if (brk != 0) soundPool.play(brk, 0.92f, 0.92f, 2, 0, 1.0f)
                        if (hit != 0) soundPool.play(hit, 0.55f, 0.55f, 1, 0, 1.12f)
                    }
                    GameSkin.WOOD,
                    GameSkin.WATER_BALLOON,
                    GameSkin.AIR_BALLOON,
                    GameSkin.HOT_LAVA,
                    GameSkin.CHARCOAL,
                    GameSkin.PLANT_LEAF,
                    GameSkin.FIRE,
                    GameSkin.CHURCH_BELL -> {
                        val brk = currentBreakId(skin)
                        if (brk != 0) soundPool.play(brk, 0.95f, 0.95f, 2, 0, 1.0f)
                    }
                }
            }
        }
        vibrateTick(durationMs = 14L, amplitude = 110)
    }

    fun playBrickHit(destroyed: Boolean) {
        val now = System.currentTimeMillis()
        // Reset musical scale if more than 450ms since last hit
        comboStep = if (now - lastHitTimeMs < 450L) {
            (comboStep + 1).coerceAtMost(pentatonicRates.lastIndex)
        } else {
            0
        }
        lastHitTimeMs = now

        if (soundEnabled && !isReleased) {
            val skin = activeSkin
            val baseRate = pentatonicRates[comboStep]
            // Subtle pitch scaling keeps organic/acoustic skins authentic while preserving musical rise
            val rate = when (skin) {
                GameSkin.NEON -> baseRate
                GameSkin.GLASS, GameSkin.DIAMOND -> (0.94f + (baseRate - 1.0f) * 0.48f).coerceIn(0.85f, 1.48f)
                GameSkin.WOOD -> (0.92f + (baseRate - 1.0f) * 0.55f).coerceIn(0.85f, 1.55f)
                GameSkin.WATER_BALLOON -> (0.95f + (baseRate - 1.0f) * 0.42f).coerceIn(0.88f, 1.42f)
                GameSkin.AIR_BALLOON -> (0.94f + (baseRate - 1.0f) * 0.40f).coerceIn(0.88f, 1.40f)
                GameSkin.HOT_LAVA, GameSkin.FIRE -> (0.88f + (baseRate - 1.0f) * 0.35f).coerceIn(0.82f, 1.28f)
                GameSkin.CHARCOAL -> (0.90f + (baseRate - 1.0f) * 0.36f).coerceIn(0.84f, 1.32f)
                GameSkin.PLANT_LEAF -> (0.92f + (baseRate - 1.0f) * 0.45f).coerceIn(0.86f, 1.45f)
                GameSkin.CHURCH_BELL -> (0.88f + (baseRate - 1.0f) * 0.52f).coerceIn(0.84f, 1.50f)
            }
            val hitId = currentHitId(skin)
            val breakId = currentBreakId(skin)
            synchronized(poolLock) {
                if (isReleased) return
                if (destroyed && breakId != 0) {
                    soundPool.play(breakId, 0.90f, 0.90f, 1, 0, rate)
                    if (skin == GameSkin.NEON && windchimeSoundId != 0) {
                        val v = 0.32f * windchimeGain
                        soundPool.play(windchimeSoundId, v, v, 1, 0, rate)
                    }
                } else if (hitId != 0) {
                    soundPool.play(hitId, 0.68f, 0.68f, 1, 0, rate)
                }
            }
        }

        if (destroyed) vibrateTick(durationMs = 12L, amplitude = 90)
    }

    fun playWindchime(volume: Float = 0.75f, rate: Float = 1.0f) {
        if (soundEnabled && !isReleased && windchimeSoundId != 0) {
            val clampedRate = rate.coerceIn(0.5f, 2.0f)
            val scaledVol = (volume * windchimeGain).coerceIn(0f, 1f)
            synchronized(poolLock) {
                if (!isReleased) {
                    soundPool.play(windchimeSoundId, scaledVol, scaledVol, 2, 0, clampedRate)
                }
            }
        }
    }

    fun playMagneticPulse() {
        if (soundEnabled && !isReleased) {
            val pulseId = currentPulseId()
            synchronized(poolLock) {
                if (!isReleased && pulseId != 0) {
                    soundPool.play(pulseId, 1.0f, 1.0f, 2, 0, 1.0f)
                }
            }
        }
        vibrateTick(durationMs = 28L, amplitude = 180)
    }

    fun playPrismExplosion() {
        if (soundEnabled && !isReleased) {
            val pulseId = currentPulseId()
            val breakId = currentBreakId()
            synchronized(poolLock) {
                if (isReleased) return
                if (pulseId != 0) {
                    soundPool.play(pulseId, 1.0f, 1.0f, 3, 0, 0.88f)
                }
                if (breakId != 0) {
                    soundPool.play(breakId, 1.0f, 1.0f, 3, 0, 1.12f)
                }
                if (windchimeSoundId != 0) {
                    val v = 0.75f * windchimeGain
                    soundPool.play(windchimeSoundId, v, v, 2, 0, 1.26f)
                }
            }
        }
        vibrateTick(durationMs = 45L, amplitude = 240)
    }

    fun playFireballIgnite() {
        if (soundEnabled && !isReleased) {
            val pulseId = currentPulseId()
            val breakId = currentBreakId()
            synchronized(poolLock) {
                if (isReleased) return
                if (pulseId != 0) {
                    soundPool.play(pulseId, 0.95f, 0.95f, 3, 0, 1.25f)
                }
                if (breakId != 0) {
                    soundPool.play(breakId, 0.75f, 0.75f, 2, 0, 0.82f)
                }
            }
        }
        vibrateTick(durationMs = 32L, amplitude = 210)
    }

    fun playVoidDrainAlert() {
        if (soundEnabled && !isReleased) {
            synchronized(poolLock) {
                if (isReleased) return
                if (neonPulseSoundId != 0) {
                    soundPool.play(neonPulseSoundId, 0.90f, 0.90f, 3, 0, 0.58f)
                }
                if (windchimeSoundId != 0) {
                    val v = 0.55f * windchimeGain
                    soundPool.play(windchimeSoundId, v, v, 2, 0, 0.62f)
                }
            }
        }
        vibrateTick(durationMs = 40L, amplitude = 190)
    }

    fun resetCombo() {
        comboStep = 0
    }

    private fun vibrateTick(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled || vibrator == null || !vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(durationMs)
        }
    }

    fun release() {
        synchronized(poolLock) {
            if (!isReleased) {
                isReleased = true
                soundPool.release()
            }
        }
    }
}
