package com.domainlens.app

import com.domainlens.app.data.health.EmailAuthParser
import com.domainlens.app.model.AbuseContact
import com.domainlens.app.model.DomainEvents
import com.domainlens.app.model.DomainReport
import com.domainlens.app.model.RegistrarInfo
import com.domainlens.app.util.ReportDiff
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 邮件认证解析与变更对比的纯逻辑单测。
 */
class EmailAuthAndDiffTest {

    @Test
    fun `spf record and policy parsed`() {
        val auth = EmailAuthParser.parse(
            listOf("v=spf1 include:_spf.example.com ~all"),
            emptyList()
        )
        assertEquals("v=spf1 include:_spf.example.com ~all", auth.spfRecord)
        assertEquals("~all", auth.spfPolicy)
        assertNull(auth.dmarcPolicy)
    }

    @Test
    fun `spf hard fail policy parsed`() {
        assertEquals("-all", EmailAuthParser.spfPolicy("v=spf1 -all"))
        assertEquals("?all", EmailAuthParser.spfPolicy("v=spf1 ip4:1.2.3.4 ?all"))
        assertNull(EmailAuthParser.spfPolicy("v=spf1 include:a.com"))
    }

    @Test
    fun `dmarc policy parsed case insensitively`() {
        val auth = EmailAuthParser.parse(
            emptyList(),
            listOf("v=DMARC1; p=quarantine; rua=mailto:dmarc@example.com")
        )
        assertEquals("QUARANTINE", auth.dmarcPolicy)
        assertEquals("REJECT", EmailAuthParser.dmarcPolicy("v=DMARC1; p=reject; pct=100"))
    }

    @Test
    fun `missing records yield nulls`() {
        val auth = EmailAuthParser.parse(listOf("google-site-verification=abc"), listOf("other"))
        assertNull(auth.spfRecord)
        assertNull(auth.dmarcRecord)
        assertNull(auth.dmarcPolicy)
    }

    @Test
    fun `diff reports expired date change and nameserver change`() {
        val previous = DomainReport(
            domain = "example.com",
            registrar = RegistrarInfo(name = "Registrar A", ianaId = "1"),
            events = DomainEvents(expires = "2027-01-01"),
            nameServers = listOf("ns1.old.com")
        )
        val current = DomainReport(
            domain = "example.com",
            registrar = RegistrarInfo(name = "Registrar B", ianaId = "1"),
            events = DomainEvents(expires = "2028-01-01"),
            nameServers = listOf("ns1.new.com")
        )

        val changes = ReportDiff.compare(previous, current)

        assertTrue(changes.any { it.startsWith("注册商：Registrar A → Registrar B") })
        assertTrue(changes.any { it.startsWith("到期时间：2027-01-01 → 2028-01-01") })
        assertTrue(changes.any { it.startsWith("新增 NS：ns1.new.com") })
        assertTrue(changes.any { it.startsWith("移除 NS：ns1.old.com") })
    }

    @Test
    fun `diff reports status and abuse email changes`() {
        val previous = DomainReport(
            domain = "example.com",
            statuses = listOf("clientTransferProhibited"),
            abuse = AbuseContact(email = "old@example.com")
        )
        val current = DomainReport(
            domain = "example.com",
            statuses = listOf("clientDeleteProhibited"),
            abuse = AbuseContact(email = "new@example.com")
        )

        val changes = ReportDiff.compare(previous, current)

        assertTrue(changes.any { it.startsWith("新增状态：") && it.contains("客户端禁止删除") })
        assertTrue(changes.any { it.startsWith("移除状态：") && it.contains("客户端禁止转移") })
        assertTrue(changes.any { it == "滥用邮箱：old@example.com → new@example.com" })
    }

    @Test
    fun `identical reports produce no changes`() {
        val report = DomainReport(
            domain = "example.com",
            registrar = RegistrarInfo(name = "R"),
            events = DomainEvents(expires = "2030-01-01"),
            nameServers = listOf("ns1.example.com")
        )
        assertTrue(ReportDiff.compare(report, report).isEmpty())
    }
}