package com.domainlens.app.data.ip

import com.domainlens.app.model.AddressInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * A 记录 IP → ASN / 组织。
 * 优先 ipinfo（可配 token，HTTPS），无 token 或失败时用 ip-api 免费接口（HTTP，已在 network_security_config 放行）。
 * 只作为“可选补充信息”：失败只记 warning，不影响主结果。
 */
class AsnLookup(
    private val client: OkHttpClient,
    private val json: Json
) {

    suspend fun enrich(ip: String, ipinfoToken: String?): AddressInfo = withContext(Dispatchers.IO) {
        if (isPrivate(ip)) return@withContext AddressInfo(ip, organization = "私有 / 保留地址")

        val token = ipinfoToken?.trim().orEmpty()
        if (token.isNotEmpty()) {
            queryIpinfo(ip, token)?.let { return@withContext it }
        }
        queryIpApi(ip) ?: AddressInfo(ip)
    }

    private fun queryIpinfo(ip: String, token: String): AddressInfo? = runCatching {
        val url = "https://ipinfo.io/$ip/json".toHttpUrl().newBuilder()
            .addQueryParameter("token", token)
            .build()
        val body = execute(url.toString()) ?: return@runCatching null
        val obj = json.parseToJsonElement(body).jsonObject
        val (asn, orgFromAs) = splitAsn(obj.stringOrNull("org"))
        AddressInfo(
            ip = ip,
            asn = asn,
            organization = orgFromAs ?: obj.stringOrNull("org"),
            country = obj.stringOrNull("country")
        )
    }.getOrNull()

    private fun queryIpApi(ip: String): AddressInfo? = runCatching {
        val url = "http://ip-api.com/json/$ip?fields=status,message,country,isp,org,as,query"
        val body = execute(url) ?: return@runCatching null
        val obj = json.parseToJsonElement(body).jsonObject
        if (obj.stringOrNull("status") != "success") return@runCatching null
        val (asn, orgFromAs) = splitAsn(obj.stringOrNull("as"))
        AddressInfo(
            ip = ip,
            asn = asn,
            organization = obj.stringOrNull("org") ?: orgFromAs,
            country = obj.stringOrNull("country"),
            isp = obj.stringOrNull("isp")
        )
    }.getOrNull()

    private fun execute(url: String): String? {
        val request = Request.Builder().url(url).header("Accept", "application/json").get().build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return response.body?.string()?.takeIf { it.isNotBlank() }
        }
    }

    /** "AS13335 Cloudflare, Inc." → ("AS13335", "Cloudflare, Inc.") */
    private fun splitAsn(raw: String?): Pair<String?, String?> {
        if (raw.isNullOrBlank()) return null to null
        val match = AS_PATTERN.find(raw.trim()) ?: return null to raw.trim()
        val asn = "AS${match.groupValues[1]}"
        val org = match.groupValues[2].trim().takeIf { it.isNotEmpty() }
        return asn to org
    }

    private fun isPrivate(ip: String): Boolean =
        PRIVATE_PREFIXES.any { ip.startsWith(it) } || ip.startsWith("::1") || ip.startsWith("fc") || ip.startsWith("fd")

    private fun JsonObject.stringOrNull(key: String): String? =
        (this[key] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() && it != "null" }

    private companion object {
        val AS_PATTERN = Regex("^AS(\\d+)\\s*(.*)$", RegexOption.IGNORE_CASE)
        val PRIVATE_PREFIXES = listOf(
            "10.", "127.", "192.168.", "169.254.", "0.",
            "172.16.", "172.17.", "172.18.", "172.19.", "172.20.", "172.21.", "172.22.",
            "172.23.", "172.24.", "172.25.", "172.26.", "172.27.", "172.28.", "172.29.",
            "172.30.", "172.31."
        )
    }
}