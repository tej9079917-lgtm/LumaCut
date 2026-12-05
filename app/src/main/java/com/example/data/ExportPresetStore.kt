package com.example.data

import android.content.Context
import com.example.model.AspectRatio
import com.example.model.ExportConfig
import com.example.model.ExportResolution
import com.example.model.ExportVideoCodec
import com.lumacut.shared.SharedAspectRatio
import com.lumacut.shared.SharedExportCodec
import com.lumacut.shared.SharedExportPreset
import com.lumacut.shared.SharedExportPresets

/**
 * Local SharedPreferences store for Android saveable Export Presets (built-in + custom)
 * and first-use onboarding state for the KineMaster radial wheel gesture tutorial.
 */
object ExportPresetStore {
    private const val PREFS_NAME = "lumacut_studio_prefs"
    private const val KEY_CUSTOM_EXPORT_PRESETS = "custom_export_presets_tsv"
    private const val KEY_SEEN_RADIAL_ONBOARDING = "seen_radial_wheel_onboarding_v1"

    fun loadCustomPresets(context: Context): List<SharedExportPreset> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_CUSTOM_EXPORT_PRESETS, null).orEmpty()
        return SharedExportPresets.decodeCustomPresets(raw)
    }

    fun loadAllPresets(context: Context): List<SharedExportPreset> =
        SharedExportPresets.builtIn + loadCustomPresets(context)

    fun saveCustomPreset(
        context: Context,
        name: String,
        aspectRatio: AspectRatio,
        config: ExportConfig
    ): List<SharedExportPreset> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return loadAllPresets(context)
        val (w, h) = aspectRatio.exportDimensions(config.resolution)
        val newPreset = SharedExportPreset(
            name = cleanName,
            aspectRatio = aspectRatio.toSharedAspectRatio(),
            width = w,
            height = h,
            fps = config.fps,
            codec = config.codec.toSharedCodec(),
            crf = if (config.bitrateMbps >= 30) 16 else 20,
            bitrateMbps = config.bitrateMbps,
            tenBitColor = config.tenBitColor,
            isBuiltIn = false
        )
        val updated = loadCustomPresets(context) + newPreset
        persistCustomPresets(context, updated)
        return SharedExportPresets.builtIn + updated
    }

    fun deleteCustomPreset(context: Context, presetId: String): List<SharedExportPreset> {
        val updated = loadCustomPresets(context).filterNot { it.id == presetId }
        persistCustomPresets(context, updated)
        return SharedExportPresets.builtIn + updated
    }

    private fun persistCustomPresets(context: Context, presets: List<SharedExportPreset>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_CUSTOM_EXPORT_PRESETS, SharedExportPresets.encodeCustomPresets(presets))
            .apply()
    }

    fun hasSeenRadialWheelOnboarding(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_SEEN_RADIAL_ONBOARDING, false)
    }

    fun markRadialWheelOnboardingSeen(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_SEEN_RADIAL_ONBOARDING, true).apply()
    }
}

fun AspectRatio.toSharedAspectRatio(): SharedAspectRatio = when (this) {
    AspectRatio.PORTRAIT_9_16 -> SharedAspectRatio.RATIO_9_16
    AspectRatio.LANDSCAPE_16_9 -> SharedAspectRatio.RATIO_16_9
    AspectRatio.SQUARE_1_1 -> SharedAspectRatio.RATIO_1_1
}

fun SharedExportPreset.toAndroidAspectRatio(): AspectRatio = when (aspectRatio) {
    SharedAspectRatio.RATIO_9_16 -> AspectRatio.PORTRAIT_9_16
    SharedAspectRatio.RATIO_16_9 -> AspectRatio.LANDSCAPE_16_9
    SharedAspectRatio.RATIO_1_1 -> AspectRatio.SQUARE_1_1
    SharedAspectRatio.RATIO_4_5 -> AspectRatio.PORTRAIT_9_16
}

fun ExportVideoCodec.toSharedCodec(): SharedExportCodec = when (this) {
    ExportVideoCodec.H264 -> SharedExportCodec.H264
    ExportVideoCodec.HEVC -> SharedExportCodec.HEVC
    ExportVideoCodec.AV1 -> SharedExportCodec.AV1
}

fun SharedExportPreset.toAndroidExportConfig(current: ExportConfig): ExportConfig {
    val maxDim = maxOf(width, height)
    val res = when {
        maxDim >= 3000 -> ExportResolution.UHD_4K
        maxDim >= 1080 -> ExportResolution.FHD_1080P
        else -> ExportResolution.HD_720P
    }
    val mappedCodec = when (codec) {
        SharedExportCodec.H264 -> ExportVideoCodec.H264
        SharedExportCodec.HEVC -> ExportVideoCodec.HEVC
        SharedExportCodec.AV1 -> ExportVideoCodec.AV1
    }
    return current.copy(
        resolution = res,
        fps = fps.coerceIn(24, 60),
        bitrateMbps = bitrateMbps.coerceIn(4, 60),
        codec = mappedCodec,
        tenBitColor = tenBitColor
    )
}
