package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class PhotoDisplayMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    AUTO("Auto")
}

data class EditorPropertySettings(
    val snapToScreen: Boolean = true,
    val snapToTimeline: Boolean = true,
    val autoPinNewLayers: Boolean = false,
    val autoRotateEnabled: Boolean = true,
    val photoDisplayMode: PhotoDisplayMode = PhotoDisplayMode.FIT,
    val defaultPhotoDurationSec: Float = 4.5f,
    val defaultTransitionDurationSec: Float = 1.5f,
    val videoFadeInEnabled: Boolean = false,
    val videoFadeInSec: Float = 1.0f,
    val videoFadeOutEnabled: Boolean = false,
    val videoFadeOutSec: Float = 1.0f,
    val autoMasterVolume: Boolean = false,
    val masterVolumePercent: Int = 100,
    val audioFadeInEnabled: Boolean = false,
    val audioFadeInSec: Float = 1.0f,
    val audioFadeOutEnabled: Boolean = false,
    val audioFadeOutSec: Float = 1.0f
)

/**
 * Persistent SharedPreferences-backed store for Android Property Settings
 * (Common orientation/snapping, Project defaults, Video fades, Audio master & fades).
 */
object EditorPropertyPreferences {
    private const val PREFS_NAME = "lumacut_editor_property_prefs"

    private val _settings = MutableStateFlow(EditorPropertySettings())
    val settings: StateFlow<EditorPropertySettings> = _settings.asStateFlow()

    fun load(context: Context): EditorPropertySettings {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val loaded = EditorPropertySettings(
            snapToScreen = prefs.getBoolean("snap_to_screen", true),
            snapToTimeline = prefs.getBoolean("snap_to_timeline", true),
            autoPinNewLayers = prefs.getBoolean("auto_pin_new_layers", false),
            autoRotateEnabled = prefs.getBoolean("auto_rotate_enabled", true),
            photoDisplayMode = PhotoDisplayMode.entries.firstOrNull {
                it.name == prefs.getString("photo_display_mode", PhotoDisplayMode.FIT.name)
            } ?: PhotoDisplayMode.FIT,
            defaultPhotoDurationSec = prefs.getFloat("default_photo_duration_sec", 4.5f),
            defaultTransitionDurationSec = prefs.getFloat("default_transition_duration_sec", 1.5f),
            videoFadeInEnabled = prefs.getBoolean("video_fade_in_enabled", false),
            videoFadeInSec = prefs.getFloat("video_fade_in_sec", 1.0f),
            videoFadeOutEnabled = prefs.getBoolean("video_fade_out_enabled", false),
            videoFadeOutSec = prefs.getFloat("video_fade_out_sec", 1.0f),
            autoMasterVolume = prefs.getBoolean("auto_master_volume", false),
            masterVolumePercent = prefs.getInt("master_volume_percent", 100),
            audioFadeInEnabled = prefs.getBoolean("audio_fade_in_enabled", false),
            audioFadeInSec = prefs.getFloat("audio_fade_in_sec", 1.0f),
            audioFadeOutEnabled = prefs.getBoolean("audio_fade_out_enabled", false),
            audioFadeOutSec = prefs.getFloat("audio_fade_out_sec", 1.0f)
        )
        _settings.value = loaded
        return loaded
    }

    fun update(context: Context, transform: (EditorPropertySettings) -> EditorPropertySettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("snap_to_screen", updated.snapToScreen)
            .putBoolean("snap_to_timeline", updated.snapToTimeline)
            .putBoolean("auto_pin_new_layers", updated.autoPinNewLayers)
            .putBoolean("auto_rotate_enabled", updated.autoRotateEnabled)
            .putString("photo_display_mode", updated.photoDisplayMode.name)
            .putFloat("default_photo_duration_sec", updated.defaultPhotoDurationSec)
            .putFloat("default_transition_duration_sec", updated.defaultTransitionDurationSec)
            .putBoolean("video_fade_in_enabled", updated.videoFadeInEnabled)
            .putFloat("video_fade_in_sec", updated.videoFadeInSec)
            .putBoolean("video_fade_out_enabled", updated.videoFadeOutEnabled)
            .putFloat("video_fade_out_sec", updated.videoFadeOutSec)
            .putBoolean("auto_master_volume", updated.autoMasterVolume)
            .putInt("master_volume_percent", updated.masterVolumePercent)
            .putBoolean("audio_fade_in_enabled", updated.audioFadeInEnabled)
            .putFloat("audio_fade_in_sec", updated.audioFadeInSec)
            .putBoolean("audio_fade_out_enabled", updated.audioFadeOutEnabled)
            .putFloat("audio_fade_out_sec", updated.audioFadeOutSec)
            .apply()
    }
}
