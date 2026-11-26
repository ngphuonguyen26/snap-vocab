package com.finalexam.snapvocab.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper

/**
 * Theo dõi mạng cho toàn app.
 * isOnline: đang có Internet thật (đã được hệ thống xác nhận).
 * onBackOnline: chạy khi vừa có mạng trở lại (tải gói dịch offline, kiểm tra từ thêm lúc offline...).
 */
object NetworkMonitor {

    private lateinit var cm: ConnectivityManager
    private val main = Handler(Looper.getMainLooper())
    private val listeners = mutableListOf<() -> Unit>()
    private var wasOnline = false

    fun init(context: Context) {
        cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
        wasOnline = isOnline
        cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                if (online && !wasOnline) main.post { listeners.forEach { it() } }
                wasOnline = online
            }

            override fun onLost(network: Network) {
                wasOnline = isOnline
            }
        })
    }

    val isOnline: Boolean
        get() {
            if (!::cm.isInitialized) return true
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }

    /** Wi-Fi (hoặc mạng không tính tiền) để tải gói dịch ~30 MB */
    val isUnmetered: Boolean
        get() {
            if (!::cm.isInitialized) return false
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        }

    fun onBackOnline(listener: () -> Unit) {
        listeners += listener
    }
}
