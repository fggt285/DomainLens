package com.domainlens.app.data.intel

import com.domainlens.app.model.ScanStatus
import kotlinx.serialization.json.Json
import java.net.URLEncoder

/** 一次请求的最终形态：URL 与需要附加的请求头 */
data class IntelRequestSpec(
    val url: String,
    val headers: Map<String, String> = emptyMap()
)

/**
 * 配置驱动的请求构建器（纯函数，便于单测）。
 *
 * 规则：
 * 1. 占位符 {domain}/{ip}/{target} 统一替换为查询目标，{key} 替换为 URL 编码后的密钥；
 * 2. auth=header：把「用户填写的 Header 字段名 → 密钥」放进请求头；未填字段名时退回 Authorization（不带 Bearer）；
 * 3. auth=query：模板里没有 {key} 时，用「用户填写的参数名 → 密钥」追加参数；已有 {key} 则只做替换，绝不重复拼接；
 * 4. auth=bearer：仅此模式使用标准的 Authorization: Bearer <key>；
 * 5. 不按厂商 ID 做任何分支，一切由配置决定。
 */
object IntelRequestBuilder {

    fun build(template: String, target: String, config: IntelConfig): IntelRequestSpec {
        // 端点先做协议清洗：手填 ttps:// 这类笔误不应当以 OkHttp 异常的形式暴露给用户
        val normalized = IntelEndpoint.normalize(template)
        if (normalized.isBlank()) return IntelRequestSpec("")

        val encodedKey = urlEncode(config.key)
        val hasKeyPlaceholder = normalized.contains("{key}")

        var url = normalized
            .replace("{domain}", target)
            .replace("{ip}", target)
            .replace("{target}", target)
            .replace("{key}", encodedKey)

        val headers = mutableMapOf<String, String>()
        when (IntelConfig.normalizeAuth(config.auth)) {
            IntelConfig.AUTH_HEADER -> {
                if (config.key.isNotBlank()) {
                    val name = config.headerName.trim().ifBlank { "Authorization" }
                    headers[name] = config.key
                }
            }

            IntelConfig.AUTH_BEARER -> {
                if (config.key.isNotBlank()) headers["Authorization"] = "Bearer ${config.key}"
            }

            IntelConfig.AUTH_QUERY -> {
                if (config.key.isNotBlank() && !hasKeyPlaceholder) {
                    val name = config.queryParamName.trim().ifBlank { "key" }
                    val separator = if (url.contains('?')) "&" else "?"
                    url = "$url$separator${urlEncode(name)}=$encodedKey"
                }
            }
        }
        return IntelRequestSpec(url, headers)
    }

    private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")
}

/**
 * 需密钥情报厂商的调用器：只负责发请求与解释响应，鉴权细节全部交给 IntelRequestBuilder。
 * 新增厂商时只需增加配置（端点模板 + 鉴权方式 + 字段名），无需改动此处的分支逻辑。
 */
class IntelClient(
    private val client: okhttp3.OkHttpClient,
    private val json: Json
) {
    suspend fun query(
        vendor: IntelVendor,
        config: IntelConfig,
        target: String,
        targetKind: String = IntelTarget.DOMAIN
    ): IntelInterpretation {
        // 模板按目标类型取：域名走 endpoint，IP 走 ipEndpoint，不再互相顶替
        val template = config.templateFor(targetKind).ifBlank {
            when (IntelTarget.normalize(targetKind)) {
                IntelTarget.IP -> vendor.ipTemplate.orEmpty()
                else -> vendor.domainTemplate.orEmpty()
            }
        }
        if (template.isBlank()) {
            val kindLabel = IntelTarget.label(targetKind)
            return IntelInterpretation(
                ScanStatus.NOT_CONFIGURED,
                "未配置${kindLabel}模板",
                "在设置页为该厂商填写「$kindLabel」端点模板后生效"
            )
        }
        val spec = IntelRequestBuilder.build(template, target, config)
        if (spec.url.isBlank()) {
            return IntelInterpretation(
                ScanStatus.ERROR,
                "端点地址不可用",
                "端点只支持 http/https，请检查设置页填写的模板"
            )
        }

        val builder = okhttp3.Request.Builder()
            .url(spec.url)
            .header("Accept", "application/json")
        spec.headers.forEach { (name, value) -> builder.header(name, value) }
        val request = builder.get().build()

        val body = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException("HTTP ${response.code}：${text.take(120)}")
                }
                text
            }
        }
        return IntelInterpreter.interpret(body, json)
    }
}

/** 兼容旧调用方的薄封装：query 鉴权默认参数名为 apikey，实际逻辑仍由 IntelRequestBuilder 承担 */
@Deprecated("使用 IntelRequestBuilder.build(template, target, config)")
object IntelRequest {
    fun build(template: String, target: String, key: String, auth: String): String {
        val config = IntelConfig(
            endpoint = template,
            key = key,
            auth = auth,
            queryParamName = "apikey"
        )
        return IntelRequestBuilder.build(template, target, config).url
    }
}
