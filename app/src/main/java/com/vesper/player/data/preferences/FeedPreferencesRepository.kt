package com.vesper.player.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vesper.player.domain.model.FeedPreferences
import com.vesper.player.domain.model.FeedPriorityMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.feedDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vesper_feed_preferences"
)

@Singleton
class FeedPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val SELECTED_LANGUAGES = stringSetPreferencesKey("selected_languages")
        val CONTENT_COUNTRY = stringPreferencesKey("content_country")
        val SELECTED_GENRES = stringSetPreferencesKey("selected_genres")
        val FEED_PRIORITY_MODE = stringPreferencesKey("feed_priority_mode")
        val SHOW_PICKED_FOR_YOU = booleanPreferencesKey("show_picked_for_you_shelf")
        val SHOW_GENRE_MIXES = booleanPreferencesKey("show_genre_mixes_shelf")
        val SHOW_RECENTLY_PLAYED = booleanPreferencesKey("show_recently_played_shelf")
        val SHOW_ARTISTS = booleanPreferencesKey("show_artists_shelf")
    }

    val feedPreferences: Flow<FeedPreferences> = context.feedDataStore.data.map { prefs ->
        val languages = prefs[Keys.SELECTED_LANGUAGES]?.takeIf { it.isNotEmpty() } ?: setOf("English")
        val country = prefs[Keys.CONTENT_COUNTRY]?.takeIf { it.isNotBlank() } ?: "AUTO"
        val genres = prefs[Keys.SELECTED_GENRES] ?: setOf("Electronic & Ambient", "Indie & Alternative")
        val priority = FeedPriorityMode.entries.firstOrNull { it.name == prefs[Keys.FEED_PRIORITY_MODE] }
            ?: FeedPriorityMode.BALANCED_MIX

        FeedPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            selectedLanguages = languages,
            contentCountry = country,
            selectedGenres = genres,
            feedPriorityMode = priority,
            showPickedForYouShelf = prefs[Keys.SHOW_PICKED_FOR_YOU] ?: true,
            showGenreMixesShelf = prefs[Keys.SHOW_GENRE_MIXES] ?: true,
            showRecentlyPlayedShelf = prefs[Keys.SHOW_RECENTLY_PLAYED] ?: true,
            showArtistsShelf = prefs[Keys.SHOW_ARTISTS] ?: true
        )
    }

    val onboardingCompleted: Flow<Boolean> = feedPreferences.map { it.onboardingCompleted }

    suspend fun setOnboardingCompleted(completed: Boolean) = update { prefs ->
        prefs[Keys.ONBOARDING_COMPLETED] = completed
    }

    suspend fun saveSkipDefaults() = update { prefs ->
        if (prefs[Keys.SELECTED_LANGUAGES].isNullOrEmpty()) {
            prefs[Keys.SELECTED_LANGUAGES] = setOf("English")
        }
        if (prefs[Keys.FEED_PRIORITY_MODE].isNullOrBlank()) {
            prefs[Keys.FEED_PRIORITY_MODE] = FeedPriorityMode.BALANCED_MIX.name
        }
        prefs[Keys.ONBOARDING_COMPLETED] = true
    }

    suspend fun toggleLanguage(language: String) = update { prefs ->
        val current = prefs[Keys.SELECTED_LANGUAGES]?.toMutableSet() ?: mutableSetOf("English")
        if (language in current) {
            if (current.size > 1) {
                current.remove(language)
            }
        } else {
            current.add(language)
        }
        prefs[Keys.SELECTED_LANGUAGES] = current
    }

    suspend fun setSelectedLanguages(languages: Set<String>) = update { prefs ->
        prefs[Keys.SELECTED_LANGUAGES] = languages.ifEmpty { setOf("English") }
    }

    suspend fun setContentCountry(countryCode: String) = update { prefs ->
        prefs[Keys.CONTENT_COUNTRY] = countryCode.ifBlank { "AUTO" }
    }

    suspend fun toggleGenre(genre: String) = update { prefs ->
        val current = (prefs[Keys.SELECTED_GENRES] ?: setOf("Electronic & Ambient", "Indie & Alternative"))
            .toMutableSet()
        if (genre in current) {
            current.remove(genre)
        } else {
            current.add(genre)
        }
        prefs[Keys.SELECTED_GENRES] = current
    }

    suspend fun setSelectedGenres(genres: Set<String>) = update { prefs ->
        prefs[Keys.SELECTED_GENRES] = genres
    }

    suspend fun setFeedPriorityMode(mode: FeedPriorityMode) = update { prefs ->
        prefs[Keys.FEED_PRIORITY_MODE] = mode.name
    }

    suspend fun setShowPickedForYouShelf(show: Boolean) = update { it[Keys.SHOW_PICKED_FOR_YOU] = show }
    suspend fun setShowGenreMixesShelf(show: Boolean) = update { it[Keys.SHOW_GENRE_MIXES] = show }
    suspend fun setShowRecentlyPlayedShelf(show: Boolean) = update { it[Keys.SHOW_RECENTLY_PLAYED] = show }
    suspend fun setShowArtistsShelf(show: Boolean) = update { it[Keys.SHOW_ARTISTS] = show }

    private suspend fun update(block: (MutablePreferences) -> Unit) {
        context.feedDataStore.edit(block)
    }
}
