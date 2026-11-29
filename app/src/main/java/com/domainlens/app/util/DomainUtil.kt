package com.domainlens.app.util

import com.domainlens.app.model.RegisteredDomain
import java.net.IDN

/**
 * 域名归一化：用户经常直接粘贴 URL、带 www 或端口、大小写混杂，这里统一清洗成 punycode 形式。
 */
object DomainUtil {

    /** 常见二线后缀：这些 TLD 的 WHOIS 服务器按完整后缀区分 */
    private val SECOND_LEVEL_SUFFIXES = setOf(
        "com.cn", "net.cn", "org.cn", "gov.cn",
        "co.uk", "org.uk", "me.uk", "ac.uk",
        "co.jp", "co.kr", "com.br", "com.tw", "com.hk", "com.sg",
        "com.au", "net.au", "co.nz", "co.za", "com.mx", "com.tr", "com.ar", "co.in"
    )

    private val ASCII_LABEL = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?$")

    fun normalize(raw: String): RegisteredDomain? {
        var value = raw.trim().lowercase()
        if (value.isEmpty()) return null

        // 容忍 https://example.com/path?x=1 这类输入
        value = value.substringAfter("://", value)
        value = value.substringBefore('/')
        value = value.substringBefore('?')
        value = value.substringBefore('#')
        value = value.substringBefore(':')
        value = value.trimEnd('.')
        if (value.startsWith("www.")) value = value.removePrefix("www.")
        if (value.isEmpty()) return null

        val ascii = try {
            IDN.toASCII(value, IDN.ALLOW_UNASSIGNED)
        } catch (e: IllegalArgumentException) {
            return null
        }
        if (ascii.isEmpty() || ascii.length > 253) return null

        val labels = ascii.split('.')
        if (labels.size < 2) return null
        if (labels.any { !isValidLabel(it) }) return null

        val lastLabel = labels.last()
        if (lastLabel.length < 2) return null
        // TLD 必须是纯字母，或 IDN 的 punycode 形式
        if (!lastLabel.all { it.isLetter() } && !lastLabel.startsWith("xn--")) return null

        val secondLevel = if (labels.size >= 3) labels.takeLast(2).joinToString(".") else ""
        val isSecondLevel = secondLevel.isNotEmpty() && SECOND_LEVEL_SUFFIXES.contains(secondLevel)
        val tld = if (isSecondLevel) secondLevel else lastLabel
        val tldLabelCount = if (isSecondLevel) 2 else 1

        return RegisteredDomain(
            domain = ascii,
            tld = tld,
            registrableLabel = labels[labels.size - tldLabelCount - 1]
        )
    }

    private fun isValidLabel(label: String): Boolean {
        if (label.isEmpty()) return false
        if (label.startsWith("xn--")) return label.length > 4
        return ASCII_LABEL.matches(label)
    }

    /** 域名 → 规范 https 地址；无法解析时返回 null，避免拼出无效链接 */
    fun httpsUrl(raw: String): String? {
        val parsed = normalize(raw) ?: return null
        return "https://${parsed.domain}/"
    }

    /** 输入若只有主机名，补成 https 形式再交给后续 HTTP 探测 / 打开浏览器 */
    fun ensureHttps(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        return httpsUrl(trimmed) ?: trimmed
    }

    /** 批量输入解析：按行切分、去空行、保序去重 */
    fun splitBatch(input: String): List<String> {
        val seen = LinkedHashSet<String>()
        input.lineSequence().forEach { line ->
            line.split(',', ' ', '\t', ';').forEach { token ->
                val trimmed = token.trim()
                if (trimmed.isNotEmpty()) seen += trimmed
            }
        }
        return seen.toList()
    }
}