package com.domainlens.app.model

import kotlinx.serialization.Serializable

/**
 * 域名健康体检结果：DNSSEC、MX、HTTP 可达性、TLS 证书有效期。
 * 这些都属于“附加信息”，单项失败只记在该项上，不影响其它项与主报告。
 */
@Serializable
data class HealthCheck(
    val domain: String,
    val dnskeyFound: Boolean = false,
    val dsFound: Boolean = false,
    val mx: List<String> = emptyList(),
    /** 邮件认证：SPF / DMARC 是否存在及策略 */
    val spfRecord: String? = null,
    val spfPolicy: String? = null,
    val dmarcRecord: String? = null,
    val dmarcPolicy: String? = null,
    val httpStatus: Int? = null,
    val finalUrl: String? = null,
    val redirects: Int = 0,
    val tlsIssuer: String? = null,
    val tlsExpiresAt: Long? = null,
    val tlsDaysLeft: Long? = null,
    val serverHeader: String? = null,
    val cdn: String? = null,
    val redirectChain: List<String> = emptyList(),
    val certChainLength: Int = 0,
    val error: String? = null,
    val checkedAt: Long = 0L
) {
    /** DS 在父区、DNSKEY 在本区，两者齐全才算链路上完整签名 */
    val dnssecSigned: Boolean get() = dnskeyFound && dsFound
}