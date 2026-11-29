package com.domainlens.app.data.whois

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Serializable
private data class WhoisServerFile(
    val version: Int = 1,
    val servers: Map<String, String> = emptyMap(),
    val notes: Map<String, String> = emptyMap()
)

/**
 * TLD → WHOIS 服务器目录，来自 assets/whois_servers.json。
 * 首次读取后常驻内存，避免批量查询时反复读 assets。
 */
class WhoisServerDirectory(
    context: Context,
    private val json: Json
) {
    private val appContext = context.applicationContext
    private val mutex = Mutex()

    @Volatile
    private var cached: Map<String, String>? = null

    suspend fun serverFor(tld: String): String? {
        val servers = servers()
        return servers[tld] ?: servers[tld.substringAfterLast('.')]
    }

    suspend fun servers(): Map<String, String> {
        cached?.let { return it }
        return mutex.withLock {
            cached ?: load().also { cached = it }
        }
    }

    suspend fun reload(): Map<String, String> {
        val fresh = withContext(Dispatchers.IO) { load() }
        cached = fresh
        return fresh
    }

    private fun load(): Map<String, String> = try {
        val text = appContext.assets.open(FILE_NAME).bufferedReader().use { it.readText() }
        json.decodeFromString<WhoisServerFile>(text).servers
    } catch (e: Exception) {
        // 资源缺失或损坏时不阻断查询：调用方会走 RDAP，并在需要时报告 TLD 不支持
        emptyMap()
    }

    companion object {
        const val FILE_NAME = "whois_servers.json"
    }
}