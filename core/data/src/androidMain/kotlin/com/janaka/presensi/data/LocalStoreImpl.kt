package com.janaka.presensi.data

import android.content.Context
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.Notice
import com.janaka.presensi.domain.Preferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json

internal val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

class LocalStoreImpl(context: Context) : LocalStore {
    private val prefs = context.getSharedPreferences("janaka", Context.MODE_PRIVATE)

    override val preferences = MutableStateFlow(read("preferences") ?: Preferences())
    override val notices = MutableStateFlow(read<List<Notice>>("notices") ?: emptyList())

    private inline fun <reified T> read(key: String): T? =
        prefs.getString(key, null)?.let { runCatching { json.decodeFromString<T>(it) }.getOrNull() }

    override fun update(change: (Preferences) -> Preferences) {
        preferences.update(change)
        prefs.edit().putString("preferences", json.encodeToString(preferences.value)).apply()
    }

    override fun addNotice(notice: Notice) = saveNotices { list ->
        if (list.any { it.id == notice.id }) list else (listOf(notice) + list).take(50)
    }

    override fun markNoticesRead() = saveNotices { list -> list.map { it.copy(read = true) } }

    private fun saveNotices(change: (List<Notice>) -> List<Notice>) {
        notices.update(change)
        prefs.edit().putString("notices", json.encodeToString(notices.value)).apply()
    }
}
