package com.domainlens.app.data.hosting

import com.domainlens.app.model.HostingGuess
import kotlinx.serialization.Serializable

/**
 * 映射表的一行。
 * match = suffix：NS 等于 value 或以 .value 结尾（ns1.cloudflare.com → cloudflare.com）
 * match = contains：用于 awsdns-12.org 这种变长主机名（命中 awsdns- 片段）
 */
@Serializable
data class HostingRule(
    val value: String,
    val provider: String,
    val category: String? = null,
    val website: String? = null,
    val match: String = "suffix"
)

@Serializable
data class HostingMapFile(
    val version: Int = 1,
    val updatedAt: String? = null,
    val description: String? = null,
    val rules: List<HostingRule> = emptyList()
)

data class HostingMap(
    val version: String,
    val rules: List<HostingRule>,
    val source: String
) {
    /**
     * 按 NS 投票推断托管商：每条 NS 取“最长命中”的规则，再统计各服务商命中的 NS 数量。
     * 多 NS 指向同一家时置信度高；混用时给较低置信度，避免过度断言。
     */
    fun infer(nameServers: List<String>): HostingGuess? {
        if (nameServers.isEmpty() || rules.isEmpty()) return null

        val matches = mutableListOf<Pair<HostingRule, Int>>()
        for (raw in nameServers) {
            val ns = raw.trim().trimEnd('.').lowercase()
            if (ns.isEmpty()) continue

            var bestRule: HostingRule? = null
            var bestLength = 0
            for (rule in rules) {
                val value = rule.value.trim().trimEnd('.').lowercase()
                if (value.isEmpty()) continue
                val hitLength = when (rule.match.lowercase()) {
                    "contains" -> if (ns.contains(value)) value.length else 0
                    else -> if (ns == value || ns.endsWith(".$value")) value.length else 0
                }
                if (hitLength > bestLength) {
                    bestLength = hitLength
                    bestRule = rule
                }
            }
            if (bestRule != null) matches += bestRule to bestLength
        }

        if (matches.isEmpty()) return null

        val winner = matches.groupBy { it.first.provider }
            .entries
            .sortedWith(
                compareByDescending<Map.Entry<String, List<Pair<HostingRule, Int>>>> { it.value.size }
                    .thenByDescending { it.value.maxOf { pair -> pair.second } }
            )
            .firstOrNull() ?: return null

        val rule = winner.value.first().first
        val ratio = winner.value.size.toFloat() / nameServers.size
        return HostingGuess(
            provider = rule.provider,
            category = rule.category,
            website = rule.website,
            matchedRule = rule.value,
            confidence = (0.55f + 0.45f * ratio).coerceIn(0.55f, 1f)
        )
    }
}