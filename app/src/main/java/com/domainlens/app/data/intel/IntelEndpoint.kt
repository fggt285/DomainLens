package com.domainlens.app.data.intel

/**
 * 端点模板的查询目标类型：一个模板只查域名、只查 IP，或两者都查。
 * 厂商的域名接口与 IP 接口往往是两个不同路径（微步就是），因此模板必须带目标类型。
 */
object IntelTarget {
    const val DOMAIN = "domain"
    const val IP = "ip"
    const val BOTH = "both"

    fun normalize(raw: String?): String = when (raw?.trim()?.lowercase()) {
        DOMAIN -> DOMAIN
        IP -> IP
        else -> BOTH
    }

    fun allowsDomain(raw: String?): Boolean = normalize(raw) != IP

    fun allowsIp(raw: String?): Boolean = normalize(raw) != DOMAIN

    fun label(raw: String?): String = when (normalize(raw)) {
        DOMAIN -> "查域名"
        IP -> "查 IP"
        else -> "域名 / IP"
    }
}

/**
 * 端点模板的清洗与校验（纯逻辑，便于单测）。
 *
 * 用户手填端点时最容易出现的是协议头笔误，例如把 https 打成 ttps（少一个 h），
 * 结果 OkHttp 直接抛 "Expected URL scheme 'http' or 'https' but was 'ttps'"。
 * 这里在发请求前统一纠正，并在设置页给出可读的校验提示。
 */
object IntelEndpoint {

    /**
     * 纠正常见的协议头笔误并返回可请求的地址；无法纠正时返回空串。
     * - ttps:// / ttps: / tps:// / tp:// → https://
     * - //host/path → https://host/path
     * - 缺协议（api.example.com/x）→ 补 https://
     * - 其余非 http/https 协议（file://、ftp:// 等）一律拒绝
     */
    fun normalize(raw: String): String {
        var value = raw.trim()
        if (value.isEmpty()) return ""

        // 只去掉“协议头残缺”的那部分字母，不动主机名
        value = when {
            value.startsWith("ttps://", true) -> "h" + value
            value.startsWith("ttps:", true) -> "h" + value
            value.startsWith("tps://", true) -> "ht" + value
            value.startsWith("tp://", true) -> "htt" + value
            else -> value
        }

        if (value.startsWith("://")) value = "https" + value
        if (value.startsWith("//")) value = "https:" + value

        if (!value.contains("://")) {
            // 形如 https:/api.example.com 的半截协议
            value = if (value.startsWith("https:/", true) || value.startsWith("http:/", true)) {
                value.replaceFirst(":/", "://")
            } else {
                "https://$value"
            }
        }

        val lower = value.lowercase()
        return when {
            lower.startsWith("https://") || lower.startsWith("http://") -> value
            else -> ""
        }
    }

    /** 是否是合法的 http/https 端点（允许带占位符） */
    fun isValid(raw: String): Boolean = normalize(raw).isNotEmpty()

    /** 端点里是否有目标占位符；没有占位符意味着所有查询都打到同一个固定地址 */
    fun hasTargetPlaceholder(raw: String): Boolean {
        val t = raw.lowercase()
        return t.contains("{domain}") || t.contains("{ip}") || t.contains("{target}")
    }

    /**
     * 面向界面的校验：返回 null 表示可用，否则是可展示的错误原因。
     * kind 决定需要哪一种占位符（domain/ip/both）。
     */
    fun problem(raw: String, kind: String = IntelTarget.BOTH): String? {
        val value = raw.trim()
        if (value.isEmpty()) return null // 允许留空，表示不启用该模板
        if (normalize(value).isEmpty()) return "端点只支持 http/https"
        if (!hasTargetPlaceholder(value)) {
            return "端点缺少占位符：${placeholderHint(kind)}"
        }
        return null
    }

    fun placeholderHint(kind: String): String = when (IntelTarget.normalize(kind)) {
        IntelTarget.DOMAIN -> "{domain} 或 {target}"
        IntelTarget.IP -> "{ip} 或 {target}"
        else -> "{domain}、{ip} 或 {target}"
    }
}