package com.nimavaziri.noto.domain.link

import com.nimavaziri.noto.domain.text.PersianNormalizer

data class LinkCandidate(
    val id: Long,
    val title: String,
    val body: String = "",
    val projectId: Long? = null
)

/**
 * Computes conservative, non-intrusive suggested links between Tasks and Notes.
 * Per Section 4: suggestions are ONLY shown for explicit user approval and are NEVER auto-linked.
 */
object SuggestedLinkMatcher {

    private val STOP_WORDS = setOf(
        "برای", "این", "انجام", "کار", "یادداشت", "امروز", "فردا",
        "the", "and", "for", "with", "task", "note", "from", "into"
    )

    fun suggestNotesForTask(
        taskTitle: String,
        taskProjectId: Long?,
        currentlyLinkedNoteId: Long?,
        allNotes: List<LinkCandidate>,
        limit: Int = 3
    ): List<LinkCandidate> {
        val taskTokens = significantTokens(taskTitle)
        if (taskTokens.isEmpty() && taskProjectId == null) return emptyList()

        return allNotes
            .asSequence()
            .filter { it.id != currentlyLinkedNoteId }
            .map { note ->
                val noteTokens = significantTokens("${note.title} ${note.body.take(240)}")
                val overlap = taskTokens.intersect(noteTokens).size
                val projectBonus = if (taskProjectId != null && taskProjectId == note.projectId) 1 else 0
                val score = overlap * 2 + projectBonus
                note to score
            }
            .filter { (_, score) -> score >= 2 }
            .sortedByDescending { (_, score) -> score }
            .take(limit)
            .map { (note, _) -> note }
            .toList()
    }

    private fun significantTokens(text: String): Set<String> =
        PersianNormalizer.normalizeForSearch(text)
            .split(' ', '\n', ',', '،', '.', ':', '-', '/', '(', ')')
            .map { it.trim() }
            .filter { it.length >= 3 && it !in STOP_WORDS }
            .toSet()
}
