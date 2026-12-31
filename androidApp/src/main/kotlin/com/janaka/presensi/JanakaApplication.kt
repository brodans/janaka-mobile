package com.janaka.presensi

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.janaka.presensi.data.dataModule
import com.janaka.presensi.domain.AppConfig
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.Session
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.ui.AndroidPlatform
import com.janaka.presensi.ui.Platform
import com.janaka.presensi.ui.displayMillis
import com.janaka.presensi.ui.uiModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import org.koin.android.ext.android.get
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.dsl.module

open class JanakaApplication : Application(), SingletonImageLoader.Factory {
    /** Dimuat terakhir; uji layar mengganti sumber datanya di sini. */
    protected open val overrides: List<Module> = emptyList()

    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@JanakaApplication)
            modules(
                appModule,
                dataModule { SyncWorker.retryWhenOnline(this@JanakaApplication) },
                uiModule,
                *overrides.toTypedArray(),
            )
        }
        Notifications.createChannels(this)
        SyncWorker.schedule(this)
        get<CoroutineScope>().launch {
            combine(get<AuthRepository>().session, get<LocalStore>().preferences) { session, prefs
                    ->
                    Triple(
                        (session as? Session.Active)?.profile?.uid,
                        prefs.reminders,
                        prefs.reminderMinutes,
                    )
                }
                .distinctUntilChanged()
                .collect { Reminders.reschedule(this@JanakaApplication) }
        }
        watchWidget()
    }

    /** Widget ikut berubah begitu presensi tersimpan, selama aplikasi masih hidup. */
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private fun watchWidget() {
        val clock = get<TrustedClock>()
        get<CoroutineScope>().launch {
            get<AuthRepository>()
                .session
                .flatMapLatest { session ->
                    val today = Clock.dayKey(clock.displayMillis())
                    if (session is Session.Active)
                        get<WorkRepository>().attendance(today, today).map { it[today] }
                    else flowOf(null)
                }
                .distinctUntilChanged()
                .debounce(1_000)
                .collect { TodayWidget.refresh(this@JanakaApplication) }
        }
    }

    private val appModule = module {
        single {
            AppConfig(
                versionName = BuildConfig.VERSION_NAME,
                firebaseApiKey = BuildConfig.FIREBASE_API_KEY,
                firebaseAppId = BuildConfig.FIREBASE_APP_ID,
                firebaseProjectId = BuildConfig.FIREBASE_PROJECT_ID,
                firebaseSenderId = BuildConfig.FIREBASE_SENDER_ID,
                cloudName = BuildConfig.CLOUDINARY_CLOUD_NAME,
                uploadPreset = BuildConfig.CLOUDINARY_UPLOAD_PRESET,
                leavePreset = BuildConfig.CLOUDINARY_LEAVE_PRESET,
                updateRepo = BuildConfig.UPDATE_REPO,
            )
        }
        single<Platform> { AndroidPlatform(androidContext(), get()) }
    }

    /** Server ubin OpenStreetMap mewajibkan User-Agent yang mengenali aplikasi. */
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val http =
            get<OkHttpClient>()
                .newBuilder()
                .addInterceptor {
                    it.proceed(
                        it.request()
                            .newBuilder()
                            .header("User-Agent", "JANAKA-Presensi/${BuildConfig.VERSION_NAME}")
                            .build()
                    )
                }
                .build()
        return ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { http })) }
            .crossfade(true)
            .build()
    }
}
