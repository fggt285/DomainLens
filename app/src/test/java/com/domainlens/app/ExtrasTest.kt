package com.domainlens.app

import com.domainlens.app.export.ReportExporter
import com.domainlens.app.model.DomainEvents
import com.domainlens.app.model.DomainReport
import com.domainlens.app.model.HealthCheck
import com.domainlens.app.model.RegistrarInfo
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.ScanVendorResult
import com.domainlens.app.model.SecurityScan
import com.domainlens.app.util.ShareInbox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 附加功能单测：Markdown 报告、DNSSEC 判定、分享入口中转。
 */
class ExtrasTest {

    @Test
    fun `markdown report contains domain sections and security table`() {
        val report = DomainReport(
            domain = "example.com",
            registrar = RegistrarInfo(name = "Registrar X", ianaId = "146"),
            events = DomainEvents(registered = "2020-01-01", expires = "2030-01-01"),
            statuses = listOf("clientTransferProhibited"),
            nameServers = listOf("ns1.example.com")
        )
        val scan = SecurityScan(
            domain = "example.com",
            results = listOf(
                ScanVendorResult(
                    vendorId = "virustotal",
                    vendorName = "VirusTotal",
                    status = ScanStatus.MALICIOUS,
                    summary = "1/70 个引擎判定为恶意",
                    keyless = false
                )
            ),
            overall = ScanStatus.MALICIOUS,
            scannedAt = 0L
        )

        val markdown = ReportExporter.toMarkdown(listOf(report), mapOf("example.com" to scan))

        assertTrue(markdown.contains("## example.com"))
        assertTrue(markdown.contains("注册商：Registrar X（IANA 146）"))
        assertTrue(markdown.contains("客户端禁止转移"))
        assertTrue(markdown.contains("### 安全扫描（总体：恶意）"))
        assertTrue(markdown.contains("| VirusTotal | 恶意 |"))
    }

    @Test
    fun `markdown escapes pipe in vendor summary`() {
        val report = DomainReport(domain = "example.com")
        val scan = SecurityScan(
            domain = "example.com",
            results = listOf(
                ScanVendorResult(
                    vendorId = "x",
                    vendorName = "X",
                    status = ScanStatus.CLEAN,
                    summary = "a|b"
                )
            ),
            overall = ScanStatus.CLEAN
        )
        val markdown = ReportExporter.toMarkdown(listOf(report), mapOf("example.com" to scan))
        assertTrue(markdown.contains("| a/b |"))
        assertFalse(markdown.contains("| a|b |"))
    }

    @Test
    fun `dnssec signed requires both dnskey and ds`() {
        assertTrue(HealthCheck(domain = "a.com", dnskeyFound = true, dsFound = true).dnssecSigned)
        assertFalse(HealthCheck(domain = "a.com", dnskeyFound = true, dsFound = false).dnssecSigned)
        assertFalse(HealthCheck(domain = "a.com", dnskeyFound = false, dsFound = true).dnssecSigned)
    }

    @Test
    fun `share inbox keeps text until consumed`() {
        ShareInbox.offer("  https://www.example.com/login  ")
        assertEquals("https://www.example.com/login", ShareInbox.consume())
        assertNull(ShareInbox.consume())
    }

    @Test
    fun `share inbox ignores blank input`() {
        ShareInbox.offer("   ")
        assertNull(ShareInbox.consume())
    }
}