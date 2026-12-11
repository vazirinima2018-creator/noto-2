package com.nimavaziri.noto.ui

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nimavaziri.noto.R
import com.nimavaziri.noto.data.preferences.DEFAULT_SWEET_THOUGHTS_MANIFEST_URL
import com.nimavaziri.noto.data.preferences.ThemePreference
import com.nimavaziri.noto.data.preferences.UserPreferences
import com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifestValidator
import com.nimavaziri.noto.domain.text.PersianNormalizer
import com.nimavaziri.noto.online.OnlineGateway
import kotlinx.coroutines.launch

enum class MoreDestination {
    SWEET_THOUGHTS,
    PODCAST,
    ONLINE_TOOLS,
    BACKUP_RESTORE,
    SETTINGS,
    ABOUT
}

private fun isNetworkConnected(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

private fun formatMillis(ms: Long, isPersian: Boolean): String {
    if (ms <= 0L) return if (isPersian) "۰۰:۰۰" else "00:00"
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val raw = "%02d:%02d".format(mins, secs)
    return if (isPersian) PersianNormalizer.toPersianDigits(raw) else raw
}

@Composable
fun MoreContainerScreen(
    destination: MoreDestination?,
    onSelectDestination: (MoreDestination?) -> Unit,
    viewModel: NotoViewModel,
    onlineGateway: OnlineGateway,
    prefs: UserPreferences,
    onEditProfile: () -> Unit
) {
    if (destination != null) {
        BackHandler { onSelectDestination(null) }
    }
    val isPersian = prefs.languageTag.startsWith("fa")

    when (destination) {
        null -> MoreRootList(
            prefs = prefs,
            isPersian = isPersian,
            onEditProfile = onEditProfile,
            onSelect = onSelectDestination
        )
        MoreDestination.SWEET_THOUGHTS -> SweetThoughtsScreen(
            viewModel = viewModel,
            onlineGateway = onlineGateway,
            isPersian = isPersian,
            onBack = { onSelectDestination(null) }
        )
        MoreDestination.PODCAST -> PodcastScreen(
            viewModel = viewModel,
            onlineGateway = onlineGateway,
            isPersian = isPersian,
            onBack = { onSelectDestination(null) }
        )
        MoreDestination.ONLINE_TOOLS -> OnlineToolsScreen(
            onlineGateway = onlineGateway,
            isPersian = isPersian,
            onOpenSweetThoughts = { onSelectDestination(MoreDestination.SWEET_THOUGHTS) },
            onBack = { onSelectDestination(null) }
        )
        MoreDestination.BACKUP_RESTORE -> BackupRestoreScreen(
            viewModel = viewModel,
            onBack = { onSelectDestination(null) }
        )
        MoreDestination.SETTINGS -> SettingsScreen(
            viewModel = viewModel,
            onBack = { onSelectDestination(null) }
        )
        MoreDestination.ABOUT -> AboutScreen(
            onBack = { onSelectDestination(null) }
        )
    }
}

@Composable
private fun MoreRootList(
    prefs: UserPreferences,
    isPersian: Boolean,
    onEditProfile: () -> Unit,
    onSelect: (MoreDestination) -> Unit
) {
    val items = listOf(
        Triple(MoreDestination.SWEET_THOUGHTS, Icons.Rounded.AutoAwesome, R.string.sweet_thoughts_title to R.string.sweet_thoughts_subtitle),
        Triple(MoreDestination.PODCAST, Icons.Rounded.Headphones, R.string.more_podcast_title to R.string.more_podcast_sub),
        Triple(MoreDestination.ONLINE_TOOLS, Icons.Rounded.OpenInBrowser, R.string.more_online_title to R.string.more_online_sub),
        Triple(MoreDestination.BACKUP_RESTORE, Icons.Rounded.Backup, R.string.more_backup_title to R.string.more_backup_sub),
        Triple(MoreDestination.SETTINGS, Icons.Rounded.Settings, R.string.more_settings_title to R.string.more_settings_sub),
        Triple(MoreDestination.ABOUT, Icons.Rounded.Info, R.string.more_about_title to R.string.more_about_sub)
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            UserProfileBannerCard(
                prefs = prefs,
                isPersian = isPersian,
                pageContextLabel = if (isPersian) "پروفایلِ" else "Profile:",
                onEditClick = onEditProfile
            )
        }
        items(items) { (dest, icon, resPair) ->
            MoreMenuItem(
                icon = icon,
                title = stringResource(resPair.first),
                subtitle = stringResource(resPair.second),
                onClick = { onSelect(dest) }
            )
        }
    }
}

@Composable
private fun MoreMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 64.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SubScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(
            onClick = onBack,
            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.action_close))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.weight(1f)
        )
    }
}

/* ============================================================================
   MODULE 6: PODCASTS (Library, RSS, Play/Pause/Seek/Progress/Duration, Offline)
   ============================================================================ */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PodcastScreen(
    viewModel: NotoViewModel,
    onlineGateway: OnlineGateway,
    isPersian: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val feeds by viewModel.podcastFeeds.collectAsStateWithLifecycle()
    val episodes by viewModel.podcastEpisodes.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val isLoading by viewModel.podcastLoading.collectAsStateWithLifecycle()
    val podcastError by viewModel.podcastError.collectAsStateWithLifecycle()
    val downloadingId by viewModel.downloadingEpisodeId.collectAsStateWithLifecycle()

    var castboxQuery by rememberSaveable { mutableStateOf("") }
    var rssUrl by rememberSaveable { mutableStateOf("") }
    var urlError by rememberSaveable { mutableStateOf<String?>(null) }

    val totalBytes = episodes.sumOf { it.localBytes }
    val storageFormatted = "%.2f MB".format(totalBytes / (1024.0 * 1024.0))

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SubScreenHeader(stringResource(R.string.more_podcast_title), onBack) }

        // Active Media3 Playback Controller Card
        if (playback.mediaId != null || playback.isBuffering || playback.error != null) {
            item {
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = playback.title.ifBlank { stringResource(R.string.more_podcast_title) },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (playback.isBuffering) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = stringResource(R.string.podcast_buffering),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (playback.error != null) {
                            Text(
                                text = playback.error ?: stringResource(R.string.podcast_playback_error),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        val durationMs = playback.durationMs.coerceAtLeast(0L)
                        var dragFraction by remember(playback.mediaId, playback.positionMs) {
                            mutableFloatStateOf(
                                if (durationMs > 0L) (playback.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                            )
                        }
                        if (durationMs > 0L) {
                            Slider(
                                value = dragFraction,
                                onValueChange = { dragFraction = it },
                                onValueChangeFinished = {
                                    viewModel.seekPlayback((dragFraction * durationMs).toLong())
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatMillis(playback.positionMs, isPersian),
                                    style = MaterialTheme.typography.labelMedium
                                )
                                Text(
                                    text = formatMillis(durationMs, isPersian),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        } else if (!playback.isBuffering && playback.error == null) {
                            Text(
                                text = "${formatMillis(playback.positionMs, isPersian)} • ${stringResource(R.string.podcast_duration_unknown)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    if (playback.isPlaying) viewModel.pausePlayback()
                                    else viewModel.resumePlayback()
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.podcast_play_pause)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (playback.isPlaying) {
                                        if (isPersian) "مکث" else "Pause"
                                    } else {
                                        if (isPersian) "ادامه پخش" else "Resume"
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.stopPlayback() },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null)
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.podcast_stop))
                            }
                        }
                        Text(
                            text = stringResource(R.string.podcast_background_note),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (!onlineGateway.isOnlineFlavor) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = stringResource(R.string.podcast_offline_flavor_notice),
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = rssUrl,
                            onValueChange = { rssUrl = it; urlError = null },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.podcast_rss_label)) },
                            placeholder = { Text("https://...") },
                            isError = urlError != null,
                            supportingText = urlError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = {
                                val check = runCatching { SweetThoughtManifestValidator.requireSafeHttpsUrl(rssUrl) }
                                if (check.isFailure) {
                                    urlError = check.exceptionOrNull()?.message
                                } else if (!isNetworkConnected(context)) {
                                    urlError = if (isPersian) "اتصال اینترنت برقرار نیست." else "No internet connection."
                                } else {
                                    viewModel.fetchPodcastRss(rssUrl)
                                }
                            },
                            enabled = rssUrl.isNotBlank() && !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(stringResource(R.string.podcast_add_rss))
                        }
                        if (podcastError != null) {
                            Text(
                                text = podcastError ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Text(
                            text = stringResource(R.string.podcast_data_note),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = castboxQuery,
                            onValueChange = { castboxQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.podcast_castbox_btn)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        Button(
                            onClick = { onlineGateway.openCastboxDiscovery(context, castboxQuery) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(stringResource(R.string.podcast_castbox_btn))
                        }
                        Text(
                            text = stringResource(R.string.podcast_castbox_explain),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (feeds.isNotEmpty()) {
            item {
                Text(
                    text = if (isPersian) "کتابخانهٔ پادکست‌های ذخیره‌شده" else "Saved Podcast Library",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            items(feeds, key = { "feed_${it.id}" }) { feed ->
                val feedEpisodes = episodes.filter { it.feedId == feed.id }
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(feed.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (onlineGateway.isOnlineFlavor) {
                                IconButton(
                                    onClick = { viewModel.fetchPodcastRss(feed.feedUrl) },
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = if (isPersian) "تازه‌سازی" else "Refresh")
                                }
                            }
                        }
                        if (feed.description.isNotBlank()) {
                            Text(
                                text = feed.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (isPersian) "${PersianNormalizer.toPersianDigits(feedEpisodes.size.toString())} قسمت" else "${feedEpisodes.size} episodes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.podcast_storage_used, storageFormatted),
                style = MaterialTheme.typography.labelLarge
            )
        }

        if (episodes.isEmpty()) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = if (isPersian) {
                            "هنوز پادکستی اضافه نکرده‌ای. نشانی یک فید RSS عمومی با HTTPS را در بالا وارد کن تا قسمت‌ها نمایش داده شوند."
                        } else {
                            "No podcast episodes yet. Enter a public HTTPS RSS feed URL above to load episodes."
                        },
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(episodes, key = { it.id }) { ep ->
                val mediaId = "ep_${ep.id}"
                val isCurrent = playback.mediaId == mediaId
                val isEpDownloading = downloadingId == ep.id
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(ep.title, style = MaterialTheme.typography.titleMedium)
                        val meta = buildList {
                            if (ep.publishedText.isNotBlank()) add(ep.publishedText)
                            ep.durationSeconds?.let { sec -> add(formatMillis(sec * 1000L, isPersian)) }
                            if (ep.localFilePath != null) add(if (isPersian) "ذخیره آفلاین" else "Downloaded")
                        }.joinToString(" • ")
                        if (meta.isNotBlank()) {
                            Text(meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            val canPlay = ep.localFilePath != null || onlineGateway.isOnlineFlavor
                            if (canPlay) {
                                Button(
                                    onClick = {
                                        if (isCurrent && playback.isPlaying) viewModel.pausePlayback()
                                        else if (isCurrent && playback.isPaused) viewModel.resumePlayback()
                                        else viewModel.playEpisode(ep)
                                    },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(
                                        when {
                                            isCurrent && playback.isPlaying -> if (isPersian) "مکث" else "Pause"
                                            isCurrent && playback.isPaused -> if (isPersian) "ادامه" else "Resume"
                                            ep.localFilePath != null -> stringResource(R.string.podcast_play_offline)
                                            else -> stringResource(R.string.podcast_stream)
                                        }
                                    )
                                }
                            }
                            if (onlineGateway.isOnlineFlavor && ep.localFilePath == null) {
                                OutlinedButton(
                                    onClick = { viewModel.downloadEpisode(ep) },
                                    enabled = !isEpDownloading,
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(
                                        if (isEpDownloading) {
                                            if (isPersian) "در حال دانلود…" else "Downloading…"
                                        } else {
                                            stringResource(R.string.podcast_download)
                                        }
                                    )
                                }
                            }
                            if (ep.localFilePath != null) {
                                OutlinedButton(
                                    onClick = { viewModel.deleteDownloadedEpisode(ep) },
                                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                                ) {
                                    Text(
                                        stringResource(R.string.podcast_delete_file),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
   MODULE 5: ONLINE TOOLS (Validated HTTPS Custom Tabs + Network Status + No Fakes)
   ============================================================================ */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnlineToolsScreen(
    onlineGateway: OnlineGateway,
    isPersian: Boolean,
    onOpenSweetThoughts: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var customUrl by rememberSaveable { mutableStateOf("") }
    var urlError by rememberSaveable { mutableStateOf<String?>(null) }
    var lastStatus by rememberSaveable { mutableStateOf<String?>(null) }
    val networkOnline = remember(customUrl) { isNetworkConnected(context) }

    fun launchSafe(url: String, label: String) {
        if (!isNetworkConnected(context)) {
            urlError = if (isPersian) {
                "اینترنت در دسترس نیست. پس از اتصال دوباره تلاش کنید."
            } else {
                "No internet connection. Reconnect and try again."
            }
            return
        }
        val validated = runCatching { SweetThoughtManifestValidator.requireSafeHttpsUrl(url) }
        if (validated.isFailure) {
            urlError = validated.exceptionOrNull()?.message
            return
        }
        onlineGateway.openExternalCustomTab(context, validated.getOrThrow().toASCIIString())
            .onSuccess {
                urlError = null
                lastStatus = if (isPersian) "«$label» در تب امن مرورگر باز شد." else "Opened $label in Custom Tab."
            }
            .onFailure { err ->
                urlError = err.message ?: if (isPersian) "مرورگر برای بازکردن لینک پیدا نشد." else "Could not open browser tab."
            }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { SubScreenHeader(stringResource(R.string.more_online_title), onBack) }

        if (!onlineGateway.isOnlineFlavor) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = stringResource(R.string.online_offline_flavor_notice),
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            item {
                Surface(
                    color = if (networkOnline) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (networkOnline) {
                            if (isPersian) "وضعیت شبکه: متصل — تمام پیوندها از طریق HTTPS و Custom Tabs باز می‌شوند."
                            else "Network status: Connected — links open via HTTPS Custom Tabs."
                        } else {
                            if (isPersian) "وضعیت شبکه: آفلاین — ابزارهای وب نیازمند اتصال اینترنت هستند؛ کارها و یادداشت‌ها بدون اینترنت فعال‌اند."
                            else "Network status: Offline — web tools require internet while tasks & notes work offline."
                        },
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (lastStatus != null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = lastStatus ?: "",
                            modifier = Modifier.padding(14.dp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                launchSafe(context.getString(R.string.chatgpt_official_url), "ChatGPT")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 52.dp),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(stringResource(R.string.online_open_chatgpt))
                        }
                        Text(
                            text = stringResource(R.string.online_honest_notice),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Free curated public web tools (zero paid APIs)
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (isPersian) "ابزارهای رایگان و بخش افکار شیرین" else "Free Web Shortcuts & Sweet Thoughts",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onOpenSweetThoughts,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(stringResource(R.string.sweet_thoughts_title))
                            }
                            OutlinedButton(
                                onClick = { launchSafe("https://fa.wikipedia.org/", "ویکی‌پدیا فارسی") },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text(if (isPersian) "ویکی‌پدیا فارسی" else "Persian Wikipedia")
                            }
                            OutlinedButton(
                                onClick = { launchSafe("https://duckduckgo.com/", "DuckDuckGo") },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Text("DuckDuckGo")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = customUrl,
                            onValueChange = { customUrl = it; urlError = null },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.online_custom_url_label)) },
                            placeholder = { Text("https://example.com") },
                            isError = urlError != null,
                            supportingText = urlError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                        OutlinedButton(
                            onClick = { launchSafe(customUrl, customUrl.trim()) },
                            enabled = customUrl.isNotBlank(),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(stringResource(R.string.online_open_url))
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
   BACKUP & RESTORE
   ============================================================================ */
@Composable
private fun BackupRestoreScreen(
    viewModel: NotoViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preview by viewModel.backupPreview.collectAsStateWithLifecycle()

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val jsonText = viewModel.buildJsonBackup()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(jsonText.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val exportMdLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val mdText = viewModel.buildMarkdownExport()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(mdText.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!raw.isNullOrBlank()) {
                viewModel.inspectBackupJson(raw)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { SubScreenHeader(stringResource(R.string.more_backup_title), onBack) }

        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Text(
                    text = stringResource(R.string.backup_safety_note),
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Button(
                onClick = { exportJsonLauncher.launch("noto_backup_v2.json") },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(stringResource(R.string.backup_export_json))
            }
        }

        item {
            OutlinedButton(
                onClick = { importJsonLauncher.launch(arrayOf("application/json", "text/*")) },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(stringResource(R.string.backup_import_json))
            }
        }

        item {
            OutlinedButton(
                onClick = { exportMdLauncher.launch("noto_export.md") },
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(stringResource(R.string.backup_export_md))
            }
        }

        preview?.let { p ->
            item {
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            stringResource(R.string.backup_preview_title, p.schemaVersion),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            stringResource(
                                R.string.backup_preview_counts,
                                p.projectCount,
                                p.noteCount,
                                p.taskCount,
                                p.linkedTaskNotePairs
                            )
                        )
                        Button(
                            onClick = { viewModel.confirmRestoreBackup(replaceExisting = false) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(stringResource(R.string.backup_confirm_merge))
                        }
                        OutlinedButton(
                            onClick = { viewModel.confirmRestoreBackup(replaceExisting = true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                stringResource(R.string.backup_confirm_replace),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        TextButton(onClick = viewModel::dismissBackupPreview) {
                            Text(stringResource(R.string.action_cancel))
                        }
                    }
                }
            }
        }
    }
}

/* ============================================================================
   SETTINGS (Language, Theme, Sweet Thoughts Manifest URL, Explicit Profile Reset, Battery)
   ============================================================================ */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsScreen(
    viewModel: NotoViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    var manifestInput by rememberSaveable(prefs.sweetThoughtsManifestUrl) {
        mutableStateOf(prefs.sweetThoughtsManifestUrl)
    }
    var manifestError by rememberSaveable { mutableStateOf<String?>(null) }
    var showResetConfirm by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { SubScreenHeader(stringResource(R.string.more_settings_title), onBack) }

        item {
            Text(stringResource(R.string.settings_language), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.languageTag.startsWith("fa"),
                    onClick = { viewModel.setLanguage("fa") },
                    label = { Text(stringResource(R.string.lang_persian)) }
                )
                FilterChip(
                    selected = prefs.languageTag.startsWith("en"),
                    onClick = { viewModel.setLanguage("en") },
                    label = { Text(stringResource(R.string.lang_english)) }
                )
            }
        }

        item {
            Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.theme == ThemePreference.SYSTEM,
                    onClick = { viewModel.setTheme(ThemePreference.SYSTEM) },
                    label = { Text(stringResource(R.string.theme_system)) }
                )
                FilterChip(
                    selected = prefs.theme == ThemePreference.LIGHT,
                    onClick = { viewModel.setTheme(ThemePreference.LIGHT) },
                    label = { Text(stringResource(R.string.theme_light)) }
                )
                FilterChip(
                    selected = prefs.theme == ThemePreference.DARK,
                    onClick = { viewModel.setTheme(ThemePreference.DARK) },
                    label = { Text(stringResource(R.string.theme_dark)) }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.settings_pin_podcast),
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = prefs.showPodcastShortcutOnToday,
                    onCheckedChange = viewModel::setPinPodcast
                )
            }
        }

        // Configurable Sweet Thoughts HTTPS Source (preconfigured with production Cloudflare endpoint)
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        stringResource(R.string.sweet_thoughts_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedTextField(
                        value = manifestInput,
                        onValueChange = { manifestInput = it; manifestError = null },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.sweet_thoughts_manifest_url)) },
                        placeholder = { Text(stringResource(R.string.sweet_thoughts_manifest_hint)) },
                        isError = manifestError != null,
                        supportingText = manifestError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val check = runCatching {
                                    if (manifestInput.isNotBlank()) SweetThoughtManifestValidator.requireSafeHttpsUrl(manifestInput)
                                }
                                if (check.isFailure) {
                                    manifestError = check.exceptionOrNull()?.message
                                } else {
                                    viewModel.setSweetThoughtsManifestUrl(manifestInput)
                                }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(stringResource(R.string.sweet_thoughts_save_source))
                        }
                        OutlinedButton(
                            onClick = {
                                manifestInput = DEFAULT_SWEET_THOUGHTS_MANIFEST_URL
                                manifestError = null
                                viewModel.setSweetThoughtsManifestUrl(DEFAULT_SWEET_THOUGHTS_MANIFEST_URL)
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(if (prefs.languageTag.startsWith("fa")) "بازگشت به منبع پیش‌فرض" else "Reset default")
                        }
                    }
                }
            }
        }

        // Explicit Profile Reset (requires confirmation; preserves tasks/notes/finances/interests)
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.profile_reset),
                        style = MaterialTheme.typography.titleMedium
                    )
                    OutlinedButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.profile_reset),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        stringResource(R.string.settings_battery_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        stringResource(R.string.settings_battery_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            viewModel.sendTestNotification(
                                if (prefs.languageTag.startsWith("fa")) "اعلان یادآور کارهای NOTO روی گوشی شما فعال و آماده است!"
                                else "NOTO local task reminder notifications are active!"
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            if (prefs.languageTag.startsWith("fa")) "ارسال نوتیفیکیشن آزمایشی همین الان"
                            else "Send Test Notification Now"
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(stringResource(R.string.settings_open_app_info))
                    }
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text(stringResource(R.string.profile_reset_confirm_title)) },
            text = { Text(stringResource(R.string.profile_reset_confirm_message)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirm = false
                        viewModel.resetUserProfile()
                    }
                ) {
                    Text(stringResource(R.string.action_done))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

/* ============================================================================
   MODULE 3: SIMPLIFIED ABOUT SCREEN (Minimalist: ONLY Creator & Version)
   ============================================================================ */
@Composable
private fun AboutScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SubScreenHeader(stringResource(R.string.more_about_title), onBack)

        OutlinedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.about_creator_name),
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = stringResource(R.string.app_version_display),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
