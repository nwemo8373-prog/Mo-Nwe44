package com.example.core

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AspectRatioOption
import com.example.model.VideoQuality
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.negmPrefsDataStore by preferencesDataStore(name = "negm_studio_prefs")

data class UserSettings(
    val isArabic: Boolean = true,
    val defaultQuality: VideoQuality = VideoQuality.HD_720P,
    val defaultAspectRatio: AspectRatioOption = AspectRatioOption.RATIO_16_9,
    val localStudioModeEnabled: Boolean = false,
    val localCreatorName: String = "NEGM Creator",
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val IS_ARABIC = booleanPreferencesKey("is_arabic")
        val DEFAULT_QUALITY = stringPreferencesKey("default_quality")
        val DEFAULT_ASPECT = stringPreferencesKey("default_aspect")
        val LOCAL_MODE = booleanPreferencesKey("local_studio_mode")
        val LOCAL_CREATOR_NAME = stringPreferencesKey("local_creator_name")
    }

    val settingsFlow: Flow<UserSettings> = context.negmPrefsDataStore.data.map { prefs ->
        UserSettings(
            isArabic = prefs[Keys.IS_ARABIC] ?: true,
            defaultQuality = prefs[Keys.DEFAULT_QUALITY]?.let { name ->
                VideoQuality.entries.firstOrNull { it.name == name }
            } ?: VideoQuality.HD_720P,
            defaultAspectRatio = prefs[Keys.DEFAULT_ASPECT]?.let { name ->
                AspectRatioOption.entries.firstOrNull { it.name == name }
            } ?: AspectRatioOption.RATIO_16_9,
            localStudioModeEnabled = prefs[Keys.LOCAL_MODE] ?: false,
            localCreatorName = prefs[Keys.LOCAL_CREATOR_NAME] ?: "NEGM Creator",
        )
    }

    suspend fun setArabic(isArabic: Boolean) {
        context.negmPrefsDataStore.edit { it[Keys.IS_ARABIC] = isArabic }
    }

    suspend fun setDefaultQuality(quality: VideoQuality) {
        context.negmPrefsDataStore.edit { it[Keys.DEFAULT_QUALITY] = quality.name }
    }

    suspend fun setDefaultAspectRatio(ratio: AspectRatioOption) {
        context.negmPrefsDataStore.edit { it[Keys.DEFAULT_ASPECT] = ratio.name }
    }

    suspend fun setLocalStudioMode(enabled: Boolean, creatorName: String? = null) {
        context.negmPrefsDataStore.edit { prefs ->
            prefs[Keys.LOCAL_MODE] = enabled
            if (!creatorName.isNullOrBlank()) {
                prefs[Keys.LOCAL_CREATOR_NAME] = creatorName.trim()
            }
        }
    }

    suspend fun setLocalCreatorName(name: String) {
        val clean = name.trim().take(80).ifBlank { return }
        context.negmPrefsDataStore.edit { prefs ->
            prefs[Keys.LOCAL_CREATOR_NAME] = clean
        }
    }
}
