package com.nimavaziri.noto.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "notes",
    foreignKeys = [ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["project_id"], onDelete = ForeignKey.SET_NULL)],
    indices = [Index("project_id"), Index("updated_at")]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "rowid") val id: Long = 0,
    val title: String,
    val body: String,
    @ColumnInfo(name = "normalized_search") val normalizedSearch: String,
    @ColumnInfo(name = "project_id") val projectId: Long? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Fts4(contentEntity = NoteEntity::class)
@Entity(tableName = "notes_fts")
data class NoteFtsEntity(
    val title: String,
    val body: String,
    @ColumnInfo(name = "normalized_search") val normalizedSearch: String
)

@Entity(
    tableName = "tasks",
    foreignKeys = [
        ForeignKey(entity = ProjectEntity::class, parentColumns = ["id"], childColumns = ["project_id"], onDelete = ForeignKey.SET_NULL),
        ForeignKey(entity = NoteEntity::class, parentColumns = ["rowid"], childColumns = ["related_note_id"], onDelete = ForeignKey.SET_NULL)
    ],
    indices = [Index("due_date_iso"), Index("project_id"), Index("related_note_id"), Index("is_completed")]
)
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) @ColumnInfo(name = "rowid") val id: Long = 0,
    val title: String,
    @ColumnInfo(name = "is_completed") val isCompleted: Boolean = false,
    @ColumnInfo(name = "due_date_iso") val dueDateIso: String? = null,
    @ColumnInfo(name = "due_instant_utc_millis") val dueInstantUtcMillis: Long? = null,
    @ColumnInfo(name = "time_zone_id") val timeZoneId: String? = null,
    @ColumnInfo(name = "reminder_instant_utc_millis") val reminderInstantUtcMillis: Long? = null,
    @ColumnInfo(name = "reminder_local_hour") val reminderLocalHour: Int? = null,
    @ColumnInfo(name = "reminder_local_minute") val reminderLocalMinute: Int? = null,
    @ColumnInfo(name = "request_exact_alarm") val requestExactAlarm: Boolean = true,
    @ColumnInfo(name = "recurrence_rule") val recurrenceRule: String? = null,
    @ColumnInfo(name = "project_id") val projectId: Long? = null,
    @ColumnInfo(name = "related_note_id") val relatedNoteId: Long? = null,
    @ColumnInfo(name = "normalized_title") val normalizedTitle: String,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Fts4(contentEntity = TaskEntity::class)
@Entity(tableName = "tasks_fts")
data class TaskFtsEntity(
    val title: String,
    @ColumnInfo(name = "normalized_title") val normalizedTitle: String
)

@Entity(tableName = "interest_items", indices = [Index("category"), Index("updated_at")])
data class InterestItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val title: String,
    val subtitle: String = "",
    val status: String = "PLANNED",
    val rating: Int = 0,
    @ColumnInfo(name = "metric_minutes") val metricMinutes: Int = 0,
    @ColumnInfo(name = "date_iso") val dateIso: String,
    val notes: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "updated_at") val updatedAt: Long
)

@Entity(tableName = "finance_transactions", indices = [Index("type"), Index("date_iso")])
data class FinanceTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    @ColumnInfo(name = "amount_toman") val amountToman: Long,
    val category: String,
    val title: String,
    @ColumnInfo(name = "date_iso") val dateIso: String,
    @ColumnInfo(name = "created_at") val createdAt: Long
)

@Entity(tableName = "podcast_feeds")
data class PodcastFeedEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val feedUrl: String,
    val description: String = "",
    @ColumnInfo(name = "cover_image_url") val coverImageUrl: String? = null,
    @ColumnInfo(name = "website_url") val websiteUrl: String? = null,
    val lastFetchedAt: Long
)

@Entity(
    tableName = "podcast_episodes",
    foreignKeys = [ForeignKey(entity = PodcastFeedEntity::class, parentColumns = ["id"], childColumns = ["feed_id"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("feed_id")]
)
data class PodcastEpisodeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "feed_id") val feedId: Long,
    val title: String,
    val audioUrl: String,
    val publishedText: String = "",
    val localFilePath: String? = null,
    val localBytes: Long = 0L,
    @ColumnInfo(name = "duration_seconds") val durationSeconds: Long? = null,
    @ColumnInfo(name = "artwork_url") val artworkUrl: String? = null
)

/** Public editorial content cached on-device; draft items are retained only if present in manifest. */
@Entity(tableName = "sweet_thoughts_cache", indices = [Index("status"), Index("published_at"), Index("manifest_url")])
data class SweetThoughtEntity(
    @PrimaryKey @ColumnInfo(name = "content_id") val contentId: String,
    val category: String,
    val title: String,
    val description: String,
    @ColumnInfo(name = "published_at") val publishedAt: String,
    @ColumnInfo(name = "thumbnail_url") val thumbnailUrl: String? = null,
    @ColumnInfo(name = "thumbnail_local_path") val thumbnailLocalPath: String? = null,
    @ColumnInfo(name = "content_url") val contentUrl: String,
    @ColumnInfo(name = "content_type") val contentType: String,
    val status: String,
    @ColumnInfo(name = "cached_body") val cachedBody: String? = null,
    @ColumnInfo(name = "downloaded_file_path") val downloadedFilePath: String? = null,
    @ColumnInfo(name = "downloaded_file_bytes") val downloadedFileBytes: Long = 0L,
    @ColumnInfo(name = "manifest_url") val manifestUrl: String,
    @ColumnInfo(name = "synced_at") val syncedAt: Long
)
