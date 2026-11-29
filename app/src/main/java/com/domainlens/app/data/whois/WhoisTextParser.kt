package com.domainlens.app.data.whois

import com.domainlens.app.data.WhoisSnapshot

/**
 * 43 端口 WHOIS 文本解析。
 * 不同注册局的字段名差异很大（Creation Date / created / Registered on ...），
 * 因此按“字段别名集合”匹配，未识别字段直接忽略，不猜测。
 */
object WhoisTextParser {

    private val NOT_FOUND_HINTS = listOf(
        "no match for",
        "not found",
        "no entries found",
        "no data found",
        "domain not found",
        "no matching record",
        "not been registered",
        "no object found",
        "status: free",
        "status: available",
        "is available for registration"
    )

    private val RATE_LIMIT_HINTS = listOf(
        "limit exceeded",
        "query rate",
        "rate limit",
        "too many requests",
        "exceeded the maximum",
        "quota exceeded",
        "exceeded allowed",
        "request limit",
        "try again later",
        "excessive querying"
    )

    private val CREATED_KEYS = setOf(
        "creation date", "created", "created on", "created date",
        "registered on", "registered", "registration time", "registration date",
        "domain registration date", "record created"
    )

    private val UPDATED_KEYS = setOf(
        "updated date", "last updated", "last update", "last-modified",
        "last modified", "changed", "modified"
    )

    private val EXPIRES_KEYS = setOf(
        "registry expiry date", "expiration date", "expiry date", "expires",
        "expire date", "expiration time", "paid-till",
        "registrar registration expiration date"
    )

    fun isNotFound(text: String): Boolean {
        val lower = text.lowercase()
        return NOT_FOUND_HINTS.any { lower.contains(it) }
    }

    fun isRateLimited(text: String): Boolean {
        val lower = text.lowercase()
        return RATE_LIMIT_HINTS.any { lower.contains(it) }
    }

    /** 注册局响应里的 "Registrar WHOIS Server" / "ReferralServer" 指向注册商 WHOIS，可再查一次拿 IANA ID */
    fun extractReferral(text: String): String? {
        val keys = listOf("registrar whois server:", "referralserver:", "whois server:")
        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val lower = line.lowercase()
            if (keys.none { lower.startsWith(it) }) continue
            var value = line.substring(line.indexOf(':') + 1).trim()
            value = value.removePrefix("whois://")
            value = value.substringBefore('/').substringBefore(' ').trim().trimEnd('.')
            if (value.isNotBlank() && value.contains('.')) return value.lowercase()
        }
        return null
    }

    /**
     * @param registryText 注册局返回的原文（通常含日期、状态、NS、注册商名称）
     * @param registrarText 注册商 WHOIS 返回的原文（含 IANA ID、滥用邮箱），可为空
     */
    fun parse(registryText: String, registrarText: String? = null): WhoisSnapshot {
        val registry = parseFields(registryText)
        val registrar = registrarText?.let { parseFields(it) }

        return registry.copy(
            registrarName = registrar?.registrarName ?: registry.registrarName,
            registrarIanaId = registrar?.registrarIanaId ?: registry.registrarIanaId,
            registrarWhoisServer = registrar?.registrarWhoisServer ?: registry.registrarWhoisServer,
            abuseEmail = registrar?.abuseEmail ?: registry.abuseEmail,
            abuseEmails = (registrar?.abuseEmails.orEmpty() + registry.abuseEmails).distinct(),
            registered = registry.registered ?: registrar?.registered,
            updated = registry.updated ?: registrar?.updated,
            expires = registry.expires ?: registrar?.expires,
            statuses = registry.statuses.ifEmpty { registrar?.statuses.orEmpty() },
            nameServers = registry.nameServers.ifEmpty { registrar?.nameServers.orEmpty() }
        )
    }

    private fun parseFields(text: String): WhoisSnapshot {
        var name: String? = null
        var iana: String? = null
        var server: String? = null
        var abuse: String? = null
        var registered: String? = null
        var updated: String? = null
        var expires: String? = null
        val statuses = LinkedHashSet<String>()
        val nameServers = LinkedHashSet<String>()
        val abuseEmails = LinkedHashSet<String>()

        for (rawLine in text.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("%") || line.startsWith("#")) continue
            val separator = line.indexOf(':')
            if (separator <= 0) continue

            val key = line.substring(0, separator).trim().lowercase()
            val value = line.substring(separator + 1).trim()
            if (value.isEmpty()) continue

            when {
                key == "registrar" || key == "registrar name" ->
                    if (name == null) name = value

                key == "registrar iana id" || key == "iana id" ->
                    if (iana == null) iana = value.substringBefore(' ').trim()

                key == "registrar whois server" ->
                    if (server == null) server = value.substringBefore(' ').trim()

                key == "registrar abuse contact email" || key == "abuse-mailbox" ||
                    key == "abuse email" || key == "orgabuseemail" || key == "abuseemail" ->
                    value.substringBefore(' ').trim()
                        .takeIf { it.contains('@') }
                        ?.let { email ->
                            abuseEmails += email.lowercase()
                            if (abuse == null) abuse = email
                        }

                key in CREATED_KEYS ->
                    if (registered == null) registered = value

                key in UPDATED_KEYS ->
                    if (updated == null) updated = value

                key in EXPIRES_KEYS ->
                    if (expires == null) expires = value

                key == "domain status" || key == "status" || key == "state" ->
                    value.substringBefore(' ').trim().takeIf { it.isNotBlank() }?.let(statuses::add)

                key == "name server" || key == "name servers" || key == "nserver" || key == "nameserver" ->
                    value.substringBefore(' ').trim().trimEnd('.').lowercase()
                        .takeIf { it.isNotBlank() && it.contains('.') }
                        ?.let(nameServers::add)
            }
        }

        return WhoisSnapshot(
            registrarName = name,
            registrarIanaId = iana,
            registrarWhoisServer = server,
            abuseEmail = abuse,
            abuseEmails = abuseEmails.toList(),
            registered = registered,
            updated = updated,
            expires = expires,
            statuses = statuses.toList(),
            nameServers = nameServers.toList()
        )
    }
}