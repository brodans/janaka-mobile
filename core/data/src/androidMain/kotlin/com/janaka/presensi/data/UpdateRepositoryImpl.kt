package com.janaka.presensi.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.janaka.presensi.domain.AppConfig
import com.janaka.presensi.domain.Release
import com.janaka.presensi.domain.UpdateRepository
import com.janaka.presensi.domain.UpdateState
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.domain.Version
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.Request

@Serializable
private data class GhAsset(
    val name: String,
    val size: Long = 0,
    val digest: String? = null,
    @SerialName("browser_download_url") val url: String,
)

@Serializable
private data class GhRelease(
    @SerialName("tag_name") val tag: String,
    val body: String? = null,
    val assets: List<GhAsset> = emptyList(),
)

class UpdateRepositoryImpl(
    private val context: Context,
    private val http: OkHttpClient,
    private val config: AppConfig,
) : UpdateRepository {
    override val state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private val dir = File(context.cacheDir, "updates")

    override suspend fun check() =
        withContext(Dispatchers.IO) {
            if (state.value is UpdateState.Downloading || state.value is UpdateState.Ready)
                return@withContext
            // Versi Play Store diperbarui oleh Play, bukan oleh aplikasi sendiri.
            if (!config.selfUpdate) {
                state.value = UpdateState.UpToDate
                return@withContext
            }
            state.value = UpdateState.Checking
            state.value =
                try {
                    val request =
                        Request.Builder()
                            .url(
                                "https://api.github.com/repos/${config.updateRepo}/releases/latest"
                            )
                            .header("Accept", "application/vnd.github+json")
                            .header("User-Agent", "JANAKA-Presensi")
                            .build()
                    http.newCall(request).execute().use { res ->
                        if (res.code == 404) return@use UpdateState.UpToDate
                        check(res.isSuccessful) { "HTTP ${res.code}" }
                        val gh = json.decodeFromString<GhRelease>(res.body.string())
                        val apk = gh.assets.firstOrNull { it.name.endsWith(".apk") }
                        if (apk == null || !Version.isNewer(gh.tag, config.versionName))
                            UpdateState.UpToDate
                        else
                            UpdateState.Available(
                                Release(
                                    gh.tag.removePrefix("v"),
                                    gh.body.orEmpty().trim(),
                                    apk.url,
                                    apk.size,
                                    apk.digest?.removePrefix("sha256:"),
                                )
                            )
                    }
                } catch (e: java.io.IOException) {
                    UpdateState.Failed("Tidak dapat memeriksa pembaruan. Periksa koneksi.")
                } catch (e: IllegalStateException) {
                    UpdateState.Failed("GitHub tidak merespons dengan benar. Coba lagi nanti.")
                } catch (e: IllegalArgumentException) {
                    UpdateState.Failed("Data rilis tidak dikenali.")
                }
        }

    override suspend fun download() =
        withContext(Dispatchers.IO) {
            val release =
                when (val s = state.value) {
                    is UpdateState.Available -> s.release
                    is UpdateState.Failed -> s.release
                    else -> null
                } ?: return@withContext
            state.value = UpdateState.Downloading(release, 0f)
            dir.deleteRecursively()
            dir.mkdirs()
            val file =
                File(
                    dir,
                    "janaka-${release.version.filter { it.isLetterOrDigit() || it == '.' }}.apk",
                )
            state.value =
                try {
                    val digest = MessageDigest.getInstance("SHA-256")
                    http.newCall(Request.Builder().url(release.apkUrl).build()).execute().use { res
                        ->
                        check(res.isSuccessful) { "HTTP ${res.code}" }
                        val total = res.body.contentLength().takeIf { it > 0 } ?: release.sizeBytes
                        var done = 0L
                        res.body.byteStream().use { input ->
                            file.outputStream().use { out ->
                                val buffer = ByteArray(64 * 1024)
                                while (true) {
                                    coroutineContext.ensureActive()
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    out.write(buffer, 0, n)
                                    digest.update(buffer, 0, n)
                                    done += n
                                    if (total > 0)
                                        state.value =
                                            UpdateState.Downloading(
                                                release,
                                                (done.toFloat() / total).coerceIn(0f, 1f),
                                            )
                                }
                            }
                        }
                    }
                    val hash = digest.digest().joinToString("") { "%02x".format(it) }
                    if (release.sha256 != null && !release.sha256.equals(hash, ignoreCase = true))
                        throw UserError("Berkas unduhan rusak. Unduh ulang.")
                    verify(file)
                    UpdateState.Ready(release, file.path)
                } catch (e: UserError) {
                    file.delete()
                    UpdateState.Failed(e.message!!, release)
                } catch (e: java.io.IOException) {
                    UpdateState.Failed("Unduhan terputus. Coba lagi.", release)
                } catch (e: IllegalStateException) {
                    UpdateState.Failed("Unduhan gagal dari GitHub.", release)
                }
        }

    /** APK harus aplikasi yang sama dan ditandatangani kunci yang sama. */
    private fun verify(file: File) {
        val pm = context.packageManager
        val flag =
            if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
            else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val apk =
            pm.getPackageArchiveInfo(file.path, flag)
                ?: throw UserError("Berkas pembaruan tidak valid.")
        val own = pm.getPackageInfo(context.packageName, flag)
        if (
            apk.packageName != own.packageName ||
                apk.signers().isEmpty() ||
                apk.signers() != own.signers()
        ) {
            throw UserError("Tanda tangan pembaruan tidak cocok. Pembaruan dibatalkan.")
        }
    }

    @Suppress("DEPRECATION")
    private fun PackageInfo.signers(): Set<Signature> =
        (if (Build.VERSION.SDK_INT >= 28) signingInfo?.apkContentsSigners else signatures)
            .orEmpty()
            .toSet()

    override fun canInstall() = context.packageManager.canRequestPackageInstalls()

    override fun openInstallPermission() =
        context.startActivity(
            Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                )
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )

    override fun install() {
        val path = (state.value as? UpdateState.Ready)?.path ?: return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", File(path))
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        )
    }
}
