package com.domainlens.app.data.repo

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/**
 * 查询前判断网络是否可用，用于区分“无网络”与“域名不存在 / 服务器错误”。
 */
class NetworkMonitor(context: Context) {

    private val appContext = context.applicationContext

    fun isOnline(): Boolean {
        val manager = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}