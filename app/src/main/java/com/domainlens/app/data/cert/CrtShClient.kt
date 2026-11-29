package com.domainlens.app.data.cert

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

data class CertEntry(
    val issuer: String?,
    val commonName: String?,
    val names: List<String>,
    val notBefore: String?,
    val notAfter: String?
)

data class CertShResult(
    val domain: String,
    val entries: List<CertEntry>,
    val uniqueNames: List<String>,
    val fetchedAt: Long,
    val fromCache: Boolean = false
)

/**
 * crt.sh 证书透明日志查询（免费、无认证）。
 * 该服务偶发 502/超时，因此内置 3 次重试与 24 小时本地缓存；仍失败时由界面如实提示。
 */
class CrtShClient(
    context: Context,
    private val client: OkHttpClient,
    private val json: Json,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val cacheDir = File(context.cacheDir, "crtsh")

    suspend fun lookup(domain: String, force: Boolean = false): CertShResult = withContext(Dispatchers.IO) {
        val cache = cacheFile(domain)
        if (!force && cache.exists() && clock() - cache.lastModified() < TTL_MS) {
            parse(domain, cache.readText(), cached = true)?.let { return@withContext it }
        }

        var lastError: Exception? = null
        repeat(3) { attempt ->
            try {
                val text = download(domain)
                runCatching {
                    cache.parentFile?.mkdirs()
                    cache.writeText(text)
                }
                return@withContext parse(domain, text, cached = false)
                    ?: throw IllegalStateException("crt.sh 返回内容无法解析")
            } catch (e: Exception) {
                lastError = e
                if (attempt < 2) delay(1_500L * (attempt + 1))
            }
        }
        throw lastError ?: IllegalStateException("crt.sh 查询失败")
    }

    private fun download(domain: String): String {
        val url = "https://crt.sh/?q=%25.$domain&output=json"
        val request = Request.Builder().url(url).header("User-Agent", "DomainLens/1.5").get().build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("crt.sh HTTP ${response.code}")
            response.body?.string()?.takeIf { it.isNotBlank() } ?: error("crt.sh 返回空响应")
        }
    }

    private fun parse(domain: String, text: String, cached: Boolean): CertShResult? {
        val array = runCatching { json.parseToJsonElement(text) as? JsonArray }.getOrNull() ?: return null
        val entries = array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val names = (obj.string("name_value") ?: "")
                .split('\n', ',')
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
            CertEntry(
                issuer = obj.string("issuer_name"),
                commonName = obj.string("common_name"),
                names = names,
                notBefore = obj.string("not_before"),
                notAfter = obj.string("not_after")
            )
        }
        val uniqueNames = entries.flatMap { it.names }
            .filter { it.endsWith(domain) || it.endsWith(".$domain") }
            .distinct()
            .sorted()
            .take(MAX_NAMES)
        return CertShResult(
            domain = domain,
            entries = entries,
            uniqueNames = uniqueNames,
            fetchedAt = clock(),
            fromCache = cached
        )
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

    private fun cacheFile(domain: String): File = File(cacheDir, "$domain.json")

    companion object {
        private const val TTL_MS = 24 * 60 * 60 * 1000L
        private const val MAX_NAMES = 60
    }
}