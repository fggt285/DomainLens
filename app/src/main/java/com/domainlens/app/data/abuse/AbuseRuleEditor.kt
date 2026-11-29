package com.domainlens.app.data.abuse

/**
 * 手动补录规则的纯逻辑（不碰文件，便于单测）：
 * 同一厂商名（不区分大小写）只保留一条，新网址覆盖旧网址，其余规则原样保留。
 */
object AbuseRuleEditor {

    fun upsert(
        existing: AbuseFormFile,
        rule: AbuseFormRule,
        today: String
    ): AbuseFormFile {
        val name = rule.provider.trim()
        val kept = existing.rules.filterNot { it.provider.trim().equals(name, ignoreCase = true) }
        return existing.copy(
            version = maxOf(existing.version, 1),
            updatedAt = today,
            description = existing.description
                ?: "本机手动补充的投诉表单规则：优先于内置表匹配，可在设置页「恢复内置」清除。",
            rules = kept + rule.copy(provider = name, formUrl = rule.formUrl.trim())
        )
    }

    /** 校验输入：返回 null 表示可用，否则是给用户看的原因 */
    fun problem(provider: String, formUrl: String, ianaId: String): String? {
        if (provider.isBlank()) return "厂商名不能为空"
        if (formUrl.isBlank()) return "请填写投诉表单网址"
        if (!formUrl.trim().startsWith("http://") && !formUrl.trim().startsWith("https://")) {
            return "表单网址必须以 http:// 或 https:// 开头"
        }
        val id = ianaId.trim()
        if (id.isNotEmpty() && !id.all { it.isDigit() }) return "IANA ID 只能是数字"
        return null
    }

    /** 把逗号 / 空格分隔的关键词串拆成列表 */
    fun parseKeywords(raw: String): List<String> = raw
        .split(',', '，', ' ', ';', '；')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
}
