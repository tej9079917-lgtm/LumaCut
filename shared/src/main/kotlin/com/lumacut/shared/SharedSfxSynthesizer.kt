package com.lumacut.shared

import java.io.ByteArrayOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * 100% Local Offline Procedural 25-SFX Synthesizer shared between Android and Windows Desktop.
 * Synthesizes crisp 16-bit PCM mono WAV files on the fly with zero network requests or bundled audio bloat.
 */
object SharedSfxSynthesizer {

    enum class SfxCategory(val label: String) {
        TRANSITION("Transition"),
        IMPACT("Impact"),
        UI_POP("UI & Pop"),
        CINEMA("Cinema"),
        COMEDY("Comedy")
    }

    enum class SfxPreset(
        val id: String,
        val displayName: String,
        val category: SfxCategory,
        val durationMs: Long
    ) {
        // Transitions (5)
        CINEMA_WHOOSH("sfx_whoosh", "Cinema Whoosh", SfxCategory.TRANSITION, 650L),
        WHIP_PAN("sfx_whip_pan", "Whip Pan Swish", SfxCategory.TRANSITION, 380L),
        TAPE_REWIND("sfx_tape_rewind", "Tape Rewind", SfxCategory.TRANSITION, 700L),
        GLITCH_ZAP("sfx_glitch_zap", "Digital Glitch Zap", SfxCategory.TRANSITION, 420L),
        AIR_SWEEP("sfx_air_sweep", "Airy Transition Sweep", SfxCategory.TRANSITION, 800L),

        // Impacts (5)
        SUB_DROP("sfx_sub_drop", "Cinematic Sub Drop", SfxCategory.IMPACT, 1200L),
        BASS_BOOM("sfx_bass_boom", "Trailer Bass Boom", SfxCategory.IMPACT, 950L),
        PUNCH_HIT("sfx_punch_hit", "Action Punch Hit", SfxCategory.IMPACT, 320L),
        METAL_CLANG("sfx_metal_clang", "Metallic Impact", SfxCategory.IMPACT, 750L),
        SLAM_THUD("sfx_slam_thud", "Heavy Door Slam", SfxCategory.IMPACT, 500L),

        // UI & Pop (5)
        BUBBLE_POP("sfx_bubble_pop", "Bubble Pop", SfxCategory.UI_POP, 220L),
        SUBSCRIBE_DING("sfx_subscribe_ding", "Subscribe Bell Ding", SfxCategory.UI_POP, 900L),
        CAMERA_SHUTTER("sfx_camera_shutter", "DSLR Camera Shutter", SfxCategory.UI_POP, 260L),
        MOUSE_CLICK("sfx_mouse_click", "Crisp Click", SfxCategory.UI_POP, 140L),
        NOTIFICATION_CHIME("sfx_notif_chime", "Sparkle Chime", SfxCategory.UI_POP, 650L),

        // Cinema (5)
        TENSION_RISER("sfx_tension_riser", "Suspense Riser", SfxCategory.CINEMA, 1800L),
        BRAAM_HORN("sfx_braam_horn", "Trailer Braam", SfxCategory.CINEMA, 1600L),
        HEARTBEAT_PULSE("sfx_heartbeat", "Double Heartbeat", SfxCategory.CINEMA, 1100L),
        LASER_BEAM("sfx_laser_beam", "Sci-Fi Laser", SfxCategory.CINEMA, 500L),
        DREAM_SHIMMER("sfx_dream_shimmer", "Dream Harp Shimmer", SfxCategory.CINEMA, 1300L),

        // Comedy & Creator (5)
        CARTOON_BOING("sfx_boing", "Cartoon Boing", SfxCategory.COMEDY, 650L),
        SLIDE_WHISTLE_UP("sfx_slide_up", "Slide Whistle Up", SfxCategory.COMEDY, 600L),
        RECORD_SCRATCH("sfx_vinyl_scratch", "Record Scratch", SfxCategory.COMEDY, 480L),
        RIMSHOT_HIT("sfx_rimshot", "Comedy Rimshot", SfxCategory.COMEDY, 750L),
        SUCCESS_FANFARE("sfx_level_up", "Level-Up Bling", SfxCategory.COMEDY, 850L);

        companion object {
            fun byId(id: String): SfxPreset? = entries.firstOrNull { it.id == id || it.name.equals(id, ignoreCase = true) }
        }
    }

    val allPresets: List<SfxPreset> = SfxPreset.entries

    fun synthesizeWavBytes(preset: SfxPreset, sampleRate: Int = 44100): ByteArray {
        val totalSamples = ((sampleRate * preset.durationMs) / 1000L).toInt().coerceAtLeast(1024)
        val pcm = ShortArray(totalSamples)
        val rng = Random(preset.id.hashCode())
        var phase = 0.0
        var phase2 = 0.0
        var lpState = 0.0

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate.toDouble()
            val norm = i.toDouble() / totalSamples.toDouble()
            val noise = rng.nextDouble() * 2.0 - 1.0

            val sample: Double = when (preset) {
                SfxPreset.CINEMA_WHOOSH -> {
                    val env = sin(norm * PI)
                    val alpha = 0.02 + 0.25 * sin(norm * PI)
                    lpState += alpha * (noise - lpState)
                    val tone = sin(2.0 * PI * (90.0 + 260.0 * sin(norm * PI)) * t) * 0.25
                    (lpState * 1.4 + tone) * env
                }
                SfxPreset.WHIP_PAN -> {
                    val env = sin(norm * PI) * exp(-norm * 1.1)
                    val freq = 260.0 + 950.0 * norm
                    phase += 2.0 * PI * freq / sampleRate
                    lpState += 0.35 * (noise - lpState)
                    (sin(phase) * 0.45 + lpState * 0.85) * env
                }
                SfxPreset.TAPE_REWIND -> {
                    val env = sin(norm * PI)
                    val freq = 350.0 + 1800.0 * (norm * norm)
                    phase += 2.0 * PI * freq / sampleRate
                    val flutter = 0.6 + 0.4 * sin(2.0 * PI * 32.0 * t)
                    (sin(phase) * 0.55 + sin(phase * 1.5) * 0.25 + noise * 0.15) * env * flutter
                }
                SfxPreset.GLITCH_ZAP -> {
                    val env = exp(-norm * 3.5)
                    val stepFreq = if ((i / 600) % 2 == 0) 980.0 else 240.0
                    phase += 2.0 * PI * stepFreq / sampleRate
                    val sq = if (sin(phase) >= 0) 0.7 else -0.7
                    (sq * 0.6 + noise * 0.4) * env
                }
                SfxPreset.AIR_SWEEP -> {
                    val env = sin(norm * PI)
                    lpState += (0.04 + 0.12 * norm) * (noise - lpState)
                    lpState * 1.5 * env
                }
                SfxPreset.SUB_DROP -> {
                    val env = exp(-norm * 2.8) * (1.0 - exp(-norm * 60.0))
                    val freq = 140.0 * exp(-norm * 2.1) + 32.0
                    phase += 2.0 * PI * freq / sampleRate
                    (sin(phase) * 0.92 + sin(phase * 2.0) * 0.15) * env
                }
                SfxPreset.BASS_BOOM -> {
                    val env = exp(-norm * 3.2) * (1.0 - exp(-norm * 80.0))
                    val freq = 110.0 * exp(-norm * 1.8) + 36.0
                    phase += 2.0 * PI * freq / sampleRate
                    val punch = noise * exp(-norm * 22.0) * 0.55
                    (sin(phase) * 0.85 + punch) * env
                }
                SfxPreset.PUNCH_HIT -> {
                    val env = exp(-norm * 9.5)
                    val freq = 180.0 * exp(-norm * 5.0) + 45.0
                    phase += 2.0 * PI * freq / sampleRate
                    (sin(phase) * 0.7 + noise * 0.65) * env
                }
                SfxPreset.METAL_CLANG -> {
                    val env = exp(-norm * 4.5)
                    val s1 = sin(2.0 * PI * 420.0 * t)
                    val s2 = sin(2.0 * PI * 687.0 * t)
                    val s3 = sin(2.0 * PI * 1190.0 * t)
                    (s1 * 0.4 + s2 * 0.35 + s3 * 0.25 + noise * exp(-norm * 25.0) * 0.5) * env
                }
                SfxPreset.SLAM_THUD -> {
                    val env = exp(-norm * 6.5)
                    val freq = 95.0 * exp(-norm * 4.0) + 28.0
                    phase += 2.0 * PI * freq / sampleRate
                    lpState += 0.18 * (noise - lpState)
                    (sin(phase) * 0.75 + lpState * 0.8) * env
                }
                SfxPreset.BUBBLE_POP -> {
                    val env = sin(norm * PI) * exp(-norm * 2.0)
                    val freq = 260.0 + 820.0 * norm * norm
                    phase += 2.0 * PI * freq / sampleRate
                    sin(phase) * 0.9 * env
                }
                SfxPreset.SUBSCRIBE_DING -> {
                    val env = exp(-norm * 4.2) * (1.0 - exp(-norm * 120.0))
                    val s = sin(2.0 * PI * 1318.5 * t) * 0.6 +
                        sin(2.0 * PI * 2637.0 * t) * 0.25 +
                        sin(2.0 * PI * 3955.5 * t) * 0.15
                    s * env
                }
                SfxPreset.CAMERA_SHUTTER -> {
                    val click1 = exp(-((norm - 0.12) * 35.0).let { it * it })
                    val click2 = exp(-((norm - 0.52) * 30.0).let { it * it })
                    (noise * 0.75 + sin(2.0 * PI * 1800.0 * t) * 0.25) * (click1 + click2 * 0.8)
                }
                SfxPreset.MOUSE_CLICK -> {
                    val env = exp(-norm * 22.0)
                    (noise * 0.6 + sin(2.0 * PI * 2200.0 * t) * 0.4) * env
                }
                SfxPreset.NOTIFICATION_CHIME -> {
                    val n1 = if (norm < 0.45) sin(2.0 * PI * 880.0 * t) * exp(-norm * 5.0) else 0.0
                    val n2 = if (norm >= 0.30) sin(2.0 * PI * 1318.5 * t) * exp(-(norm - 0.30) * 5.0) else 0.0
                    (n1 * 0.6 + n2 * 0.65)
                }
                SfxPreset.TENSION_RISER -> {
                    val env = norm * norm * (1.0 - exp(-(1.0 - norm) * 28.0))
                    val freq = 110.0 + 760.0 * (norm * norm)
                    phase += 2.0 * PI * freq / sampleRate
                    phase2 += 2.0 * PI * (freq * 1.015) / sampleRate
                    (sin(phase) * 0.45 + sin(phase2) * 0.35 + noise * 0.25) * env
                }
                SfxPreset.BRAAM_HORN -> {
                    val env = (1.0 - exp(-norm * 20.0)) * exp(-norm * 1.4)
                    val base = 65.41 // C2
                    val saw = ((t * base) % 1.0) * 2.0 - 1.0
                    val sub = sin(2.0 * PI * base * t)
                    val fifth = sin(2.0 * PI * base * 1.5 * t)
                    (saw * 0.35 + sub * 0.5 + fifth * 0.25) * env
                }
                SfxPreset.HEARTBEAT_PULSE -> {
                    val b1 = exp(-((norm - 0.18) * 14.0).let { it * it })
                    val b2 = exp(-((norm - 0.48) * 14.0).let { it * it }) * 0.85
                    sin(2.0 * PI * 58.0 * t) * (b1 + b2) * 0.95
                }
                SfxPreset.LASER_BEAM -> {
                    val env = exp(-norm * 3.5)
                    val freq = 1900.0 * exp(-norm * 3.2) + 140.0
                    phase += 2.0 * PI * freq / sampleRate
                    sin(phase) * 0.85 * env
                }
                SfxPreset.DREAM_SHIMMER -> {
                    val env = sin(norm * PI) * exp(-norm * 1.2)
                    val chord = sin(2.0 * PI * 523.25 * t) * 0.3 +
                        sin(2.0 * PI * 659.25 * t) * 0.25 +
                        sin(2.0 * PI * 783.99 * t) * 0.25 +
                        sin(2.0 * PI * 1046.5 * t) * 0.2
                    chord * (0.7 + 0.3 * sin(2.0 * PI * 6.0 * t)) * env
                }
                SfxPreset.CARTOON_BOING -> {
                    val env = exp(-norm * 2.5)
                    val freq = 180.0 + 340.0 * norm + 90.0 * sin(2.0 * PI * 14.0 * t)
                    phase += 2.0 * PI * freq / sampleRate
                    sin(phase) * 0.85 * env
                }
                SfxPreset.SLIDE_WHISTLE_UP -> {
                    val env = sin(norm * PI)
                    val freq = 420.0 + 1350.0 * norm
                    phase += 2.0 * PI * freq / sampleRate
                    sin(phase) * 0.82 * env
                }
                SfxPreset.RECORD_SCRATCH -> {
                    val env = sin(norm * PI)
                    val freq = 550.0 + 420.0 * sin(2.0 * PI * 11.0 * t)
                    phase += 2.0 * PI * freq / sampleRate
                    (sin(phase) * 0.65 + noise * 0.35) * env
                }
                SfxPreset.RIMSHOT_HIT -> {
                    val h1 = if (norm < 0.28) (noise * 0.7 + sin(2.0 * PI * 210.0 * t) * 0.4) * exp(-norm * 20.0) else 0.0
                    val h2 = if (norm in 0.28..0.58) (noise * 0.7 + sin(2.0 * PI * 180.0 * t) * 0.4) * exp(-(norm - 0.28) * 20.0) else 0.0
                    val crash = if (norm >= 0.56) noise * exp(-(norm - 0.56) * 5.0) * 0.65 else 0.0
                    h1 + h2 + crash
                }
                SfxPreset.SUCCESS_FANFARE -> {
                    val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.5)
                    val idx = (norm * notes.size).toInt().coerceIn(0, notes.lastIndex)
                    val localNorm = (norm * notes.size) - idx
                    val env = (1.0 - exp(-localNorm * 35.0)) * exp(-localNorm * 2.8)
                    val f = notes[idx]
                    (sin(2.0 * PI * f * t) * 0.65 + sin(2.0 * PI * f * 2.0 * t) * 0.2) * env
                }
            }

            pcm[i] = (sample.coerceIn(-0.98, 0.98) * 32767.0).toInt().toShort()
        }

        return encodePcm16MonoWav(pcm, sampleRate)
    }

    private fun encodePcm16MonoWav(samples: ShortArray, sampleRate: Int): ByteArray {
        val dataBytes = samples.size * 2
        val out = ByteArrayOutputStream(44 + dataBytes)
        fun writeAscii(s: String) = s.forEach { out.write(it.code) }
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
        writeIntLE(36 + dataBytes)
        writeAscii("WAVE")
        writeAscii("fmt ")
        writeIntLE(16)
        writeShortLE(1) // PCM
        writeShortLE(1) // Mono
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * 2)
        writeShortLE(2)
        writeShortLE(16)
        writeAscii("data")
        writeIntLE(dataBytes)
        for (s in samples) {
            writeShortLE(s.toInt())
        }
        return out.toByteArray()
    }
}
