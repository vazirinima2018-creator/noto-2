package com.nimavaziri.noto.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nimavaziri.noto.data.backup.BackupPreview
import com.nimavaziri.noto.data.local.FinanceTransactionEntity
import com.nimavaziri.noto.data.local.InterestItemEntity
import com.nimavaziri.noto.data.local.NoteEntity
import com.nimavaziri.noto.data.local.PodcastEpisodeEntity
import com.nimavaziri.noto.data.local.PodcastFeedEntity
import com.nimavaziri.noto.data.local.ProjectEntity
import com.nimavaziri.noto.data.local.SweetThoughtEntity
import com.nimavaziri.noto.data.local.TaskEntity
import com.nimavaziri.noto.data.preferences.ThemePreference
import com.nimavaziri.noto.data.preferences.UserPreferences
import com.nimavaziri.noto.data.preferences.UserPreferencesRepository
import com.nimavaziri.noto.data.repository.NotoRepository
import com.nimavaziri.noto.data.repository.UnifiedSearchResult
import com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifestValidator
import com.nimavaziri.noto.domain.time.RecurrenceRule
import com.nimavaziri.noto.online.OnlineGateway
import com.nimavaziri.noto.reminder.TaskReminderScheduler
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotoViewModel(
    private val app: Application,
    private val repository: NotoRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val onlineGateway: OnlineGateway
) : AndroidViewModel(app) {

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UserPreferences())

    private val _appReady = MutableStateFlow(false)
    val appReady: StateFlow<Boolean> = _appReady.asStateFlow()

    val projects: StateFlow<List<ProjectEntity>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val notes: StateFlow<List<NoteEntity>> = repository.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentNotes: StateFlow<List<NoteEntity>> = repository.recentNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val tasks: StateFlow<List<TaskEntity>> = repository.tasks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val interests: StateFlow<List<InterestItemEntity>> = repository.interests
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val financeTransactions: StateFlow<List<FinanceTransactionEntity>> = repository.financeTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val podcastFeeds: StateFlow<List<PodcastFeedEntity>> = repository.podcastFeeds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val podcastEpisodes: StateFlow<List<PodcastEpisodeEntity>> = repository.podcastEpisodes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val sweetThoughts: StateFlow<List<SweetThoughtEntity>> = repository.sweetThoughts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playback = onlineGateway.playback

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchResults = MutableStateFlow<List<UnifiedSearchResult>>(emptyList())
    val searchResults: StateFlow<List<UnifiedSearchResult>> = _searchResults.asStateFlow()

    private val _backupPreview = MutableStateFlow<BackupPreview?>(null)
    val backupPreview: StateFlow<BackupPreview?> = _backupPreview.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Sweet Thoughts UI state
    private val _sweetThoughtsLoading = MutableStateFlow(false)
    val sweetThoughtsLoading: StateFlow<Boolean> = _sweetThoughtsLoading.asStateFlow()

    private val _sweetThoughtsError = MutableStateFlow<String?>(null)
    val sweetThoughtsError: StateFlow<String?> = _sweetThoughtsError.asStateFlow()

    private val _sweetThoughtsLoadingBodyId = MutableStateFlow<String?>(null)
    val sweetThoughtsLoadingBodyId: StateFlow<String?> = _sweetThoughtsLoadingBodyId.asStateFlow()

    private val _sweetThoughtsDownloadingId = MutableStateFlow<String?>(null)
    val sweetThoughtsDownloadingId: StateFlow<String?> = _sweetThoughtsDownloadingId.asStateFlow()

    // Podcast UI state
    private val _podcastLoading = MutableStateFlow(false)
    val podcastLoading: StateFlow<Boolean> = _podcastLoading.asStateFlow()

    private val _podcastError = MutableStateFlow<String?>(null)
    val podcastError: StateFlow<String?> = _podcastError.asStateFlow()

    private val _downloadingEpisodeId = MutableStateFlow<Long?>(null)
    val downloadingEpisodeId: StateFlow<Long?> = _downloadingEpisodeId.asStateFlow()

    init {
        // Check legacy installs once without creating unsolicited sample tasks/reminders/transactions.
        viewModelScope.launch {
            runCatching {
                val stored = preferencesRepository.preferencesFlow.first()
                if (!stored.hasCompletedOnboarding && repository.hasExistingPersonalData()) {
                    preferencesRepository.completeExistingInstallation()
                }
            }
            _appReady.value = true
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun todayIso(): String = LocalDate.now(ZoneId.systemDefault()).toString()

    /* -------- Module 1: First-Launch Profile & Persistence -------- */
    fun completeFirstLaunchProfile(fullName: String, avatarId: String, auraId: String) {
        if (fullName.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.updateUserProfile(
                fullName = fullName.trim(),
                roleTitle = "",
                city = "",
                bioMotto = "",
                avatarId = avatarId,
                auraId = auraId,
                flairId = "sparkles"
            )
        }
    }

    fun updateUserProfile(
        fullName: String,
        roleTitle: String,
        city: String,
        bioMotto: String,
        avatarId: String,
        auraId: String,
        flairId: String = "sparkles"
    ) {
        if (fullName.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.updateUserProfile(fullName, roleTitle, city, bioMotto, avatarId, auraId, flairId)
        }
    }

    fun resetUserProfile() {
        viewModelScope.launch { preferencesRepository.resetUserProfile() }
    }

    /* -------- Tasks & Reminders -------- */
    fun quickAddTodayTask(title: String) {
        val trimmed = title.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            repository.saveTask(
                title = trimmed,
                dueDateIso = todayIso(),
                reminderLocalHour = null,
                reminderLocalMinute = null,
                requestExactAlarm = true,
                recurrenceRule = RecurrenceRule.NONE,
                projectId = null,
                relatedNoteId = null
            )
        }
    }

    fun saveTask(
        id: Long = 0,
        title: String,
        dueDateIso: String?,
        reminderLocalHour: Int?,
        reminderLocalMinute: Int?,
        requestExactAlarm: Boolean,
        recurrenceRule: RecurrenceRule,
        projectId: Long?,
        relatedNoteId: Long?
    ) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val saved = repository.saveTask(
                id = id,
                title = title,
                dueDateIso = dueDateIso,
                reminderLocalHour = reminderLocalHour,
                reminderLocalMinute = reminderLocalMinute,
                requestExactAlarm = requestExactAlarm,
                recurrenceRule = recurrenceRule,
                projectId = projectId,
                relatedNoteId = relatedNoteId
            )
            if (saved.reminderInstantUtcMillis != null) {
                TaskReminderScheduler.schedule(app, saved)
            } else {
                TaskReminderScheduler.cancel(app, saved.id)
            }
        }
    }

    fun sendTestNotification(message: String): Boolean =
        TaskReminderScheduler.sendImmediateTestNotification(app, message)

    fun toggleTaskCompleted(task: TaskEntity) {
        viewModelScope.launch {
            val nextCompleted = !task.isCompleted
            val spawned = repository.setTaskCompleted(task.id, nextCompleted)
            if (nextCompleted) {
                TaskReminderScheduler.cancel(app, task.id)
            } else if (task.reminderInstantUtcMillis != null) {
                TaskReminderScheduler.schedule(app, task)
            }
            if (spawned?.reminderInstantUtcMillis != null) {
                TaskReminderScheduler.schedule(app, spawned)
            }
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            TaskReminderScheduler.cancel(app, taskId)
            repository.deleteTask(taskId)
        }
    }

    fun linkTaskToNote(taskId: Long, noteId: Long?) {
        viewModelScope.launch { repository.linkTaskAndNote(taskId, noteId) }
    }

    /* -------- Notes & Projects -------- */
    fun saveNote(id: Long = 0, title: String, body: String, projectId: Long?, onSaved: (Long) -> Unit = {}) {
        if (title.isBlank() && body.isBlank()) return
        viewModelScope.launch { onSaved(repository.saveNote(id, title, body, projectId)) }
    }

    fun deleteNote(noteId: Long) {
        viewModelScope.launch { repository.deleteNote(noteId) }
    }

    fun saveProject(name: String, colorHex: String?) {
        if (name.isNotBlank()) viewModelScope.launch { repository.saveProject(name, colorHex) }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch { repository.deleteProject(projectId) }
    }

    /* -------- Favorites & Income/Expenses -------- */
    fun addInterest(category: String, title: String, subtitle: String, status: String, rating: Int, metricMinutes: Int) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.saveInterestItem(
                category = category,
                title = title,
                subtitle = subtitle,
                status = status,
                rating = rating,
                metricMinutes = metricMinutes,
                dateIso = todayIso(),
                notes = ""
            )
        }
    }

    fun cycleInterestStatus(item: InterestItemEntity) {
        viewModelScope.launch { repository.cycleInterestStatus(item) }
    }

    fun updateInterestRating(item: InterestItemEntity, rating: Int) {
        viewModelScope.launch { repository.updateInterestRating(item, rating) }
    }

    fun deleteInterest(id: Long) {
        viewModelScope.launch { repository.deleteInterestItem(id) }
    }

    fun addFinanceTransaction(type: String, amountToman: Long, category: String, title: String) {
        if (amountToman > 0L) {
            viewModelScope.launch {
                repository.addFinanceTransaction(type, amountToman, category, title, todayIso())
            }
        }
    }

    fun deleteFinanceTransaction(id: Long) {
        viewModelScope.launch { repository.deleteFinanceTransaction(id) }
    }

    /* -------- Search & Settings -------- */
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        viewModelScope.launch { _searchResults.value = repository.searchAll(query) }
    }

    fun setLanguage(tag: String) { viewModelScope.launch { preferencesRepository.setLanguage(tag) } }
    fun setTheme(theme: ThemePreference) { viewModelScope.launch { preferencesRepository.setTheme(theme) } }
    fun setPinPodcast(pinned: Boolean) { viewModelScope.launch { preferencesRepository.setPinPodcast(pinned) } }

    /* -------- Module 4: Sweet Thoughts (افکار شیرین) -------- */
    fun setSweetThoughtsManifestUrl(url: String) {
        viewModelScope.launch {
            runCatching {
                if (url.isNotBlank()) SweetThoughtManifestValidator.requireSafeHttpsUrl(url)
                preferencesRepository.setSweetThoughtsManifestUrl(url)
            }.onFailure { _sweetThoughtsError.value = it.message ?: "نشانی HTTPS معتبر نیست." }
        }
    }

    fun refreshSweetThoughts() {
        val manifestUrl = preferences.value.sweetThoughtsManifestUrl.trim()
        if (!onlineGateway.isOnlineFlavor) {
            _sweetThoughtsError.value = "نسخهٔ آفلاین است؛ تنها محتوای کش‌شده روی گوشی قابل مطالعه است."
            return
        }
        if (manifestUrl.isBlank()) {
            _sweetThoughtsError.value = "نشانی منبع محتوا را در بخش تنظیمات وارد کنید."
            return
        }
        if (_sweetThoughtsLoading.value) return

        viewModelScope.launch {
            _sweetThoughtsLoading.value = true
            _sweetThoughtsError.value = null
            onlineGateway.fetchSweetThoughtsManifest(manifestUrl).fold(
                onSuccess = { manifest ->
                    runCatching { repository.syncSweetThoughtsManifest(manifestUrl, manifest) }
                        .onSuccess { count ->
                            _sweetThoughtsError.value = null
                            _statusMessage.value = if (count == 0) {
                                "اتصال برقرار شد؛ هنوز محتوایی منتشر نشده است."
                            } else {
                                "محتوای افکار شیرین به‌روزرسانی شد ($count مورد)."
                            }
                        }
                        .onFailure { _sweetThoughtsError.value = it.message ?: "ذخیرهٔ کش محلی ناموفق بود." }
                },
                onFailure = { err ->
                    _sweetThoughtsError.value = err.message
                        ?: "ارتباط با سرور افکار شیرین برقرار نشد. اینترنت را بررسی کنید؛ موارد کش‌شده همچنان در دسترس‌اند."
                }
            )
            _sweetThoughtsLoading.value = false
        }
    }

    fun loadSweetThoughtBody(item: SweetThoughtEntity) {
        if (item.contentUrl.isBlank()) return
        if (!onlineGateway.isOnlineFlavor) {
            _statusMessage.value = "در نسخهٔ آفلاین فقط متن‌های قبلاً کش‌شده قابل مطالعه هستند."
            return
        }
        viewModelScope.launch {
            _sweetThoughtsLoadingBodyId.value = item.contentId
            onlineGateway.fetchSweetThoughtText(item.contentUrl).fold(
                onSuccess = { body ->
                    runCatching { repository.cacheSweetThoughtBody(item.contentId, body) }
                        .onFailure { _statusMessage.value = it.message }
                },
                onFailure = {
                    _statusMessage.value = it.message ?: "دریافت متن مقاله ناموفق بود."
                }
            )
            _sweetThoughtsLoadingBodyId.value = null
        }
    }

    fun cacheSweetThoughtThumbnail(item: SweetThoughtEntity) {
        val url = item.thumbnailUrl ?: return
        if (!onlineGateway.isOnlineFlavor || !item.thumbnailLocalPath.isNullOrBlank()) return
        viewModelScope.launch {
            onlineGateway.downloadSweetThoughtAsset(app, "${item.contentId}-thumbnail", url, 3L * 1024 * 1024)
                .onSuccess { repository.cacheSweetThoughtThumbnail(item.contentId, it.filePath) }
        }
    }

    fun downloadSweetThoughtFile(item: SweetThoughtEntity) {
        if (item.contentUrl.isBlank()) return
        if (!onlineGateway.isOnlineFlavor) {
            _statusMessage.value = "دانلود آنلاین در نسخهٔ آفلاین غیرفعال است."
            return
        }
        viewModelScope.launch {
            _sweetThoughtsDownloadingId.value = item.contentId
            onlineGateway.downloadSweetThoughtAsset(app, item.contentId, item.contentUrl, 25L * 1024 * 1024)
                .onSuccess {
                    repository.setSweetThoughtOfflineFile(item.contentId, it.filePath, it.sizeBytes)
                    _statusMessage.value = "فایل برای مطالعهٔ آفلاین ذخیره شد."
                }
                .onFailure { _statusMessage.value = it.message ?: "دانلود فایل ناموفق بود." }
            _sweetThoughtsDownloadingId.value = null
        }
    }

    fun removeSweetThoughtFile(item: SweetThoughtEntity) {
        viewModelScope.launch {
            onlineGateway.deleteLocalMedia(app, item.downloadedFilePath)
            repository.setSweetThoughtOfflineFile(item.contentId, null, 0L)
        }
    }

    fun openSweetThoughtUrl(url: String) {
        onlineGateway.openExternalCustomTab(app, url).onFailure {
            _statusMessage.value = it.message ?: "بازکردن لینک HTTPS انجام نشد."
        }
    }

    fun openSweetThoughtFile(item: SweetThoughtEntity) {
        val path = item.downloadedFilePath ?: run {
            _statusMessage.value = "ابتدا فایل را برای مطالعهٔ آفلاین دانلود کنید."
            return
        }
        val mime = when {
            item.contentType == "pdf" || path.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
            item.contentType == "image" -> "image/*"
            else -> "application/octet-stream"
        }
        onlineGateway.openLocalFile(app, path, mime).onFailure {
            _statusMessage.value = it.message ?: "برنامه‌ای برای بازکردن این فایل روی گوشی پیدا نشد."
        }
    }

    /* -------- Module 6: Podcasts (RSS + Media3 Controls + Offline Download) -------- */
    fun fetchPodcastRss(feedUrl: String) {
        if (!onlineGateway.isOnlineFlavor) {
            _podcastError.value = "دریافت RSS جدید در نسخهٔ آفلاین غیرفعال است."
            return
        }
        val cleanUrl = feedUrl.trim()
        if (cleanUrl.isBlank() || _podcastLoading.value) return
        viewModelScope.launch {
            _podcastLoading.value = true
            _podcastError.value = null
            onlineGateway.fetchPublicRssFeed(cleanUrl).fold(
                onSuccess = { feed ->
                    runCatching { repository.saveFetchedPodcastFeed(feed, cleanUrl) }
                        .onSuccess {
                            _podcastError.value = null
                            _statusMessage.value = "پادکست «${feed.title}» به‌روز شد (${feed.episodes.size} قسمت)."
                        }
                        .onFailure { _podcastError.value = it.message ?: "ذخیرهٔ فید RSS ناموفق بود." }
                },
                onFailure = { _podcastError.value = it.message ?: "دریافت فید RSS ناموفق بود. نشانی HTTPS و اینترنت را بررسی کنید." }
            )
            _podcastLoading.value = false
        }
    }

    fun downloadEpisode(episode: PodcastEpisodeEntity) {
        if (!onlineGateway.isOnlineFlavor) return
        viewModelScope.launch {
            _downloadingEpisodeId.value = episode.id
            onlineGateway.downloadEpisodeAudio(app, episode.id, episode.audioUrl)
                .onSuccess {
                    repository.markEpisodeDownloaded(episode.id, it.filePath, it.sizeBytes)
                    _statusMessage.value = "قسمت «${episode.title}» برای پخش آفلاین ذخیره شد."
                }
                .onFailure { _podcastError.value = it.message ?: "دانلود قسمت ناموفق بود." }
            _downloadingEpisodeId.value = null
        }
    }

    fun deleteDownloadedEpisode(episode: PodcastEpisodeEntity) {
        viewModelScope.launch {
            onlineGateway.deleteLocalMedia(app, episode.localFilePath)
            repository.markEpisodeDownloaded(episode.id, null, 0L)
        }
    }

    fun playEpisode(episode: PodcastEpisodeEntity) {
        val target = episode.localFilePath ?: episode.audioUrl
        onlineGateway.playAudio(app, target, "ep_${episode.id}", episode.title)
            .onFailure { _podcastError.value = it.message ?: "پخش قسمت انجام نشد." }
    }

    fun pausePlayback() = onlineGateway.pauseAudio()
    fun resumePlayback() = onlineGateway.resumeAudio()
    fun seekPlayback(positionMs: Long) = onlineGateway.seekAudioTo(positionMs)
    fun stopPlayback() = onlineGateway.stopAudio()

    /* -------- Backup & Restore -------- */
    suspend fun buildJsonBackup(): String = repository.exportJsonBackup()
    suspend fun buildMarkdownExport(): String = repository.exportMarkdown()

    fun inspectBackupJson(rawJson: String) {
        repository.previewBackup(rawJson)
            .onSuccess { _backupPreview.value = it }
            .onFailure { _statusMessage.value = it.message ?: "فایل پشتیبان معتبر نیست." }
    }

    fun dismissBackupPreview() { _backupPreview.value = null }

    fun confirmRestoreBackup(replaceExisting: Boolean) {
        val preview = _backupPreview.value ?: return
        viewModelScope.launch {
            repository.applyBackup(preview, replaceExisting)
            _backupPreview.value = null
            repository.getPendingReminderTasks().forEach { TaskReminderScheduler.schedule(app, it) }
            _statusMessage.value = "بازیابی کامل اطلاعات انجام شد."
        }
    }

    override fun onCleared() {
        super.onCleared()
        // Only release local controller binding; MediaSessionService keeps playing if active in background.
        onlineGateway.release()
    }

    class Factory(
        private val app: Application,
        private val repository: NotoRepository,
        private val preferencesRepository: UserPreferencesRepository,
        private val onlineGateway: OnlineGateway
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            NotoViewModel(app, repository, preferencesRepository, onlineGateway) as T
    }
}
