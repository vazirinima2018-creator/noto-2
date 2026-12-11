package com.nimavaziri.noto.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "noto_user_preferences")

const val DEFAULT_SWEET_THOUGHTS_MANIFEST_URL =
    "https://orange-voice-5040.vaziri-nima2018.workers.dev/manifest.json"

enum class ThemePreference { SYSTEM, LIGHT, DARK }

data class UserPreferences(
    val isLoaded: Boolean = false,
    val languageTag: String = "fa",
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val showPodcastShortcutOnToday: Boolean = false,
    val userFullName: String = "",
    val userRoleTitle: String = "",
    val userCity: String = "",
    val userBioMotto: String = "",
    val userAvatarId: String = "forest-mage",
    val userAuraId: String = "forest",
    val userFlairId: String = "sparkles",
    val hasCompletedOnboarding: Boolean = false,
    val sweetThoughtsManifestUrl: String = DEFAULT_SWEET_THOUGHTS_MANIFEST_URL
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language_tag")
        val THEME = stringPreferencesKey("theme_preference")
        val PIN_PODCAST = booleanPreferencesKey("pin_podcast_shortcut")
        val USER_FULL_NAME = stringPreferencesKey("user_full_name")
        val USER_ROLE = stringPreferencesKey("user_role_title")
        val USER_CITY = stringPreferencesKey("user_city")
        val USER_BIO = stringPreferencesKey("user_bio_motto")
        val USER_AVATAR = stringPreferencesKey("user_avatar_id")
        val USER_AURA = stringPreferencesKey("user_aura_id")
        val USER_FLAIR = stringPreferencesKey("user_flair_id")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed_v13")
        val SWEET_THOUGHTS_MANIFEST_URL = stringPreferencesKey("sweet_thoughts_manifest_https_url")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val legacySavedName = prefs[Keys.USER_FULL_NAME]?.takeIf(String::isNotBlank)
        val onboardingComplete =
            prefs[Keys.ONBOARDING_COMPLETED] ?: (legacySavedName != null)
        val theme = runCatching {
            ThemePreference.valueOf(prefs[Keys.THEME] ?: ThemePreference.SYSTEM.name)
        }.getOrDefault(ThemePreference.SYSTEM)

        UserPreferences(
            isLoaded = true,
            languageTag = prefs[Keys.LANGUAGE] ?: "fa",
            theme = theme,
            showPodcastShortcutOnToday = prefs[Keys.PIN_PODCAST] ?: false,
            userFullName = prefs[Keys.USER_FULL_NAME] ?: "",
            userRoleTitle = prefs[Keys.USER_ROLE] ?: "",
            userCity = prefs[Keys.USER_CITY] ?: "",
            userBioMotto = prefs[Keys.USER_BIO] ?: "",
            userAvatarId = prefs[Keys.USER_AVATAR] ?: "forest-mage",
            userAuraId = prefs[Keys.USER_AURA] ?: "forest",
            userFlairId = prefs[Keys.USER_FLAIR] ?: "sparkles",
            hasCompletedOnboarding = onboardingComplete,
            sweetThoughtsManifestUrl = prefs[Keys.SWEET_THOUGHTS_MANIFEST_URL]
                ?.takeIf(String::isNotBlank)
                ?: DEFAULT_SWEET_THOUGHTS_MANIFEST_URL
        )
    }

    suspend fun setLanguage(tag: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = tag }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setPinPodcast(pinned: Boolean) {
        context.dataStore.edit { it[Keys.PIN_PODCAST] = pinned }
    }

    suspend fun completeExistingInstallation() {
        context.dataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            if (prefs[Keys.USER_FULL_NAME].isNullOrBlank()) {
                prefs[Keys.USER_FULL_NAME] = "کاربر نوتو"
            }
        }
    }

    suspend fun resetUserProfile() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.USER_FULL_NAME)
            prefs.remove(Keys.USER_ROLE)
            prefs.remove(Keys.USER_CITY)
            prefs.remove(Keys.USER_BIO)
            prefs.remove(Keys.USER_AVATAR)
            prefs.remove(Keys.USER_AURA)
            prefs.remove(Keys.USER_FLAIR)
            prefs[Keys.ONBOARDING_COMPLETED] = false
        }
    }

    suspend fun setSweetThoughtsManifestUrl(url: String) {
        context.dataStore.edit { prefs ->
            val value = url.trim()
            if (value.isBlank()) prefs.remove(Keys.SWEET_THOUGHTS_MANIFEST_URL)
            else prefs[Keys.SWEET_THOUGHTS_MANIFEST_URL] = value
        }
    }

    suspend fun updateUserProfile(
        fullName: String,
        roleTitle: String,
        city: String,
        bioMotto: String,
        avatarId: String,
        auraId: String,
        flairId: String = "sparkles"
    ) {
        context.dataStore.edit {
            it[Keys.USER_FULL_NAME] = fullName.trim()
            it[Keys.USER_ROLE] = roleTitle.trim()
            it[Keys.USER_CITY] = city.trim()
            it[Keys.USER_BIO] = bioMotto.trim()
            it[Keys.USER_AVATAR] = avatarId
            it[Keys.USER_AURA] = auraId
            it[Keys.USER_FLAIR] = flairId
            it[Keys.ONBOARDING_COMPLETED] = true
        }
    }
}
