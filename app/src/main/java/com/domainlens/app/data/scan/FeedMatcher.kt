package com.domainlens.app.data.scan

import com.domainlens.app.util.DomainUtil

/**
 * 钓鱼订阅源域名匹配（纯逻辑，便于单测）。
 * 订阅源里的条目可能是整条 URL 或主机名，这里统一归一化后与查询域名比对。
 */
object FeedMatcher {

    fun match(hosts: Set<String>, domain: String): List<String> {
        val normalized = DomainUtil.normalize(domain)?.domain ?: domain.trim().lowercase()
        if (normalized.isEmpty()) return emptyList()
        return hosts.filter { it == normalized || it.endsWith(".$normalized") }
            .sorted()
            .take(5)
    }
}