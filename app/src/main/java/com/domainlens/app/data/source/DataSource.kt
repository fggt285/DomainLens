package com.domainlens.app.data.source

import kotlinx.serialization.Serializable

@Serializable
data class DataSourceProvider(
    val id: String,
    val name: String,
    val description: String = "",
    /** TLD → RDAP base URL；"*" 表示通配 */
    val endpoints: Map<String, String> = emptyMap(),
    val supportsCustomEndpoint: Boolean = false
)

@Serializable
data class DataSourceFile(
    val version: Int = 1,
    val updatedAt: String? = null,
    val description: String? = null,
    val providers: List<DataSourceProvider> = emptyList()
)

/** 一次解析结果：最终 URL、实际使用的数据源、是否发生了回退 */
data class ResolvedEndpoint(
    val url: String,
    val providerId: String,
    val providerName: String,
    val requestedTld: String,
    val fellBack: Boolean,
    val note: String? = null
)

/**
 * 数据源目录与解析规则（纯逻辑，便于单测）。
 *
 * 解析顺序：
 * 1. custom 数据源：用用户填写的 base，支持 {domain} 占位符；
 * 2. 指定数据源按 TLD 精确匹配（含二线后缀，如 com.cn）→ 一级后缀 → 通配 *；
 * 3. 仍未命中说明该数据源不覆盖此 TLD，回退 auto，并把 fellBack 置为 true 供界面提示。
 */
data class DataSourceCatalog(
    val providers: List<DataSourceProvider>
) {
    fun providerById(id: String?): DataSourceProvider =
        providers.firstOrNull { it.id == id }
            ?: providers.firstOrNull { it.id == AUTO_ID }
            ?: DataSourceProvider(id = AUTO_ID, name = "自动")

    fun resolve(
        providerId: String?,
        customEndpoint: String,
        domain: String,
        tld: String
    ): ResolvedEndpoint {
        val selected = providerById(providerId)

        if (selected.supportsCustomEndpoint) {
            val base = customEndpoint.trim().trimEnd('/')
            if (base.isEmpty()) {
                val auto = providerById(AUTO_ID)
                return ResolvedEndpoint(
                    url = buildUrl(autoBase(auto), domain),
                    providerId = auto.id,
                    providerName = auto.name,
                    requestedTld = tld,
                    fellBack = true,
                    note = "自定义 RDAP 入口为空，已回退自动数据源"
                )
            }
            return ResolvedEndpoint(
                url = buildUrl(base, domain),
                providerId = selected.id,
                providerName = selected.name,
                requestedTld = tld,
                fellBack = false
            )
        }

        val base = selected.endpoints[tld]
            ?: selected.endpoints[tld.substringAfterLast('.')]
            ?: selected.endpoints[WILDCARD]

        if (base != null) {
            return ResolvedEndpoint(
                url = buildUrl(base, domain),
                providerId = selected.id,
                providerName = selected.name,
                requestedTld = tld,
                fellBack = false
            )
        }

        val auto = providerById(AUTO_ID)
        return ResolvedEndpoint(
            url = buildUrl(autoBase(auto), domain),
            providerId = auto.id,
            providerName = auto.name,
            requestedTld = tld,
            fellBack = true,
            note = "所选数据源（${selected.name}）不覆盖 .$tld，已回退自动 RDAP"
        )
    }

    /** 自动入口的 base；assets 异常缺失时退回 rdap.org，保证查询仍可用 */
    private fun autoBase(auto: DataSourceProvider): String =
        auto.endpoints[WILDCARD]?.takeIf { it.isNotBlank() } ?: DEFAULT_AUTO_BASE

    /** base 支持 {domain} 占位符；否则按 RDAP 惯例拼 /{domain} */
    private fun buildUrl(base: String, domain: String): String {
        val normalized = base.trim().trimEnd('/')
        return if (normalized.contains("{domain}")) {
            normalized.replace("{domain}", domain)
        } else {
            "$normalized/$domain"
        }
    }

    companion object {
        const val AUTO_ID = "auto"
        const val CUSTOM_ID = "custom"
        private const val DEFAULT_AUTO_BASE = "https://rdap.org/domain"
        private const val WILDCARD = "*"
    }
}