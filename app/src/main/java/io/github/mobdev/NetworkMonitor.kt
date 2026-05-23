package io.github.mobdev

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper

class NetworkMonitor(
    context: Context,
    private val onChanged: (Boolean) -> Unit
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var registered = false

    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            post(true)
        }

        override fun onLost(network: Network) {
            post(isOnline())
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            post(networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
        }
    }

    fun start(): Boolean {
        val online = isOnline()
        onChanged(online)
        connectivityManager.registerDefaultNetworkCallback(callback)
        registered = true
        return online
    }

    fun stop() {
        if (registered) {
            connectivityManager.unregisterNetworkCallback(callback)
            registered = false
        }
    }

    fun isOnline(): Boolean {
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun post(online: Boolean) {
        mainHandler.post { onChanged(online) }
    }
}
