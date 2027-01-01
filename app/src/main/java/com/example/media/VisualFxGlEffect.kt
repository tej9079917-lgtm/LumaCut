package com.example.media

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.example.model.CropRect
import com.example.model.FxLayer
import com.example.model.FxShape
import com.example.model.FxType
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Pure JVM-testable geometry, shader-code mapping, and timing evaluator for all 12 Visual FX
 * layers and CropRect aspect presets.
 */
object VisualFxMath {

    fun isLayerActiveAt(layer: FxLayer, globalTimeMs: Long): Boolean =
        globalTimeMs in layer.startTimeMs..layer.endTimeMs

    /**
     * Maps every [FxType] to its unique OpenGL ES shader branch code (1..12) so zero Fusion FX
     * types are silently dropped during MP4 export.
     */
    fun fxTypeCode(type: FxType): Float = when (type) {
        FxType.MAGNIFIER -> 1f
        FxType.MOSAIC -> 2f
        FxType.BLUR -> 3f
        FxType.GLOW_BLOOM -> 4f
        FxType.CHROMATIC_ABERRATION -> 5f
        FxType.GLITCH_VHS -> 6f
        FxType.LIGHT_LEAK -> 7f
        FxType.VIGNETTE_FOCUS -> 8f
        FxType.LENS_DISTORTION -> 9f
        FxType.CAMERA_SHAKE -> 10f
        FxType.KALEIDOSCOPE -> 11f
        FxType.DUOTONE_HALFTONE -> 12f
        FxType.FILM_BURN -> 13f
        FxType.HALATION -> 14f
        FxType.CRT_SCANLINES -> 15f
        FxType.NIGHT_VISION -> 16f
        FxType.THERMAL -> 17f
        FxType.RADIAL_BLUR -> 18f
        FxType.PRISM_SPLIT -> 19f
        FxType.SHARPEN_CRISP -> 20f
        FxType.SEPIA_NOIR_FX -> 21f
        FxType.BLUEPRINT -> 22f
        FxType.NEGATIVE -> 23f
        FxType.STARLIGHT -> 24f
    }

    /**
     * Unpacks an ARGB color Long into normalized RGB floats in [0f..1f] for GLSL uniforms.
     */
    fun unpackAccentRgb(argb: Long): FloatArray {
        val c = argb.toInt()
        val r = ((c shr 16) and 0xFF) / 255f
        val g = ((c shr 8) and 0xFF) / 255f
        val b = (c and 0xFF) / 255f
        return floatArrayOf(r, g, b)
    }

    /**
     * Evaluates signed region inclusion weight [0..1] for a normalized point (nx, ny) in [0..1].
     * Respects [FxLayer.fullFrame] and [FxLayer.invertMask].
     */
    fun evaluateRegionWeight(layer: FxLayer, nx: Float, ny: Float): Float {
        if (layer.fullFrame) return layer.opacity.coerceIn(0f, 1f)
        val halfW = (layer.width * 0.5f).coerceAtLeast(0.03f)
        val halfH = (layer.height * 0.5f).coerceAtLeast(0.03f)
        val dx = nx - layer.centerX
        val dy = ny - layer.centerY
        val feather = layer.feather.coerceIn(0.002f, 0.30f)

        val signedDist = when (layer.shape) {
            FxShape.CIRCLE -> {
                val radial = hypot(dx / halfW, dy / halfH)
                (radial - 1f) * min(halfW, halfH)
            }
            FxShape.ROUNDED_RECT -> {
                val r = 0.14f * min(halfW, halfH) * 2f
                val qx = abs(dx) - (halfW - r)
                val qy = abs(dy) - (halfH - r)
                hypot(max(qx, 0f), max(qy, 0f)) + min(max(qx, qy), 0f) - r
            }
        }
        val smooth = smoothstep(-feather, feather, signedDist)
        val inside = 1f - smooth
        val maskWeight = if (layer.invertMask) 1f - inside else inside
        return (maskWeight * layer.opacity).coerceIn(0f, 1f)
    }

    /**
     * Computes a centered [CropRect] matching a named KineMaster-style aspect preset
     * relative to the current canvas aspect ratio.
     */
    fun cropPresetForRatio(preset: String, stageAspect: Float): CropRect {
        val targetAspect = when (preset) {
            "16:9" -> 16f / 9f
            "9:16" -> 9f / 16f
            "1:1" -> 1f
            "4:5" -> 4f / 5f
            "4:3" -> 4f / 3f
            else -> return CropRect(0f, 0f, 0f, 0f, "Free")
        }
        val safeStage = stageAspect.coerceIn(0.25f, 4f)
        return if (targetAspect > safeStage) {
            val desiredH = (safeStage / targetAspect).coerceIn(0.2f, 1f)
            val marginV = ((1f - desiredH) * 0.5f).coerceIn(0f, 0.42f)
            CropRect(left = 0f, top = marginV, right = 0f, bottom = marginV, aspectPreset = preset)
        } else {
            val desiredW = (targetAspect / safeStage).coerceIn(0.2f, 1f)
            val marginH = ((1f - desiredW) * 0.5f).coerceIn(0f, 0.42f)
            CropRect(left = marginH, top = 0f, right = marginH, bottom = 0f, aspectPreset = preset)
        }
    }

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        if (edge1 <= edge0) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}

/**
 * Hardware OpenGL ES 2.0 Media3 [GlEffect] rendering all 12 time-windowed Fusion Visual FX
 * (Magnifier, Mosaic, Blur, Glow Bloom, RGB Split, Glitch VHS, Light Leak, Vignette Focus,
 * Fisheye Lens Distortion, Camera Shake, Kaleidoscope, and Duotone Halftone) in either
 * Movable Spot Region (with optional invert mask) or Full-Frame mode during MP4 export.
 */
@UnstableApi
data class VisualFxGlEffect(
    val fxLayer: FxLayer,
    val clipGlobalStartMs: Long
) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return VisualFxShaderProgram(
            useHdr = useHdr,
            fxLayer = fxLayer,
            clipGlobalStartMs = clipGlobalStartMs
        )
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = fxLayer.opacity <= 0.01f
}

@UnstableApi
private class VisualFxShaderProgram(
    useHdr: Boolean,
    private val fxLayer: FxLayer,
    private val clipGlobalStartMs: Long
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    private val glProgram: GlProgram
    private var frameW = 1080f
    private var frameH = 1920f
    private val accentRgb = VisualFxMath.unpackAccentRgb(fxLayer.accentColorArgb)

    init {
        try {
            glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
            )
        } catch (e: Exception) {
            throw VideoFrameProcessingException("Failed to initialize VisualFxShaderProgram", e)
        }
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        frameW = inputWidth.coerceAtLeast(1).toFloat()
        frameH = inputHeight.coerceAtLeast(1).toFloat()
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            val globalMs = clipGlobalStartMs + (presentationTimeUs / 1000L).coerceAtLeast(0L)
            val active = VisualFxMath.isLayerActiveAt(fxLayer, globalMs)
            val fxCode = if (active) VisualFxMath.fxTypeCode(fxLayer.type) else 0f
            val shapeCode = if (fxLayer.shape == FxShape.CIRCLE) 1f else 2f
            val glCenterY = 1f - fxLayer.centerY.coerceIn(0.02f, 0.98f)
            val localSec = ((globalMs - fxLayer.startTimeMs).coerceAtLeast(0L) / 1000f) *
                fxLayer.animationSpeed.coerceIn(0.25f, 3.0f)

            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, 0)
            glProgram.setFloatUniform("uFxType", fxCode)
            glProgram.setFloatUniform("uFullFrame", if (fxLayer.fullFrame) 1f else 0f)
            glProgram.setFloatUniform("uInvertMask", if (fxLayer.invertMask && !fxLayer.fullFrame) 1f else 0f)
            glProgram.setFloatUniform("uShapeType", shapeCode)
            glProgram.setFloatsUniform("uCenter", floatArrayOf(fxLayer.centerX.coerceIn(0.02f, 0.98f), glCenterY))
            glProgram.setFloatsUniform(
                "uHalfSize",
                floatArrayOf(
                    (fxLayer.width * 0.5f).coerceIn(0.04f, 0.5f),
                    (fxLayer.height * 0.5f).coerceIn(0.04f, 0.5f)
                )
            )
            glProgram.setFloatsUniform("uTexSize", floatArrayOf(frameW, frameH))
            glProgram.setFloatUniform("uIntensity", fxLayer.intensity.coerceIn(0.05f, 1f))
            glProgram.setFloatUniform("uMagnification", fxLayer.magnification.coerceIn(1.2f, 4.0f))
            glProgram.setFloatUniform("uFeather", fxLayer.feather.coerceIn(0.003f, 0.28f))
            glProgram.setFloatUniform("uOpacity", fxLayer.opacity.coerceIn(0f, 1f))
            glProgram.setFloatUniform("uBorderRing", if (fxLayer.showBorderRing && !fxLayer.fullFrame) 1f else 0f)
            glProgram.setFloatUniform("uTimeSec", localSec)
            glProgram.setFloatsUniform("uAccentColor", accentRgb)
            glProgram.bindAttributesAndUniforms()

            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GlUtil.checkGlError()
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e, presentationTimeUs)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (e: Exception) {
            throw VideoFrameProcessingException(e)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            #version 100
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            #version 100
            precision mediump float;
            uniform sampler2D uTexSampler;
            uniform float uFxType;
            uniform float uFullFrame;
            uniform float uInvertMask;
            uniform float uShapeType;
            uniform vec2 uCenter;
            uniform vec2 uHalfSize;
            uniform vec2 uTexSize;
            uniform float uIntensity;
            uniform float uMagnification;
            uniform float uFeather;
            uniform float uOpacity;
            uniform float uBorderRing;
            uniform float uTimeSec;
            uniform vec3 uAccentColor;
            varying vec2 vTexSamplingCoord;

            float hash11(float p) {
                return fract(sin(p * 127.1 + 311.7) * 43758.5453);
            }

            void main() {
                vec2 uv = vTexSamplingCoord;
                vec4 baseCol = texture2D(uTexSampler, uv);
                if (uFxType < 0.5) {
                    gl_FragColor = baseCol;
                    return;
                }

                float signedDist = -1.0;
                if (uFullFrame < 0.5) {
                    vec2 d = uv - uCenter;
                    if (uShapeType < 1.5) {
                        vec2 n = d / max(uHalfSize, vec2(0.01));
                        signedDist = (length(n) - 1.0) * min(uHalfSize.x, uHalfSize.y);
                    } else {
                        float r = 0.14 * min(uHalfSize.x, uHalfSize.y) * 2.0;
                        vec2 q = abs(d) - (uHalfSize - vec2(r));
                        signedDist = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
                    }
                }

                float inside = (uFullFrame > 0.5) ? 1.0 : (1.0 - smoothstep(-uFeather, uFeather, signedDist));
                float regionMask = (uInvertMask > 0.5 && uFullFrame < 0.5) ? (1.0 - inside) : inside;
                float weight = clamp(regionMask * uOpacity, 0.0, 1.0);

                if (weight <= 0.001) {
                    gl_FragColor = baseCol;
                    return;
                }

                vec2 centerPt = (uFullFrame > 0.5) ? vec2(0.5, 0.5) : uCenter;
                vec4 fxCol = baseCol;

                if (uFxType < 1.5) {
                    // 1: MAGNIFIER - radial zoom around lens center with subtle glass specular lift
                    vec2 zoomedUv = centerPt + (uv - centerPt) / max(uMagnification, 1.05);
                    zoomedUv = clamp(zoomedUv, vec2(0.001), vec2(0.999));
                    fxCol = texture2D(uTexSampler, zoomedUv);
                    fxCol.rgb = clamp(fxCol.rgb * 1.03, 0.0, 1.0);
                } else if (uFxType < 2.5) {
                    // 2: MOSAIC - crisp block pixelation
                    float blockPx = mix(6.0, 56.0, uIntensity);
                    vec2 grid = max(uTexSize / blockPx, vec2(4.0));
                    vec2 mosaicUv = (floor(uv * grid) + vec2(0.5)) / grid;
                    fxCol = texture2D(uTexSampler, clamp(mosaicUv, vec2(0.001), vec2(0.999)));
                } else if (uFxType < 3.5) {
                    // 3: GAUSSIAN BLUR - 13-tap dual-ring circular blur kernel
                    vec2 texel = (mix(1.5, 16.0, uIntensity)) / max(uTexSize, vec2(64.0));
                    vec4 acc = baseCol * 0.20;
                    acc += texture2D(uTexSampler, clamp(uv + vec2( texel.x,  0.0), 0.001, 0.999)) * 0.09;
                    acc += texture2D(uTexSampler, clamp(uv + vec2(-texel.x,  0.0), 0.001, 0.999)) * 0.09;
                    acc += texture2D(uTexSampler, clamp(uv + vec2( 0.0,  texel.y), 0.001, 0.999)) * 0.09;
                    acc += texture2D(uTexSampler, clamp(uv + vec2( 0.0, -texel.y), 0.001, 0.999)) * 0.09;
                    acc += texture2D(uTexSampler, clamp(uv + vec2( texel.x,  texel.y) * 1.4, 0.001, 0.999)) * 0.06;
                    acc += texture2D(uTexSampler, clamp(uv + vec2(-texel.x,  texel.y) * 1.4, 0.001, 0.999)) * 0.06;
                    acc += texture2D(uTexSampler, clamp(uv + vec2( texel.x, -texel.y) * 1.4, 0.001, 0.999)) * 0.06;
                    acc += texture2D(uTexSampler, clamp(uv + vec2(-texel.x, -texel.y) * 1.4, 0.001, 0.999)) * 0.06;
                    acc += texture2D(uTexSampler, clamp(uv + vec2( texel.x * 2.2, 0.0), 0.001, 0.999)) * 0.05;
                    acc += texture2D(uTexSampler, clamp(uv + vec2(-texel.x * 2.2, 0.0), 0.001, 0.999)) * 0.05;
                    acc += texture2D(uTexSampler, clamp(uv + vec2( 0.0,  texel.y * 2.2), 0.001, 0.999)) * 0.05;
                    acc += texture2D(uTexSampler, clamp(uv + vec2( 0.0, -texel.y * 2.2), 0.001, 0.999)) * 0.05;
                    fxCol = acc;
                } else if (uFxType < 4.5) {
                    // 4: GLOW BLOOM - highlight threshold + radial dream halo tinted by accent
                    vec2 spread = (mix(3.0, 22.0, uIntensity)) / max(uTexSize, vec2(64.0));
                    vec3 bloom = vec3(0.0);
                    vec3 s0 = texture2D(uTexSampler, clamp(uv + vec2( spread.x,  0.0), 0.001, 0.999)).rgb;
                    vec3 s1 = texture2D(uTexSampler, clamp(uv + vec2(-spread.x,  0.0), 0.001, 0.999)).rgb;
                    vec3 s2 = texture2D(uTexSampler, clamp(uv + vec2( 0.0,  spread.y), 0.001, 0.999)).rgb;
                    vec3 s3 = texture2D(uTexSampler, clamp(uv + vec2( 0.0, -spread.y), 0.001, 0.999)).rgb;
                    vec3 s4 = texture2D(uTexSampler, clamp(uv + vec2( spread.x,  spread.y) * 1.5, 0.001, 0.999)).rgb;
                    vec3 s5 = texture2D(uTexSampler, clamp(uv + vec2(-spread.x,  spread.y) * 1.5, 0.001, 0.999)).rgb;
                    vec3 s6 = texture2D(uTexSampler, clamp(uv + vec2( spread.x, -spread.y) * 1.5, 0.001, 0.999)).rgb;
                    vec3 s7 = texture2D(uTexSampler, clamp(uv + vec2(-spread.x, -spread.y) * 1.5, 0.001, 0.999)).rgb;
                    bloom = (s0 + s1 + s2 + s3) * 0.16 + (s4 + s5 + s6 + s7) * 0.09;
                    float luma = dot(bloom, vec3(0.299, 0.587, 0.114));
                    float mask = smoothstep(0.32, 0.95, luma);
                    vec3 tinted = mix(bloom, bloom * (0.65 + 0.55 * uAccentColor), 0.35);
                    fxCol = vec4(clamp(baseCol.rgb + tinted * mask * (0.45 + 0.85 * uIntensity), 0.0, 1.0), baseCol.a);
                } else if (uFxType < 5.5) {
                    // 5: CHROMATIC ABERRATION - radial RGB channel separation
                    vec2 dir = uv - centerPt;
                    float shift = mix(0.003, 0.024, uIntensity);
                    vec2 off = dir * (shift * 2.2) + vec2(shift * 0.45, 0.0);
                    float rCh = texture2D(uTexSampler, clamp(uv + off, 0.001, 0.999)).r;
                    float gCh = baseCol.g;
                    float bCh = texture2D(uTexSampler, clamp(uv - off, 0.001, 0.999)).b;
                    fxCol = vec4(rCh, gCh, bCh, baseCol.a);
                } else if (uFxType < 6.5) {
                    // 6: GLITCH VHS - animated scanline tear, RGB split, and CRT lines
                    float band = floor(uv.y * 28.0);
                    float jitterSeed = hash11(band + floor(uTimeSec * 14.0) * 17.0);
                    float tear = (jitterSeed > (0.86 - 0.25 * uIntensity))
                        ? (jitterSeed - 0.5) * 0.09 * uIntensity
                        : 0.0;
                    vec2 gUv = vec2(fract(uv.x + tear), uv.y);
                    float rgbOff = 0.008 * uIntensity * (0.5 + 0.5 * sin(uTimeSec * 19.0 + band));
                    float rCh = texture2D(uTexSampler, clamp(gUv + vec2(rgbOff, 0.0), 0.001, 0.999)).r;
                    float gCh = texture2D(uTexSampler, clamp(gUv, 0.001, 0.999)).g;
                    float bCh = texture2D(uTexSampler, clamp(gUv - vec2(rgbOff, 0.0), 0.001, 0.999)).b;
                    float scan = 1.0 - 0.14 * uIntensity * (0.5 + 0.5 * sin(uv.y * uTexSize.y * 0.75 + uTimeSec * 12.0));
                    fxCol = vec4(clamp(vec3(rCh, gCh, bCh) * scan, 0.0, 1.0), baseCol.a);
                } else if (uFxType < 7.5) {
                    // 7: LIGHT LEAK - animated warm cinematic optical flare sweep
                    float driftX = 0.5 + 0.34 * sin(uTimeSec * 1.15);
                    float driftY = 0.5 + 0.22 * cos(uTimeSec * 0.85);
                    float d1 = length(uv - vec2(driftX, driftY));
                    float d2 = length(uv - vec2(1.0 - driftX * 0.7, 0.25 + 0.2 * sin(uTimeSec * 0.7)));
                    float flare = smoothstep(0.75, 0.0, d1) * 0.70 + smoothstep(0.60, 0.0, d2) * 0.45;
                    vec3 leakTint = mix(vec3(1.0, 0.54, 0.18), uAccentColor, 0.60);
                    vec3 screenBlend = 1.0 - (1.0 - baseCol.rgb) * (1.0 - clamp(leakTint * flare * uIntensity, 0.0, 0.92));
                    fxCol = vec4(clamp(screenBlend, 0.0, 1.0), baseCol.a);
                } else if (uFxType < 8.5) {
                    // 8: VIGNETTE FOCUS - dramatic darkened edge framing around focus center
                    vec2 d = (uv - centerPt) * vec2(1.15, 1.0);
                    float dist = length(d);
                    float dark = smoothstep(0.24, 0.85, dist) * (0.45 + 0.52 * uIntensity);
                    fxCol = vec4(baseCol.rgb * (1.0 - dark), baseCol.a);
                } else if (uFxType < 9.5) {
                    // 9: LENS DISTORTION - barrel fisheye optical warp
                    vec2 d = uv - centerPt;
                    float r2 = dot(d, d);
                    float k = mix(0.25, 1.45, uIntensity);
                    vec2 warped = centerPt + d * (1.0 + k * r2) / (1.0 + k * 0.25);
                    if (warped.x < 0.0 || warped.x > 1.0 || warped.y < 0.0 || warped.y > 1.0) {
                        fxCol = vec4(0.02, 0.02, 0.03, baseCol.a);
                    } else {
                        fxCol = texture2D(uTexSampler, warped);
                    }
                } else if (uFxType < 10.5) {
                    // 10: CAMERA SHAKE - organic multi-frequency handheld displacement
                    float amp = mix(0.005, 0.035, uIntensity);
                    float dx = (sin(uTimeSec * 17.3) * 0.6 + sin(uTimeSec * 31.7) * 0.4) * amp;
                    float dy = (cos(uTimeSec * 14.9) * 0.6 + sin(uTimeSec * 27.1) * 0.4) * amp;
                    float zoomPad = 1.0 + amp * 2.4;
                    vec2 shaken = vec2(0.5) + (uv - vec2(0.5)) / zoomPad + vec2(dx, dy);
                    fxCol = texture2D(uTexSampler, clamp(shaken, vec2(0.001), vec2(0.999)));
                } else if (uFxType < 11.5) {
                    // 11: KALEIDOSCOPE - radial multi-mirror prism reflection
                    vec2 p = uv - centerPt;
                    float r = length(p);
                    float ang = atan(p.y, p.x) + uTimeSec * 0.35;
                    float slices = mix(4.0, 10.0, uIntensity);
                    float seg = 6.2831853 / slices;
                    float a = mod(ang, seg);
                    a = abs(a - seg * 0.5);
                    vec2 kUv = centerPt + vec2(cos(a), sin(a)) * r;
                    fxCol = texture2D(uTexSampler, clamp(kUv, vec2(0.001), vec2(0.999)));
                } else if (uFxType < 12.5) {
                    // 12: DUOTONE HALFTONE - stylized ink duotone + comic halftone dot screen
                    float luma = dot(baseCol.rgb, vec3(0.299, 0.587, 0.114));
                    float dotFreq = mix(90.0, 42.0, uIntensity);
                    vec2 cell = fract(uv * dotFreq) - vec2(0.5);
                    float dotMask = smoothstep(0.18, 0.48, luma + (0.28 - length(cell)) * 0.55 * uIntensity);
                    vec3 shadowTone = vec3(0.06, 0.07, 0.12);
                    vec3 highlightTone = mix(vec3(0.98, 0.94, 0.85), uAccentColor, 0.65);
                    fxCol = vec4(mix(shadowTone, highlightTone, clamp(dotMask, 0.0, 1.0)), baseCol.a);
                } else if (uFxType < 13.5) {
                    // 13: FILM BURN - organic amber/crimson edge flare sweep
                    float burnPos = 0.15 + 0.70 * (0.5 + 0.5 * sin(uTimeSec * 1.4));
                    float band = smoothstep(0.55, 0.0, abs(uv.x - burnPos)) * (0.55 + 0.45 * sin(uv.y * 5.0 + uTimeSec * 2.1));
                    vec3 burnCol = mix(vec3(1.0, 0.25, 0.04), vec3(1.0, 0.82, 0.25), band);
                    vec3 screenB = 1.0 - (1.0 - baseCol.rgb) * (1.0 - clamp(burnCol * band * uIntensity, 0.0, 0.95));
                    fxCol = vec4(clamp(screenB, 0.0, 1.0), baseCol.a);
                } else if (uFxType < 14.5) {
                    // 14: HALATION - red/orange film highlight bleed halo
                    vec2 sp = mix(2.5, 14.0, uIntensity) / max(uTexSize, vec2(64.0));
                    vec3 h = texture2D(uTexSampler, clamp(uv + vec2(sp.x, 0.0), 0.001, 0.999)).rgb
                           + texture2D(uTexSampler, clamp(uv - vec2(sp.x, 0.0), 0.001, 0.999)).rgb
                           + texture2D(uTexSampler, clamp(uv + vec2(0.0, sp.y), 0.001, 0.999)).rgb
                           + texture2D(uTexSampler, clamp(uv - vec2(0.0, sp.y), 0.001, 0.999)).rgb;
                    h *= 0.25;
                    float hl = smoothstep(0.58, 0.98, dot(h, vec3(0.299, 0.587, 0.114)));
                    fxCol = vec4(clamp(baseCol.rgb + vec3(1.0, 0.22, 0.08) * hl * uIntensity * 0.85, 0.0, 1.0), baseCol.a);
                } else if (uFxType < 15.5) {
                    // 15: CRT SCANLINES - retro monitor horizontal scanlines + subtle vignette
                    float line = 0.72 + 0.28 * sin(uv.y * uTexSize.y * 1.15);
                    float mask = mix(1.0, line, 0.45 + 0.5 * uIntensity);
                    float vig = 1.0 - smoothstep(0.35, 0.95, length(uv - vec2(0.5))) * 0.35 * uIntensity;
                    fxCol = vec4(baseCol.rgb * mask * vig * vec3(0.95, 1.02, 1.06), baseCol.a);
                } else if (uFxType < 16.5) {
                    // 16: NIGHT VISION - phosphor green amplification + grain + reticle vignette
                    float luma = dot(baseCol.rgb, vec3(0.299, 0.587, 0.114));
                    float noise = (hash11(uv.x * 317.0 + uv.y * 191.0 + uTimeSec * 41.0) - 0.5) * 0.16 * uIntensity;
                    float boost = clamp(pow(max(luma, 0.001), 0.72) * 1.25 + noise, 0.0, 1.0);
                    float scope = 1.0 - smoothstep(0.34, 0.72, length(uv - centerPt)) * 0.65;
                    vec3 nv = vec3(boost * 0.16, boost * 1.0, boost * 0.28) * scope;
                    fxCol = vec4(mix(baseCol.rgb, nv, clamp(0.55 + 0.45 * uIntensity, 0.0, 1.0)), baseCol.a);
                } else if (uFxType < 17.5) {
                    // 17: THERMAL - false-color infrared heat palette
                    float t = clamp(dot(baseCol.rgb, vec3(0.299, 0.587, 0.114)), 0.0, 1.0);
                    vec3 c0 = vec3(0.05, 0.02, 0.28);
                    vec3 c1 = vec3(0.58, 0.06, 0.55);
                    vec3 c2 = vec3(0.98, 0.42, 0.06);
                    vec3 c3 = vec3(1.0, 0.98, 0.55);
                    vec3 therm = (t < 0.33) ? mix(c0, c1, t / 0.33)
                               : (t < 0.66) ? mix(c1, c2, (t - 0.33) / 0.33)
                               : mix(c2, c3, (t - 0.66) / 0.34);
                    fxCol = vec4(mix(baseCol.rgb, therm, clamp(0.45 + 0.55 * uIntensity, 0.0, 1.0)), baseCol.a);
                } else if (uFxType < 18.5) {
                    // 18: RADIAL BLUR - multi-tap zoom streak toward focal center
                    vec2 dir = (uv - centerPt) * mix(0.01, 0.055, uIntensity);
                    vec4 acc = baseCol * 0.22;
                    acc += texture2D(uTexSampler, clamp(uv - dir * 1.0, 0.001, 0.999)) * 0.18;
                    acc += texture2D(uTexSampler, clamp(uv - dir * 2.0, 0.001, 0.999)) * 0.16;
                    acc += texture2D(uTexSampler, clamp(uv - dir * 3.0, 0.001, 0.999)) * 0.14;
                    acc += texture2D(uTexSampler, clamp(uv + dir * 1.0, 0.001, 0.999)) * 0.16;
                    acc += texture2D(uTexSampler, clamp(uv + dir * 2.0, 0.001, 0.999)) * 0.14;
                    fxCol = acc;
                } else if (uFxType < 19.5) {
                    // 19: PRISM SPLIT - diagonal rainbow spectral refraction
                    vec2 offs = vec2(mix(0.006, 0.028, uIntensity), mix(0.004, 0.018, uIntensity));
                    float pr = texture2D(uTexSampler, clamp(uv + offs, 0.001, 0.999)).r;
                    float pg = texture2D(uTexSampler, clamp(uv + vec2(0.0, -offs.y * 0.5), 0.001, 0.999)).g;
                    float pb = texture2D(uTexSampler, clamp(uv - offs, 0.001, 0.999)).b;
                    vec3 prism = mix(baseCol.rgb, vec3(pr, pg, pb), 0.85);
                    fxCol = vec4(clamp(prism * 1.05, 0.0, 1.0), baseCol.a);
                } else if (uFxType < 20.5) {
                    // 20: SHARPEN CRISP - 5-tap unsharp mask detail enhancer
                    vec2 tx = 1.5 / max(uTexSize, vec2(64.0));
                    vec3 n = texture2D(uTexSampler, clamp(uv + vec2(0.0,  tx.y), 0.001, 0.999)).rgb;
                    vec3 s = texture2D(uTexSampler, clamp(uv + vec2(0.0, -tx.y), 0.001, 0.999)).rgb;
                    vec3 e = texture2D(uTexSampler, clamp(uv + vec2( tx.x, 0.0), 0.001, 0.999)).rgb;
                    vec3 w = texture2D(uTexSampler, clamp(uv + vec2(-tx.x, 0.0), 0.001, 0.999)).rgb;
                    float k = mix(0.35, 1.85, uIntensity);
                    vec3 sharp = baseCol.rgb * (1.0 + 4.0 * k) - (n + s + e + w) * k;
                    fxCol = vec4(clamp(sharp, 0.0, 1.0), baseCol.a);
                } else if (uFxType < 21.5) {
                    // 21: SEPIA NOIR FX - high-contrast archival silver/sepia tone
                    float lum = dot(baseCol.rgb, vec3(0.299, 0.587, 0.114));
                    float contrast = clamp((lum - 0.5) * (1.15 + 0.45 * uIntensity) + 0.5, 0.0, 1.0);
                    vec3 sep = vec3(contrast * 1.08, contrast * 0.92, contrast * 0.72);
                    fxCol = vec4(clamp(sep, 0.0, 1.0), baseCol.a);
                } else if (uFxType < 22.5) {
                    // 22: BLUEPRINT - Sobel-lite cyan technical edge outline
                    vec2 tx = 1.5 / max(uTexSize, vec2(64.0));
                    float lL = dot(texture2D(uTexSampler, clamp(uv - vec2(tx.x, 0.0), 0.001, 0.999)).rgb, vec3(0.3, 0.59, 0.11));
                    float lR = dot(texture2D(uTexSampler, clamp(uv + vec2(tx.x, 0.0), 0.001, 0.999)).rgb, vec3(0.3, 0.59, 0.11));
                    float lD = dot(texture2D(uTexSampler, clamp(uv - vec2(0.0, tx.y), 0.001, 0.999)).rgb, vec3(0.3, 0.59, 0.11));
                    float lU = dot(texture2D(uTexSampler, clamp(uv + vec2(0.0, tx.y), 0.001, 0.999)).rgb, vec3(0.3, 0.59, 0.11));
                    float edge = clamp((abs(lR - lL) + abs(lU - lD)) * (2.8 + 4.0 * uIntensity), 0.0, 1.0);
                    vec3 bp = mix(vec3(0.04, 0.16, 0.38), vec3(0.75, 0.95, 1.0), edge);
                    fxCol = vec4(bp, baseCol.a);
                } else if (uFxType < 23.5) {
                    // 23: NEGATIVE - clean film color inversion
                    vec3 inv = vec3(1.0) - baseCol.rgb;
                    fxCol = vec4(mix(baseCol.rgb, inv, clamp(uIntensity, 0.0, 1.0)), baseCol.a);
                } else {
                    // 24: STARLIGHT - twinkling soft highlight glints
                    float lum = dot(baseCol.rgb, vec3(0.299, 0.587, 0.114));
                    float grid = hash11(floor(uv.x * 48.0) + floor(uv.y * 84.0) * 57.0);
                    float twinkle = (grid > (0.975 - 0.03 * uIntensity))
                        ? (0.5 + 0.5 * sin(uTimeSec * 5.0 + grid * 62.0)) * smoothstep(0.35, 0.9, lum)
                        : 0.0;
                    vec3 star = vec3(1.0, 0.96, 0.85) * twinkle * 1.4;
                    fxCol = vec4(clamp(baseCol.rgb + star, 0.0, 1.0), baseCol.a);
                }

                vec4 blended = mix(baseCol, fxCol, weight);

                // Optional crisp glass rim on Magnifier lens
                if (uFxType < 1.5 && uBorderRing > 0.5 && abs(signedDist) < 0.006) {
                    blended.rgb = mix(blended.rgb, vec3(0.96, 0.68, 0.12), 0.85);
                }
                gl_FragColor = blended;
            }
        """
    }
}
