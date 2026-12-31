package com.janaka.presensi.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.janaka.presensi.domain.AppConfig
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Diinisialisasi dari konfigurasi build, sehingga google-services.json tidak perlu masuk repo. */
class Firebase(context: Context, config: AppConfig) {
    private val app: FirebaseApp =
        FirebaseApp.getApps(context).firstOrNull()
            ?: FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApiKey(config.firebaseApiKey)
                    .setApplicationId(config.firebaseAppId)
                    .setProjectId(config.firebaseProjectId)
                    .setGcmSenderId(config.firebaseSenderId)
                    .build(),
            )
    val auth: FirebaseAuth = FirebaseAuth.getInstance(app)
    val db: FirebaseFirestore = FirebaseFirestore.getInstance(app)
}

/** Kegagalan baca (offline, belum berhak) tidak memutus layar: nilai terakhir tetap dipakai. */
internal fun Query.snapshots(): Flow<QuerySnapshot> = callbackFlow {
    val reg = addSnapshotListener { value, _ -> if (value != null) trySend(value) }
    awaitClose { reg.remove() }
}

internal fun com.google.firebase.firestore.DocumentReference.snapshots(): Flow<DocumentSnapshot> =
    callbackFlow {
        val reg =
            addSnapshotListener(MetadataChanges.INCLUDE) { value, _ ->
                if (value != null) trySend(value)
            }
        awaitClose { reg.remove() }
    }

/** Dokumen lama bisa menyimpan angka sebagai teks atau sebaliknya; pembacaan dibuat toleran. */
internal fun DocumentSnapshot.str(vararg keys: String): String =
    keys
        .firstNotNullOfOrNull { k ->
            get(k)?.takeIf { it is String || it is Number }?.toString()?.takeIf(String::isNotBlank)
        }
        .orEmpty()

internal fun Any?.asInt(): Int? =
    when (this) {
        is Number -> toInt()
        is String -> trim().toDoubleOrNull()?.toInt()
        else -> null
    }

internal fun DocumentSnapshot.int(key: String): Int? = get(key).asInt()

internal fun DocumentSnapshot.dbl(vararg keys: String): Double? = keys.firstNotNullOfOrNull { k ->
    (get(k) as? Number)?.toDouble() ?: (get(k) as? String)?.toDoubleOrNull()
}

internal fun DocumentSnapshot.notFalse(key: String): Boolean = get(key) != false

internal val Throwable.isDenied: Boolean
    get() =
        (this as? FirebaseFirestoreException)?.code ==
            FirebaseFirestoreException.Code.PERMISSION_DENIED
