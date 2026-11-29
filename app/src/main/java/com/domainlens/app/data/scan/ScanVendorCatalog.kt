package com.domainlens.app.data.scan

import android.content.Context
import com.domainlens.app.model.ScanVendor
import com.domainlens.app.model.ScanVendorFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * 安全厂商目录：读取 assets/scan_vendors.json。
 * 目录只用于界面展示与密钥提示，实际调用逻辑按 vendor.id 在 SecurityScanner 中实现。
 */
class ScanVendorCatalog(context: Context, private val json: Json) {

    private val appContext = context.applicationContext
    private val mutex = Mutex()

    @Volatile
    private var cached: List<ScanVendor>? = null

    suspend fun vendors(): List<ScanVendor> {
        cached?.let { return it }
        return mutex.withLock {
            cached ?: withContext(Dispatchers.IO) { read() }.also { cached = it }
        }
    }

    private fun read(): List<ScanVendor> = runCatching {
        val text = appContext.assets.open(ASSET).bufferedReader().use { it.readText() }
        json.decodeFromString<ScanVendorFile>(text).vendors
    }.getOrElse { emptyList() }

    private companion object {
        const val ASSET = "scan_vendors.json"
    }
}