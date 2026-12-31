package com.janaka.presensi.data

import android.content.Context
import android.os.SystemClock
import android.util.Base64
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.Notice
import com.janaka.presensi.domain.PinResult
import com.janaka.presensi.domain.Preferences
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.Json

internal val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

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

    override fun removeNotice(id: String) = saveNotices { list -> list.filterNot { it.id == id } }

    override fun clearNotices() = saveNotices { emptyList() }

    override fun setPin(pin: String?) {
        if (pin == null)
            return prefs
                .edit()
                .remove("pin")
                .remove("pin_salt")
                .remove("pin_tries")
                .remove("pin_until")
                .apply()
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        prefs
            .edit()
            .putString("pin_salt", encode(salt))
            .putString("pin", encode(derive(pin, salt)))
            .putInt("pin_tries", 0)
            .apply()
    }

    override fun checkPin(pin: String): PinResult {
        // elapsedRealtime tidak bisa dimajukan lewat setelan jam; setelah HP dinyalakan ulang jeda
        // dihitung lagi.
        val now = SystemClock.elapsedRealtime()
        val until = prefs.getLong("pin_until", 0)
        if (until in (now + 1)..(now + LOCK_MILLIS))
            return PinResult.Locked(((until - now) / 1000).toInt() + 1)
        val salt = prefs.getString("pin_salt", null)?.let(::decode)
        val hash = prefs.getString("pin", null)?.let(::decode)
        if (salt != null && hash != null && MessageDigest.isEqual(hash, derive(pin, salt))) {
            prefs.edit().putInt("pin_tries", 0).remove("pin_until").apply()
            return PinResult.Correct
        }
        val tries = prefs.getInt("pin_tries", 0) + 1
        if (tries < MAX_TRIES) {
            prefs.edit().putInt("pin_tries", tries).apply()
            return PinResult.Wrong(MAX_TRIES - tries)
        }
        prefs.edit().putInt("pin_tries", 0).putLong("pin_until", now + LOCK_MILLIS).apply()
        return PinResult.Locked((LOCK_MILLIS / 1000).toInt())
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, 60_000, 256))
            .encoded

    private fun encode(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)

    private fun decode(s: String) = Base64.decode(s, Base64.NO_WRAP)

    private companion object {
        const val MAX_TRIES = 5
        const val LOCK_MILLIS = 60_000L
    }

    private fun saveNotices(change: (List<Notice>) -> List<Notice>) {
        notices.update(change)
        prefs.edit().putString("notices", json.encodeToString(notices.value)).apply()
    }
}
