package com.janaka.presensi.data

import com.janaka.presensi.domain.AppConfig
import com.janaka.presensi.domain.Files
import com.janaka.presensi.domain.UserError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** Unggah tanpa rahasia lewat unsigned preset, sama dengan Admin. */
class Uploader(private val http: OkHttpClient, private val config: AppConfig) {
    suspend fun upload(bytes: ByteArray, folder: String, leave: Boolean = false): String =
        withContext(Dispatchers.IO) {
            val preset =
                config.leavePreset.takeIf { leave && it.isNotBlank() } ?: config.uploadPreset
            val pdf = Files.isPdf(bytes)
            // Titik unggah `image` juga menerima PDF, dan aturan server hanya mengizinkan alamat
            // itu.
            val body =
                MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("upload_preset", preset)
                    .addFormDataPart("folder", folder)
                    .addFormDataPart(
                        "file",
                        if (pdf) "lampiran.pdf" else "foto.jpg",
                        bytes.toRequestBody(
                            (if (pdf) "application/pdf" else "image/jpeg").toMediaType()
                        ),
                    )
                    .build()
            val request =
                Request.Builder()
                    .url("https://api.cloudinary.com/v1_1/${config.cloudName}/image/upload")
                    .post(body)
                    .build()
            http.newCall(request).execute().use { res ->
                val text = res.body.string()
                // 4xx tidak akan berhasil bila diulang, selain batas laju.
                if (res.code in 400..499 && res.code != 429 && res.code != 408)
                    throw UserError(
                        "${if (pdf) "PDF" else "Foto"} ditolak server penyimpanan (${res.code})."
                    )
                check(res.isSuccessful) { "HTTP ${res.code}" }
                json
                    .parseToJsonElement(text)
                    .jsonObject
                    .getValue("secure_url")
                    .jsonPrimitive
                    .content
            }
        }
}
