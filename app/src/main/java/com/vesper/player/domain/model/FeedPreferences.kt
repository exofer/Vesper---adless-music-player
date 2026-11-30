package com.vesper.player.domain.model

enum class FeedPriorityMode(val label: String, val subtitle: String) {
    BALANCED_MIX("Balanced Mix", "Local + Streaming"),
    LOCAL_FIRST("Local Library First", "On-device files first"),
    DISCOVERY_CHARTS("Discovery & Charts", "Streaming mixes first")
}

data class ContentRegionOption(
    val code: String,
    val label: String
)

val AVAILABLE_MUSIC_LANGUAGES = listOf(
    "English",
    "Hindi",
    "Punjabi",
    "Tamil",
    "Telugu",
    "Spanish",
    "Korean",
    "Japanese",
    "French",
    "Instrumental"
)

val AVAILABLE_MUSIC_GENRES = listOf(
    "Lo-Fi & Chill",
    "Hip-Hop & Rap",
    "Indie & Alternative",
    "Pop",
    "Electronic & Ambient",
    "R&B & Soul",
    "Acoustic & Classical",
    "Rock"
)

val AVAILABLE_CONTENT_REGIONS = listOf(
    ContentRegionOption("AUTO", "Auto / Device Region"),
    ContentRegionOption("IN", "India"),
    ContentRegionOption("US", "United States"),
    ContentRegionOption("GB", "United Kingdom"),
    ContentRegionOption("GLOBAL", "Global"),
    ContentRegionOption("JP", "Japan"),
    ContentRegionOption("KR", "South Korea"),
    ContentRegionOption("DE", "Germany"),
    ContentRegionOption("FR", "France"),
    ContentRegionOption("BR", "Brazil")
)

data class FeedPreferences(
    val onboardingCompleted: Boolean = false,
    val selectedLanguages: Set<String> = setOf("English"),
    val contentCountry: String = "AUTO",
    val selectedGenres: Set<String> = setOf("Electronic & Ambient", "Indie & Alternative"),
    val feedPriorityMode: FeedPriorityMode = FeedPriorityMode.BALANCED_MIX,
    val showPickedForYouShelf: Boolean = true,
    val showGenreMixesShelf: Boolean = true,
    val showRecentlyPlayedShelf: Boolean = true,
    val showArtistsShelf: Boolean = true
)
