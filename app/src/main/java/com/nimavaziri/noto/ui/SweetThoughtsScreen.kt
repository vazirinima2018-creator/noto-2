package com.nimavaziri.noto.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nimavaziri.noto.R
import com.nimavaziri.noto.data.local.SweetThoughtEntity
import com.nimavaziri.noto.domain.text.PersianNormalizer
import com.nimavaziri.noto.domain.time.JalaliCalendar
import com.nimavaziri.noto.online.OnlineGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SweetThoughtsScreen(
    viewModel: NotoViewModel,
    onlineGateway: OnlineGateway,
    isPersian: Boolean,
    onBack: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val items by viewModel.sweetThoughts.collectAsStateWithLifecycle()
    val isLoading by viewModel.sweetThoughtsLoading.collectAsStateWithLifecycle()
    val errorMsg by viewModel.sweetThoughtsError.collectAsStateWithLifecycle()
    val loadingBodyId by viewModel.sweetThoughtsLoadingBodyId.collectAsStateWithLifecycle()
    val downloadingId by viewModel.sweetThoughtsDownloadingId.collectAsStateWithLifecycle()

    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var readingItemId by rememberSaveable { mutableStateOf<String?>(null) }

    // Fetch live manifest when the user explicitly opens Sweet Thoughts (online flavor only; never at app launch)
    LaunchedEffect(onlineGateway.isOnlineFlavor, prefs.sweetThoughtsManifestUrl) {
        if (onlineGateway.isOnlineFlavor && prefs.sweetThoughtsManifestUrl.isNotBlank()) {
            viewModel.refreshSweetThoughts()
        }
    }

    val categories = remember(items) {
        items.map { it.category }.distinct()
    }
    val visibleItems = remember(items, selectedCategory) {
        val base = if (selectedCategory == null) items else items.filter { it.category == selectedCategory }
        base.sortedWith(compareByDescending<SweetThoughtEntity> { it.publishedAt }.thenBy { it.contentId })
    }
    val readingItem = remember(items, readingItemId) {
        readingItemId?.let { id -> items.firstOrNull { it.contentId == id } }
    }
    val totalMediaBytes = remember(items) { items.sumOf { it.downloadedFileBytes } }
    val storageFormatted = "%.2f MB".format(totalMediaBytes / (1024.0 * 1024.0))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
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
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.sweet_thoughts_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                if (onlineGateway.isOnlineFlavor) {
                    OutlinedButton(
                        onClick = { viewModel.refreshSweetThoughts() },
                        enabled = !isLoading,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isPersian) "به‌روزرسانی" else "Refresh")
                    }
                }
            }
        }

        item {
            OutlinedCard(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.sweet_thoughts_subtitle),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (onlineGateway.isOnlineFlavor && errorMsg == null) {
                                Icons.Rounded.CloudDone
                            } else {
                                Icons.Rounded.CloudOff
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (items.isNotEmpty()) {
                                stringResource(R.string.sweet_thoughts_cached)
                            } else {
                                stringResource(R.string.sweet_thoughts_security)
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (totalMediaBytes > 0L) {
                        Text(
                            text = stringResource(R.string.sweet_thoughts_media_usage, storageFormatted),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        if (isLoading && items.isEmpty()) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Text(stringResource(R.string.sweet_thoughts_refreshing))
                    }
                }
            }
        }

        if (errorMsg != null) {
            item {
                OutlinedCard(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = errorMsg ?: stringResource(R.string.sweet_thoughts_error),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        if (onlineGateway.isOnlineFlavor) {
                            OutlinedButton(
                                onClick = { viewModel.refreshSweetThoughts() },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPersian) "تلاش مجدد" else "Retry")
                            }
                        }
                    }
                }
            }
        }

        if (categories.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text(stringResource(R.string.filter_all_projects)) }
                    )
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }
            }
        }

        if (visibleItems.isEmpty() && !isLoading) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = if (prefs.sweetThoughtsManifestUrl.isBlank()) {
                                stringResource(R.string.sweet_thoughts_source_missing)
                            } else {
                                stringResource(R.string.sweet_thoughts_empty)
                            },
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (onlineGateway.isOnlineFlavor && prefs.sweetThoughtsManifestUrl.isNotBlank()) {
                            OutlinedButton(
                                onClick = { viewModel.refreshSweetThoughts() },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.sweet_thoughts_refresh))
                            }
                        }
                    }
                }
            }
        } else {
            items(visibleItems, key = { it.contentId }) { item ->
                LaunchedEffect(item.contentId, item.thumbnailUrl, item.thumbnailLocalPath) {
                    if (onlineGateway.isOnlineFlavor && item.thumbnailUrl != null && item.thumbnailLocalPath == null) {
                        viewModel.cacheSweetThoughtThumbnail(item)
                    }
                }
                SweetThoughtCard(
                    item = item,
                    isPersian = isPersian,
                    isOnlineFlavor = onlineGateway.isOnlineFlavor,
                    isDownloading = downloadingId == item.contentId,
                    onRead = {
                        if (item.cachedBody.isNullOrBlank() && item.contentUrl.isNotBlank() &&
                            (item.contentType == "short_text" || item.contentType == "article")
                        ) {
                            viewModel.loadSweetThoughtBody(item)
                        }
                        readingItemId = item.contentId
                    },
                    onOpenLink = { viewModel.openSweetThoughtUrl(item.contentUrl) },
                    onDownloadFile = { viewModel.downloadSweetThoughtFile(item) },
                    onOpenLocalFile = { viewModel.openSweetThoughtFile(item) },
                    onRemoveDownload = { viewModel.removeSweetThoughtFile(item) }
                )
            }
        }
    }

    if (readingItem != null) {
        ModalBottomSheet(onDismissRequest = { readingItemId = null }) {
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "${readingItem.category} • ${JalaliCalendar.formatShort(readingItem.publishedAt, isPersian)}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(readingItem.title, style = MaterialTheme.typography.headlineSmall)
                if (readingItem.description.isNotBlank()) {
                    Text(
                        readingItem.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LocalBitmapView(
                    path = readingItem.downloadedFilePath?.takeIf { readingItem.contentType == "image" }
                        ?: readingItem.thumbnailLocalPath
                )
                if (loadingBodyId == readingItem.contentId) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.sweet_thoughts_refreshing))
                    }
                } else if (!readingItem.cachedBody.isNullOrBlank()) {
                    OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                        Text(
                            text = readingItem.cachedBody.orEmpty(),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                } else if (readingItem.contentUrl.isNotBlank() && onlineGateway.isOnlineFlavor) {
                    Button(
                        onClick = { viewModel.loadSweetThoughtBody(readingItem) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(stringResource(R.string.sweet_thoughts_read))
                    }
                }
                if (readingItem.contentUrl.isNotBlank() && onlineGateway.isOnlineFlavor) {
                    OutlinedButton(
                        onClick = { viewModel.openSweetThoughtUrl(readingItem.contentUrl) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sweet_thoughts_open_link))
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SweetThoughtCard(
    item: SweetThoughtEntity,
    isPersian: Boolean,
    isOnlineFlavor: Boolean,
    isDownloading: Boolean,
    onRead: () -> Unit,
    onOpenLink: () -> Unit,
    onDownloadFile: () -> Unit,
    onOpenLocalFile: () -> Unit,
    onRemoveDownload: () -> Unit
) {
    val typeLabel = when (item.contentType) {
        "short_text" -> if (isPersian) "دل‌نوشته / فکر کوتاه" else "Short thought"
        "article" -> if (isPersian) "مقاله" else "Article"
        "image" -> if (isPersian) "تصویر" else "Image"
        "pdf" -> "PDF"
        "web_link" -> if (isPersian) "لینک وب" else "Web link"
        else -> if (isPersian) "منبع آموزشی" else "Resource"
    }
    val typeIcon = when (item.contentType) {
        "short_text" -> Icons.Rounded.AutoAwesome
        "article" -> Icons.Rounded.MenuBook
        "image" -> Icons.Rounded.Image
        "pdf" -> Icons.Rounded.PictureAsPdf
        "resource" -> Icons.Rounded.School
        else -> Icons.Rounded.Description
    }

    OutlinedCard(
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LocalBitmapView(
                path = item.downloadedFilePath?.takeIf { item.contentType == "image" } ?: item.thumbnailLocalPath
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(typeIcon, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Text(
                    text = "${item.category} • ${JalaliCalendar.formatShort(item.publishedAt, isPersian)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (item.description.isNotBlank()) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.contentType == "short_text" || item.contentType == "article") {
                    Button(
                        onClick = onRead,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            if (!item.cachedBody.isNullOrBlank()) {
                                if (isPersian) "مطالعه (آفلاین موجود)" else "Read (cached)"
                            } else {
                                stringResource(R.string.sweet_thoughts_read)
                            }
                        )
                    }
                }

                if (item.contentType == "pdf" || item.contentType == "image") {
                    if (item.downloadedFilePath != null) {
                        Button(
                            onClick = onOpenLocalFile,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text(
                                if (isPersian) "بازکردن فایل آفلاین" else "Open offline file"
                            )
                        }
                        OutlinedButton(
                            onClick = onRemoveDownload,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.sweet_thoughts_remove_download))
                        }
                    } else if (isOnlineFlavor && item.contentUrl.isNotBlank()) {
                        Button(
                            onClick = onDownloadFile,
                            enabled = !isDownloading,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isDownloading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.Download, null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(
                                    if (item.contentType == "pdf") R.string.sweet_thoughts_download_pdf
                                    else R.string.sweet_thoughts_download_image
                                )
                            )
                        }
                    }
                }

                if (item.contentUrl.isNotBlank() && isOnlineFlavor) {
                    OutlinedButton(
                        onClick = onOpenLink,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.sweet_thoughts_open_link))
                    }
                }
            }

            if (item.downloadedFileBytes > 0L) {
                val kb = PersianNormalizer.toPersianDigits((item.downloadedFileBytes / 1024L).coerceAtLeast(1L).toString())
                Text(
                    text = if (isPersian) "ذخیره‌شده روی گوشی ($kb کیلوبایت)" else "Saved locally (${item.downloadedFileBytes / 1024L} KB)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun LocalBitmapView(path: String?) {
    if (path.isNullOrBlank()) return
    val imageBitmap by produceState<ImageBitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }
    imageBitmap?.let { bmp ->
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 220.dp)
                .clip(RoundedCornerShape(14.dp))
        ) {
            Image(
                bitmap = bmp,
                contentDescription = stringResource(R.string.sweet_thoughts_preview_image),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
