package com.nimavaziri.noto.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface NotoDao {

    /* -------- Projects -------- */
    @Query("SELECT * FROM projects ORDER BY createdAt ASC")
    fun observeProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects ORDER BY createdAt ASC")
    suspend fun getAllProjectsSnapshot(): List<ProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProject(projectId: Long)

    /* -------- Notes -------- */
    @Query("SELECT * FROM notes ORDER BY updated_at DESC")
    fun observeNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updated_at DESC LIMIT 3")
    fun observeRecentNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updated_at DESC")
    suspend fun getAllNotesSnapshot(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE rowid = :noteId LIMIT 1")
    suspend fun getNoteById(noteId: Long): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE rowid = :noteId")
    suspend fun deleteNote(noteId: Long)

    @Query(
        """
        SELECT notes.* FROM notes
        JOIN notes_fts ON notes.rowid = notes_fts.rowid
        WHERE notes_fts MATCH :ftsQuery
        ORDER BY notes.updated_at DESC
        """
    )
    suspend fun searchNotesFts(ftsQuery: String): List<NoteEntity>

    /* -------- Tasks -------- */
    @Query("SELECT * FROM tasks ORDER BY is_completed ASC, COALESCE(due_date_iso, '9999-99-99') ASC, updated_at DESC")
    fun observeTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks ORDER BY created_at ASC")
    suspend fun getAllTasksSnapshot(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE rowid = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Query("SELECT * FROM tasks WHERE is_completed = 0 AND reminder_instant_utc_millis IS NOT NULL")
    suspend fun getPendingReminderTasks(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Update
    suspend fun updateTask(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE rowid = :taskId")
    suspend fun deleteTask(taskId: Long)

    @Query(
        """
        SELECT tasks.* FROM tasks
        JOIN tasks_fts ON tasks.rowid = tasks_fts.rowid
        WHERE tasks_fts MATCH :ftsQuery
        ORDER BY tasks.is_completed ASC, tasks.updated_at DESC
        """
    )
    suspend fun searchTasksFts(ftsQuery: String): List<TaskEntity>

    /** Compatibility check for pre-v1.3 installations before showing one-time onboarding. */
    @Query("SELECT (SELECT count(*) FROM tasks) + (SELECT count(*) FROM notes) + (SELECT count(*) FROM projects) + (SELECT count(*) FROM interest_items) + (SELECT count(*) FROM finance_transactions)")
    suspend fun existingPersonalDataCount(): Int

    /* -------- Interests -------- */
    @Query("SELECT * FROM interest_items ORDER BY updated_at DESC, id DESC")
    fun observeInterestItems(): Flow<List<InterestItemEntity>>

    @Query("SELECT * FROM interest_items ORDER BY id ASC")
    suspend fun getAllInterestsSnapshot(): List<InterestItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInterestItem(item: InterestItemEntity): Long

    @Update
    suspend fun updateInterestItem(item: InterestItemEntity)

    @Query("DELETE FROM interest_items WHERE id = :id")
    suspend fun deleteInterestItem(id: Long)

    @Query("DELETE FROM interest_items")
    suspend fun clearAllInterests()

    /* -------- Finance Manager -------- */
    @Query("SELECT * FROM finance_transactions ORDER BY date_iso DESC, id DESC")
    fun observeFinanceTransactions(): Flow<List<FinanceTransactionEntity>>

    @Query("SELECT * FROM finance_transactions ORDER BY id ASC")
    suspend fun getAllFinanceSnapshot(): List<FinanceTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinanceTransaction(tx: FinanceTransactionEntity): Long

    @Query("DELETE FROM finance_transactions WHERE id = :id")
    suspend fun deleteFinanceTransaction(id: Long)

    @Query("DELETE FROM finance_transactions")
    suspend fun clearAllFinance()

    /* -------- Sweet Thoughts: Persistent Offline Cache -------- */
    @Query("SELECT * FROM sweet_thoughts_cache WHERE status = 'published' ORDER BY published_at DESC, content_id ASC")
    fun observePublishedSweetThoughts(): Flow<List<SweetThoughtEntity>>

    @Query("SELECT * FROM sweet_thoughts_cache ORDER BY published_at DESC, content_id ASC")
    suspend fun getSweetThoughtsSnapshot(): List<SweetThoughtEntity>

    @Query("SELECT * FROM sweet_thoughts_cache WHERE content_id = :id LIMIT 1")
    suspend fun getSweetThoughtById(id: String): SweetThoughtEntity?

    @Query("SELECT * FROM sweet_thoughts_cache WHERE manifest_url = :manifestUrl")
    suspend fun getSweetThoughtsByManifest(manifestUrl: String): List<SweetThoughtEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSweetThought(item: SweetThoughtEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSweetThoughts(items: List<SweetThoughtEntity>)

    @Query("DELETE FROM sweet_thoughts_cache WHERE manifest_url = :manifestUrl")
    suspend fun clearSweetThoughtsForManifest(manifestUrl: String)

    @Transaction
    suspend fun replaceSweetThoughtsForManifest(manifestUrl: String, items: List<SweetThoughtEntity>) {
        clearSweetThoughtsForManifest(manifestUrl)
        if (items.isNotEmpty()) upsertSweetThoughts(items)
    }

    @Query("UPDATE sweet_thoughts_cache SET cached_body = :body WHERE content_id = :id")
    suspend fun cacheSweetThoughtBody(id: String, body: String)

    @Query("UPDATE sweet_thoughts_cache SET thumbnail_local_path = :path WHERE content_id = :id")
    suspend fun cacheSweetThoughtThumbnail(id: String, path: String)

    @Query("UPDATE sweet_thoughts_cache SET downloaded_file_path = :path, downloaded_file_bytes = :bytes WHERE content_id = :id")
    suspend fun setSweetThoughtDownloadedFile(id: String, path: String?, bytes: Long)

    /* -------- Transactional Backup Restore -------- */
    @Query("DELETE FROM tasks")
    suspend fun clearAllTasks()

    @Query("DELETE FROM notes")
    suspend fun clearAllNotes()

    @Query("DELETE FROM projects")
    suspend fun clearAllProjects()

    @Query("INSERT INTO tasks_fts(tasks_fts) VALUES('rebuild')")
    suspend fun rebuildTasksFts()

    @Query("INSERT INTO notes_fts(notes_fts) VALUES('rebuild')")
    suspend fun rebuildNotesFts()

    @Transaction
    suspend fun replaceWorkspace(
        projects: List<ProjectEntity>,
        notes: List<NoteEntity>,
        tasks: List<TaskEntity>,
        interests: List<InterestItemEntity> = emptyList(),
        finances: List<FinanceTransactionEntity> = emptyList()
    ) {
        clearAllTasks()
        clearAllNotes()
        clearAllProjects()
        clearAllInterests()
        clearAllFinance()
        projects.forEach { insertProject(it) }
        notes.forEach { insertNote(it) }
        tasks.forEach { insertTask(it) }
        interests.forEach { insertInterestItem(it) }
        finances.forEach { insertFinanceTransaction(it) }
        rebuildNotesFts()
        rebuildTasksFts()
    }

    /* -------- Optional Podcasts -------- */
    @Query("SELECT * FROM podcast_feeds ORDER BY lastFetchedAt DESC")
    fun observePodcastFeeds(): Flow<List<PodcastFeedEntity>>

    @Query("SELECT * FROM podcast_episodes ORDER BY id DESC")
    fun observePodcastEpisodes(): Flow<List<PodcastEpisodeEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPodcastFeed(feed: PodcastFeedEntity): Long

    @Query("SELECT * FROM podcast_feeds WHERE feedUrl = :url LIMIT 1")
    suspend fun getPodcastFeedByUrl(url: String): PodcastFeedEntity?

    @Query("SELECT * FROM podcast_episodes WHERE feed_id = :feedId ORDER BY id DESC")
    suspend fun getPodcastEpisodesForFeed(feedId: Long): List<PodcastEpisodeEntity>

    @Update
    suspend fun updatePodcastFeed(feed: PodcastFeedEntity)

    @Query("DELETE FROM podcast_episodes WHERE feed_id = :feedId AND localFilePath IS NULL")
    suspend fun clearNonDownloadedEpisodesForFeed(feedId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPodcastEpisodes(episodes: List<PodcastEpisodeEntity>)

    @Update
    suspend fun updatePodcastEpisode(episode: PodcastEpisodeEntity)

    @Query("UPDATE podcast_episodes SET localFilePath = :path, localBytes = :bytes WHERE id = :episodeId")
    suspend fun updateEpisodeLocalFile(episodeId: Long, path: String?, bytes: Long)

    @Query("SELECT * FROM podcast_episodes WHERE id = :episodeId LIMIT 1")
    suspend fun getEpisodeById(episodeId: Long): PodcastEpisodeEntity?
}
