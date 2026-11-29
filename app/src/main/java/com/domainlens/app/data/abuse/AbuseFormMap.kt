package com.domainlens.app.data.abuse

import kotlinx.serialization.Serializable

/**
 * 一条注册商投诉表单规则。
 * 优先用 IANA ID 精确匹配（RDAP/WHOIS 能给到）；没有 ID 时退回注册商名称关键词匹配。
 */
@Serializable
data class AbuseFormRule(
    val provider: String,
    val formUrl: String,
    val ianaId: String? = null,
    val nameKeywords: List<String> = emptyList()
)

/**
 * 通用兜底入口：当注册商不在表内时使用。
 * 目前指向 ICANN 合同合规投诉页，界面会明确标注这是“通用入口”而非注册商专属表单。
 */
@Serializable
data class AbuseFallback(
    val provider: String,
    val formUrl: String,
    val note: String? = null
)

@Serializable
data class AbuseFormFile(
    val version: Int = 1,
    val updatedAt: String? = null,
    val description: String? = null,
    val fallback: AbuseFallback? = null,
    val rules: List<AbuseFormRule> = emptyList()
)

/** 命中结果，带命中依据，便于界面说明“这个链接是怎么来的” */
data class AbuseFormMatch(
    val provider: String,
    val formUrl: String,
    val isGeneric: Boolean,
    val matchedBy: String
)

data class AbuseFormMap(
    val version: String,
    val rules: List<AbuseFormRule>,
    val fallback: AbuseFallback?,
    val source: String
) {
    /**
     * 只匹配注册商专属表单：IANA ID 精确命中 → 注册商名称关键词。
     * 未命中返回 null，界面据此提示“未收录”，绝不编造链接。
     */
    fun matchRegistrar(ianaId: String?, registrarName: String?): AbuseFormMatch? {
        val id = ianaId?.trim().orEmpty()
        if (id.isNotEmpty()) {
            rules.firstOrNull { it.ianaId?.trim() == id }?.let { rule ->
                return AbuseFormMatch(rule.provider, rule.formUrl, isGeneric = false, matchedBy = "IANA ID $id")
            }
        }

        val name = registrarName?.trim()?.lowercase().orEmpty()
        if (name.isNotEmpty()) {
            rules.firstOrNull { rule ->
                rule.nameKeywords.any { keyword -> keyword.isNotBlank() && name.contains(keyword.lowercase()) }
            }?.let { rule ->
                val keyword = rule.nameKeywords.firstOrNull { name.contains(it.lowercase()) }.orEmpty()
                return AbuseFormMatch(
                    provider = rule.provider,
                    formUrl = rule.formUrl,
                    isGeneric = false,
                    matchedBy = "注册商名称包含「$keyword」"
                )
            }
        }

        return null
    }

    /** 通用兜底入口（固定展示在注册商专属入口之后，作为最后一项） */
    fun genericMatch(): AbuseFormMatch? = fallback?.let {
        AbuseFormMatch(
            provider = it.provider,
            formUrl = it.formUrl,
            isGeneric = true,
            matchedBy = "通用兜底（未收录该注册商专属表单）"
        )
    }

    /**
     * 兼容旧行为：先注册商专属，再通用兜底。
     * 界面现在分别展示两者，此方法主要用于需要单一链接的场景与测试。
     */
    fun resolve(ianaId: String?, registrarName: String?): AbuseFormMatch? =
        matchRegistrar(ianaId, registrarName) ?: genericMatch()
}