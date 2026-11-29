package com.domainlens.app.data.scan

/**
 * DNSBL 返回码解释（纯逻辑，便于单测）。
 *
 * Spamhaus / SURBL 等 DNSBL 命中时返回 127.0.0.0/8 内的地址：
 *  - Spamhaus DBL：127.0.1.x 为命中，127.255.255.x 表示查询被拒绝/被限流；
 *  - SURBL：127.0.0.x 为命中。
 */
object DnsblClassifier {

    sealed interface Outcome {
        /** 未命中黑名单 */
        data object Clean : Outcome

        /** 命中黑名单，带返回码 */
        data class Listed(val codes: List<String>) : Outcome

        /** 查询被拒绝或被限流，不能据此判断安全 */
        data class Refused(val codes: List<String>) : Outcome
    }

    fun classify(addresses: List<String>, listedPrefix: String): Outcome {
        if (addresses.any { it.startsWith(REFUSED_PREFIX) }) {
            return Outcome.Refused(addresses)
        }
        val hits = addresses.filter { it.startsWith(listedPrefix) }
        return if (hits.isEmpty()) Outcome.Clean else Outcome.Listed(hits)
    }

    private const val REFUSED_PREFIX = "127.255.255."
}