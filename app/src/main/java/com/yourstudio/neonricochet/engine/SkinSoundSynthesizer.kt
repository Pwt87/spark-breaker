package com.yourstudio.neonricochet.engine

import com.yourstudio.neonricochet.model.GameSkin
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.*
import kotlin.random.Random

/**
 * Pure-Kotlin procedural PCM WAV synthesizer for themed skin sound effects
 * (Wooden knocks/splinters, Glass clinks/shattering, Water Balloon bloops/splashes,
 * Air Balloon boings/pops, and Hot Lava thuds/magma sizzles).
 *
 * Writes compact 22050Hz 16-bit mono WAV files into the app cache directory so
 * SoundPool can load and pitch-shift them with ultra-low latency and zero APK bloat.
 */
object SkinSoundSynthesizer {

    const val SAMPLE_RATE = 22050
    private const val CACHE_DIR_NAME = "skin_sfx_v2"

    enum class SoundKind(val suffix: String) {
        HIT("hit"),
        BREAK("break"),
        PULSE("pulse"),
    }

    fun ensureWavFile(cacheDir: File, skin: GameSkin, kind: SoundKind): File? {
        if (skin == GameSkin.NEON) return null
        val dir = File(cacheDir, CACHE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        val outFile = File(dir, "${skin.storageKey}_${kind.suffix}.wav")
        if (outFile.exists() && outFile.length() > 44L) {
            return outFile
        }
        val wavBytes = synthesizeWavBytes(skin, kind)
        FileOutputStream(outFile).use { it.write(wavBytes) }
        return outFile
    }

    fun synthesizeWavBytes(skin: GameSkin, kind: SoundKind): ByteArray {
        val samples = when (skin) {
            GameSkin.WOOD -> when (kind) {
                SoundKind.HIT -> synthWoodHit()
                SoundKind.BREAK -> synthWoodBreak()
                SoundKind.PULSE -> synthWoodPulse()
            }
            GameSkin.GLASS -> when (kind) {
                SoundKind.HIT -> synthGlassHit()
                SoundKind.BREAK -> synthGlassBreak()
                SoundKind.PULSE -> synthGlassPulse()
            }
            GameSkin.WATER_BALLOON -> when (kind) {
                SoundKind.HIT -> synthWaterHit()
                SoundKind.BREAK -> synthWaterBreak()
                SoundKind.PULSE -> synthWaterPulse()
            }
            GameSkin.AIR_BALLOON -> when (kind) {
                SoundKind.HIT -> synthAirHit()
                SoundKind.BREAK -> synthAirBreak()
                SoundKind.PULSE -> synthAirPulse()
            }
            GameSkin.HOT_LAVA -> when (kind) {
                SoundKind.HIT -> synthLavaHit()
                SoundKind.BREAK -> synthLavaBreak()
                SoundKind.PULSE -> synthLavaPulse()
            }
            GameSkin.DIAMOND -> when (kind) {
                SoundKind.HIT -> synthDiamondHit()
                SoundKind.BREAK -> synthDiamondBreak()
                SoundKind.PULSE -> synthDiamondPulse()
            }
            GameSkin.CHARCOAL -> when (kind) {
                SoundKind.HIT -> synthCharcoalHit()
                SoundKind.BREAK -> synthCharcoalBreak()
                SoundKind.PULSE -> synthCharcoalPulse()
            }
            GameSkin.PLANT_LEAF -> when (kind) {
                SoundKind.HIT -> synthLeafHit()
                SoundKind.BREAK -> synthLeafBreak()
                SoundKind.PULSE -> synthLeafPulse()
            }
            GameSkin.FIRE -> when (kind) {
                SoundKind.HIT -> synthFireHit()
                SoundKind.BREAK -> synthFireBreak()
                SoundKind.PULSE -> synthFirePulse()
            }
            GameSkin.CHURCH_BELL -> when (kind) {
                SoundKind.HIT -> synthBellHit()
                SoundKind.BREAK -> synthBellBreak()
                SoundKind.PULSE -> synthBellPulse()
            }
            GameSkin.NEON -> synthWoodHit() // Fallback; NEON uses bundled R.raw assets
        }
        return encodePcm16Wav(samples, SAMPLE_RATE)
    }

    // -------------------------------------------------------------------------
    // 1. WOODEN STYLE: hollow hardwood knock, timber splinter break, log boom
    // -------------------------------------------------------------------------
    private fun synthWoodHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.11f).toInt()
        val out = FloatArray(n)
        val rng = Random(101)
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val bodyEnv = exp(-t * 42f)
            val clickEnv = exp(-t * 240f)
            // Hollow marimba / oak block resonant formants
            val f1 = 410f * (1f + 0.14f * exp(-t * 95f))
            val f2 = 860f
            val f3 = 1340f
            val tone = 0.62f * sin(2f * PI.toFloat() * f1 * t) +
                0.28f * sin(2f * PI.toFloat() * f2 * t) * exp(-t * 18f) +
                0.15f * sin(2f * PI.toFloat() * f3 * t) * exp(-t * 35f)
            val noise = (rng.nextFloat() * 2f - 1f)
            lp = lp * 0.65f + noise * 0.35f
            out[i] = tone * bodyEnv * 0.85f + lp * clickEnv * 0.45f
        }
        return normalizeToShorts(out, peak = 0.92f)
    }

    private fun synthWoodBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.24f).toInt()
        val out = FloatArray(n)
        val rng = Random(102)
        val tapTimes = floatArrayOf(0f, 0.026f, 0.058f, 0.095f)
        val tapFreqs = floatArrayOf(340f, 520f, 430f, 610f)
        var hpPrev = 0f
        var prevNoise = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            var acc = 0f
            // Staggered woody clatter + hollow timber fracture
            for (k in tapTimes.indices) {
                val dt = t - tapTimes[k]
                if (dt >= 0f) {
                    val env = exp(-dt * (46f + k * 8f))
                    val f = tapFreqs[k]
                    acc += env * (0.55f * sin(2f * PI.toFloat() * f * dt) +
                        0.28f * sin(2f * PI.toFloat() * f * 2.15f * dt)) * (1f - k * 0.16f)
                }
            }
            // Dry splinter crackle burst
            val raw = rng.nextFloat() * 2f - 1f
            hpPrev = 0.72f * (hpPrev + raw - prevNoise)
            prevNoise = raw
            val crackEnv = exp(-t * 28f) * (0.6f + 0.4f * sin(t * 290f))
            acc += hpPrev * crackEnv * 0.55f
            out[i] = acc
        }
        return normalizeToShorts(out, peak = 0.94f)
    }

    private fun synthWoodPulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.34f).toInt()
        val out = FloatArray(n)
        var phase = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 105f + 125f * exp(-t * 14f)
            phase += 2f * PI.toFloat() * freq / SAMPLE_RATE
            val env = exp(-t * 9.5f) * (1f - exp(-t * 180f))
            val overtone = sin(phase * 2.75f) * exp(-t * 24f) * 0.32f
            out[i] = (sin(phase) * 0.78f + overtone) * env
        }
        return normalizeToShorts(out, peak = 0.92f)
    }

    // -------------------------------------------------------------------------
    // 2. GLASS STYLE: crisp crystal ping, unmistakable glass shattering cascade
    // -------------------------------------------------------------------------
    private fun synthGlassHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.17f).toInt()
        val out = FloatArray(n)
        val rng = Random(201)
        val partials = floatArrayOf(2180f, 3490f, 5210f, 6720f)
        val amps = floatArrayOf(0.55f, 0.36f, 0.24f, 0.14f)
        val decays = floatArrayOf(22f, 28f, 38f, 52f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            var acc = 0f
            for (k in partials.indices) {
                acc += amps[k] * sin(2f * PI.toFloat() * partials[k] * t) * exp(-t * decays[k])
            }
            // Crisp sharp attack click
            val attack = (rng.nextFloat() * 2f - 1f) * exp(-t * 380f) * 0.35f
            out[i] = acc + attack
        }
        return normalizeToShorts(out, peak = 0.88f)
    }

    private fun synthGlassBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.36f).toInt()
        val out = FloatArray(n)
        val rng = Random(202)
        // 16 scattered falling glass shards tinkering at bright inharmonic crystal pitches
        val shardCount = 16
        val shardStarts = FloatArray(shardCount) { idx ->
            if (idx < 4) idx * 0.006f else 0.02f + rng.nextFloat() * 0.19f
        }
        val shardFreqs = FloatArray(shardCount) { 2600f + rng.nextFloat() * 5400f }
        val shardAmps = FloatArray(shardCount) { idx ->
            if (idx < 4) 0.45f else 0.18f + rng.nextFloat() * 0.26f
        }
        var hp = 0f
        var prev = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            var acc = 0f
            for (k in 0 until shardCount) {
                val dt = t - shardStarts[k]
                if (dt >= 0f && dt < 0.14f) {
                    val f = shardFreqs[k]
                    val env = exp(-dt * (28f + (k % 5) * 9f))
                    acc += shardAmps[k] * env * (
                        sin(2f * PI.toFloat() * f * dt) +
                            0.42f * sin(2f * PI.toFloat() * f * 1.41f * dt)
                        )
                }
            }
            // High-frequency crisp shatter burst right at impact
            val white = rng.nextFloat() * 2f - 1f
            hp = 0.84f * (hp + white - prev)
            prev = white
            val shatterNoise = hp * exp(-t * 22f) * 0.85f
            out[i] = acc * 0.65f + shatterNoise
        }
        return normalizeToShorts(out, peak = 0.94f)
    }

    private fun synthGlassPulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.38f).toInt()
        val out = FloatArray(n)
        val chord = floatArrayOf(1046.5f, 1568f, 2093f, 2637f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = (1f - exp(-t * 36f)) * exp(-t * 7.5f)
            val shimmer = 0.85f + 0.15f * sin(2f * PI.toFloat() * 18f * t)
            var acc = 0f
            for (k in chord.indices) {
                acc += sin(2f * PI.toFloat() * chord[k] * t) * (0.45f - k * 0.08f)
            }
            out[i] = acc * env * shimmer
        }
        return normalizeToShorts(out, peak = 0.88f)
    }

    // -------------------------------------------------------------------------
    // 3. WATER BALLOON STYLE: liquid bloop hit, splashy burst break, hydro wave
    // -------------------------------------------------------------------------
    private fun synthWaterHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.14f).toInt()
        val out = FloatArray(n)
        var phase = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            // Classic rising water-droplet / bubble "bloop!" chirp
            val freq = 250f + 560f * (1f - exp(-t * 24f))
            phase += 2f * PI.toFloat() * freq / SAMPLE_RATE
            val env = (1f - exp(-t * 160f)) * exp(-t * 26f)
            // Soft elastic water-balloon membrane bounce underneath
            val wobble = 0.25f * sin(2f * PI.toFloat() * 140f * t) * exp(-t * 32f)
            out[i] = sin(phase) * env * 0.85f + wobble
        }
        return normalizeToShorts(out, peak = 0.92f)
    }

    private fun synthWaterBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.34f).toInt()
        val out = FloatArray(n)
        val rng = Random(302)
        // Multiple rapid bubble bloops during splash
        val dropStarts = floatArrayOf(0.015f, 0.048f, 0.085f, 0.125f, 0.165f, 0.21f)
        val dropBase = floatArrayOf(380f, 520f, 440f, 640f, 510f, 760f)
        val dropPhases = FloatArray(dropStarts.size)
        var bp1 = 0f
        var bp2 = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            // Initial rubber water-balloon snap
            val snap = sin(2f * PI.toFloat() * (190f - t * 2000f).coerceAtLeast(60f) * t) *
                exp(-t * 140f) * 0.65f

            // Bandpass filtered bubbling splash noise
            val white = rng.nextFloat() * 2f - 1f
            bp1 += 0.28f * (white - bp1)
            bp2 += 0.06f * (bp1 - bp2)
            val splashBand = bp1 - bp2
            val rippleMod = 0.72f + 0.28f * sin(2f * PI.toFloat() * 24f * t)
            val splashEnv = (1f - exp(-t * 90f)) * exp(-t * 9.5f)
            var acc = snap + splashBand * splashEnv * rippleMod * 1.45f

            // Cascading water droplets
            for (k in dropStarts.indices) {
                val dt = t - dropStarts[k]
                if (dt >= 0f && dt < 0.085f) {
                    val f = dropBase[k] + 480f * (dt / 0.085f)
                    dropPhases[k] += 2f * PI.toFloat() * f / SAMPLE_RATE
                    val dEnv = (1f - exp(-dt * 180f)) * exp(-dt * 38f)
                    acc += sin(dropPhases[k]) * dEnv * 0.32f
                }
            }
            out[i] = acc
        }
        return normalizeToShorts(out, peak = 0.94f)
    }

    private fun synthWaterPulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.38f).toInt()
        val out = FloatArray(n)
        val rng = Random(303)
        var lp = 0f
        var phase = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val freq = 140f + 360f * sin((t / 0.38f) * PI.toFloat())
            phase += 2f * PI.toFloat() * freq / SAMPLE_RATE
            val noise = rng.nextFloat() * 2f - 1f
            lp = lp * 0.82f + noise * 0.18f
            val env = sin((t / 0.38f) * PI.toFloat()) * exp(-t * 3.5f)
            out[i] = (sin(phase) * 0.55f + lp * 0.85f) * env
        }
        return normalizeToShorts(out, peak = 0.90f)
    }

    // -------------------------------------------------------------------------
    // 4. AIR BALLOON STYLE: hollow elastic boing hit, punchy party POP! break
    // -------------------------------------------------------------------------
    private fun synthAirHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.15f).toInt()
        val out = FloatArray(n)
        var phase = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            // Hollow inflated latex bounce: pitch dips and springs back
            val freq = 230f + 135f * sin(t * 48f) * exp(-t * 18f) - 45f * t
            phase += 2f * PI.toFloat() * freq.coerceAtLeast(90f) / SAMPLE_RATE
            val env = (1f - exp(-t * 170f)) * exp(-t * 21f)
            val hollow = 0.28f * sin(phase * 2.02f) * exp(-t * 30f)
            out[i] = (sin(phase) * 0.82f + hollow) * env
        }
        return normalizeToShorts(out, peak = 0.92f)
    }

    private fun synthAirBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.18f).toInt()
        val out = FloatArray(n)
        val rng = Random(402)
        var phase = 0f
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            // Explosive pressurized POP impulse (first 14ms) + rapid air-burst hiss
            val punchFreq = 260f * exp(-t * 85f) + 52f
            phase += 2f * PI.toFloat() * punchFreq / SAMPLE_RATE
            val punch = sin(phase) * exp(-t * 62f) * 0.95f

            val white = rng.nextFloat() * 2f - 1f
            val crack = white * exp(-t * 145f) * 1.15f

            // Brief escaping air puff right after pop
            lp = lp * 0.58f + white * 0.42f
            val puffEnv = if (t > 0.005f) exp(-(t - 0.005f) * 32f) else 0f
            out[i] = punch + crack + lp * puffEnv * 0.48f
        }
        return normalizeToShorts(out, peak = 0.96f)
    }

    private fun synthAirPulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.34f).toInt()
        val out = FloatArray(n)
        val rng = Random(403)
        var lp = 0f
        var prevLp = 0f
        var phase = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            lp = lp * 0.78f + white * 0.22f
            val airy = lp - prevLp * 0.6f
            prevLp = lp
            val sweepFreq = 320f + 540f * (t / 0.34f)
            phase += 2f * PI.toFloat() * sweepFreq / SAMPLE_RATE
            val env = sin((t / 0.34f) * PI.toFloat())
            out[i] = (airy * 1.1f + sin(phase) * 0.35f) * env
        }
        return normalizeToShorts(out, peak = 0.90f)
    }

    // -------------------------------------------------------------------------
    // 5. HOT LAVA STYLE: sizzling volcanic thud, erupting magma crackle & hiss
    // -------------------------------------------------------------------------
    private fun synthLavaHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.16f).toInt()
        val out = FloatArray(n)
        val rng = Random(501)
        var phase = 0f
        var hp = 0f
        var prev = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            // Heavy volcanic rock thud
            val f = 78f + 95f * exp(-t * 42f)
            phase += 2f * PI.toFloat() * f / SAMPLE_RATE
            val thud = tanh(sin(phase) * 1.6f) * exp(-t * 28f) * 0.80f

            // Hot steam sizzle hiss
            val white = rng.nextFloat() * 2f - 1f
            hp = 0.80f * (hp + white - prev)
            prev = white
            val sizzleEnv = exp(-t * 18f) * (0.75f + 0.25f * sin(t * 220f))
            out[i] = thud + hp * sizzleEnv * 0.62f
        }
        return normalizeToShorts(out, peak = 0.94f)
    }

    private fun synthLavaBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.36f).toInt()
        val out = FloatArray(n)
        val rng = Random(502)
        var phase = 0f
        var hp = 0f
        var prev = 0f
        val popTimes = floatArrayOf(0.02f, 0.065f, 0.115f, 0.17f, 0.23f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            // Deep molten rumble
            val rumbleFreq = 48f + 92f * exp(-t * 14f)
            phase += 2f * PI.toFloat() * rumbleFreq / SAMPLE_RATE
            val rumble = tanh(sin(phase) * 1.9f) * exp(-t * 9.5f) * 0.82f

            // Intense steam & lava hiss
            val white = rng.nextFloat() * 2f - 1f
            hp = 0.82f * (hp + white - prev)
            prev = white
            val hiss = hp * exp(-t * 8.5f) * 0.72f

            // Staggered magma ember pops/crackles
            var crackle = 0f
            for (k in popTimes.indices) {
                val dt = t - popTimes[k]
                if (dt >= 0f && dt < 0.03f) {
                    val f = 220f + k * 90f + 420f * (dt / 0.03f)
                    crackle += sin(2f * PI.toFloat() * f * dt) * exp(-dt * 95f) * 0.35f
                }
            }
            out[i] = rumble + hiss + crackle
        }
        return normalizeToShorts(out, peak = 0.95f)
    }

    private fun synthLavaPulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.40f).toInt()
        val out = FloatArray(n)
        val rng = Random(503)
        var phase = 0f
        var hp = 0f
        var prev = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val f = 46f + 130f * exp(-t * 9f)
            phase += 2f * PI.toFloat() * f / SAMPLE_RATE
            val roar = tanh(sin(phase) * 2.1f) * exp(-t * 6.5f) * 0.82f
            val white = rng.nextFloat() * 2f - 1f
            hp = 0.78f * (hp + white - prev)
            prev = white
            val cinderHiss = hp * sin((t / 0.40f) * PI.toFloat()) * 0.55f
            out[i] = roar + cinderHiss
        }
        return normalizeToShorts(out, peak = 0.94f)
    }

    // -------------------------------------------------------------------------
    // 6. DIAMOND STYLE: sparkling high-Q crystal gemstone pings & prism cascade
    // -------------------------------------------------------------------------
    private fun synthDiamondHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.22f).toInt()
        val out = FloatArray(n)
        val partials = floatArrayOf(3136f, 4698f, 6272f, 7902f)
        val amps = floatArrayOf(0.55f, 0.38f, 0.26f, 0.16f)
        val decays = floatArrayOf(16f, 21f, 28f, 36f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val shimmer = 0.88f + 0.12f * sin(2f * PI.toFloat() * 34f * t)
            var acc = 0f
            for (k in partials.indices) {
                acc += amps[k] * sin(2f * PI.toFloat() * partials[k] * t) * exp(-t * decays[k])
            }
            out[i] = acc * shimmer
        }
        return normalizeToShorts(out, peak = 0.88f)
    }

    private fun synthDiamondBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.40f).toInt()
        val out = FloatArray(n)
        // Dazzling ascending crystalline diamond arpeggio + glittering facets
        val notes = floatArrayOf(2093f, 2637f, 3136f, 4186f, 5274f, 6272f)
        val starts = floatArrayOf(0f, 0.025f, 0.052f, 0.082f, 0.115f, 0.15f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            var acc = 0f
            for (k in notes.indices) {
                val dt = t - starts[k]
                if (dt >= 0f) {
                    val f = notes[k]
                    val env = (1f - exp(-dt * 280f)) * exp(-dt * 15f)
                    acc += env * (0.65f * sin(2f * PI.toFloat() * f * dt) +
                        0.30f * sin(2f * PI.toFloat() * f * 1.5f * dt)) * (0.85f - k * 0.07f)
                }
            }
            out[i] = acc
        }
        return normalizeToShorts(out, peak = 0.90f)
    }

    private fun synthDiamondPulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.42f).toInt()
        val out = FloatArray(n)
        val chord = floatArrayOf(1568f, 2349f, 3136f, 4698f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val env = (1f - exp(-t * 45f)) * exp(-t * 6.5f)
            val sparkle = 0.80f + 0.20f * sin(2f * PI.toFloat() * 26f * t)
            var acc = 0f
            for (k in chord.indices) {
                acc += sin(2f * PI.toFloat() * chord[k] * t) * (0.45f - k * 0.07f)
            }
            out[i] = acc * env * sparkle
        }
        return normalizeToShorts(out, peak = 0.88f)
    }

    // -------------------------------------------------------------------------
    // 7. CHARCOAL STYLE: dry brittle carbon crunch, crumbling briquette crackle
    // -------------------------------------------------------------------------
    private fun synthCharcoalHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.13f).toInt()
        val out = FloatArray(n)
        val rng = Random(701)
        var bp1 = 0f
        var bp2 = 0f
        var phase = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val f = 180f + 140f * exp(-t * 65f)
            phase += 2f * PI.toFloat() * f / SAMPLE_RATE
            val thud = sin(phase) * exp(-t * 46f) * 0.62f

            // Gritty dry charcoal scrape/crunch
            val white = rng.nextFloat() * 2f - 1f
            bp1 += 0.34f * (white - bp1)
            bp2 += 0.11f * (bp1 - bp2)
            val grit = (bp1 - bp2) * (0.65f + 0.35f * sin(t * 360f))
            out[i] = thud + grit * exp(-t * 32f) * 1.35f
        }
        return normalizeToShorts(out, peak = 0.92f)
    }

    private fun synthCharcoalBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.30f).toInt()
        val out = FloatArray(n)
        val rng = Random(702)
        val snapTimes = floatArrayOf(0f, 0.022f, 0.050f, 0.088f, 0.132f, 0.180f)
        var hp = 0f
        var prev = 0f
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            hp = 0.70f * (hp + white - prev)
            prev = white
            lp = lp * 0.72f + white * 0.28f

            var crunch = 0f
            for (k in snapTimes.indices) {
                val dt = t - snapTimes[k]
                if (dt >= 0f && dt < 0.055f) {
                    crunch += hp * exp(-dt * 85f) * (1.0f - k * 0.12f)
                }
            }
            val crumbleTail = lp * exp(-t * 14f) * 0.55f
            out[i] = crunch * 0.95f + crumbleTail
        }
        return normalizeToShorts(out, peak = 0.94f)
    }

    private fun synthCharcoalPulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.36f).toInt()
        val out = FloatArray(n)
        val rng = Random(703)
        var phase = 0f
        var hp = 0f
        var prev = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val f = 68f + 92f * exp(-t * 12f)
            phase += 2f * PI.toFloat() * f / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            hp = 0.76f * (hp + white - prev)
            prev = white
            val env = (1f - exp(-t * 60f)) * exp(-t * 8f)
            out[i] = (sin(phase) * 0.75f + hp * 0.55f * (0.7f + 0.3f * sin(t * 190f))) * env
        }
        return normalizeToShorts(out, peak = 0.92f)
    }

    // -------------------------------------------------------------------------
    // 8. PLANT LEAF STYLE: organic leaf rustle, crisp stem snap, forest breeze
    // -------------------------------------------------------------------------
    private fun synthLeafHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.15f).toInt()
        val out = FloatArray(n)
        val rng = Random(801)
        var bp1 = 0f
        var bp2 = 0f
        var phase = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            // Soft hollow botanical stem/bamboo pluck
            val f = 490f + 170f * exp(-t * 50f)
            phase += 2f * PI.toFloat() * f / SAMPLE_RATE
            val stem = sin(phase) * exp(-t * 44f) * 0.48f

            // Crisp leafy rustle swish
            val white = rng.nextFloat() * 2f - 1f
            bp1 += 0.42f * (white - bp1)
            bp2 += 0.16f * (bp1 - bp2)
            val rustle = (bp1 - bp2) * sin((t / 0.15f).coerceIn(0f, 1f) * PI.toFloat())
            out[i] = stem + rustle * 1.45f
        }
        return normalizeToShorts(out, peak = 0.90f)
    }

    private fun synthLeafBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.30f).toInt()
        val out = FloatArray(n)
        val rng = Random(802)
        var bp1 = 0f
        var bp2 = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            // Crisp green twig snap at impact
            val snap = sin(2f * PI.toFloat() * (880f - t * 3200f).coerceAtLeast(240f) * t) *
                exp(-t * 130f) * 0.65f

            // Fluttering multi-leaf foliage rustle swish
            val white = rng.nextFloat() * 2f - 1f
            bp1 += 0.46f * (white - bp1)
            bp2 += 0.18f * (bp1 - bp2)
            val flutter = 0.55f + 0.45f * sin(2f * PI.toFloat() * 28f * t)
            val rustleEnv = (1f - exp(-t * 55f)) * exp(-t * 10.5f)
            out[i] = snap + (bp1 - bp2) * rustleEnv * flutter * 1.85f
        }
        return normalizeToShorts(out, peak = 0.92f)
    }

    private fun synthLeafPulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.42f).toInt()
        val out = FloatArray(n)
        val rng = Random(803)
        var bp1 = 0f
        var bp2 = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            val cutoff = 0.22f + 0.34f * sin((t / 0.42f) * PI.toFloat())
            bp1 += cutoff * (white - bp1)
            bp2 += (cutoff * 0.35f) * (bp1 - bp2)
            val breezeEnv = sin((t / 0.42f) * PI.toFloat())
            val chime = sin(2f * PI.toFloat() * 660f * t) * exp(-t * 8f) * 0.22f
            out[i] = (bp1 - bp2) * breezeEnv * 2.1f + chime
        }
        return normalizeToShorts(out, peak = 0.90f)
    }

    // -------------------------------------------------------------------------
    // 9. FIRE STYLE: blazing flame whoosh, roaring fire burst & crackling sparks
    // -------------------------------------------------------------------------
    private fun synthFireHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.17f).toInt()
        val out = FloatArray(n)
        val rng = Random(901)
        var lp = 0f
        var hp = 0f
        var prev = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            lp = lp * 0.78f + white * 0.22f
            hp = 0.80f * (hp + white - prev)
            prev = white
            val whooshEnv = (1f - exp(-t * 85f)) * exp(-t * 20f)
            val sparkEnv = exp(-t * 48f) * (0.6f + 0.4f * sin(t * 420f))
            out[i] = lp * whooshEnv * 1.45f + hp * sparkEnv * 0.65f
        }
        return normalizeToShorts(out, peak = 0.94f)
    }

    private fun synthFireBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.36f).toInt()
        val out = FloatArray(n)
        val rng = Random(902)
        var lp = 0f
        var hp = 0f
        var prev = 0f
        var phase = 0f
        val crackles = floatArrayOf(0.018f, 0.055f, 0.095f, 0.145f, 0.205f, 0.255f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            lp = lp * 0.80f + white * 0.20f
            hp = 0.84f * (hp + white - prev)
            prev = white

            // Ignition flare punch
            val f = 140f * exp(-t * 28f) + 58f
            phase += 2f * PI.toFloat() * f / SAMPLE_RATE
            val flarePunch = sin(phase) * exp(-t * 24f) * 0.72f

            // Roaring flame whoosh
            val roarEnv = (1f - exp(-t * 48f)) * exp(-t * 8.2f)
            val flicker = 0.75f + 0.25f * sin(2f * PI.toFloat() * 19f * t)
            var acc = flarePunch + lp * roarEnv * flicker * 1.65f

            // Sharp fiery campfire crackle pops
            for (k in crackles.indices) {
                val dt = t - crackles[k]
                if (dt >= 0f && dt < 0.025f) {
                    acc += hp * exp(-dt * 120f) * 0.85f
                }
            }
            out[i] = acc
        }
        return normalizeToShorts(out, peak = 0.95f)
    }

    private fun synthFirePulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.42f).toInt()
        val out = FloatArray(n)
        val rng = Random(903)
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            val white = rng.nextFloat() * 2f - 1f
            val sweep = 0.10f + 0.30f * sin((t / 0.42f) * PI.toFloat())
            lp += sweep * (white - lp)
            val env = sin((t / 0.42f) * PI.toFloat())
            val sub = sin(2f * PI.toFloat() * 72f * t) * env * 0.45f
            out[i] = (lp * 1.8f + sub) * env
        }
        return normalizeToShorts(out, peak = 0.94f)
    }

    // -------------------------------------------------------------------------
    // 10. CHURCH BELL STYLE: cast-bronze cathedral bell toll (minor-3rd partials)
    // -------------------------------------------------------------------------
    private fun synthBellHit(): ShortArray {
        val n = (SAMPLE_RATE * 0.34f).toInt()
        val out = FloatArray(n)
        val rng = Random(1001)
        // Classic church bell partial ratios: hum, prime, minor-third tierce, quint, nominal
        val baseFreq = 587.3f // D5
        val ratios = floatArrayOf(0.5f, 1.0f, 1.189f, 1.50f, 2.0f, 2.51f)
        val amps = floatArrayOf(0.35f, 0.55f, 0.36f, 0.24f, 0.30f, 0.14f)
        val decays = floatArrayOf(6.5f, 8.5f, 11.5f, 15.0f, 19.0f, 26.0f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            var acc = 0f
            for (k in ratios.indices) {
                acc += amps[k] * sin(2f * PI.toFloat() * (baseFreq * ratios[k]) * t) * exp(-t * decays[k])
            }
            // Metallic bronze clapper strike transient
            val clapper = (rng.nextFloat() * 2f - 1f) * exp(-t * 260f) * 0.38f
            out[i] = acc + clapper
        }
        return normalizeToShorts(out, peak = 0.90f)
    }

    private fun synthBellBreak(): ShortArray {
        val n = (SAMPLE_RATE * 0.64f).toInt()
        val out = FloatArray(n)
        val rng = Random(1002)
        // Deep majestic cathedral church bell toll (A4 / A3 hum)
        val baseFreq = 392.0f // G4 cathedral toll
        val ratios = floatArrayOf(0.5f, 1.0f, 1.189f, 1.498f, 2.0f, 2.378f, 3.0f)
        val amps = floatArrayOf(0.46f, 0.58f, 0.42f, 0.28f, 0.34f, 0.18f, 0.12f)
        val decays = floatArrayOf(3.8f, 4.8f, 6.4f, 8.5f, 11.0f, 15.0f, 20.0f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            // Warm bronze warble/beating characteristic of heavy cast bells
            val beat = 0.92f + 0.08f * sin(2f * PI.toFloat() * 6.5f * t)
            var acc = 0f
            for (k in ratios.indices) {
                acc += amps[k] * sin(2f * PI.toFloat() * (baseFreq * ratios[k]) * t) * exp(-t * decays[k])
            }
            val clapper = (rng.nextFloat() * 2f - 1f) * exp(-t * 210f) * 0.42f
            out[i] = acc * beat + clapper
        }
        return normalizeToShorts(out, peak = 0.92f)
    }

    private fun synthBellPulse(): ShortArray {
        val n = (SAMPLE_RATE * 0.62f).toInt()
        val out = FloatArray(n)
        // Grand cathedral twin-bell peal (G4 + D5)
        val bells = floatArrayOf(392.0f, 523.25f)
        val starts = floatArrayOf(0f, 0.11f)
        val ratios = floatArrayOf(0.5f, 1.0f, 1.189f, 2.0f)
        val amps = floatArrayOf(0.42f, 0.52f, 0.34f, 0.26f)
        for (i in 0 until n) {
            val t = i.toFloat() / SAMPLE_RATE
            var acc = 0f
            for (b in bells.indices) {
                val dt = t - starts[b]
                if (dt >= 0f) {
                    for (k in ratios.indices) {
                        acc += amps[k] * sin(2f * PI.toFloat() * (bells[b] * ratios[k]) * dt) * exp(-dt * (4.5f + k * 2.5f))
                    }
                }
            }
            out[i] = acc
        }
        return normalizeToShorts(out, peak = 0.92f)
    }

    // -------------------------------------------------------------------------
    // Normalization & 16-bit PCM RIFF/WAVE encoding
    // -------------------------------------------------------------------------
    private fun normalizeToShorts(samples: FloatArray, peak: Float): ShortArray {
        var maxAbs = 0.0001f
        for (v in samples) {
            val a = abs(v)
            if (a > maxAbs) maxAbs = a
        }
        val scale = (Short.MAX_VALUE * peak) / maxAbs
        return ShortArray(samples.size) { idx ->
            (samples[idx] * scale).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun encodePcm16Wav(samples: ShortArray, sampleRate: Int): ByteArray {
        val dataSize = samples.size * 2
        val byteRate = sampleRate * 2
        val out = ByteArrayOutputStream(44 + dataSize)

        fun writeAscii(s: String) {
            for (c in s) out.write(c.code)
        }
        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
            out.write((v ushr 16) and 0xFF)
            out.write((v ushr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
        }

        writeAscii("RIFF")
        writeIntLE(36 + dataSize)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16) // PCM chunk size
        writeShortLE(1) // AudioFormat = PCM
        writeShortLE(1) // NumChannels = 1 (mono)
        writeIntLE(sampleRate)
        writeIntLE(byteRate)
        writeShortLE(2) // BlockAlign
        writeShortLE(16) // BitsPerSample
        writeAscii("data")
        writeIntLE(dataSize)

        for (s in samples) {
            writeShortLE(s.toInt())
        }
        return out.toByteArray()
    }
}
