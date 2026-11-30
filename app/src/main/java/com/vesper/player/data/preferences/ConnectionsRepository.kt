package com.vesper.player.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.connectionsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "vesper_optional_connections"
)

enum class ConnectionService(
    val label: String,
    val hint: String
) {
    YOUTUBE_MUSIC("YouTube Music", "Optional cookie or session token"),
    SPOTIFY("Spotify", "Optional OAuth token for private playlists"),
    SOUNDCLOUD("SoundCloud", "Optional OAuth token"),
    LASTFM_LISTENBRAINZ("Last.fm / ListenBrainz", "Optional scrobble token or username")
}

data class ConnectionState(
    val service: ConnectionService,
    val isConnected: Boolean,
    val accountLabel: String?
)

@Singleton
class ConnectionsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private fun keyFor(service: ConnectionService) = stringPreferencesKey("conn_${service.name}")

    val connections: Flow<List<ConnectionState>> = context.connectionsDataStore.data.map { prefs ->
        ConnectionService.entries.map { service ->
            val token = prefs[keyFor(service)]
            ConnectionState(
                service = service,
                isConnected = !token.isNullOrBlank(),
                accountLabel = token?.takeIf { it.isNotBlank() }?.let { raw ->
                    if (raw.length > 10) "${raw.take(6)}••••" else raw
                }
            )
        }
    }

    suspend fun connect(service: ConnectionService, credential: String) {
        val trimmed = credential.trim()
        if (trimmed.isEmpty()) return
        context.connectionsDataStore.edit { prefs ->
            prefs[keyFor(service)] = trimmed
        }
    }

    suspend fun signOutAndClear(service: ConnectionService) {
        context.connectionsDataStore.edit { prefs ->
            prefs.remove(keyFor(service))
        }
    }
}
