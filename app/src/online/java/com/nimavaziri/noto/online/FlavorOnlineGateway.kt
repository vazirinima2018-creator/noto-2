package com.nimavaziri.noto.online

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Xml
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.FileProvider
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifest
import com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifestValidator
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.xmlpull.v1.XmlPullParser

/** Online-only adapters. No object constructor, app start, or service start performs a network request. */
object FlavorOnlineGateway : OnlineGateway {
    private const val MAX_REDIRECTS = 4
    private const val MAX_RSS_BYTES = 2L * 1024 * 1024
    private const val MAX_RSS_EPISODES = 100
    private const val MAX_MANIFEST_BYTES = 1024L * 1024
    private const val MAX_ARTICLE_BYTES = 768L * 1024
    private const val MAX_ASSET_BYTES = 35L * 1024 * 1024
    private const val MAX_EPISODE_BYTES = 300L * 1024 * 1024
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 25_000
    private const val USER_AGENT = "NOTO/1.3 (Android; user-triggered public content)"

    override val isOnlineFlavor = true
    private val _playback = MutableStateFlow(PlaybackSnapshot())
    override val playback: StateFlow<PlaybackSnapshot> = _playback

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val json = Json { ignoreUnknownKeys = true; isLenient = false }

    @Volatile private var appContext: Context? = null
    @Volatile private var controller: MediaController? = null
    @Volatile private var controllerFuture: ListenableFuture<MediaController>? = null
    @Volatile private var pendingMediaItem: MediaItem? = null
    private var progressJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = updateSnapshot(player)
        override fun onPlayerError(error: PlaybackException) {
            _playback.value = _playback.value.copy(
                isPlaying = false,
                isBuffering = false,
                isPaused = false,
                error = error.message ?: "پخش پادکست با خطا مواجه شد."
            )
        }
    }

    override fun openCastboxDiscovery(context: Context, query: String) {
        appContext = context.applicationContext
        val q = query.trim()
        val url = if (q.isBlank()) "https://castbox.fm" else "https://castbox.fm/Search?q=${Uri.encode(q)}"
        openExternalCustomTab(context, url)
    }

    override fun openExternalCustomTab(context: Context, url: String): Result<Unit> = runCatching {
        appContext = context.applicationContext
        val uri = requireHttpsUri(url)
        val tabs = CustomTabsIntent.Builder()
            .setShowTitle(true)
            .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
            .build()
        try {
            tabs.launchUrl(context, uri)
        } catch (_: Exception) {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).apply {
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    override fun openLocalFile(context: Context, filePath: String, mimeType: String): Result<Unit> = runCatching {
        appContext = context.applicationContext
        val file = requirePrivateAppFile(context, filePath)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    override suspend fun fetchPublicRssFeed(feedUrl: String): Result<ParsedRssFeed> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readHttpsBody(feedUrl, MAX_RSS_BYTES, "application/rss+xml, application/xml, text/xml")
            parseRssXml(bytes.inputStream())
        }
    }

    private fun parseRssXml(inputStream: java.io.InputStream): ParsedRssFeed {
        val parser = Xml.newPullParser().apply {
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            setInput(inputStream, null)
        }
        var channelTitle = "Podcast"
        var description = ""
        var cover: String? = null
        var website: String? = null
        val episodes = mutableListOf<PodcastEpisodeMetadata>()
        var insideItem = false
        var title = ""
        var enclosure = ""
        var published = ""
        var duration: Long? = null
        var artwork: String? = null
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.substringAfter(':').lowercase()) {
                    "item" -> { insideItem = true; title = ""; enclosure = ""; published = ""; duration = null; artwork = null }
                    "title" -> parser.nextText().trim().take(400).let {
                        if (insideItem) title = it else if (channelTitle == "Podcast") channelTitle = it
                    }
                    "description", "summary" -> parser.nextText().trim().take(2_000).let {
                        if (!insideItem && description.isBlank()) description = it
                    }
                    "link" -> {
                        val href = parser.getAttributeValue(null, "href")
                        if (!insideItem && website.isNullOrBlank()) website = href ?: runCatching { parser.nextText().trim() }.getOrNull()
                    }
                    "enclosure" -> if (insideItem) enclosure = parser.getAttributeValue(null, "url").orEmpty()
                    "image" -> {
                        val href = parser.getAttributeValue(null, "href") ?: parser.getAttributeValue(null, "url")
                        if (insideItem) artwork = href ?: artwork else cover = href ?: cover
                    }
                    "url" -> if (!insideItem && cover.isNullOrBlank()) cover = parser.nextText().trim()
                    "pubdate", "published" -> if (insideItem) published = parser.nextText().trim().take(160)
                    "duration" -> if (insideItem) duration = parseDuration(parser.nextText())
                }
                XmlPullParser.END_TAG -> if (parser.name.substringAfter(':').equals("item", true)) {
                    if (title.isNotBlank() && isSafeHttps(enclosure) && episodes.size < MAX_RSS_EPISODES) {
                        episodes += PodcastEpisodeMetadata(title, enclosure, published, duration, artwork?.takeIf(::isSafeHttps))
                    }
                    insideItem = false
                }
            }
            event = parser.next()
        }
        return ParsedRssFeed(channelTitle, description, cover?.takeIf(::isSafeHttps), website?.takeIf(::isSafeHttps), episodes)
    }

    private fun parseDuration(value: String): Long? {
        value.trim().toLongOrNull()?.let { return it.takeIf { seconds -> seconds >= 0L } }
        val parts = value.trim().split(':').mapNotNull { it.toLongOrNull() }
        if (parts.size !in 2..3) return null
        return if (parts.size == 2) parts[0] * 60 + parts[1] else parts[0] * 3600 + parts[1] * 60 + parts[2]
    }

    override suspend fun fetchSweetThoughtsManifest(manifestUrl: String): Result<SweetThoughtManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = readHttpsBody(manifestUrl, MAX_MANIFEST_BYTES, "application/json")
            val manifest = json.decodeFromString<SweetThoughtManifest>(bytes.decodeToString())
            SweetThoughtManifestValidator.validate(manifest, manifestUrl)
            manifest
        }
    }

    override suspend fun fetchSweetThoughtText(contentUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val (bytes, mime) = readHttpsBodyWithType(contentUrl, MAX_ARTICLE_BYTES, "text/plain, text/markdown")
            require(mime.contains("text/plain") || mime.contains("text/markdown")) {
                "مقاله باید متن ساده یا Markdown باشد؛ محتوای HTML پذیرفته نمی‌شود."
            }
            bytes.decodeToString().removePrefix("\uFEFF")
        }
    }

    override suspend fun downloadEpisodeAudio(context: Context, episodeId: Long, audioUrl: String): Result<DownloadedMedia> {
        appContext = context.applicationContext
        return downloadPrivate(context, "podcasts", "episode_$episodeId", audioUrl, MAX_EPISODE_BYTES)
    }

    override suspend fun downloadSweetThoughtAsset(
        context: Context,
        contentId: String,
        assetUrl: String,
        maxBytes: Long
    ): Result<DownloadedMedia> {
        appContext = context.applicationContext
        val safeName = contentId.hashCode().toUInt().toString(16)
        return downloadPrivate(context, "sweet-thoughts", safeName, assetUrl, maxBytes.coerceIn(1, MAX_ASSET_BYTES))
    }

    private suspend fun downloadPrivate(
        context: Context,
        folder: String,
        name: String,
        url: String,
        limit: Long
    ): Result<DownloadedMedia> = withContext(Dispatchers.IO) {
        runCatching {
            val (bytes, mime) = readHttpsBodyWithType(url, limit, "audio/*, image/*, application/pdf, application/octet-stream")
            val extension = when {
                mime.contains("pdf") -> ".pdf"
                mime.contains("png") -> ".png"
                mime.contains("webp") -> ".webp"
                mime.contains("jpeg") || mime.contains("jpg") -> ".jpg"
                mime.contains("mpeg") || mime.contains("mp3") -> ".mp3"
                mime.contains("ogg") -> ".ogg"
                mime.contains("mp4") || mime.contains("m4a") -> ".m4a"
                else -> ".bin"
            }
            val directory = File(context.filesDir, folder).apply { mkdirs() }
            val target = File(directory, "$name$extension")
            val part = File(directory, "$name$extension.part")
            FileOutputStream(part).use { it.write(bytes) }
            check(part.renameTo(target)) { "ذخیره فایل در فضای خصوصی برنامه انجام نشد." }
            DownloadedMedia(target.canonicalPath, target.length())
        }
    }

    override fun playAudio(context: Context, uriOrPath: String, mediaId: String, title: String): Result<Unit> = runCatching {
        appContext = context.applicationContext
        val uri = if (uriOrPath.startsWith("/")) Uri.fromFile(requirePrivateAppFile(context, uriOrPath)) else requireHttpsUri(uriOrPath)
        val item = MediaItem.Builder()
            .setMediaId(mediaId.take(120))
            .setUri(uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title.take(240)).setDisplayTitle(title.take(240)).build())
            .build()
        val future = controllerFor(context)
        val readyController = controller
        if (readyController != null) {
            readyController.setMediaItem(item)
            readyController.prepare()
            readyController.play()
        } else {
            pendingMediaItem = item
        }
        _playback.value = PlaybackSnapshot(mediaId = mediaId, title = title, isBuffering = true)
        future.addListener({
            runCatching { future.get() }
                .onFailure { _playback.value = _playback.value.copy(error = it.message ?: "اتصال MediaSession انجام نشد.") }
        }, MoreExecutors.directExecutor())
    }

    override fun pauseAudio() { controller?.pause() }
    override fun resumeAudio() { controller?.play() }
    override fun seekAudioTo(positionMs: Long) { controller?.seekTo(positionMs.coerceAtLeast(0L)) }
    override fun stopAudio() {
        pendingMediaItem = null
        controller?.stop()
        _playback.value = PlaybackSnapshot()
    }

    private fun controllerFor(context: Context): ListenableFuture<MediaController> {
        appContext = context.applicationContext
        controllerFuture?.takeUnless { it.isCancelled }?.let { return it }
        controller?.let { return Futures.immediateFuture(it) }
        val app = context.applicationContext
        val token = SessionToken(app, ComponentName(app, NotoPlaybackService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val player = future.get()
                controller = player
                player.addListener(playerListener)
                startProgressPolling(player)
                pendingMediaItem?.let { item ->
                    pendingMediaItem = null
                    player.setMediaItem(item)
                    player.prepare()
                    player.play()
                }
                updateSnapshot(player)
            }.onFailure { _playback.value = _playback.value.copy(error = it.message ?: "اتصال پخش‌گر انجام نشد.") }
        }, MoreExecutors.directExecutor())
        return future
    }

    private fun startProgressPolling(player: Player) {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (controller === player) {
                updateSnapshot(player)
                delay(450L)
            }
        }
    }

    private fun updateSnapshot(player: Player) {
        val duration = player.duration.takeIf { it > 0L && it != C.TIME_UNSET } ?: 0L
        val position = player.currentPosition.coerceAtLeast(0L)
        val buffered = if (duration > 0L) ((player.bufferedPosition * 100L) / duration).toInt().coerceIn(0, 100) else 0
        _playback.value = PlaybackSnapshot(
            mediaId = player.currentMediaItem?.mediaId,
            title = player.mediaMetadata.title?.toString().orEmpty(),
            isPlaying = player.isPlaying,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            isPaused = !player.isPlaying && player.playbackState == Player.STATE_READY,
            positionMs = position,
            durationMs = duration,
            bufferedPercent = buffered
        )
    }

    override fun deleteLocalMedia(context: Context, localFilePath: String?): Boolean {
        if (localFilePath.isNullOrBlank()) return false
        val file = runCatching { requirePrivateAppFile(context, localFilePath) }.getOrNull() ?: return false
        if (_playback.value.mediaId == localFilePath || _playback.value.mediaId == file.nameWithoutExtension) stopAudio()
        return runCatching { file.delete() }.getOrDefault(false)
    }

    private fun requirePrivateAppFile(context: Context, path: String): File {
        val file = File(path).canonicalFile
        val root = context.filesDir.canonicalPath + File.separator
        require(file.path.startsWith(root)) { "فقط فایل‌های دانلودشدهٔ خصوصی برنامه قابل دسترسی هستند." }
        require(file.isFile) { "فایل دانلودشده پیدا نشد." }
        return file
    }

    override fun release() {
        progressJob?.cancel()
        progressJob = null
        controller?.removeListener(playerListener)
        controllerFuture?.let(MediaController::releaseFuture)
        controllerFuture = null
        controller = null
        pendingMediaItem = null
        _playback.value = PlaybackSnapshot()
    }

    private fun requireHttpsUri(raw: String): Uri {
        val uri = SweetThoughtManifestValidator.requireSafeHttpsUrl(raw.trim())
        return Uri.parse(uri.toASCIIString())
    }

    private fun isSafeHttps(raw: String): Boolean =
        runCatching { SweetThoughtManifestValidator.requireSafeHttpsUrl(raw); true }.getOrDefault(false)

    private suspend fun readHttpsBody(raw: String, limit: Long, accept: String): ByteArray =
        readHttpsBodyWithType(raw, limit, accept).first

    private suspend fun readHttpsBodyWithType(raw: String, limit: Long, accept: String): Pair<ByteArray, String> = withContext(Dispatchers.IO) {
        var uri = SweetThoughtManifestValidator.requireSafeHttpsUrl(raw.trim())
        repeat(MAX_REDIRECTS + 1) { hop ->
            val connection = (URL(uri.toString()).openConnection() as HttpsURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                requestMethod = "GET"
                setRequestProperty("Accept", accept)
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                val code = connection.responseCode
                if (code in 300..399) {
                    require(hop < MAX_REDIRECTS) { "redirectهای منبع از حد مجاز بیشتر شد." }
                    val location = connection.getHeaderField("Location") ?: error("redirect بدون Location")
                    uri = SweetThoughtManifestValidator.requireSafeHttpsUrl(uri.resolve(location).toString())
                } else {
                    check(code in 200..299) { "سرور پاسخ HTTP $code داد." }
                    val declared = connection.contentLengthLong
                    require(declared <= 0L || declared <= limit) { "فایل از سقف حجم مجاز بزرگ‌تر است." }
                    val mime = (connection.contentType ?: "application/octet-stream").substringBefore(';').trim().lowercase()
                    val out = ByteArrayOutputStream(minOf(if (declared > 0L) declared.toInt() else 8192, 64 * 1024))
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                            require(total <= limit) { "فایل از سقف حجم مجاز بزرگ‌تر است." }
                            out.write(buffer, 0, read)
                        }
                    }
                    return@withContext out.toByteArray() to mime
                }
            } finally {
                connection.disconnect()
            }
        }
        error("redirect نامعتبر")
    }
}
