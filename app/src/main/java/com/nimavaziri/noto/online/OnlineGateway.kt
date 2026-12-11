package com.nimavaziri.noto.online

import android.content.Context
import com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifest
import kotlinx.coroutines.flow.StateFlow

data class PodcastEpisodeMetadata(
    val title: String,
    val audioUrl: String,
    val publishedText: String,
    val durationSeconds: Long? = null,
    val artworkUrl: String? = null
)

data class ParsedRssFeed(
    val title: String,
    val description: String,
    val coverImageUrl: String? = null,
    val websiteUrl: String? = null,
    val episodes: List<PodcastEpisodeMetadata>
)

data class DownloadedMedia(val filePath: String, val sizeBytes: Long)

data class PlaybackSnapshot(
    val mediaId: String? = null,
    val title: String = "",
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isPaused: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPercent: Int = 0,
    val error: String? = null
)

/** User-triggered online actions only. Core personal data always remains in the local Room database. */
interface OnlineGateway {
    val isOnlineFlavor: Boolean
    val playback: StateFlow<PlaybackSnapshot>

    fun openCastboxDiscovery(context: Context, query: String)
    fun openExternalCustomTab(context: Context, url: String): Result<Unit>
    fun openLocalFile(context: Context, filePath: String, mimeType: String): Result<Unit>
    suspend fun fetchPublicRssFeed(feedUrl: String): Result<ParsedRssFeed>
    suspend fun downloadEpisodeAudio(context: Context, episodeId: Long, audioUrl: String): Result<DownloadedMedia>
    fun playAudio(context: Context, uriOrPath: String, mediaId: String, title: String): Result<Unit>
    fun pauseAudio()
    fun resumeAudio()
    fun seekAudioTo(positionMs: Long)
    fun stopAudio()

    suspend fun fetchSweetThoughtsManifest(manifestUrl: String): Result<SweetThoughtManifest>
    suspend fun fetchSweetThoughtText(contentUrl: String): Result<String>
    suspend fun downloadSweetThoughtAsset(
        context: Context,
        contentId: String,
        assetUrl: String,
        maxBytes: Long
    ): Result<DownloadedMedia>

    fun deleteLocalMedia(context: Context, localFilePath: String?): Boolean
    fun release()
}
