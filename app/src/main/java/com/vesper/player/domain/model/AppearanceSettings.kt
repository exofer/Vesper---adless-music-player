package com.vesper.player.domain.model

enum class ThemePreset(
    val label: String,
    val isDark: Boolean,
    val defaultBlurDp: Float,
    val defaultTintOpacity: Float
) {
    MIDNIGHT_FROST(
        label = "Midnight Frost",
        isDark = true,
        defaultBlurDp = 24f,
        defaultTintOpacity = 0.56f
    ),
    MORNING_MIST(
        label = "Morning Mist",
        isDark = false,
        defaultBlurDp = 22f,
        defaultTintOpacity = 0.68f
    ),
    PURE_OLED_BLACK(
        label = "Pure OLED Black",
        isDark = true,
        defaultBlurDp = 16f,
        defaultTintOpacity = 0.88f
    ),
    WARM_SAND(
        label = "Warm Sand",
        isDark = false,
        defaultBlurDp = 20f,
        defaultTintOpacity = 0.72f
    ),
    SAGE_MIST(
        label = "Sage Mist",
        isDark = true,
        defaultBlurDp = 24f,
        defaultTintOpacity = 0.54f
    )
}

data class AppearanceSettings(
    val themePreset: ThemePreset = ThemePreset.MIDNIGHT_FROST,
    val blurIntensityDp: Float = 24f,
    val surfaceTintOpacity: Float = 0.56f,
    val grainOpacity: Float = 0.03f,
    val specularRimBrightness: Float = 0.85f,
    val artworkCornerRadiusDp: Float = 20f,
    val reduceMotion: Boolean = false,
    val pureOledBlack: Boolean = false
) {
    val effectiveThemePreset: ThemePreset
        get() = if (pureOledBlack) ThemePreset.PURE_OLED_BLACK else themePreset
}

enum class SettingsCategory(val label: String) {
    ALL("All"),
    APPEARANCE("Appearance"),
    HOME_FEED("Home Feed & Taste"),
    AUDIO_DSP("Audio & DSP"),
    PLAYBACK("Playback"),
    STORAGE("Storage"),
    LYRICS_GESTURES("Lyrics & Gestures"),
    ACCOUNTS_BACKUP("Accounts & Backup"),
    ABOUT("About")
}
