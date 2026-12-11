package com.nimavaziri.noto

import android.app.Application
import com.nimavaziri.noto.data.local.NotoDatabase
import com.nimavaziri.noto.data.preferences.UserPreferencesRepository
import com.nimavaziri.noto.data.repository.NotoRepository

/**
 * Application entrypoint.
 * Strictly makes ZERO network requests and creates ZERO notification channels at startup.
 */
class NotoApplication : Application() {

    val database: NotoDatabase by lazy { NotoDatabase.getInstance(this) }
    val repository: NotoRepository by lazy { NotoRepository(database.notoDao()) }
    val preferencesRepository: UserPreferencesRepository by lazy { UserPreferencesRepository(this) }
}
