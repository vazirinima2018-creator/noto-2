package com.nimavaziri.noto.online

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifest
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Strict offline: no networking/Custom Tabs. Previously downloaded media can play locally with ExoPlayer. */
object FlavorOnlineGateway : OnlineGateway {
    override val isOnlineFlavor: Boolean = false
    private val _playback = MutableStateFlow(PlaybackSnapshot())
    override val playback: StateFlow<PlaybackSnapshot> = _playback
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var player: ExoPlayer? = null
    private var progressJob: Job? = null
    private var appContext: Context? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = updateSnapshot(player)
        override fun onPlayerError(error: PlaybackException) {
            _playback.value = _playback.value.copy(error = "پخش فایل محلی انجام نشد.", isPlaying = false, isBuffering = false)
        }
    }

    override fun openCastboxDiscovery(context: Context, query: String) = Unit

    override fun openExternalCustomTab(context: Context, url: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("این نسخه کاملاً آفلاین است."))

    override fun openLocalFile(context: Context, filePath: String, mimeType: String): Result<Unit> = runCatching {
        val file = requirePrivateAppFile(context, filePath)
        val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    override suspend fun fetchPublicRssFeed(feedUrl: String): Result<ParsedRssFeed> =
        Result.failure(UnsupportedOperationException("دریافت RSS در نسخهٔ آفلاین خاموش است؛ قسمت‌های قبلاً دانلودشده آفلاین قابل پخش‌اند."))

    override suspend fun downloadEpisodeAudio(context: Context, episodeId: Long, audioUrl: String): Result<DownloadedMedia> =
        Result.failure(UnsupportedOperationException("دانلود نیاز به اینترنت دارد و در نسخهٔ آفلاین وجود ندارد."))

    override fun playAudio(context: Context, uriOrPath: String, mediaId: String, title: String): Result<Unit> = runCatching {
        require(uriOrPath.startsWith("/")) { "در نسخهٔ آفلاین فقط فایل صوتی محلی قابل پخش است." }
        val file = requirePrivateAppFile(context, uriOrPath)
        appContext = context.applicationContext
        val exo = player ?: ExoPlayer.Builder(context.applicationContext)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .also {
                player = it
                it.addListener(playerListener)
                startProgressPolling(it)
            }
        val item = MediaItem.Builder()
            .setMediaId(mediaId)
            .setUri(Uri.fromFile(file))
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setDisplayTitle(title).build())
            .build()
        exo.setMediaItem(item)
        exo.prepare()
        exo.play()
        _playback.value = PlaybackSnapshot(mediaId = mediaId, title = title, isBuffering = true)
    }

    override fun pauseAudio() { player?.pause() }
    override fun resumeAudio() { player?.play() }
    override fun seekAudioTo(positionMs: Long) { player?.seekTo(positionMs.coerceAtLeast(0L)) }
    override fun stopAudio() { player?.stop(); _playback.value = PlaybackSnapshot() }

    private fun startProgressPolling(active: ExoPlayer) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (player === active) {
                updateSnapshot(active)
                delay(500L)
            }
        }
    }

    private fun updateSnapshot(active: Player) {
        val duration = active.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 0L
        val position = active.currentPosition.coerceAtLeast(0L)
        val buffered = if (duration > 0L) ((active.bufferedPosition * 100L) / duration).toInt().coerceIn(0, 100) else 0
        _playback.value = PlaybackSnapshot(
            mediaId = active.currentMediaItem?.mediaId,
            title = active.mediaMetadata.title?.toString().orEmpty(),
            isPlaying = active.isPlaying,
            isBuffering = active.playbackState == Player.STATE_BUFFERING,
            isPaused = !active.isPlaying && active.playbackState == Player.STATE_READY,
            positionMs = position,
            durationMs = duration,
            bufferedPercent = buffered
        )
    }

    override suspend fun fetchSweetThoughtsManifest(manifestUrl: String): Result<SweetThoughtManifest> =
        Result.failure(UnsupportedOperationException("در نسخهٔ آفلاین، فهرست ذخیره‌شده از Room نمایش داده می‌شود."))

    override suspend fun fetchSweetThoughtText(contentUrl: String): Result<String> =
        Result.failure(UnsupportedOperationException("در نسخهٔ آفلاین، متن کش‌شده از Room نمایش داده می‌شود."))

    override suspend fun downloadSweetThoughtAsset(context: Context, contentId: String, assetUrl: String, maxBytes: Long): Result<DownloadedMedia> =
        Result.failure(UnsupportedOperationException("دریافت فایل جدید در نسخهٔ آفلاین غیرفعال است."))

    override fun deleteLocalMedia(context: Context, localFilePath: String?): Boolean {
        if (localFilePath.isNullOrBlank()) return false
        val file = runCatching { requirePrivateAppFile(context, localFilePath) }.getOrNull() ?: return false
        if (_playback.value.mediaId == file.nameWithoutExtension) stopAudio()
        return runCatching { file.delete() }.getOrDefault(false)
    }

    private fun requirePrivateAppFile(context: Context, path: String): File {
        val file = File(path).canonicalFile
        val filesRoot = context.filesDir.canonicalPath + File.separator
        val cacheRoot = context.cacheDir.canonicalPath + File.separator
        require(file.path.startsWith(filesRoot) || file.path.startsWith(cacheRoot)) {
            "فقط فایل‌های خصوصی خود برنامه قابل دسترسی هستند."
        }
        require(file.isFile) { "فایل آفلاین پیدا نشد." }
        return file
    }

    override fun release() {
        progressJob?.cancel()
        progressJob = null
        player?.removeListener(playerListener)
        player?.release()
        player = null
        scope.cancel()
        _playback.value = PlaybackSnapshot()
    }
}
