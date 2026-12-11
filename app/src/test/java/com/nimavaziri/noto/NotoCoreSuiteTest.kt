package com.nimavaziri.noto

import com.nimavaziri.noto.data.backup.BackupCodec
import com.nimavaziri.noto.data.local.FinanceTransactionEntity
import com.nimavaziri.noto.data.local.InterestItemEntity
import com.nimavaziri.noto.data.local.NoteEntity
import com.nimavaziri.noto.data.local.ProjectEntity
import com.nimavaziri.noto.data.local.TaskEntity
import com.nimavaziri.noto.domain.link.LinkCandidate
import com.nimavaziri.noto.domain.link.SuggestedLinkMatcher
import com.nimavaziri.noto.domain.text.PersianNormalizer
import com.nimavaziri.noto.domain.time.JalaliCalendar
import com.nimavaziri.noto.domain.time.JalaliDate
import com.nimavaziri.noto.domain.time.RecurrenceRule
import com.nimavaziri.noto.domain.time.ReminderTimeCalculator
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotoCoreSuiteTest {

    @Test
    fun persianNormalizer_handlesArabicVariantsDigitsDiacriticsAndZwnj() {
        val arabicVariant = "كِتاب‌خانه يِ شماره ١٢٣"
        val persianQuery = "کتاب خانه ی شماره ۱۲۳"
        assertEquals(
            PersianNormalizer.normalizeForSearch(arabicVariant),
            PersianNormalizer.normalizeForSearch(persianQuery)
        )
        // ZWNJ ("برنامه‌ریزی") matches spaced ("برنامه ریزی") and compact ("برنامهریزی")
        assertTrue(PersianNormalizer.matchesQuery("برنامه‌ریزی هفتگی", "برنامه ریزی"))
        assertTrue(PersianNormalizer.matchesQuery("برنامه‌ریزی هفتگی", "برنامهریزی"))
        assertEquals("۱۴۰۵/۰۹/۲۰", PersianNormalizer.toPersianDigits("1405/09/20"))
    }

    @Test
    fun jalaliCalendar_roundTripsEveryDayAcrossMultipleYearsAndNowruz() {
        assertEquals(JalaliDate(1404, 1, 1), JalaliCalendar.fromLocalDate(LocalDate.of(2025, 3, 21)))
        assertEquals(JalaliDate(1405, 1, 1), JalaliCalendar.fromLocalDate(LocalDate.of(2026, 3, 21)))

        val start = LocalDate.of(2023, 1, 1)
        for (offset in 0L..1800L) {
            val greg = start.plusDays(offset)
            val jalali = JalaliCalendar.fromLocalDate(greg)
            val back = JalaliCalendar.toLocalDate(jalali)
            assertEquals("Round-trip mismatch on $greg -> $jalali", greg, back)
        }
    }

    @Test
    fun reminderCalculator_preservesOneTimeUtcInstantAndRecurringWallClockAcrossZonesAndDst() {
        val tehran = ZoneId.of("Asia/Tehran")
        val newYork = ZoneId.of("America/New_York")

        val oneTimeUtc = ReminderTimeCalculator.computeWallClockInstantUtcMillis(
            dueDateIso = "2027-04-10",
            localHour = 9,
            localMinute = 30,
            zoneId = tehran
        )
        val nowBefore = oneTimeUtc - 3_600_000L

        // One-time reminder must NOT silently shift its UTC instant when device zone changes
        val resolvedInNy = ReminderTimeCalculator.resolveScheduledAlarmUtcMillis(
            storedReminderUtcMillis = oneTimeUtc,
            dueDateIso = "2027-04-10",
            localHour = 9,
            localMinute = 30,
            rule = RecurrenceRule.NONE,
            currentZone = newYork,
            nowUtcMillis = nowBefore
        )
        assertEquals(oneTimeUtc, resolvedInNy)

        // Recurring reminder preserves 09:30 local wall-clock in the active timezone
        val recurringInNy = ReminderTimeCalculator.resolveScheduledAlarmUtcMillis(
            storedReminderUtcMillis = oneTimeUtc,
            dueDateIso = "2027-04-10",
            localHour = 9,
            localMinute = 30,
            rule = RecurrenceRule.DAILY,
            currentZone = newYork,
            nowUtcMillis = nowBefore
        )
        val expectedNyWallClock = ReminderTimeCalculator.computeWallClockInstantUtcMillis(
            dueDateIso = "2027-04-10",
            localHour = 9,
            localMinute = 30,
            zoneId = newYork
        )
        assertEquals(expectedNyWallClock, recurringInNy)

        // US Spring-Forward DST gap (2026-03-08 02:30 does not exist in America/New_York) resolves without crash
        val dstGapInstant = ReminderTimeCalculator.computeWallClockInstantUtcMillis(
            dueDateIso = "2026-03-08",
            localHour = 2,
            localMinute = 30,
            zoneId = newYork
        )
        assertTrue(dstGapInstant > 0L)

        // Iranian workweek skips Thursday (2026-12-10) & Friday (2026-12-11) -> Saturday (2026-12-12)
        val wednesday = LocalDate.of(2026, 12, 9)
        val nextWorkday = ReminderTimeCalculator.nextDueDate(
            currentDueIso = wednesday.toString(),
            rule = RecurrenceRule.WEEKDAYS,
            today = wednesday,
            useIranianWorkweek = true
        )
        assertEquals(LocalDate.of(2026, 12, 12), nextWorkday)
    }

    @Test
    fun backupCodec_roundTripsRelationshipsAndRejectsUnsupportedSchema() {
        val projects = listOf(
            ProjectEntity(id = 10, name = "کارهای خانه", colorHex = "#286B5D", createdAt = 100L, updatedAt = 100L)
        )
        val notes = listOf(
            NoteEntity(
                id = 20,
                title = "لیست خرید هفتگی",
                body = "- [ ] نان\n- [ ] شیر",
                normalizedSearch = PersianNormalizer.normalizeForSearch("لیست خرید هفتگی نان شیر"),
                projectId = 10,
                createdAt = 200L,
                updatedAt = 250L
            )
        )
        val tasks = listOf(
            TaskEntity(
                id = 30,
                title = "خرید از نانوایی",
                isCompleted = false,
                dueDateIso = "2026-12-11",
                dueInstantUtcMillis = null,
                timeZoneId = "Asia/Tehran",
                reminderInstantUtcMillis = null,
                reminderLocalHour = null,
                reminderLocalMinute = null,
                requestExactAlarm = false,
                recurrenceRule = "WEEKLY",
                projectId = 10,
                relatedNoteId = 20,
                normalizedTitle = PersianNormalizer.normalizeForSearch("خرید از نانوایی"),
                createdAt = 300L,
                updatedAt = 350L
            )
        )

        val interests = listOf(
            InterestItemEntity(
                id = 40,
                category = "MOVIE_SERIES",
                title = "جدایی نادر از سیمین",
                subtitle = "فیلم سینمایی",
                status = "DONE",
                rating = 5,
                metricMinutes = 0,
                dateIso = "2026-12-11",
                notes = "",
                createdAt = 400L,
                updatedAt = 400L
            )
        )
        val finances = listOf(
            FinanceTransactionEntity(
                id = 50,
                type = "EXPENSE",
                amountToman = 250_000L,
                category = "خوراک و خرید",
                title = "خرید میوه",
                dateIso = "2026-12-11",
                createdAt = 450L
            )
        )

        val rawJson = BackupCodec.encodeJson(projects, notes, tasks, interests, finances, exportedAtUtcMillis = 500L)
        val preview = BackupCodec.validateAndPreview(rawJson).getOrThrow()
        assertEquals(2, preview.schemaVersion)
        assertEquals(1, preview.projectCount)
        assertEquals(1, preview.noteCount)
        assertEquals(1, preview.taskCount)
        assertEquals(1, preview.interestCount)
        assertEquals(1, preview.financeCount)
        assertEquals(1, preview.linkedTaskNotePairs)

        val decoded = BackupCodec.toEntities(preview.payload)
        assertEquals(10L, decoded.notes.single().projectId)
        assertEquals(10L, decoded.tasks.single().projectId)
        assertEquals(20L, decoded.tasks.single().relatedNoteId)
        assertEquals("WEEKLY", decoded.tasks.single().recurrenceRule)
        assertEquals("جدایی نادر از سیمین", decoded.interests.single().title)
        assertEquals(250_000L, decoded.finances.single().amountToman)

        val md = BackupCodec.exportMarkdown(decoded.projects, decoded.notes, decoded.tasks, decoded.interests, decoded.finances)
        assertTrue(md.contains("خرید از نانوایی"))
        assertTrue(md.contains("لیست خرید هفتگی"))
        assertTrue(md.contains("جدایی نادر از سیمین"))
        assertTrue(md.contains("250000"))

        val futureSchemaJson = rawJson.replace("\"schemaVersion\": 2", "\"schemaVersion\": 99")
        assertFalse(BackupCodec.validateAndPreview(futureSchemaJson).isSuccess)
    }

    @Test
    fun sweetThoughtsManifest_parsesLiveCloudflareSchemaAndFiltersDraftsNewestFirst() {
        val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true; isLenient = false }

        // Exact live Cloudflare payload returned by https://orange-voice-5040.vaziri-nima2018.workers.dev/manifest.json
        val liveEmptyPayload = """
            {
              "schemaVersion": 1,
              "app": "NOTO",
              "section": "sweet-thoughts",
              "updatedAt": "2026-12-11T00:00:00Z",
              "content": []
            }
        """.trimIndent()
        val parsedEmpty = json.decodeFromString<com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifest>(liveEmptyPayload)
        val previewEmpty = com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifestValidator.validate(
            parsedEmpty,
            "https://orange-voice-5040.vaziri-nima2018.workers.dev/manifest.json"
        )
        assertTrue(previewEmpty.publishedItems.isEmpty())
        assertEquals(0, previewEmpty.draftCount)

        // Populated manifest with published & draft entries, ISO timestamps, relative HTTPS assets, and inline text
        val populatedPayload = """
            {
              "schemaVersion": 1,
              "app": "NOTO",
              "section": "sweet-thoughts",
              "updatedAt": "2026-12-11T12:00:00Z",
              "content": [
                {
                  "id": "older-note",
                  "category": "تأمل",
                  "title": "یادداشت قدیمی‌تر",
                  "description": "خلاصه کوتاه",
                  "publishedAt": "2026-12-01",
                  "contentType": "short_text",
                  "body": "متن کامل فکر شیرین",
                  "status": "published"
                },
                {
                  "id": "draft-item",
                  "category": "پیش‌نویس",
                  "title": "مقاله پیش‌نویس",
                  "publishedAt": "2026-12-12T00:00:00Z",
                  "contentType": "article",
                  "contentUrl": "/articles/draft.md",
                  "status": "draft"
                },
                {
                  "id": "newest-pdf",
                  "category": "آموزشی",
                  "title": "جزوه برنامه‌ریزی",
                  "publishedAt": "2026-12-11T08:30:00Z",
                  "thumbnailUrl": "/media/cover.png",
                  "contentUrl": "/media/guide.pdf",
                  "contentType": "pdf",
                  "status": "published"
                }
              ]
            }
        """.trimIndent()
        val parsedPopulated = json.decodeFromString<com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifest>(populatedPayload)
        val preview = com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifestValidator.validate(
            parsedPopulated,
            "https://orange-voice-5040.vaziri-nima2018.workers.dev/manifest.json"
        )
        assertEquals(1, preview.draftCount)
        assertEquals(2, preview.publishedItems.size)
        // Newest-first sorting
        assertEquals("newest-pdf", preview.publishedItems[0].id)
        assertEquals("https://orange-voice-5040.vaziri-nima2018.workers.dev/media/guide.pdf", preview.publishedItems[0].contentUrl)
        assertEquals("https://orange-voice-5040.vaziri-nima2018.workers.dev/media/cover.png", preview.publishedItems[0].thumbnailUrl)
        assertEquals("older-note", preview.publishedItems[1].id)
        assertEquals("متن کامل فکر شیرین", preview.publishedItems[1].inlineBody)

        // Reject insecure http:// links
        val insecurePayload = """
            {
              "schemaVersion": 1,
              "app": "NOTO",
              "section": "sweet-thoughts",
              "content": [
                {
                  "id": "bad-link",
                  "category": "وب",
                  "title": "لینک ناامن",
                  "publishedAt": "2026-12-11",
                  "contentUrl": "http://example.com/unsafe",
                  "contentType": "web_link",
                  "status": "published"
                }
              ]
            }
        """.trimIndent()
        val parsedBad = json.decodeFromString<com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifest>(insecurePayload)
        val badResult = runCatching {
            com.nimavaziri.noto.domain.sweetthoughts.SweetThoughtManifestValidator.validate(parsedBad)
        }
        assertTrue(badResult.isFailure)
    }

    @Test
    fun suggestedLinkMatcher_suggestsRelevantNotesWithoutMutatingInput() {
        val notes = listOf(
            LinkCandidate(id = 1, title = "یادداشت جلسه طراحی محصول", body = "بررسی رابط کاربری اندروید"),
            LinkCandidate(id = 2, title = "لیست خرید میوه", body = "سیب و پرتقال")
        )
        val suggestions = SuggestedLinkMatcher.suggestNotesForTask(
            taskTitle = "آماده‌کردن خلاصه جلسه طراحی",
            taskProjectId = null,
            currentlyLinkedNoteId = null,
            allNotes = notes
        )
        assertNotNull(suggestions)
        assertEquals(1, suggestions.size)
        assertEquals(1L, suggestions.first().id)
    }
}
