package com.janaka.presensi.data

import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.DeviceGuard
import com.janaka.presensi.domain.LocalStore
import com.janaka.presensi.domain.LocationSource
import com.janaka.presensi.domain.NetworkMonitor
import com.janaka.presensi.domain.OutboxRepository
import com.janaka.presensi.domain.PerformanceRepository
import com.janaka.presensi.domain.TeamRepository
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.UpdateRepository
import com.janaka.presensi.domain.WorkRepository
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

/** [onQueued] dipanggil saat ada kiriman yang harus dicoba lagi ketika jaringan kembali. */
fun dataModule(onQueued: () -> Unit): Module = module {
    single { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }
    single { Firebase(androidContext(), get()) }
    single { Uploader(get(), get()) }
    single<NetworkMonitor> { NetworkMonitorImpl(androidContext()) }
    single<LocalStore> { LocalStoreImpl(androidContext()) }
    single<DeviceGuard> { DeviceGuardImpl(androidContext()) }
    single<TrustedClock> { ServerClock(androidContext(), get()) }
    single<LocationSource> { LocationSourceImpl(androidContext()) }
    single<OutboxRepository> { OutboxRepositoryImpl(androidContext(), get(), get(), onQueued) }
    single<AuthRepository> { AuthRepositoryImpl(get(), get(), get(), get(), get()) }
    single<WorkRepository> { WorkRepositoryImpl(get(), get(), get(), get()) }
    single<PerformanceRepository> { PerformanceRepositoryImpl(get(), get(), get()) }
    single<TeamRepository> { TeamRepositoryImpl(get(), get()) }
    single<UpdateRepository> { UpdateRepositoryImpl(androidContext(), get(), get()) }
}
