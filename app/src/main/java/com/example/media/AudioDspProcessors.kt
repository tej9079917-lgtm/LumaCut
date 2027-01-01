package com.example.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.model.AudioExtensionPreset
import com.example.model.AudioSettings
import com.example.model.AudioVolumeKeyframe
import com.example.model.StemIsolationMode
import com.example.model.VoiceEffectPreset
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Media3 AudioProcessor that smoothly ducks background music tracks during active
 * voiceover/dialogue windows on MP4 export, matching live preview ducking.
 */
@UnstableApi
class AutoDuckAudioProcessor(
    private val clipTimelineStartMs: Long,
    private val voiceWindowsGlobalMs: List<LongRange>,
    private val duckFloorGain: Float = AutoDuckEvaluator.DEFAULT_DUCK_FLOOR
) : BaseAudioProcessor() {

    private var processedFrames: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        processedFrames = 0L
    }

    override fun onReset() {
        processedFrames = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        val bytesPerFrame = channels * 2
        val frameCount = remaining / bytesPerFrame
        val out = replaceOutputBuffer(remaining)

        for (f in 0 until frameCount) {
            val localMs = (processedFrames * 1000L) / sampleRate
            val globalMs = clipTimelineStartMs + localMs
            val gain = AutoDuckEvaluator.evaluateGainMultiplier(globalMs, voiceWindowsGlobalMs, duckFloorGain)
            for (c in 0 until channels) {
                val sample = inputBuffer.short.toFloat() * gain
                val clamped = sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                out.putShort(clamped)
            }
            processedFrames++
        }
        out.flip()
    }
}

/**
 * Pure JVM-testable DSP sample engine for Audio Denoise and Studio Voice Effects.
 */
object VoiceDspMath {
    fun effectiveNoiseGateDb(noiseGateDb: Float, denoiseStrength: Float): Float {
        val cleanDenoise = denoiseStrength.coerceIn(0f, 1f)
        if (cleanDenoise <= 0.02f) return noiseGateDb
        // Map denoise 0..1 to progressive noise floor threshold -52dB .. -26dB
        val denoiseGate = -52f + cleanDenoise * 26f
        return maxOf(noiseGateDb, denoiseGate)
    }

    fun applyVoicePresetSample(
        preset: VoiceEffectPreset,
        sample: Float,
        sampleIndex: Long,
        sampleRate: Int,
        delaySample: Float,
        hpState: Float,
        lpState: Float
    ): Float {
        val sr = sampleRate.coerceAtLeast(8000).toDouble()
        return when (preset) {
            VoiceEffectPreset.NONE -> sample
            VoiceEffectPreset.CHIPMUNK -> (sample * 1.06f).coerceIn(-1f, 1f)
            VoiceEffectPreset.DEEP_BASS -> (sample * 1.10f).coerceIn(-1f, 1f)
            VoiceEffectPreset.ROBOT -> {
                val carrier = sin(2.0 * PI * 58.0 * sampleIndex / sr).toFloat()
                val ring = sample * (0.45f + 0.55f * carrier)
                val comb = ring * 0.78f + delaySample * 0.34f
                tanh((comb * 1.25f).toDouble()).toFloat()
            }
            VoiceEffectPreset.RADIO -> {
                // Narrowband walkie-talkie mid-band emphasis + warm radio grit
                val band = lpState - hpState
                tanh((band * 2.1f).toDouble()).toFloat() * 0.85f
            }
            VoiceEffectPreset.ECHO_HALL -> {
                (sample * 0.82f + delaySample * 0.48f).coerceIn(-1f, 1f)
            }
            VoiceEffectPreset.MONSTER -> {
                val growl = sin(2.0 * PI * 32.0 * sampleIndex / sr).toFloat()
                val mod = sample * (0.72f + 0.28f * growl) + delaySample * 0.22f
                tanh((mod * 1.45f).toDouble()).toFloat()
            }
            VoiceEffectPreset.STUDIO_CLARITY -> {
                // Warm broadcast compression + crisp presence
                val compressed = tanh((sample * 1.35f).toDouble()).toFloat()
                (compressed * 0.92f + (sample - lpState) * 0.18f).coerceIn(-1f, 1f)
            }
            VoiceEffectPreset.PODCAST_WARM -> {
                // Rich close-mic warmth + gentle leveling
                val lowBoost = lpState * 0.34f
                tanh(((sample + lowBoost) * 1.28f).toDouble()).toFloat() * 0.94f
            }
            VoiceEffectPreset.DE_MUDDY -> {
                // High-pass cut below ~250Hz + bright clarity tilt
                val cleaned = sample - hpState * 0.85f
                (cleaned * 1.12f + (sample - lpState) * 0.22f).coerceIn(-1f, 1f)
            }
            VoiceEffectPreset.TELEPHONE -> {
                // Tight POTS bandpass (300Hz–3kHz feel) + subtle carbon grit
                val band = (lpState - hpState) * 1.65f
                tanh((band * 1.85f).toDouble()).toFloat() * 0.84f
            }
            VoiceEffectPreset.MEGAPHONE -> {
                // Aggressive midrange horn projection + overdrive saturation
                val horn = (sample - hpState * 0.9f) * 1.5f + (lpState - hpState) * 0.8f
                tanh((horn * 2.8f).toDouble()).toFloat() * 0.82f
            }
            VoiceEffectPreset.STADIUM_ECHO -> {
                // Long slapback arena echo with slight low-pass darkening
                (sample * 0.78f + delaySample * 0.56f).coerceIn(-1f, 1f)
            }
            VoiceEffectPreset.UNDERWATER -> {
                // Deep low-pass submersion + subtle wobble modulation
                val wobble = 0.85f + 0.15f * sin(2.0 * PI * 2.4 * sampleIndex / sr).toFloat()
                (lpState * 1.35f * wobble).coerceIn(-1f, 1f)
            }
            VoiceEffectPreset.CRISP_ASMR -> {
                // Airy high-frequency shelf boost + soft peak control
                val air = sample - lpState
                tanh(((sample + air * 0.65f) * 1.15f).toDouble()).toFloat()
            }
            VoiceEffectPreset.LOFI_TAPE -> {
                // Tape saturation + subtle 12-bit step & wow wobble
                val wow = 0.94f + 0.06f * sin(2.0 * PI * 1.8 * sampleIndex / sr).toFloat()
                val sat = tanh((sample * wow * 1.4f + lpState * 0.15f).toDouble()).toFloat()
                (kotlin.math.round(sat * 64f) / 64f).coerceIn(-1f, 1f)
            }
        }
    }
}

/**
 * On-device Voice Isolation, Broadband Denoise & Noise Gate AudioProcessor for Media3 export:
 * - 85 Hz..140 Hz 1st-order high-pass rumble removal when voiceIsolation or denoise is active
 * - Adaptive broadband hiss low-pass damping controlled by denoiseStrength (0..1)
 * - Smooth envelope noise gate governed by noiseGateDb + denoiseStrength
 */
@UnstableApi
class VoiceDspAudioProcessor(
    private val voiceIsolation: Boolean,
    private val noiseGateDb: Float,
    private val denoiseStrength: Float = 0f
) : BaseAudioProcessor() {

    private var hpPrevIn = FloatArray(2)
    private var hpPrevOut = FloatArray(2)
    private var lpPrevOut = FloatArray(2)
    private var hpAlpha = 0.985f
    private var lpAlpha = 0.65f
    private var envelope = 0f
    private var gateGain = 1f
    private val clampedDenoise = denoiseStrength.coerceIn(0f, 1f)
    private val effectiveGateDb = VoiceDspMath.effectiveNoiseGateDb(noiseGateDb, clampedDenoise)
    private val gateThresholdLinear: Float =
        if (effectiveGateDb <= -58f) 0f else 10.0.pow(effectiveGateDb.coerceIn(-58f, -10f) / 20.0).toFloat()

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        val ch = inputAudioFormat.channelCount.coerceAtLeast(1)
        hpPrevIn = FloatArray(ch)
        hpPrevOut = FloatArray(ch)
        lpPrevOut = FloatArray(ch)
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8000).toDouble()
        val hpCutoff = if (clampedDenoise > 0.02f) 85.0 + (clampedDenoise * 60.0) else 85.0
        val rcHp = 1.0 / (2.0 * PI * hpCutoff)
        val dt = 1.0 / sr
        hpAlpha = (rcHp / (rcHp + dt)).toFloat().coerceIn(0.8f, 0.999f)

        // Adaptive hiss-damping low-pass cutoff (9kHz down to 4.2kHz at full denoise)
        val lpCutoff = 9000.0 - (clampedDenoise * 4800.0)
        val rcLp = 1.0 / (2.0 * PI * lpCutoff)
        lpAlpha = (dt / (rcLp + dt)).toFloat().coerceIn(0.15f, 0.95f)
        return inputAudioFormat
    }

    override fun onFlush() {
        hpPrevIn.fill(0f)
        hpPrevOut.fill(0f)
        lpPrevOut.fill(0f)
        envelope = 0f
        gateGain = 1f
    }

    override fun onReset() {
        onFlush()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val bytesPerFrame = channels * 2
        val frameCount = remaining / bytesPerFrame
        val out = replaceOutputBuffer(remaining)

        for (f in 0 until frameCount) {
            var framePeak = 0f
            val temp = FloatArray(channels)
            for (c in 0 until channels) {
                var x = inputBuffer.short.toFloat() / 32768f
                if (voiceIsolation || clampedDenoise > 0.02f) {
                    val y = hpAlpha * (hpPrevOut[c] + x - hpPrevIn[c])
                    hpPrevIn[c] = x
                    hpPrevOut[c] = y
                    x = y
                }
                if (clampedDenoise > 0.02f) {
                    val lp = lpPrevOut[c] + lpAlpha * (x - lpPrevOut[c])
                    lpPrevOut[c] = lp
                    // Blend denoised low-pass signal more aggressively during quiet/hiss frames
                    val hissBlend = (clampedDenoise * (1f - (envelope * 3.5f).coerceIn(0f, 0.7f))).coerceIn(0f, 0.9f)
                    x = x * (1f - hissBlend) + lp * hissBlend
                }
                if (voiceIsolation) {
                    x = (x * 1.15f).coerceIn(-1f, 1f)
                }
                temp[c] = x
                val ax = abs(x)
                if (ax > framePeak) framePeak = ax
            }

            if (gateThresholdLinear > 0f) {
                envelope = if (framePeak > envelope) {
                    envelope * 0.92f + framePeak * 0.08f
                } else {
                    envelope * 0.9985f + framePeak * 0.0015f
                }
                val floorGain = (0.14f - clampedDenoise * 0.10f).coerceIn(0.03f, 0.18f)
                val targetGate = if (envelope >= gateThresholdLinear) 1f else floorGain
                gateGain += (targetGate - gateGain) * 0.025f
            } else {
                gateGain = 1f
            }

            for (c in 0 until channels) {
                val sample = (temp[c] * gateGain * 32767f).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                out.putShort(sample)
            }
        }
        out.flip()
    }
}

/**
 * Creative Voice Effects DSP AudioProcessor for Media3 export (Robot, Radio, Echo Hall,
 * Monster, Studio Broadcast; Chipmunk/Deep Bass pitch scaling pairs with SonicAudioProcessor).
 */
@UnstableApi
class VoiceEffectAudioProcessor(
    private val preset: VoiceEffectPreset
) : BaseAudioProcessor() {

    private var delayBuffer = FloatArray(1)
    private var delayWritePos = 0
    private var delayFrames = 1
    private var hpState = FloatArray(2)
    private var lpState = FloatArray(2)
    private var processedFrames = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        val ch = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        hpState = FloatArray(ch)
        lpState = FloatArray(ch)
        delayFrames = when (preset) {
            VoiceEffectPreset.ECHO_HALL -> (sr * 0.24f).toInt().coerceAtLeast(64)
            VoiceEffectPreset.STADIUM_ECHO -> (sr * 0.42f).toInt().coerceAtLeast(64)
            VoiceEffectPreset.ROBOT -> (sr * 0.014f).toInt().coerceAtLeast(32)
            VoiceEffectPreset.MONSTER -> (sr * 0.028f).toInt().coerceAtLeast(32)
            else -> 64
        }
        delayBuffer = FloatArray(delayFrames * ch)
        delayWritePos = 0
        processedFrames = 0L
        return inputAudioFormat
    }

    override fun onFlush() {
        delayBuffer.fill(0f)
        hpState.fill(0f)
        lpState.fill(0f)
        delayWritePos = 0
        processedFrames = 0L
    }

    override fun onReset() {
        onFlush()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val bytesPerFrame = channels * 2
        val frameCount = remaining / bytesPerFrame
        val out = replaceOutputBuffer(remaining)

        for (f in 0 until frameCount) {
            for (c in 0 until channels) {
                val x = inputBuffer.short.toFloat() / 32768f
                val bufIdx = (delayWritePos * channels + c).coerceIn(0, delayBuffer.lastIndex)
                val delayed = delayBuffer[bufIdx]

                // Simple 1-pole filter states used by Radio / Broadcast presets
                hpState[c] += 0.05f * (x - hpState[c])
                lpState[c] += 0.35f * (x - lpState[c])

                val processed = VoiceDspMath.applyVoicePresetSample(
                    preset = preset,
                    sample = x,
                    sampleIndex = processedFrames,
                    sampleRate = sr,
                    delaySample = delayed,
                    hpState = hpState[c],
                    lpState = lpState[c]
                )

                delayBuffer[bufIdx] = if (preset == VoiceEffectPreset.ECHO_HALL || preset == VoiceEffectPreset.STADIUM_ECHO) {
                    val fb = if (preset == VoiceEffectPreset.STADIUM_ECHO) 0.48f else 0.38f
                    (x + delayed * fb).coerceIn(-1f, 1f)
                } else {
                    x
                }

                val outShort = (processed * 32767f).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                out.putShort(outShort)
            }
            delayWritePos = (delayWritePos + 1) % delayFrames.coerceAtLeast(1)
            processedFrames++
        }
        out.flip()
    }
}

/**
 * Pure JVM-testable PCM DSP math for LumaCut Audio Extensions:
 * - Soft-knee compressor / broadcast limiter
 * - Sub-bass shelf & harmonic exciter
 * - Mid/Side stereo width processing
 * - Preset shaping (De-Esser, Cathedral Reverb, Studio Room, Slapback, Lo-Fi Vinyl, Telephone, Podcast/Dialogue Pro)
 */
object AudioExtensionDspMath {

    fun applyCompressor(sample: Float, amount: Float): Float {
        val amt = amount.coerceIn(0f, 1f)
        if (amt <= 0.01f) return sample.coerceIn(-1f, 1f)
        val drive = 1f + amt * 2.4f
        val makeup = 1f + amt * 0.25f
        val compressed = tanh((sample * drive).toDouble()).toFloat() * makeup
        return (sample * (1f - amt) + compressed * amt).coerceIn(-1f, 1f)
    }

    fun applyBassBoost(sample: Float, lowPassState: Float, bassDb: Float): Float {
        val db = bassDb.coerceIn(0f, 12f)
        if (db <= 0.1f) return sample.coerceIn(-1f, 1f)
        val linearGain = (10.0.pow(db / 20.0).toFloat() - 1f).coerceIn(0f, 3f)
        return (sample + lowPassState * linearGain * 0.55f).coerceIn(-1f, 1f)
    }

    fun applyStereoWidth(left: Float, right: Float, width: Float): Pair<Float, Float> {
        val w = width.coerceIn(0f, 2f)
        if (abs(w - 1f) <= 0.01f) return left.coerceIn(-1f, 1f) to right.coerceIn(-1f, 1f)
        val mid = 0.5f * (left + right)
        val side = 0.5f * (left - right) * w
        return (mid + side).coerceIn(-1f, 1f) to (mid - side).coerceIn(-1f, 1f)
    }

    /**
     * Evaluates clip-local volume from sorted [AudioVolumeKeyframe] points using smooth
     * linear interpolation, falling back to [baseVolume] when no keyframes are present.
     */
    fun evaluateVolumeEnvelope(
        keyframes: List<AudioVolumeKeyframe>,
        localMs: Long,
        baseVolume: Float
    ): Float {
        if (keyframes.isEmpty()) return baseVolume.coerceIn(0f, 2f)
        val sorted = keyframes.sortedBy { it.timeOffsetMs }
        if (sorted.size == 1 || localMs <= sorted.first().timeOffsetMs) {
            return sorted.first().volume.coerceIn(0f, 2f)
        }
        if (localMs >= sorted.last().timeOffsetMs) {
            return sorted.last().volume.coerceIn(0f, 2f)
        }
        for (i in 0 until sorted.lastIndex) {
            val k0 = sorted[i]
            val k1 = sorted[i + 1]
            if (localMs in k0.timeOffsetMs..k1.timeOffsetMs) {
                val span = (k1.timeOffsetMs - k0.timeOffsetMs).coerceAtLeast(1L)
                val t = ((localMs - k0.timeOffsetMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                return (k0.volume + (k1.volume - k0.volume) * t).coerceIn(0f, 2f)
            }
        }
        return baseVolume.coerceIn(0f, 2f)
    }

    /**
     * Computes linear makeup gain needed to bring an estimated integrated RMS level
     * toward a target LUFS loudness (e.g., -14.0 LUFS for YouTube/Instagram/Reels),
     * safely clamped to avoid extreme noise floor amplification.
     */
    fun computeLufsMakeupGain(measuredRms: Float, targetLufs: Float = -14f): Float {
        val safeRms = measuredRms.coerceAtLeast(0.002f)
        val measuredDb = (20.0 * kotlin.math.log10(safeRms.toDouble())).toFloat()
        val deltaDb = (targetLufs.coerceIn(-24f, -6f) - measuredDb).coerceIn(-12f, 14f)
        return 10.0.pow(deltaDb / 20.0).toFloat().coerceIn(0.25f, 4.0f)
    }

    /**
     * On-device stereo Mid/Side Vocal & Music Stem Separation:
     * - [StemIsolationMode.VOCALS_ONLY]: isolates center-panned vocal energy (`Mid`) with sub-bass rumble attenuation.
     * - [StemIsolationMode.INSTRUMENTAL_ONLY]: suppresses center vocals via phase-cancelled Side (`L - R`) while preserving stereo bass warmth.
     */
    fun applyStemSeparation(
        left: Float,
        right: Float,
        mode: StemIsolationMode,
        lowMidState: Float
    ): Pair<Float, Float> {
        return when (mode) {
            StemIsolationMode.FULL_MIX -> left.coerceIn(-1f, 1f) to right.coerceIn(-1f, 1f)
            StemIsolationMode.VOCALS_ONLY -> {
                val mid = 0.5f * (left + right)
                val side = 0.5f * (left - right)
                // Keep center vocal band while cancelling wide instruments and deep sub-bass
                val vocal = ((mid - lowMidState * 0.55f) - side * 0.25f) * 1.18f
                val clamped = tanh(vocal.toDouble()).toFloat().coerceIn(-1f, 1f)
                clamped to clamped
            }
            StemIsolationMode.INSTRUMENTAL_ONLY -> {
                val side = 0.5f * (left - right)
                // Re-inject low-end kick/bass mono energy so instrumental keeps punch without vocal center
                val instL = (side * 1.25f + lowMidState * 0.65f).coerceIn(-1f, 1f)
                val instR = (-side * 1.25f + lowMidState * 0.65f).coerceIn(-1f, 1f)
                instL to instR
            }
        }
    }

    fun applyExtensionPresetSample(
        preset: AudioExtensionPreset,
        sample: Float,
        intensity: Float,
        lowState: Float,
        highPassState: Float,
        delaySample: Float
    ): Float {
        val wet = intensity.coerceIn(0f, 1f)
        if (preset == AudioExtensionPreset.NONE || wet <= 0.01f) return sample.coerceIn(-1f, 1f)

        val highBand = sample - lowState
        val processed = when (preset) {
            AudioExtensionPreset.NONE -> sample
            AudioExtensionPreset.VOCAL_ENHANCER ->
                applyCompressor(sample + highBand * 0.35f, 0.45f)
            AudioExtensionPreset.BASS_BOOST ->
                applyBassBoost(sample, lowState, 7.5f)
            AudioExtensionPreset.VOCAL_COMPRESSOR ->
                applyCompressor(sample, 0.85f)
            AudioExtensionPreset.DE_ESSER -> {
                // Softly attenuate sharp high-frequency sibilance spikes
                val sibilance = if (abs(highBand) > 0.14f) highBand * 0.48f else highBand
                (lowState + sibilance).coerceIn(-1f, 1f)
            }
            AudioExtensionPreset.BASS_EXCITER -> {
                val warmSub = tanh((lowState * 2.2f).toDouble()).toFloat() * 0.65f
                (sample + warmSub).coerceIn(-1f, 1f)
            }
            AudioExtensionPreset.STEREO_WIDENER ->
                applyCompressor(sample, 0.25f)
            AudioExtensionPreset.BROADCAST_LIMITER ->
                tanh((sample * 1.9f).toDouble()).toFloat() * 0.94f
            AudioExtensionPreset.CATHEDRAL_REVERB ->
                (sample * 0.72f + delaySample * 0.58f).coerceIn(-1f, 1f)
            AudioExtensionPreset.STUDIO_ROOM ->
                (sample * 0.85f + delaySample * 0.30f).coerceIn(-1f, 1f)
            AudioExtensionPreset.SLAPBACK_DELAY ->
                (sample * 0.82f + delaySample * 0.44f).coerceIn(-1f, 1f)
            AudioExtensionPreset.LOFI_VINYL -> {
                val warm = tanh((lowState * 1.65f + sample * 0.55f).toDouble()).toFloat()
                (warm * 0.88f).coerceIn(-1f, 1f)
            }
            AudioExtensionPreset.TELEPHONE_BANDPASS -> {
                val band = (lowState - highPassState) * 1.9f
                tanh(band.toDouble()).toFloat() * 0.85f
            }
            AudioExtensionPreset.DIALOGUE_PRO -> {
                val crisp = (sample - highPassState * 0.4f) + highBand * 0.28f
                applyCompressor(crisp, 0.65f)
            }
            AudioExtensionPreset.PODCAST_WARM -> {
                val body = applyBassBoost(sample, lowState, 4.5f)
                applyCompressor(body, 0.7f)
            }
            AudioExtensionPreset.DE_PLOSIVE -> {
                // High-pass sub-110Hz plosive pops while retaining voice warmth
                (sample - lowState * 0.62f).coerceIn(-1f, 1f)
            }
            AudioExtensionPreset.CINEMA_SUB_BASS -> {
                applyBassBoost(sample, lowState, 10.5f)
            }
        }
        return (sample * (1f - wet) + processed * wet).coerceIn(-1f, 1f)
    }
}

/**
 * Media3 AudioProcessor executing real-time Audio Extensions (Mastering, Spatial Reverb/Delay,
 * Podcast/Dialogue Pro, Manual Bass Boost, Compressor, Reverb Send, and Stereo Width).
 */
@UnstableApi
class AudioExtensionAudioProcessor(
    private val settings: AudioSettings
) : BaseAudioProcessor() {

    private var lowState = FloatArray(2)
    private var hpState = FloatArray(2)
    private var delayBuffer = FloatArray(1)
    private var delayWritePos = 0
    private var delayFrames = 1
    private var processedFrames = 0L
    private var rmsSquareAccum = 0.02f
    private var lufsGainSmoothed = 1f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        val ch = inputAudioFormat.channelCount.coerceAtLeast(1)
        val sr = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        lowState = FloatArray(ch)
        hpState = FloatArray(ch)
        val delaySec = when (settings.audioExtension) {
            AudioExtensionPreset.CATHEDRAL_REVERB -> 0.26f
            AudioExtensionPreset.SLAPBACK_DELAY -> 0.095f
            AudioExtensionPreset.STUDIO_ROOM -> 0.042f
            else -> if (settings.reverbMix > 0.02f) 0.14f else 0.04f
        }
        delayFrames = (sr * delaySec).toInt().coerceAtLeast(64)
        delayBuffer = FloatArray(delayFrames * ch)
        delayWritePos = 0
        processedFrames = 0L
        rmsSquareAccum = 0.02f
        lufsGainSmoothed = 1f
        return inputAudioFormat
    }

    override fun onFlush() {
        lowState.fill(0f)
        hpState.fill(0f)
        delayBuffer.fill(0f)
        delayWritePos = 0
        processedFrames = 0L
        rmsSquareAccum = 0.02f
        lufsGainSmoothed = 1f
    }

    override fun onReset() {
        onFlush()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val bytesPerFrame = channels * 2
        val frameCount = remaining / bytesPerFrame
        val out = replaceOutputBuffer(remaining)
        val frameSamples = FloatArray(channels)

        val effectiveWidth = if (settings.audioExtension == AudioExtensionPreset.STEREO_WIDENER) {
            maxOf(settings.stereoWidth, 1f + 0.75f * settings.extensionIntensity)
        } else {
            settings.stereoWidth
        }

        val feedback = when (settings.audioExtension) {
            AudioExtensionPreset.CATHEDRAL_REVERB -> 0.48f
            AudioExtensionPreset.STUDIO_ROOM -> 0.26f
            AudioExtensionPreset.SLAPBACK_DELAY -> 0.22f
            else -> 0.34f * settings.reverbMix.coerceIn(0f, 1f)
        }

        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val hasVolumeCurve = settings.volumeKeyframes.isNotEmpty()
        val baseVolSafe = settings.volume.coerceAtLeast(0.05f)

        for (f in 0 until frameCount) {
            val localMs = (processedFrames * 1000L) / sampleRate
            val envGain = if (hasVolumeCurve) {
                (AudioExtensionDspMath.evaluateVolumeEnvelope(settings.volumeKeyframes, localMs, settings.volume) / baseVolSafe)
                    .coerceIn(0f, 2.5f)
            } else {
                1f
            }

            for (c in 0 until channels) {
                val raw = inputBuffer.short.toFloat() / 32768f
                val bufIdx = (delayWritePos * channels + c).coerceIn(0, delayBuffer.lastIndex)
                val delayed = delayBuffer[bufIdx]

                // 1-pole low-pass (~220Hz) and high-pass (~95Hz) state trackers
                lowState[c] += 0.045f * (raw - lowState[c])
                hpState[c] += 0.015f * (raw - hpState[c])

                var s = AudioExtensionDspMath.applyExtensionPresetSample(
                    preset = settings.audioExtension,
                    sample = raw,
                    intensity = settings.extensionIntensity,
                    lowState = lowState[c],
                    highPassState = hpState[c],
                    delaySample = delayed
                )
                if (settings.bassBoostDb > 0.1f) {
                    s = AudioExtensionDspMath.applyBassBoost(s, lowState[c], settings.bassBoostDb)
                }
                if (settings.compressorAmount > 0.02f) {
                    s = AudioExtensionDspMath.applyCompressor(s, settings.compressorAmount)
                }
                if (settings.reverbMix > 0.02f &&
                    settings.audioExtension != AudioExtensionPreset.CATHEDRAL_REVERB &&
                    settings.audioExtension != AudioExtensionPreset.STUDIO_ROOM
                ) {
                    val rm = settings.reverbMix.coerceIn(0f, 1f)
                    s = (s * (1f - rm * 0.3f) + delayed * (rm * 0.55f)).coerceIn(-1f, 1f)
                }

                delayBuffer[bufIdx] = (raw + delayed * feedback).coerceIn(-1f, 1f)
                frameSamples[c] = s
            }

            if (channels >= 2 && settings.stemMode != StemIsolationMode.FULL_MIX) {
                val lowMid = 0.5f * (lowState[0] + lowState[1])
                val (sl, sr) = AudioExtensionDspMath.applyStemSeparation(
                    left = frameSamples[0],
                    right = frameSamples[1],
                    mode = settings.stemMode,
                    lowMidState = lowMid
                )
                frameSamples[0] = sl
                frameSamples[1] = sr
            }

            if (channels >= 2 && abs(effectiveWidth - 1f) > 0.02f) {
                val (l, r) = AudioExtensionDspMath.applyStereoWidth(
                    frameSamples[0],
                    frameSamples[1],
                    effectiveWidth
                )
                frameSamples[0] = l
                frameSamples[1] = r
            }

            var framePower = 0f
            for (c in 0 until channels) {
                framePower += frameSamples[c] * frameSamples[c]
            }
            framePower /= channels.toFloat()

            val lufsGain = if (settings.normalizeLoudnessLufs) {
                rmsSquareAccum = rmsSquareAccum * 0.9992f + framePower * 0.0008f
                val estRms = kotlin.math.sqrt(rmsSquareAccum.coerceAtLeast(1e-6f))
                val targetGain = AudioExtensionDspMath.computeLufsMakeupGain(estRms, settings.targetLufs)
                lufsGainSmoothed += (targetGain - lufsGainSmoothed) * 0.002f
                lufsGainSmoothed
            } else {
                1f
            }

            for (c in 0 until channels) {
                val shaped = tanh((frameSamples[c] * envGain * lufsGain).toDouble()).toFloat()
                val outShort = (shaped * 32767f).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                out.putShort(outShort)
            }
            delayWritePos = (delayWritePos + 1) % delayFrames.coerceAtLeast(1)
            processedFrames++
        }
        out.flip()
    }
}
