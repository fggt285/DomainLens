package com.domainlens.app.data.otx

import com.domainlens.app.model.ScanStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

data class OtxResult(
    val pulses: Int,
    val reputation: Int?,
    val families: List<String>,
    val rawBytes: Int
)

/**
 * AlienVault OTX 公开接口（无需 Key）：
 * GET https://otx.alienvault.com/api/v1/indicators/{type}/{target}/general
 * 只提取脉冲数量与验证信息，不推断具体家族；域名 general 响应较大，调用方需放宽超时。
 */
class OtxClient(
    private val client: OkHttpClient,
    private val json: Json
) {
    suspend fun domain(domain: String): OtxResult = query("domain", domain)

    suspend fun ipAddress(ip: String): OtxResult = query("IPv4", ip)

    private suspend fun query(type: String, target: String): OtxResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://otx.alienvault.com/api/v1/indicators/$type/$target/general")
            .header("Accept", "application/json")
            .get()
            .build()

        val (code, body) = client.newCall(request).execute().use { response ->
            response.code to response.body?.string().orEmpty()
        }
        if (code !in 200..299) throw IllegalStateException("OTX HTTP $code")

        val root = json.parseToJsonElement(body) as? JsonObject
            ?: throw IllegalStateException("OTX 返回非 JSON")
        val pulses = (root["pulse_info"] as? JsonObject)?.int("count") ?: 0
        val reputation = (root["reputation"] as? JsonPrimitive)?.content?.toIntOrNull()
        val families = ((root["pulse_info"] as? JsonObject)?.get("pulses") as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.get("name")?.let { name -> (name as? JsonPrimitive)?.content } }
            .orEmpty()
            .distinct()
            .take(5)

        OtxResult(pulses, reputation, families, body.length)
    }

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.content?.toIntOrNull()

    /** 把 OTX 结果压成扫描结论：有脉冲视为可疑，无脉冲视为干净；两者都不是“恶意”断言 */
    fun interpret(result: OtxResult): Pair<ScanStatus, String> = when {
        result.pulses > 0 -> ScanStatus.SUSPICIOUS to "关联 ${result.pulses} 条 OTX 威胁情报脉冲"
        (result.reputation ?: 0) < 0 -> ScanStatus.SUSPICIOUS to "OTX 信誉为负（${result.reputation}）"
        else -> ScanStatus.CLEAN to "未关联 OTX 公开威胁情报脉冲"
    }
}