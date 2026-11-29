package com.domainlens.app.model

import kotlinx.serialization.Serializable

/**
 * 统一数据模型：RDAP 与 43 端口 WHOIS 两条链路都映射到这里，
 * 缓存里存的也是它的 JSON 形式，保证读取缓存与实时查询的界面完全一致。
 */
@Serializable
data class DomainReport(
    val domain: String,
    val registrar: RegistrarInfo? = null,
    /** 滥用投诉（Abuse）信息：邮箱来自 RDAP/WHOIS 实际返回，表单链接来自可维护映射表 */
    val abuse: AbuseContact? = null,
    val events: DomainEvents = DomainEvents(),
    val statuses: List<String> = emptyList(),
    val nameServers: List<String> = emptyList(),
    val hosting: HostingGuess? = null,
    val addresses: List<AddressInfo> = emptyList(),
    val source: WhoisSource = WhoisSource.NONE,
    val fetchedAt: Long = 0L,
    /** 部分失败或降级信息，例如 DNS 无返回、ASN 查询失败 */
    val issues: List<QueryIssue> = emptyList(),
    /** 与上一次本地快照的差异（首次查询为空） */
    val changes: List<String> = emptyList(),
) {
    /** 规范化的 https 地址：用于打开站点与 HTTP 探测，不参与序列化 */
    val httpsUrl: String get() = "https://$domain/"
}

@Serializable
data class RegistrarInfo(
    val name: String,
    val ianaId: String? = null,
    val abuseEmail: String? = null,
    val whoisServer: String? = null
)

@Serializable
data class AbuseContact(
    val email: String? = null,
    /** RDAP / WHOIS，说明邮箱来源 */
    val emailSource: String? = null,
    val formUrl: String? = null,
    val formProvider: String? = null,
    /** true 表示用的是通用入口（如 ICANN 合规投诉），不是注册商专属表单 */
    val formIsGeneric: Boolean = false,
    /** 命中依据，例如「IANA ID 376」「注册商名称包含 cloudflare」 */
    val formBasis: String? = null,
    /** 映射表来源：assets / 自定义文件名 */
    val formSource: String? = null,
    /** 通用合规入口：始终排在注册商专属入口之后展示 */
    val genericProvider: String? = null,
    val genericFormUrl: String? = null,
    val genericNote: String? = null
)

@Serializable
data class DomainEvents(
    val registered: String? = null,
    val updated: String? = null,
    val expires: String? = null
)

@Serializable
data class HostingGuess(
    val provider: String,
    val category: String? = null,
    val website: String? = null,
    /** 命中的映射规则值，便于用户判断推断依据 */
    val matchedRule: String,
    /** 0..1，命中 NS 占比越高越可信 */
    val confidence: Float
)

@Serializable
data class AddressInfo(
    val ip: String,
    val asn: String? = null,
    val organization: String? = null,
    val country: String? = null,
    val isp: String? = null
)

@Serializable
enum class WhoisSource { RDAP, WHOIS_TCP, NONE }

/**
 * 失败原因枚举：界面据此展示不同文案与处置建议，而不是笼统的“查询失败”。
 */
@Serializable
enum class IssueCode {
    INVALID_DOMAIN,
    NO_WHOIS_DATA,
    RATE_LIMITED,
    DOMAIN_NOT_FOUND,
    TLD_UNSUPPORTED,
    NO_NETWORK,
    TIMEOUT,
    SERVER_ERROR,
    DNS_FAILED,
    ASN_FAILED,
    /** 所选数据源不覆盖该 TLD，已回退到自动入口 */
    DATA_SOURCE_FALLBACK
}

@Serializable
data class QueryIssue(val code: IssueCode, val message: String)

/** 归一化后的域名：tld 可能是一级（com）或二级（com.cn）后缀 */
data class RegisteredDomain(
    val domain: String,
    val tld: String,
    val registrableLabel: String
)