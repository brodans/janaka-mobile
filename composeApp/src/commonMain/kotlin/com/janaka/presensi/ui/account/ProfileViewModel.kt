@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui.account

import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.Validation
import com.janaka.presensi.ui.ActionViewModel
import com.janaka.presensi.ui.profiles
import com.janaka.presensi.ui.share
import kotlinx.coroutines.ExperimentalCoroutinesApi

class ProfileViewModel(private val auth: AuthRepository) : ActionViewModel() {
    val profile = share(auth.profiles(), null)
    val photoStatus = share(auth.pendingPhotoStatus(), null)

    fun changePassword(current: String, new: String, repeat: String, done: () -> Unit) = act {
        if (current.isBlank()) throw UserError("Isi kata sandi saat ini.")
        Validation.newPassword(new, repeat)?.let { throw UserError(it) }
        auth.changePassword(current, new)
        messages.emit("Kata sandi berhasil diganti.")
        done()
    }

    fun changeEmail(email: String, done: () -> Unit) = act {
        if (!Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$").matches(email.trim()))
            throw UserError("Alamat email tidak valid.")
        auth.updateContactEmail(email)
        messages.emit("Email kontak tersimpan.")
        done()
    }

    fun submitPhoto(jpeg: ByteArray) = act {
        auth.submitProfilePhoto(jpeg)
        messages.emit("Foto dikirim dan menunggu persetujuan admin.")
    }
}
