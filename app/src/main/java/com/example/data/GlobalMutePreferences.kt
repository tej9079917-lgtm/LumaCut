package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistent app-wide preference store controlling whether newly created projects
 * start with "Mute All Imported Videos" enabled by default.
 */
object GlobalMutePreferences {
    private const val PREFS_NAME = "lumacut_audio_workflow_prefs"
    private const val KEY_AUTO_MUTE_IMPORTED_VIDEOS = "auto_mute_imported_videos_default"

    private val _autoMuteImportedVideosDefault = MutableStateFlow(false)
    val autoMuteImportedVideosDefault: StateFlow<Boolean> = _autoMuteImportedVideosDefault.asStateFlow()

    fun load(context: Context): Boolean {
        val enabled = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_MUTE_IMPORTED_VIDEOS, false)
        _autoMuteImportedVideosDefault.value = enabled
        return enabled
    }

    fun setAutoMuteImportedVideosDefault(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_MUTE_IMPORTED_VIDEOS, enabled)
            .apply()
        _autoMuteImportedVideosDefault.value = enabled
    }
}
