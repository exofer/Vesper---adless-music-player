package com.vesper.player.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vesper.player.domain.model.AppearanceSettings
import com.vesper.player.domain.model.ThemePreset
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vesper_appearance"
)

@Singleton
class AppearancePreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_PRESET = stringPreferencesKey("theme_preset")
        val BLUR_INTENSITY_DP = floatPreferencesKey("blur_intensity_dp")
        val SURFACE_TINT_OPACITY = floatPreferencesKey("surface_tint_opacity")
        val GRAIN_OPACITY = floatPreferencesKey("grain_opacity")
        val SPECULAR_RIM_BRIGHTNESS = floatPreferencesKey("specular_rim_brightness")
        val ARTWORK_CORNER_RADIUS_DP = floatPreferencesKey("artwork_corner_radius_dp")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val PURE_OLED_BLACK = booleanPreferencesKey("pure_oled_black")
    }

    val appearanceSettings: Flow<AppearanceSettings> = context.appearanceDataStore.data.map { prefs ->
        val presetName = prefs[Keys.THEME_PRESET]
        val preset = ThemePreset.entries.firstOrNull { it.name == presetName }
            ?: ThemePreset.MIDNIGHT_FROST
        AppearanceSettings(
            themePreset = preset,
            blurIntensityDp = prefs[Keys.BLUR_INTENSITY_DP] ?: preset.defaultBlurDp,
            surfaceTintOpacity = prefs[Keys.SURFACE_TINT_OPACITY] ?: preset.defaultTintOpacity,
            grainOpacity = prefs[Keys.GRAIN_OPACITY] ?: 0.03f,
            specularRimBrightness = prefs[Keys.SPECULAR_RIM_BRIGHTNESS] ?: 0.85f,
            artworkCornerRadiusDp = prefs[Keys.ARTWORK_CORNER_RADIUS_DP] ?: 20f,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            pureOledBlack = prefs[Keys.PURE_OLED_BLACK] ?: false
        )
    }

    suspend fun setThemePreset(preset: ThemePreset) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.THEME_PRESET] = preset.name
            prefs[Keys.PURE_OLED_BLACK] = (preset == ThemePreset.PURE_OLED_BLACK)
            prefs[Keys.BLUR_INTENSITY_DP] = preset.defaultBlurDp
            prefs[Keys.SURFACE_TINT_OPACITY] = preset.defaultTintOpacity
        }
    }

    suspend fun setBlurIntensityDp(value: Float) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.BLUR_INTENSITY_DP] = value.coerceIn(0f, 40f)
        }
    }

    suspend fun setSurfaceTintOpacity(value: Float) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.SURFACE_TINT_OPACITY] = value.coerceIn(0.15f, 0.95f)
        }
    }

    suspend fun setGrainOpacity(value: Float) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.GRAIN_OPACITY] = value.coerceIn(0f, 0.06f)
        }
    }

    suspend fun setSpecularRimBrightness(value: Float) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.SPECULAR_RIM_BRIGHTNESS] = value.coerceIn(0f, 1f)
        }
    }

    suspend fun setArtworkCornerRadiusDp(value: Float) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.ARTWORK_CORNER_RADIUS_DP] = value.coerceIn(0f, 32f)
        }
    }

    suspend fun setReduceMotion(enabled: Boolean) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.REDUCE_MOTION] = enabled
        }
    }

    suspend fun setPureOledBlack(enabled: Boolean) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.PURE_OLED_BLACK] = enabled
            if (enabled) {
                prefs[Keys.THEME_PRESET] = ThemePreset.PURE_OLED_BLACK.name
            } else if (prefs[Keys.THEME_PRESET] == ThemePreset.PURE_OLED_BLACK.name) {
                prefs[Keys.THEME_PRESET] = ThemePreset.MIDNIGHT_FROST.name
            }
        }
    }
}
