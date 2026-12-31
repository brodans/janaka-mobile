package com.janaka.presensi.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.janaka.presensi.domain.NetworkKind
import com.janaka.presensi.domain.NetworkMonitor
import com.janaka.presensi.domain.NetworkState
import kotlinx.coroutines.flow.MutableStateFlow

/** Mengikuti jaringan utama HP. `VALIDATED` berarti internetnya benar-benar bisa dipakai. */
class NetworkMonitorImpl(context: Context) : NetworkMonitor {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    override val state =
        MutableStateFlow(read(manager.getNetworkCapabilities(manager.activeNetwork)))

    init {
        manager.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    state.value = read(caps)
                }

                override fun onLost(network: Network) {
                    state.value = NetworkState(NetworkKind.NONE, false)
                }
            }
        )
    }

    private fun read(caps: NetworkCapabilities?): NetworkState {
        if (caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
            return NetworkState(NetworkKind.NONE, false)
        val kind =
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkKind.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkKind.CELLULAR
                else -> NetworkKind.OTHER
            }
        return NetworkState(
            kind,
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
        )
    }
}
