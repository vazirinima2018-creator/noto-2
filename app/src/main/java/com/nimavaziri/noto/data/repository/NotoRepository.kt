package com.nimavaziri.noto.data.repository

import com.nimavaziri.noto.data.backup.BackupCodec
import com.nimavaziri.noto.data.backup.BackupPreview
import com.nimavaziri.noto.data.local.FinanceTransactionEntity
import com.nimavaziri.noto.data.local.InterestItemEntity
import com.nimavaziri.noto.data.local.NotoDao
import com.nimavaziri.noto.data.local.NoteEntity
import com.nimavaziri.noto.data.local.PodcastEpisodeEntity
import com.nimavaziri.noto.data.local.PodcastFeedEntity
import com.nimavaziri.noto.data.local.SweetThoughtEntity
import com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifest
import com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifestValidator
import com.nimavaziri.noto.online.ParsedRssFeed
import com.nimavaziri.noto.data.local.ProjectEntity
import com.nimavaziri.noto.data.local.TaskEntity
import com.nimavaziri.noto.domain.text.PersianNormalizer
import com.nimavaziri.noto.domain.time.RecurrenceRule
import com.nimavaziri.noto.domain.time.ReminderTimeCalculator
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

sealed interface UnifiedSearchResult {
    val id: Long
    val title: String
    val subtitle: String

    data class TaskHit(
        override val id: Long,
        override val title: String,
        override val subtitle: String,
        val task: TaskEntity
    ) : UnifiedSearchResult

    data class NoteHit(
        override val id: Long,
        override val title: String,
        override val subtitle: String,
        val note: NoteEntity
    ) : UnifiedSearchResult
}

class NotoRepository(private val dao: NotoDao) {

    val projects: Flow<List<ProjectEntity>> = dao.observeProjects()
    val notes: Flow<List<NoteEntity>> = dao.observeNotes()
    val recentNotes: Flow<List<NoteEntity>> = dao.observeRecentNotes()
    val tasks: Flow<List<TaskEntity>> = dao.observeTasks()
    val interests: Flow<List<InterestItemEntity>> = dao.observeInterestItems()
    val financeTransactions: Flow<List<FinanceTransactionEntity>> = dao.observeFinanceTransactions()
    val podcastFeeds: Flow<List<PodcastFeedEntity>> = dao.observePodcastFeeds()
    val podcastEpisodes: Flow<List<PodcastEpisodeEntity>> = dao.observePodcastEpisodes()
    val sweetThoughts: Flow<List<SweetThoughtEntity>> = dao.observePublishedSweetThoughts()

    suspend fun hasExistingPersonalData(): Boolean = dao.existingPersonalDataCount() > 0

    suspend fun saveProject(name: String, colorHex: String?): Long {
        val now = System.currentTimeMillis()
        return dao.insertProject(
            ProjectEntity(
                name = name.trim(),
                colorHex = colorHex,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun deleteProject(projectId: Long) = dao.deleteProject(projectId)

    suspend fun saveNote(
        id: Long = 0,
        title: String,
        body: String,
        projectId: Long?
    ): Long {
        val now = System.currentTimeMillis()
        val existing = if (id > 0) dao.getNoteById(id) else null
        val entity = NoteEntity(
            id = existing?.id ?: 0,
            title = title.trim(),
            body = body,
            normalizedSearch = PersianNormalizer.normalizeForSearch("$title $body"),
            projectId = projectId,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        return if (existing == null) {
            dao.insertNote(entity)
        } else {
            dao.updateNote(entity)
            existing.id
        }
    }

    suspend fun deleteNote(noteId: Long) = dao.deleteNote(noteId)

    suspend fun saveTask(
        id: Long = 0,
        title: String,
        dueDateIso: String?,
        reminderLocalHour: Int?,
        reminderLocalMinute: Int?,
        requestExactAlarm: Boolean,
        recurrenceRule: RecurrenceRule,
        projectId: Long?,
        relatedNoteId: Long?,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): TaskEntity {
        val now = System.currentTimeMillis()
        val existing = if (id > 0) dao.getTaskById(id) else null
        val effectiveDueDate = dueDateIso ?: if (reminderLocalHour != null) LocalDate.now(zoneId).toString() else null
        val reminderUtc = if (effectiveDueDate != null && reminderLocalHour != null && reminderLocalMinute != null) {
            ReminderTimeCalculator.computeWallClockInstantUtcMillis(
                dueDateIso = effectiveDueDate,
                localHour = reminderLocalHour,
                localMinute = reminderLocalMinute,
                zoneId = zoneId
            )
        } else {
            null
        }
        val entity = TaskEntity(
            id = existing?.id ?: 0,
            title = title.trim(),
            isCompleted = existing?.isCompleted ?: false,
            dueDateIso = effectiveDueDate,
            dueInstantUtcMillis = reminderUtc,
            timeZoneId = zoneId.id,
            reminderInstantUtcMillis = reminderUtc,
            reminderLocalHour = reminderLocalHour,
            reminderLocalMinute = reminderLocalMinute,
            requestExactAlarm = requestExactAlarm,
            recurrenceRule = recurrenceRule.takeIf { it != RecurrenceRule.NONE }?.name,
            projectId = projectId,
            relatedNoteId = relatedNoteId,
            normalizedTitle = PersianNormalizer.normalizeForSearch(title),
            createdAt = existing?.createdAt ?: now,
            updatedAt = now
        )
        val savedId = if (existing == null) {
            dao.insertTask(entity)
        } else {
            dao.updateTask(entity)
            existing.id
        }
        return entity.copy(id = savedId)
    }

    suspend fun setTaskCompleted(
        taskId: Long,
        completed: Boolean,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): TaskEntity? {
        val current = dao.getTaskById(taskId) ?: return null
        val rule = RecurrenceRule.fromStorage(current.recurrenceRule)
        val now = System.currentTimeMillis()
        dao.updateTask(
            current.copy(
                isCompleted = completed,
                recurrenceRule = if (completed && rule != RecurrenceRule.NONE) null else current.recurrenceRule,
                updatedAt = now
            )
        )
        if (completed && rule != RecurrenceRule.NONE) {
            val today = LocalDate.now(zoneId)
            val nextDate = ReminderTimeCalculator.nextDueDate(
                currentDueIso = current.dueDateIso ?: today.toString(),
                rule = rule,
                today = today
            ) ?: return null
            val nextReminderUtc = if (current.reminderLocalHour != null && current.reminderLocalMinute != null) {
                ReminderTimeCalculator.computeWallClockInstantUtcMillis(
                    dueDateIso = nextDate.toString(),
                    localHour = current.reminderLocalHour,
                    localMinute = current.reminderLocalMinute,
                    zoneId = zoneId
                )
            } else null

            val spawned = TaskEntity(
                title = current.title,
                isCompleted = false,
                dueDateIso = nextDate.toString(),
                dueInstantUtcMillis = nextReminderUtc,
                timeZoneId = zoneId.id,
                reminderInstantUtcMillis = nextReminderUtc,
                reminderLocalHour = current.reminderLocalHour,
                reminderLocalMinute = current.reminderLocalMinute,
                requestExactAlarm = current.requestExactAlarm,
                recurrenceRule = rule.name,
                projectId = current.projectId,
                relatedNoteId = current.relatedNoteId,
                normalizedTitle = current.normalizedTitle,
                createdAt = now,
                updatedAt = now
            )
            val newId = dao.insertTask(spawned)
            return spawned.copy(id = newId)
        }
        return null
    }

    suspend fun linkTaskAndNote(taskId: Long, noteId: Long?) {
        val current = dao.getTaskById(taskId) ?: return
        dao.updateTask(current.copy(relatedNoteId = noteId, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteTask(taskId: Long) = dao.deleteTask(taskId)

    /* -------- Interests Hub (Movies/Series, Sports, Reading, Gaming) -------- */
    suspend fun saveInterestItem(
        id: Long = 0,
        category: String,
        title: String,
        subtitle: String,
        status: String,
        rating: Int,
        metricMinutes: Int,
        dateIso: String,
        notes: String
    ): Long {
        val now = System.currentTimeMillis()
        val item = InterestItemEntity(
            id = id,
            category = category,
            title = title.trim(),
            subtitle = subtitle.trim(),
            status = status,
            rating = rating.coerceIn(0, 5),
            metricMinutes = metricMinutes.coerceAtLeast(0),
            dateIso = dateIso,
            notes = notes.trim(),
            createdAt = now,
            updatedAt = now
        )
        return if (id <= 0L) {
            dao.insertInterestItem(item)
        } else {
            dao.updateInterestItem(item)
            id
        }
    }

    suspend fun cycleInterestStatus(item: InterestItemEntity) {
        val next = when (item.status) {
            "PLANNED" -> "ACTIVE"
            "ACTIVE" -> "DONE"
            else -> "PLANNED"
        }
        dao.updateInterestItem(item.copy(status = next, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateInterestRating(item: InterestItemEntity, rating: Int) {
        dao.updateInterestItem(item.copy(rating = rating.coerceIn(0, 5), updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteInterestItem(id: Long) = dao.deleteInterestItem(id)

    /* -------- Simple Financial Manager (دخل و خرج) -------- */
    suspend fun addFinanceTransaction(
        type: String,
        amountToman: Long,
        category: String,
        title: String,
        dateIso: String
    ): Long {
        val cleanAmount = amountToman.coerceAtLeast(1L)
        return dao.insertFinanceTransaction(
            FinanceTransactionEntity(
                type = if (type == "INCOME") "INCOME" else "EXPENSE",
                amountToman = cleanAmount,
                category = category,
                title = title.trim().ifBlank { category },
                dateIso = dateIso,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteFinanceTransaction(id: Long) = dao.deleteFinanceTransaction(id)

    /* -------- Unified Search -------- */
    suspend fun searchAll(rawQuery: String): List<UnifiedSearchResult> {
        val normalized = PersianNormalizer.normalizeForSearch(rawQuery)
        if (normalized.isEmpty()) return emptyList()

        val ftsTokenQuery = normalized
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { token -> "\"${token.replace("\"", "")}\"*" }

        val ftsTasks = runCatching { dao.searchTasksFts(ftsTokenQuery) }.getOrDefault(emptyList())
        val ftsNotes = runCatching { dao.searchNotesFts(ftsTokenQuery) }.getOrDefault(emptyList())

        val allTasks = dao.getAllTasksSnapshot()
        val allNotes = dao.getAllNotesSnapshot()

        val matchedTasks = (ftsTasks + allTasks.filter {
            PersianNormalizer.matchesQuery(it.title, rawQuery)
        }).distinctBy { it.id }

        val matchedNotes = (ftsNotes + allNotes.filter {
            PersianNormalizer.matchesQuery("${it.title} ${it.body}", rawQuery)
        }).distinctBy { it.id }

        val out = mutableListOf<UnifiedSearchResult>()
        matchedTasks.forEach { t ->
            out += UnifiedSearchResult.TaskHit(
                id = t.id,
                title = t.title,
                subtitle = t.dueDateIso ?: "",
                task = t
            )
        }
        matchedNotes.forEach { n ->
            out += UnifiedSearchResult.NoteHit(
                id = n.id,
                title = n.title.ifBlank { n.body.lineSequence().firstOrNull()?.take(40).orEmpty() },
                subtitle = n.body.replace('\n', ' ').take(90),
                note = n
            )
        }
        return out
    }

    suspend fun exportJsonBackup(): String = BackupCodec.encodeJson(
        projects = dao.getAllProjectsSnapshot(),
        notes = dao.getAllNotesSnapshot(),
        tasks = dao.getAllTasksSnapshot(),
        interests = dao.getAllInterestsSnapshot(),
        finances = dao.getAllFinanceSnapshot()
    )

    suspend fun exportMarkdown(): String = BackupCodec.exportMarkdown(
        projects = dao.getAllProjectsSnapshot(),
        notes = dao.getAllNotesSnapshot(),
        tasks = dao.getAllTasksSnapshot(),
        interests = dao.getAllInterestsSnapshot(),
        finances = dao.getAllFinanceSnapshot()
    )

    fun previewBackup(rawJson: String): Result<BackupPreview> =
        BackupCodec.validateAndPreview(rawJson)

    suspend fun applyBackup(preview: BackupPreview, replaceExisting: Boolean) {
        val decoded = BackupCodec.toEntities(preview.payload)
        if (replaceExisting) {
            dao.replaceWorkspace(
                projects = decoded.projects,
                notes = decoded.notes,
                tasks = decoded.tasks,
                interests = decoded.interests,
                finances = decoded.finances
            )
        } else {
            val projectIdMap = mutableMapOf<Long, Long>()
            for (p in decoded.projects) {
                val newPid = dao.insertProject(p.copy(id = 0))
                projectIdMap[p.id] = newPid
            }
            val noteIdMap = mutableMapOf<Long, Long>()
            for (n in decoded.notes) {
                val newNid = dao.insertNote(
                    n.copy(id = 0, projectId = n.projectId?.let { projectIdMap[it] })
                )
                noteIdMap[n.id] = newNid
            }
            for (t in decoded.tasks) {
                dao.insertTask(
                    t.copy(
                        id = 0,
                        projectId = t.projectId?.let { projectIdMap[it] },
                        relatedNoteId = t.relatedNoteId?.let { noteIdMap[it] }
                    )
                )
            }
            for (item in decoded.interests) {
                dao.insertInterestItem(item.copy(id = 0))
            }
            for (tx in decoded.finances) {
                dao.insertFinanceTransaction(tx.copy(id = 0))
            }
            dao.rebuildNotesFts()
            dao.rebuildTasksFts()
        }
    }

    /* -------- Sweet Thoughts public content manifest + offline cache -------- */
    suspend fun syncSweetThoughtsManifest(
        manifestUrl: String,
        manifest: SweetThoughtManifest
    ): Int {
        val validated = SweetThoughtManifestValidator.validate(manifest, manifestUrl)
        val oldById = dao.getSweetThoughtsByManifest(manifestUrl).associateBy { it.contentId }
        val now = System.currentTimeMillis()
        val updated = validated.publishedItems.map { item ->
            val old = oldById[item.id]
            SweetThoughtEntity(
                contentId = item.id,
                category = item.category,
                title = item.title,
                description = item.description,
                publishedAt = item.publishedAt,
                thumbnailUrl = item.thumbnailUrl,
                thumbnailLocalPath = old?.thumbnailLocalPath,
                contentUrl = item.contentUrl,
                contentType = item.contentType,
                status = item.status,
                cachedBody = item.inlineBody ?: old?.cachedBody,
                downloadedFilePath = old?.downloadedFilePath,
                downloadedFileBytes = old?.downloadedFileBytes ?: 0L,
                manifestUrl = manifestUrl,
                syncedAt = now
            )
        }
        // Replace the published snapshot for this source so deleted/unpublished items disappear,
        // while never touching user tasks, notes, projects, interests, or finances.
        dao.replaceSweetThoughtsForManifest(manifestUrl, updated)
        return updated.size
    }

    suspend fun cacheSweetThoughtBody(contentId: String, body: String) {
        dao.cacheSweetThoughtBody(contentId, body)
    }

    suspend fun cacheSweetThoughtThumbnail(contentId: String, path: String) {
        dao.cacheSweetThoughtThumbnail(contentId, path)
    }

    suspend fun setSweetThoughtOfflineFile(contentId: String, path: String?, bytes: Long) {
        dao.setSweetThoughtDownloadedFile(contentId, path, bytes)
    }

    /* -------- Podcasts: refresh metadata while preserving already-downloaded files -------- */
    suspend fun saveFetchedPodcastFeed(
        feed: ParsedRssFeed,
        feedUrl: String
    ) {
        val oldFeed = dao.getPodcastFeedByUrl(feedUrl)
        val now = System.currentTimeMillis()
        val feedEntity = PodcastFeedEntity(
            id = oldFeed?.id ?: 0,
            title = feed.title,
            feedUrl = feedUrl,
            description = feed.description,
            coverImageUrl = feed.coverImageUrl,
            websiteUrl = feed.websiteUrl,
            lastFetchedAt = now
        )
        val feedId = if (oldFeed == null) dao.insertPodcastFeed(feedEntity) else {
            dao.updatePodcastFeed(feedEntity)
            oldFeed.id
        }

        val priorEpisodes = dao.getPodcastEpisodesForFeed(feedId).associateBy { it.audioUrl }
        dao.clearNonDownloadedEpisodesForFeed(feedId)
        val updatedEpisodes = feed.episodes.map { ep ->
            val prior = priorEpisodes[ep.audioUrl]
            PodcastEpisodeEntity(
                id = prior?.id ?: 0L,
                feedId = feedId,
                title = ep.title,
                audioUrl = ep.audioUrl,
                publishedText = ep.publishedText,
                localFilePath = prior?.localFilePath,
                localBytes = prior?.localBytes ?: 0L,
                durationSeconds = ep.durationSeconds,
                artworkUrl = ep.artworkUrl ?: feed.coverImageUrl
            )
        }
        if (updatedEpisodes.isNotEmpty()) dao.insertPodcastEpisodes(updatedEpisodes)
    }

    suspend fun markEpisodeDownloaded(episodeId: Long, path: String?, bytes: Long) {
        dao.updateEpisodeLocalFile(episodeId, path, bytes)
    }

    suspend fun getEpisode(episodeId: Long): PodcastEpisodeEntity? = dao.getEpisodeById(episodeId)
    suspend fun getPendingReminderTasks(): List<TaskEntity> = dao.getPendingReminderTasks()
}
