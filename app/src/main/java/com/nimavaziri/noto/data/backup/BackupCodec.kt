package com.nimavaziri.noto.data.backup

import com.nimavaziri.noto.data.local.FinanceTransactionEntity
import com.nimavaziri.noto.data.local.InterestItemEntity
import com.nimavaziri.noto.data.local.NoteEntity
import com.nimavaziri.noto.data.local.ProjectEntity
import com.nimavaziri.noto.data.local.TaskEntity
import com.nimavaziri.noto.domain.text.PersianNormalizer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

const val CURRENT_BACKUP_SCHEMA_VERSION = 2

@Serializable
data class BackupProjectDto(
    val id: Long,
    val name: String,
    val colorHex: String? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class BackupNoteDto(
    val id: Long,
    val title: String,
    val body: String,
    val projectId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class BackupTaskDto(
    val id: Long,
    val title: String,
    val isCompleted: Boolean = false,
    val dueDateIso: String? = null,
    val dueInstantUtcMillis: Long? = null,
    val timeZoneId: String? = null,
    val reminderInstantUtcMillis: Long? = null,
    val reminderLocalHour: Int? = null,
    val reminderLocalMinute: Int? = null,
    val requestExactAlarm: Boolean = true,
    val recurrenceRule: String? = null,
    val projectId: Long? = null,
    val relatedNoteId: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class BackupInterestDto(
    val id: Long,
    val category: String,
    val title: String,
    val subtitle: String = "",
    val status: String = "PLANNED",
    val rating: Int = 0,
    val metricMinutes: Int = 0,
    val dateIso: String,
    val notes: String = "",
    val createdAt: Long,
    val updatedAt: Long
)

@Serializable
data class BackupFinanceDto(
    val id: Long,
    val type: String,
    val amountToman: Long,
    val category: String,
    val title: String,
    val dateIso: String,
    val createdAt: Long
)

@Serializable
data class NotoBackupPayload(
    val schemaVersion: Int = CURRENT_BACKUP_SCHEMA_VERSION,
    val exportedAtUtcMillis: Long,
    val appName: String = "NOTO",
    val projects: List<BackupProjectDto>,
    val notes: List<BackupNoteDto>,
    val tasks: List<BackupTaskDto>,
    val interests: List<BackupInterestDto> = emptyList(),
    val finances: List<BackupFinanceDto> = emptyList()
)

data class BackupPreview(
    val schemaVersion: Int,
    val projectCount: Int,
    val noteCount: Int,
    val taskCount: Int,
    val interestCount: Int,
    val financeCount: Int,
    val linkedTaskNotePairs: Int,
    val payload: NotoBackupPayload
)

data class DecodedEntities(
    val projects: List<ProjectEntity>,
    val notes: List<NoteEntity>,
    val tasks: List<TaskEntity>,
    val interests: List<InterestItemEntity>,
    val finances: List<FinanceTransactionEntity>
)

object BackupCodec {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeJson(
        projects: List<ProjectEntity>,
        notes: List<NoteEntity>,
        tasks: List<TaskEntity>,
        interests: List<InterestItemEntity> = emptyList(),
        finances: List<FinanceTransactionEntity> = emptyList(),
        exportedAtUtcMillis: Long = System.currentTimeMillis()
    ): String {
        val payload = NotoBackupPayload(
            schemaVersion = CURRENT_BACKUP_SCHEMA_VERSION,
            exportedAtUtcMillis = exportedAtUtcMillis,
            projects = projects.map {
                BackupProjectDto(it.id, it.name, it.colorHex, it.createdAt, it.updatedAt)
            },
            notes = notes.map {
                BackupNoteDto(it.id, it.title, it.body, it.projectId, it.createdAt, it.updatedAt)
            },
            tasks = tasks.map {
                BackupTaskDto(
                    id = it.id,
                    title = it.title,
                    isCompleted = it.isCompleted,
                    dueDateIso = it.dueDateIso,
                    dueInstantUtcMillis = it.dueInstantUtcMillis,
                    timeZoneId = it.timeZoneId,
                    reminderInstantUtcMillis = it.reminderInstantUtcMillis,
                    reminderLocalHour = it.reminderLocalHour,
                    reminderLocalMinute = it.reminderLocalMinute,
                    requestExactAlarm = it.requestExactAlarm,
                    recurrenceRule = it.recurrenceRule,
                    projectId = it.projectId,
                    relatedNoteId = it.relatedNoteId,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt
                )
            },
            interests = interests.map {
                BackupInterestDto(
                    id = it.id,
                    category = it.category,
                    title = it.title,
                    subtitle = it.subtitle,
                    status = it.status,
                    rating = it.rating,
                    metricMinutes = it.metricMinutes,
                    dateIso = it.dateIso,
                    notes = it.notes,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt
                )
            },
            finances = finances.map {
                BackupFinanceDto(
                    id = it.id,
                    type = it.type,
                    amountToman = it.amountToman,
                    category = it.category,
                    title = it.title,
                    dateIso = it.dateIso,
                    createdAt = it.createdAt
                )
            }
        )
        return json.encodeToString(payload)
    }

    fun validateAndPreview(rawJson: String): Result<BackupPreview> = runCatching {
        require(rawJson.isNotBlank()) { "Backup file is empty." }
        val payload = json.decodeFromString<NotoBackupPayload>(rawJson)
        require(payload.schemaVersion in 1..CURRENT_BACKUP_SCHEMA_VERSION) {
            "Unsupported backup schema version: ${payload.schemaVersion}"
        }
        val projectIds = payload.projects.map {
            require(it.id > 0 && it.name.isNotBlank()) { "Invalid project entry in backup." }
            it.id
        }.toSet()

        val cleanedNotes = payload.notes.map { n ->
            require(n.id > 0) { "Invalid note ID in backup." }
            n.copy(projectId = n.projectId?.takeIf { it in projectIds })
        }
        val noteIds = cleanedNotes.map { it.id }.toSet()

        val cleanedTasks = payload.tasks.map { t ->
            require(t.id > 0 && t.title.isNotBlank()) { "Task title is required in backup." }
            t.copy(
                projectId = t.projectId?.takeIf { it in projectIds },
                relatedNoteId = t.relatedNoteId?.takeIf { it in noteIds }
            )
        }
        val sanitized = payload.copy(notes = cleanedNotes, tasks = cleanedTasks)
        BackupPreview(
            schemaVersion = sanitized.schemaVersion,
            projectCount = sanitized.projects.size,
            noteCount = sanitized.notes.size,
            taskCount = sanitized.tasks.size,
            interestCount = sanitized.interests.size,
            financeCount = sanitized.finances.size,
            linkedTaskNotePairs = sanitized.tasks.count { it.relatedNoteId != null },
            payload = sanitized
        )
    }

    fun toEntities(payload: NotoBackupPayload): DecodedEntities {
        val projects = payload.projects.map {
            ProjectEntity(it.id, it.name.trim(), it.colorHex, it.createdAt, it.updatedAt)
        }
        val notes = payload.notes.map {
            NoteEntity(
                id = it.id,
                title = it.title,
                body = it.body,
                normalizedSearch = PersianNormalizer.normalizeForSearch("${it.title} ${it.body}"),
                projectId = it.projectId,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
        val tasks = payload.tasks.map {
            TaskEntity(
                id = it.id,
                title = it.title.trim(),
                isCompleted = it.isCompleted,
                dueDateIso = it.dueDateIso,
                dueInstantUtcMillis = it.dueInstantUtcMillis,
                timeZoneId = it.timeZoneId,
                reminderInstantUtcMillis = it.reminderInstantUtcMillis,
                reminderLocalHour = it.reminderLocalHour,
                reminderLocalMinute = it.reminderLocalMinute,
                requestExactAlarm = it.requestExactAlarm,
                recurrenceRule = it.recurrenceRule,
                projectId = it.projectId,
                relatedNoteId = it.relatedNoteId,
                normalizedTitle = PersianNormalizer.normalizeForSearch(it.title),
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
        val interests = payload.interests.map {
            InterestItemEntity(
                id = it.id,
                category = it.category,
                title = it.title.trim(),
                subtitle = it.subtitle,
                status = it.status,
                rating = it.rating.coerceIn(0, 5),
                metricMinutes = it.metricMinutes,
                dateIso = it.dateIso,
                notes = it.notes,
                createdAt = it.createdAt,
                updatedAt = it.updatedAt
            )
        }
        val finances = payload.finances.map {
            FinanceTransactionEntity(
                id = it.id,
                type = it.type,
                amountToman = it.amountToman,
                category = it.category,
                title = it.title.trim(),
                dateIso = it.dateIso,
                createdAt = it.createdAt
            )
        }
        return DecodedEntities(projects, notes, tasks, interests, finances)
    }

    fun exportMarkdown(
        projects: List<ProjectEntity>,
        notes: List<NoteEntity>,
        tasks: List<TaskEntity>,
        interests: List<InterestItemEntity> = emptyList(),
        finances: List<FinanceTransactionEntity> = emptyList()
    ): String {
        val projectMap = projects.associateBy { it.id }
        val noteMap = notes.associateBy { it.id }
        val sb = StringBuilder()
        sb.appendLine("# NOTO — خروجی محلی آفلاین")
        sb.appendLine()

        sb.appendLine("## کارها (Tasks)")
        if (tasks.isEmpty()) {
            sb.appendLine("_بدون کار_")
        } else {
            tasks.forEach { t ->
                val check = if (t.isCompleted) "x" else " "
                val meta = buildList {
                    t.dueDateIso?.let { add("due: $it") }
                    t.projectId?.let { pid -> projectMap[pid]?.let { add("project: ${it.name}") } }
                    t.relatedNoteId?.let { nid -> noteMap[nid]?.let { add("related note: ${it.title.ifBlank { "#$nid" }}") } }
                }.joinToString(" | ")
                sb.append("- [$check] ").append(t.title)
                if (meta.isNotEmpty()) sb.append(" _(").append(meta).append(")_")
                sb.appendLine()
            }
        }
        sb.appendLine()
        sb.appendLine("## یادداشت‌ها (Notes)")
        if (notes.isEmpty()) {
            sb.appendLine("_بدون یادداشت_")
        } else {
            notes.forEach { n ->
                sb.appendLine("### ${n.title.ifBlank { "Untitled Note" }}")
                n.projectId?.let { pid -> projectMap[pid]?.let { sb.appendLine("_Project: ${it.name}_") } }
                sb.appendLine()
                sb.appendLine(n.body)
                sb.appendLine()
                sb.appendLine("---")
                sb.appendLine()
            }
        }
        if (interests.isNotEmpty()) {
            sb.appendLine("## علاقه‌مندی‌ها (Interests)")
            interests.forEach { item ->
                sb.appendLine("- [${item.category}] **${item.title}** (${item.status}) ${if (item.rating > 0) "★${item.rating}" else ""}")
            }
            sb.appendLine()
        }
        if (finances.isNotEmpty()) {
            sb.appendLine("## دخل و خرج (Finance)")
            finances.forEach { tx ->
                val sign = if (tx.type == "INCOME") "+" else "-"
                sb.appendLine("- $sign${tx.amountToman} تومان | ${tx.category} | ${tx.title} (${tx.dateIso})")
            }
            sb.appendLine()
        }
        return sb.toString()
    }
}
