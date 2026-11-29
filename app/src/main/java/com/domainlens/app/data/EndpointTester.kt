package com.domainlens.app.data

import com.domainlens.app.data.intel.IntelEndpoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 端点连通性测试：配置完自定义 RDAP / 情报 / AI 端点后，先用一次无状态 GET 验证域名、协议与存活状态。
 * 只读一次响应头与前几百字节，不解析业务字段，也不带业务密钥，避免误消耗配额。
 */
class EndpointTester(baseClient: OkHttpClient) {

    private val client = baseClient.newBuilder()
        .callTimeout(15, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    suspend fun probe(url: String): String = withContext(Dispatchers.IO) {
        val normalized = IntelEndpoint.normalize(url)
        if (normalized.isBlank()) return@withContext "端点只支持 http/https"
        // 模板里的占位符替换成示例值，才能发出一次真实请求
        val probeUrl = normalized
            .replace("{domain}", "example.com")
            .replace("{ip}", "8.8.8.8")
            .replace("{target}", "example.com")
            .replace("{key}", "test")

        val request = Request.Builder()
            .url(probeUrl)
            .header("Accept", "*/*")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val snippet = response.body?.string().orEmpty().take(120)
                val head = snippet.replace(Regex("\\s+"), " ").trim()
                "HTTP ${response.code} · ${response.message}" +
                    if (head.isNotEmpty()) " · 响应前 120 字符：$head" else " · 响应体为空"
            }
        } catch (e: IOException) {
            "请求失败：${e.message ?: e.javaClass.simpleName}"
        } catch (e: IllegalArgumentException) {
            "端点格式不合法：${e.message ?: "无法解析为 URL"}"
        }
    }
}
