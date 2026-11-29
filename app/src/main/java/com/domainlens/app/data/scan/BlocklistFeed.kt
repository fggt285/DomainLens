package com.domainlens.app.data.scan

import com.domainlens.app.data.repo.NetworkMonitor
import com.domainlens.app.model.ScanVendor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * 公开黑名单订阅源的统一拉取与缓存。
 *
 * 设计取舍：
 * 1. 文件缓存 12 小时；过期后先用旧数据出结果，再后台刷新，避免每次扫描都等几 MB 下载；
 * 2. 首次使用（无缓存）才同步下载，下载受体积上限与超时限制，失败降级为“查询失败”而不是“安全”；
 * 3. 解析结果按域名哈希存 LongArray，十几万条也只占几 MB 内存。
 */
class BlocklistFeed(
    private val client: OkHttpClient,
    private val cacheDir: File,
    private val networkMonitor: NetworkMonitor,
    private val refreshScope: CoroutineScope,
    private val clock: () -> Long = System::currentTimeMillis
) {

    private data class Cached(
        val hashes: LongArray,
        val fetchedAt: Long
    )

    private val memory = ConcurrentHashMap<String, Cached>()
    private val mutexes = ConcurrentHashMap<String, Mutex>()
    private val refreshing = ConcurrentHashMap<String, Boolean>()

    /** 判定域名是否命中该订阅源；无缓存会同步下载，失败抛异常由扫描器降级 */
    suspend fun contains(vendor: ScanVendor, domain: String): Boolean = withContext(Dispatchers.IO) {
        val url = vendor.feedUrl ?: return@withContext false
        val cached = load(vendor.id)
        if (cached != null) {
            if (clock() - cached.fetchedAt > TTL_MS) {
                refreshInBackground(vendor, url)
            }
            return@withContext BlocklistParser.match(cached.hashes, domain)
        }
        if (!networkMonitor.isOnline()) {
            throw IllegalStateException("无网络，且本地没有 ${vendor.name} 的缓存")
        }
        val fresh = refresh(vendor, url)
        BlocklistParser.match(fresh.hashes, domain)
    }

    /** 预热：应用启动后后台把列表拉下来，用户第一次扫描就不用等 */
    fun warmUp(vendors: List<ScanVendor>) {
        vendors.filter { !it.feedUrl.isNullOrBlank() }.forEach { vendor ->
            val url = vendor.feedUrl ?: return@forEach
            refreshInBackground(vendor, url)
        }
    }

    private fun refreshInBackground(vendor: ScanVendor, url: String) {
        if (refreshing.putIfAbsent(vendor.id, true) != null) return
        refreshScope.launch(Dispatchers.IO) {
            try {
                runCatching { refresh(vendor, url) }
            } finally {
                refreshing.remove(vendor.id)
            }
        }
    }

    private suspend fun refresh(vendor: ScanVendor, url: String): Cached = withContext(Dispatchers.IO) {
        val mutex = mutexes.getOrPut(vendor.id) { Mutex() }
        mutex.withLock {
            val text = download(url)
            val hashes = BlocklistParser.parse(text)
            require(hashes.isNotEmpty()) { "${vendor.name} 列表为空或格式不符" }
            val cached = Cached(hashes, clock())
            memory[vendor.id] = cached
            runCatching {
                cacheFile(vendor.id).apply { parentFile?.mkdirs() }.writeText(text)
            }
            cached
        }
    }

    private fun load(vendorId: String): Cached? {
        memory[vendorId]?.let { return it }
        val file = cacheFile(vendorId)
        if (!file.exists()) return null
        val cached = runCatching {
            Cached(BlocklistParser.parse(file.readText()), file.lastModified())
        }.getOrNull() ?: return null
        memory[vendorId] = cached
        return cached
    }

    private fun download(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "DomainLens/1.4 (Android)")
            .get()
            .build()

        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}")
            val body = response.body ?: error("响应体为空")
            val declared = body.contentLength()
            if (declared > MAX_BYTES) error("列表体积 $declared 字节，超过上限")

            val out = ByteArrayOutputStream(if (declared > 0) declared.toInt() else 64 * 1024)
            body.byteStream().use { input ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_BYTES) error("列表体积超过 ${MAX_BYTES / 1024 / 1024} MB 上限")
                    out.write(buffer, 0, read)
                }
            }
            out.toByteArray().toString(Charsets.UTF_8)
        }
    }

    private fun cacheFile(vendorId: String): File = File(cacheDir, "$vendorId.txt")

    companion object {
        /** 订阅源刷新间隔 */
        const val TTL_MS = 12 * 60 * 60 * 1000L

        /** 单个列表体积上限：Phishing Army 约 3 MB，留出余量 */
        private const val MAX_BYTES = 6L * 1024 * 1024
    }
}