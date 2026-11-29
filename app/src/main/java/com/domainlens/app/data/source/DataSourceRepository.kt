package com.domainlens.app.data.source

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * 数据源目录仓库：读取 assets/data_sources.json，进程内缓存。
 * 目录随 APK 发布（端点需实测，不宜远端随意覆盖），用户可在设置页选择或填写自定义入口。
 */
class DataSourceRepository(
    context: Context,
    private val json: Json
) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    @Volatile
    private var cached: DataSourceCatalog? = null

    suspend fun load(): DataSourceCatalog {
        cached?.let { return it }
        return mutex.withLock {
            cached ?: readAsset().also { cached = it }
        }
    }

    private suspend fun readAsset(): DataSourceCatalog = withContext(Dispatchers.IO) {
        runCatching {
            val text = appContext.assets.open(ASSET_FILE).bufferedReader().use { it.readText() }
            val file = json.decodeFromString<DataSourceFile>(text)
            DataSourceCatalog(file.providers)
        }.getOrElse {
            // 资源缺失时至少保证“自动”可用，避免查询不可用
            DataSourceCatalog(
                listOf(
                    DataSourceProvider(
                        id = DataSourceCatalog.AUTO_ID,
                        name = "自动（rdap.org 引导）",
                        endpoints = mapOf("*" to "https://rdap.org/domain")
                    )
                )
            )
        }
    }

    companion object {
        private const val ASSET_FILE = "data_sources.json"
    }
}