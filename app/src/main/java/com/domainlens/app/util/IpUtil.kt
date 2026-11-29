package com.domainlens.app.util

/**
 * IP 输入的格式校验：支持 IPv4 与 IPv6（含压缩写法）。
 * 只做格式判断，不发请求；非法输入在界面上直接红字拦截，避免把域名误当成 IP 去查。
 */
object IpUtil {

    private val IPV4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""")
    private val IPV6 = Regex("""^[0-9a-fA-F:]{2,39}$""")

    fun isIpv4(raw: String): Boolean {
        val value = raw.trim()
        val match = IPV4.matchEntire(value) ?: return false
        return match.groupValues.drop(1).all { part ->
            part.toIntOrNull()?.let { it in 0..255 } == true && (part == "0" || !part.startsWith("0"))
        }
    }

    fun isIpv6(raw: String): Boolean {
        val value = raw.trim().lowercase()
        if (!IPV6.matches(value)) return false
        if (!value.contains(':')) return false
        // 至多一个 "::" 压缩
        if (value.indexOf("::") != value.lastIndexOf("::")) return false
        val groups = value.split(':').filter { it.isNotEmpty() }
        if (groups.any { it.length > 4 }) return false
        if (!value.contains("::") && groups.size != 8) return false
        return true
    }

    fun isValid(raw: String): Boolean = isIpv4(raw) || isIpv6(raw)

    /** 面向界面的错误提示；null 表示格式合法 */
    fun problem(raw: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return "请输入 IP 地址"
        return if (isValid(value)) null else "不是合法的 IPv4 / IPv6 地址"
    }

    /** 规范化：IPv6 统一小写，IPv4 去空格 */
    fun normalize(raw: String): String =
        if (isIpv4(raw)) raw.trim() else raw.trim().lowercase()
}