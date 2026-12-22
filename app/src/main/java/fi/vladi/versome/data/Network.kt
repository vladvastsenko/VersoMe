package fi.vladi.versome.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

class Internet(context: Context) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    fun online(): Boolean {
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
    fun changes() = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(online()) }
            override fun onLost(network: Network) { trySend(online()) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { trySend(online()) }
        }
        manager.registerDefaultNetworkCallback(callback)
        trySend(online())
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }
}
