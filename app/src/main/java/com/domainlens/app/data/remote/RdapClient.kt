package com.domainlens.app.data.remote

import com.domainlens.app.data.WhoisSnapshot
import com.domainlens.app.model.IssueCode
import com.domainlens.app.model.QueryIssue
import com.domainlens.app.util.QueryException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException

/**
 * RDAP 客户端：优先通道。
 * rdap.org 作为 bootstrap 入口，会 302 到该 TLD 的权威 RDAP 服务，OkHttp 默认跟随重定向。
 */
class RdapClient(
    private val api: RdapApi,
    private val json: Json
) {

    /**
     * @param url 已由 DataSourceCatalog 解析好的完整 RDAP 查询地址
     *            （数据源选择、TLD 覆盖判断与回退都在仓库层完成）
     */
    suspend fun lookup(url: String): WhoisSnapshot {
        val response = try {
            api.get(url)
        } catch (e: IOException) {
            throw QueryException(
                QueryIssue(IssueCode.NO_NETWORK, "RDAP 请求失败：${e.message ?: "网络不可用"}")
            )
        }

        if (response.isSuccessful) {
            val text = response.body()?.use { it.string() }
            if (text.isNullOrBlank()) {
                throw QueryException(QueryIssue(IssueCode.NO_WHOIS_DATA, "RDAP 返回空响应体"))
            }
            return parse(text)
                ?: throw QueryException(
                    QueryIssue(IssueCode.SERVER_ERROR, "RDAP 返回内容无法解析为 JSON 对象")
                )
        }

        val code = response.code()
        response.errorBody()?.close()
        val issue = when {
            code == 404 -> QueryIssue(IssueCode.DOMAIN_NOT_FOUND, "RDAP 返回 404，未查到该域名")
            code == 429 -> QueryIssue(IssueCode.RATE_LIMITED, "RDAP 查询被限流（HTTP 429）")
            code == 403 -> QueryIssue(IssueCode.RATE_LIMITED, "RDAP 拒绝访问（HTTP 403），通常是查询频次限制")
            code in 500..599 -> QueryIssue(IssueCode.SERVER_ERROR, "RDAP 服务端错误（HTTP $code）")
            else -> QueryIssue(IssueCode.NO_WHOIS_DATA, "RDAP 无可用数据（HTTP $code）")
        }
        throw QueryException(issue)
    }

    private fun parse(text: String): WhoisSnapshot? {
        val root = runCatching { json.parseToJsonElement(text) }.getOrNull() as? JsonObject
            ?: return null

        // 注册商信息藏在 entities[]，且可能 registry → registrar 嵌套，这里广度优先找 roles=registrar
        val registrar = findEntityByRole(root, "registrar")

        val statuses = root["status"].asStringList()
        val nameServers = root["nameservers"].asObjectList()
            .mapNotNull { it["ldhName"].asText() }
            .map { it.trimEnd('.').lowercase() }
            .distinct()

        var registered: String? = null
        var updated: String? = null
        var expires: String? = null
        root["events"].asObjectList().forEach { event ->
            val action = event["eventAction"].asText()?.lowercase() ?: return@forEach
            val date = event["eventDate"].asText()
            when (action) {
                "registration" -> registered = date
                "expiration" -> expires = date
                "last changed", "last update", "last modified" -> updated = date
            }
        }

        val registrarName = registrar?.let { readVcardValue(it["vcardArray"], "fn") }
            ?: registrar?.get("handle").asText()
        val ianaId = registrar?.get("publicIds").asObjectList()
            .firstOrNull { it["type"].asText()?.contains("IANA", ignoreCase = true) == true }
            ?.get("identifier").asText()
        // 滥用邮箱：注册商实体 vcard 里的 email 最权威；缺失时再看 roles=abuse 的实体
        val registrarEmail = registrar?.let { readVcardValue(it["vcardArray"], "email") }
        val abuseEntity = findEntityByRole(root, "abuse")
        val abuseEntityEmail = abuseEntity?.let { readVcardValue(it["vcardArray"], "email") }
        val abuseEmail = registrarEmail ?: abuseEntityEmail
        val whoisServer = registrar?.get("port43").asText()

        return WhoisSnapshot(
            registrarName = registrarName?.takeIf { it.isNotBlank() },
            registrarIanaId = ianaId?.takeIf { it.isNotBlank() },
            registrarWhoisServer = whoisServer?.takeIf { it.isNotBlank() },
            abuseEmail = abuseEmail?.takeIf { it.isNotBlank() },
            abuseEmails = listOfNotNull(abuseEmail?.takeIf { it.isNotBlank() }).distinct(),
            registered = registered,
            updated = updated,
            expires = expires,
            statuses = statuses,
            nameServers = nameServers
        )
    }

    private fun findEntityByRole(root: JsonObject, role: String): JsonObject? {
        val queue = ArrayDeque<JsonObject>()
        (root["entities"] as? JsonArray)?.forEach { (it as? JsonObject)?.let(queue::add) }
        while (queue.isNotEmpty()) {
            val entity = queue.removeFirst()
            val roles = (entity["roles"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.content }
                .orEmpty()
            if (roles.any { it.equals(role, ignoreCase = true) }) return entity
            (entity["entities"] as? JsonArray)?.forEach { (it as? JsonObject)?.let(queue::add) }
        }
        return null
    }

    /**
     * vcardArray 结构：["vcard", [ ["fn", {}, "text", "Registrar Name"], ["email", {}, "text", "abuse@x"] ]]
     * 这里按属性名取出第 4 个元素作为值。
     */
    private fun readVcardValue(vcardArray: JsonElement?, key: String): String? {
        val props = (vcardArray as? JsonArray)?.getOrNull(1) as? JsonArray ?: return null
        for (prop in props) {
            val fields = prop as? JsonArray ?: continue
            val name = (fields.getOrNull(0) as? JsonPrimitive)?.content ?: continue
            if (!name.equals(key, ignoreCase = true)) continue
            val value = (fields.getOrNull(3) as? JsonPrimitive)?.content
            if (!value.isNullOrBlank()) return value
        }
        return null
    }

    private fun JsonElement?.asText(): String? {
        val primitive = this as? JsonPrimitive ?: return null
        val content = primitive.content
        return content.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JsonElement?.asStringList(): List<String> =
        (this as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.content?.takeIf { c -> c.isNotBlank() && c != "null" } }
            .orEmpty()

    private fun JsonElement?.asObjectList(): List<JsonObject> =
        (this as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
}