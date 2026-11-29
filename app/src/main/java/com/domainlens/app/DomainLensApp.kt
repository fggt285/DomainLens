package com.domainlens.app

import android.app.Application

/**
 * 应用入口：只负责持有一个 AppContainer，避免在 Activity/ViewModel 里重复建连接池与数据库。
 */
class DomainLensApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}