package com.domainlens.app.util

import com.domainlens.app.model.DomainReport

/**
 * 关联发现（纯逻辑，可单测）。
 * 只用本次查询结果里的客观字段做提示：共用 NS、同 C 段；
 * 不做“同一团伙/同一资产”之类推断。
 */
object Correlation {

    data class Peer(val domain: String, val reason: String)

    fun find(target: DomainReport, all: List<DomainReport>): List<Peer> {
        val targetNs = target.nameServers.map { it.lowercase() }.toSet()
        val peers = mutableMapOf<String, MutableSet<String>>()

        all.asSequence()
            .filter { it.domain != target.domain }
            .forEach { other ->
                val sharedNs = other.nameServers.map { it.lowercase() }.filter { it in targetNs }
                if (sharedNs.isNotEmpty()) {
                    peers.getOrPut(other.domain) { mutableSetOf() }
                        .add("共用 NS（${sharedNs.first()}）")
                }
            }

        return peers.map { (domain, reasons) -> Peer(domain, reasons.joinToString("；")) }
            .sortedBy { it.domain }
            .take(10)
    }

    /** 把 A 记录按 /24 归类，提示同 C 段的其他已查询域名 */
    fun cSegmentPeers(target: DomainReport, all: List<DomainReport>): List<Peer> {
        val targetSegments = target.addresses
            .mapNotNull { ip -> ipSegment(ip.ip) }
            .toSet()
        if (targetSegments.isEmpty()) return emptyList()

        return all.asSequence()
            .filter { it.domain != target.domain }
            .mapNotNull { other ->
                val shared = other.addresses
                    .mapNotNull { ipSegment(it.ip) }
                    .firstOrNull { it in targetSegments }
                if (shared == null) null else Peer(other.domain, "同 C 段（$shared.0/24）")
            }
            .take(10)
            .toList()
    }

    private fun ipSegment(ip: String): String? {
        val parts = ip.split('.')
        if (parts.size != 4) return null
        return parts.take(3).joinToString(".")
    }
}