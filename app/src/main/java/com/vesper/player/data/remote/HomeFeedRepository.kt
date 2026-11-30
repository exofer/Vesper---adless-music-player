package com.vesper.player.data.remote

import com.vesper.player.domain.model.AudioSourceType
import com.vesper.player.domain.model.FeedPreferences
import com.vesper.player.domain.model.FeedPriorityMode
import com.vesper.player.domain.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class HomeFeedShelf(
    val id: String,
    val title: String,
    val tracks: List<Track>
)

@Singleton
class HomeFeedRepository @Inject constructor(
    private val streamRepository: AccountlessStreamRepository
) {
    suspend fun generateLocalizedShelves(
        prefs: FeedPreferences,
        localTracks: List<Track>
    ): List<HomeFeedShelf> = withContext(Dispatchers.IO) {
        streamRepository.configureRegion(prefs.selectedLanguages, prefs.contentCountry)

        val languages = prefs.selectedLanguages.toList().ifEmpty { listOf("English") }
        val genres = prefs.selectedGenres.toList()
        val shelves = mutableListOf<HomeFeedShelf>()

        coroutineScope {
            val pickedDeferred = if (prefs.showPickedForYouShelf) {
                async {
                    val primaryLang = languages.first()
                    val primaryGenre = genres.firstOrNull() ?: "Chill"
                    val regionHint = if (prefs.contentCountry != "AUTO" && prefs.contentCountry != "GLOBAL") {
                        " ${prefs.contentCountry}"
                    } else {
                        ""
                    }
                    val query = buildString {
                        if (!primaryLang.equals("English", ignoreCase = true)) {
                            append(primaryLang).append(' ')
                        }
                        append(primaryGenre).append(" music").append(regionHint)
                    }
                    val remote = runCatching {
                        streamRepository.searchTracks(query, AudioSourceType.YOUTUBE_MUSIC, limit = 8).tracks
                    }.getOrDefault(emptyList())

                    val combined = prioritizeTracks(
                        localTracks = localTracks,
                        remoteTracks = remote,
                        mode = prefs.feedPriorityMode
                    ).take(10)

                    if (combined.isNotEmpty()) {
                        val langSummary = languages.take(2).joinToString(" & ")
                        HomeFeedShelf(
                            id = "picked_for_you",
                            title = "Picked For You in $langSummary",
                            tracks = combined
                        )
                    } else {
                        null
                    }
                }
            } else {
                null
            }

            val genreDeferreds = if (prefs.showGenreMixesShelf && genres.isNotEmpty()) {
                genres.take(2).map { genre ->
                    async {
                        val keyword = genre.substringBefore(" &").trim()
                        val matchingLocal = localTracks.filter {
                            it.genre.contains(keyword, ignoreCase = true) ||
                                it.album.contains(keyword, ignoreCase = true)
                        }
                        val langPrefix = languages.firstOrNull()
                            ?.takeUnless { it.equals("English", ignoreCase = true) || it.equals("Instrumental", ignoreCase = true) }
                            ?.let { "$it " }
                            ?: ""
                        val remote = runCatching {
                            streamRepository.searchTracks("$langPrefix$genre mix", AudioSourceType.YOUTUBE_MUSIC, limit = 6).tracks
                        }.getOrDefault(emptyList())

                        val combined = prioritizeTracks(
                            localTracks = matchingLocal.ifEmpty { localTracks.take(2) },
                            remoteTracks = remote,
                            mode = prefs.feedPriorityMode
                        ).take(8)

                        if (combined.isNotEmpty()) {
                            HomeFeedShelf(
                                id = "genre_${genre.lowercase().replace(" ", "_")}",
                                title = "$genre Mixes",
                                tracks = combined
                            )
                        } else {
                            null
                        }
                    }
                }
            } else {
                emptyList()
            }

            pickedDeferred?.await()?.let { shelves.add(it) }
            genreDeferreds.forEach { deferred ->
                deferred.await()?.let { shelves.add(it) }
            }
        }

        shelves
    }

    private fun prioritizeTracks(
        localTracks: List<Track>,
        remoteTracks: List<Track>,
        mode: FeedPriorityMode
    ): List<Track> {
        val merged = when (mode) {
            FeedPriorityMode.LOCAL_FIRST -> localTracks + remoteTracks
            FeedPriorityMode.DISCOVERY_CHARTS -> remoteTracks + localTracks
            FeedPriorityMode.BALANCED_MIX -> {
                val interleaved = mutableListOf<Track>()
                val maxLen = maxOf(localTracks.size, remoteTracks.size)
                for (i in 0 until maxLen) {
                    if (i < remoteTracks.size) interleaved.add(remoteTracks[i])
                    if (i < localTracks.size) interleaved.add(localTracks[i])
                }
                interleaved
            }
        }
        return merged.distinctBy { it.id }
    }
}
