package com.nimavaziri.noto.domain.sweetthoughts

import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Matches the live Cloudflare Worker / Pages manifest JSON schema:
 * {
 *   "schemaVersion": 1,
 *   "app": "NOTO",
 *   "section": "sweet-thoughts",
 *   "updatedAt": "2026-12-11T00:00:00Z",
 *   "content": [ ... ]
 * }
 * Also remains backward-compatible with manifests using "items".
 */
@Serializable
data class SweetThoughtManifest(
    @SerialName("schemaVersion") val schemaVersion: Int,
    @SerialName("app") val app: String = "NOTO",
    @SerialName("section") val section: String = "sweet-thoughts",
    @SerialName("updatedAt") val updatedAt: String = "",
    @SerialName("content") val content: List<SweetThoughtRemoteItem> = emptyList(),
    @SerialName("items") val items: List<SweetThoughtRemoteItem> = emptyList()
) {
    fun allEntries(): List<SweetThoughtRemoteItem> =
        if (content.isNotEmpty()) content else items
}

@Serializable
data class SweetThoughtRemoteItem(
    @SerialName("id") val id: String,
    @SerialName("category") val category: String = "عمومی",
    @SerialName("title") val title: String,
    @SerialName("description") val description: String = "",
    @SerialName("publishedAt") val publishedAt: String = "",
    @SerialName("thumbnailUrl") val thumbnailUrl: String? = null,
    @SerialName("contentUrl") val contentUrl: String = "",
    @SerialName("url") val url: String? = null,
    @SerialName("body") val body: String? = null,
    @SerialName("text") val text: String? = null,
    @SerialName("contentType") val contentType: String = "short_text",
    @SerialName("status") val status: String = "published"
)

data class SweetThoughtManifestPreview(
    val updatedAt: String,
    val publishedItems: List<NormalizedSweetThoughtItem>,
    val draftCount: Int
)

data class NormalizedSweetThoughtItem(
    val id: String,
    val category: String,
    val title: String,
    val description: String,
    val publishedAt: String,
    val thumbnailUrl: String?,
    val contentUrl: String,
    val inlineBody: String?,
    val contentType: String,
    val status: String
)

/** Validates public metadata before caching locally. Never executes or renders untrusted HTML/scripts. */
object SweetThoughtManifestValidator {
    private val allowedTypes = setOf("short_text", "article", "image", "pdf", "web_link", "resource")

    fun validate(
        input: SweetThoughtManifest,
        manifestBaseUrl: String? = null
    ): SweetThoughtManifestPreview {
        require(input.schemaVersion == 1) { "نسخهٔ JSON افکار شیرین پشتیبانی نمی‌شود." }
        if (input.app.isNotBlank()) {
            require(input.app.equals("NOTO", ignoreCase = true)) { "این منبع متعلق به برنامهٔ NOTO نیست." }
        }
        val rawList = input.allEntries()
        require(rawList.size <= 500) { "تعداد محتوا از ۵۰۰ مورد بیشتر است." }

        val ids = mutableSetOf<String>()
        var draftCount = 0
        val published = mutableListOf<NormalizedSweetThoughtItem>()

        rawList.forEach { raw ->
            require(raw.id.matches(Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,79}"))) {
                "شناسهٔ محتوا معتبر نیست: ${raw.id}"
            }
            require(ids.add(raw.id)) { "شناسهٔ محتوا تکراری است: ${raw.id}" }
            require(raw.title.isNotBlank() && raw.title.length <= 180) {
                "عنوان هر محتوا ضروری و حداکثر ۱۸۰ نویسه است."
            }
            val cleanCategory = raw.category.trim().ifBlank { "عمومی" }
            require(cleanCategory.length <= 80) { "دسته‌بندی محتوا بیش از حد طولانی است." }
            require(raw.description.length <= 2_000) { "توضیح محتوا بیش از حد طولانی است." }

            val normalizedType = normalizeContentType(raw.contentType)
            require(allowedTypes.contains(normalizedType)) { "نوع محتوا پشتیبانی نمی‌شود: ${raw.contentType}" }

            val normalizedStatus = raw.status.trim().lowercase()
            require(normalizedStatus == "draft" || normalizedStatus == "published") {
                "وضعیت محتوا باید draft یا published باشد."
            }
            if (normalizedStatus == "draft") {
                draftCount++
            }

            val normalizedDate = parseIsoDateOrTimestamp(raw.publishedAt, fallback = input.updatedAt)
            val inlineText = (raw.body ?: raw.text)?.trim()?.takeIf { it.isNotEmpty() }
            val rawContentLink = raw.contentUrl.ifBlank { raw.url.orEmpty() }.trim()

            val resolvedContentUrl = if (rawContentLink.isNotBlank()) {
                resolveSafeHttpsUrl(rawContentLink, manifestBaseUrl).toASCIIString()
            } else {
                // Inline short_text or article without external URL is valid when body/text or description is provided
                require(normalizedType == "short_text" || normalizedType == "article") {
                    "محتوای نوع $normalizedType نیازمند نشانی امن HTTPS است."
                }
                require(inlineText != null || raw.description.isNotBlank()) {
                    "محتوای متنی باید دارای متن یا نشانی HTTPS باشد."
                }
                ""
            }

            val resolvedThumb = raw.thumbnailUrl?.trim()?.takeIf { it.isNotEmpty() }?.let {
                resolveSafeHttpsUrl(it, manifestBaseUrl).toASCIIString()
            }

            if (normalizedStatus == "published") {
                published += NormalizedSweetThoughtItem(
                    id = raw.id,
                    category = cleanCategory,
                    title = raw.title.trim(),
                    description = raw.description.trim(),
                    publishedAt = normalizedDate,
                    thumbnailUrl = resolvedThumb,
                    contentUrl = resolvedContentUrl,
                    inlineBody = inlineText ?: raw.description.trim().takeIf { normalizedType == "short_text" && resolvedContentUrl.isBlank() },
                    contentType = normalizedType,
                    status = normalizedStatus
                )
            }
        }

        return SweetThoughtManifestPreview(
            updatedAt = input.updatedAt,
            publishedItems = published.sortedWith(
                compareByDescending<NormalizedSweetThoughtItem> { it.publishedAt }.thenBy { it.id }
            ),
            draftCount = draftCount
        )
    }

    private fun normalizeContentType(raw: String): String = when (raw.trim().lowercase()) {
        "text", "quote", "inspiration", "short_text" -> "short_text"
        "link", "weblink", "web_link" -> "web_link"
        "educational", "course", "resource" -> "resource"
        else -> raw.trim().lowercase()
    }

    private fun parseIsoDateOrTimestamp(raw: String, fallback: String): String {
        val candidate = raw.trim().ifBlank { fallback.trim() }
        if (candidate.isBlank()) return "1970-01-01"
        runCatching { return LocalDate.parse(candidate).toString() }
        runCatching { return Instant.parse(candidate).atOffset(ZoneOffset.UTC).toLocalDate().toString() }
        runCatching { return OffsetDateTime.parse(candidate).toLocalDate().toString() }
        if (candidate.length >= 10) {
            runCatching { return LocalDate.parse(candidate.substring(0, 10)).toString() }
        }
        throw IllegalArgumentException("تاریخ انتشار معتبر نیست: $candidate")
    }

    fun resolveSafeHttpsUrl(raw: String, baseManifestUrl: String? = null): URI {
        val trimmed = raw.trim()
        require(trimmed.length <= 2_048) { "نشانی اینترنتی بیش از حد طولانی است." }
        val resolved = if (trimmed.startsWith("https://", ignoreCase = true) || trimmed.startsWith("http://", ignoreCase = true)) {
            URI(trimmed)
        } else if (!baseManifestUrl.isNullOrBlank()) {
            URI(baseManifestUrl.trim()).resolve(trimmed)
        } else {
            URI(trimmed)
        }
        require(resolved.scheme.equals("https", ignoreCase = true)) { "فقط لینک امن HTTPS مجاز است." }
        require(!resolved.host.isNullOrBlank()) { "نشانی HTTPS معتبر نیست." }
        require(resolved.rawUserInfo == null) { "نشانی دارای نام کاربری یا رمزعبور مجاز نیست." }
        return resolved
    }

    fun requireSafeHttpsUrl(raw: String): URI = resolveSafeHttpsUrl(raw, null)
}
