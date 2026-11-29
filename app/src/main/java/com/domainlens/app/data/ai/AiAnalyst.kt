package com.domainlens.app.data.ai

import com.domainlens.app.data.intel.IntelEndpoint
import com.domainlens.app.data.intel.IntelHeuristics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/** AI 解读的本机配置；密钥只存 DataStore，不进代码 */
data class AiConfig(
    val endpoint: String = "",
    val model: String = "",
    val key: String = ""
) {
    val isReady: Boolean get() = endpoint.isNotBlank() && key.isNotBlank() && model.isNotBlank()
}

/** AI 解读结果：只区分三档，避免把模型措辞直接当成厂商结论 */
sealed class AiOutcome {
    data class Verdict(
        val malicious: Boolean,
        val suspicious: Boolean,
        val reason: String
    ) : AiOutcome()

    data class Failure(val message: String) : AiOutcome()

    object NotConfigured : AiOutcome()
}

/**
 * AI 恶意判定：走 OpenAI 兼容的 /chat/completions 协议（DeepSeek、智谱、通义等均兼容）。
 *
 * 设计约束：
 * 1. 端点、模型、密钥全部由用户填写，不内置任何密钥；
 * 2. 只把各厂商的结论与原文片段交给模型，要求它输出严格 JSON；
 * 3. 解析失败或调用失败时明确返回失败原因，绝不当成“安全”；
 * 4. 模型说恶意即恶意，但会在结果里标注这是 AI 解读，便于与厂商结论区分。
 */
class AiAnalyst(
    private val json: Json,
    baseClient: OkHttpClient
) {
    private val client: OkHttpClient = baseClient.newBuilder()
        .callTimeout(40, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    suspend fun analyze(config: AiConfig, question: String): AiOutcome {
        if (!config.isReady) return AiOutcome.NotConfigured
        val url = IntelEndpoint.normalize(config.endpoint)
        if (url.isBlank()) return AiOutcome.Failure("AI 端点只支持 http/https")

        val payload = buildJsonObject {
            put("model", config.model.trim())
            put("temperature", 0)
            put("messages", buildJsonArray {
                add(
                    buildJsonObject {
                        put("role", "system")
                        put(
                            "content",
                            "你是域名安全分析师。只依据给定证据判断目标是否为恶意网站。" +
                                "必须只输出一个 JSON 对象，形如 " +
                                """{"verdict":"malicious|suspicious|clean|unknown","reason":"不超过80字的中文理由"}""" +
                                "，不要输出任何其他文字。"
                        )
                    }
                )
                add(
                    buildJsonObject {
                        put("role", "user")
                        put("content", question)
                    }
                )
            })
        }

        val request = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer ${config.key.trim()}")
            .header("Content-Type", "application/json")
            .post(payload.toString().toRequestBody(JSON_MEDIA))
            .build()

        return withContext(Dispatchers.IO) {
            runCatching {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    when {
                        response.code == 401 || response.code == 403 ->
                            AiOutcome.Failure("AI 密钥无效或无权限（HTTP ${response.code}）")

                        response.code == 429 -> AiOutcome.Failure("AI 接口限流（HTTP 429）")

                        !response.isSuccessful ->
                            AiOutcome.Failure("AI 接口返回 HTTP ${response.code}")

                        else -> parse(body)
                    }
                }
            }.getOrElse { error ->
                AiOutcome.Failure("AI 调用失败：${error.message ?: error.javaClass.simpleName}")
            }
        }
    }

    /** 兼容 choices[0].message.content；解析不到内容时给出原始片段便于排查 */
    internal fun parse(body: String): AiOutcome {
        val content = runCatching {
            json.parseToJsonElement(body).jsonObject["choices"]?.let { it as JsonArray }
                ?.firstOrNull()?.jsonObject
                ?.get("message")?.jsonObject
                ?.get("content")?.let { (it as JsonPrimitive).content }
        }.getOrNull()

        if (content.isNullOrBlank()) {
            return AiOutcome.Failure("AI 响应中没有内容：${body.take(120)}")
        }
        return interpretContent(content)
    }

    /** 从模型输出里抽 JSON；模型偶尔加 ```json 包裹或前后缀说明 */
    internal fun interpretContent(content: String): AiOutcome {
        val start = content.indexOf('{')
        val end = content.lastIndexOf('}')
        val candidate = if (start >= 0 && end > start) content.substring(start, end + 1) else content
        val obj = runCatching { json.parseToJsonElement(candidate).jsonObject }.getOrNull()

        val verdict = obj?.get("verdict")?.let { (it as? JsonPrimitive)?.content }
            ?.trim()?.lowercase()
            .orEmpty()
        val reason = obj?.get("reason")?.let { (it as? JsonPrimitive)?.content }
            ?.trim()
            .orEmpty()
        val reasonText = reason.ifBlank { content.take(80) }

        val maliciousTokens = IntelHeuristics.maliciousHits(verdict)
        return when {
            verdict.contains("malicious") || maliciousTokens.isNotEmpty() ->
                AiOutcome.Verdict(true, false, reasonText)

            verdict.contains("suspicious") -> AiOutcome.Verdict(false, true, reasonText)

            verdict.contains("clean") || verdict.contains("benign") || verdict.contains("safe") ->
                AiOutcome.Verdict(false, false, reasonText)

            else -> AiOutcome.Failure("AI 未给出明确结论：${content.take(120)}")
        }
    }

    internal companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}