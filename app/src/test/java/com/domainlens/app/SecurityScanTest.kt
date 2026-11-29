package com.domainlens.app

import com.domainlens.app.data.scan.DnsblClassifier
import com.domainlens.app.data.scan.FeedMatcher
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.ScanVendorResult
import com.domainlens.app.model.SecurityScan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 安全扫描纯逻辑单测：DNSBL 返回码解释、订阅源匹配、总体结论汇总。
 */
class SecurityScanTest {

    private fun result(status: ScanStatus, id: String = "v") = ScanVendorResult(
        vendorId = id,
        vendorName = id,
        status = status,
        summary = "test"
    )

    @Test
    fun `dnsbl clean when no listed address`() {
        assertEquals(DnsblClassifier.Outcome.Clean, DnsblClassifier.classify(emptyList(), "127.0.1."))
        assertEquals(
            DnsblClassifier.Outcome.Clean,
            DnsblClassifier.classify(listOf("1.2.3.4"), "127.0.1.")
        )
    }

    @Test
    fun `dnsbl listed returns codes`() {
        val outcome = DnsblClassifier.classify(listOf("127.0.1.2"), "127.0.1.")
        assertTrue(outcome is DnsblClassifier.Outcome.Listed)
        assertEquals(listOf("127.0.1.2"), (outcome as DnsblClassifier.Outcome.Listed).codes)
    }

    @Test
    fun `dnsbl refused must not be treated as clean`() {
        val outcome = DnsblClassifier.classify(listOf("127.255.255.254"), "127.0.1.")
        assertTrue(outcome is DnsblClassifier.Outcome.Refused)
    }

    @Test
    fun `surbl listed prefix differs from spamhaus`() {
        val outcome = DnsblClassifier.classify(listOf("127.0.0.254"), "127.0.0.")
        assertTrue(outcome is DnsblClassifier.Outcome.Listed)
    }

    @Test
    fun `feed matches exact host and subdomain`() {
        val hosts = setOf("evil.example.com", "phish.test")
        assertEquals(listOf("evil.example.com"), FeedMatcher.match(hosts, "evil.example.com"))
        assertEquals(listOf("evil.example.com"), FeedMatcher.match(hosts, "www.evil.example.com"))
        assertTrue(FeedMatcher.match(hosts, "example.org").isEmpty())
    }

    @Test
    fun `feed normalizes url input`() {
        val hosts = setOf("evil.example.com")
        assertEquals(listOf("evil.example.com"), FeedMatcher.match(hosts, "https://www.evil.example.com/login?a=1"))
    }

    @Test
    fun `overall malicious wins`() {
        val overall = SecurityScan.aggregate(
            listOf(result(ScanStatus.CLEAN, "a"), result(ScanStatus.MALICIOUS, "b"))
        )
        assertEquals(ScanStatus.MALICIOUS, overall)
    }

    @Test
    fun `overall suspicious when no malicious`() {
        val overall = SecurityScan.aggregate(
            listOf(result(ScanStatus.CLEAN, "a"), result(ScanStatus.SUSPICIOUS, "b"))
        )
        assertEquals(ScanStatus.SUSPICIOUS, overall)
    }

    @Test
    fun `overall unknown when nothing was actually checked`() {
        val overall = SecurityScan.aggregate(
            listOf(result(ScanStatus.NOT_CONFIGURED, "a"), result(ScanStatus.ERROR, "b"))
        )
        assertEquals(ScanStatus.UNKNOWN, overall)
    }

    @Test
    fun `hit and checked counts ignore unavailable sources`() {
        val scan = SecurityScan(
            domain = "example.com",
            results = listOf(
                result(ScanStatus.MALICIOUS, "a"),
                result(ScanStatus.CLEAN, "b"),
                result(ScanStatus.NOT_CONFIGURED, "c"),
                result(ScanStatus.ERROR, "d")
            )
        )
        assertEquals(1, scan.hitCount)
        assertEquals(2, scan.checkedCount)
    }

    @Test
    fun `overall clean when at least one vendor cleared and none flagged`() {
        val overall = SecurityScan.aggregate(
            listOf(result(ScanStatus.CLEAN, "a"), result(ScanStatus.NOT_CONFIGURED, "b"))
        )
        assertEquals(ScanStatus.CLEAN, overall)
    }
}