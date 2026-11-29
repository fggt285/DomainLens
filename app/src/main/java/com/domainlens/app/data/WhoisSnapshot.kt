package com.domainlens.app.data

/**
 * RDAP 与 WHOIS 文本两条链路的中间快照，字段含义一致，便于统一映射成 DomainReport。
 */
data class WhoisSnapshot(
    val registrarName: String? = null,
    val registrarIanaId: String? = null,
    val registrarWhoisServer: String? = null,
    val abuseEmail: String? = null,
    /** RDAP abuse 角色实体、WHOIS OrgAbuseEmail 等可能有多个，按出现顺序去重 */
    val abuseEmails: List<String> = emptyList(),
    val registered: String? = null,
    val updated: String? = null,
    val expires: String? = null,
    val statuses: List<String> = emptyList(),
    val nameServers: List<String> = emptyList()
) {
    /** 判断是否真的拿到了 WHOIS 信息：都没有则应报“无 WHOIS 数据”而不是展示空卡片 */
    fun hasCoreData(): Boolean =
        !registrarName.isNullOrBlank() ||
            !registered.isNullOrBlank() ||
            statuses.isNotEmpty() ||
            nameServers.isNotEmpty()
}