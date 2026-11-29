package com.domainlens.app

import com.domainlens.app.data.RiskAssessment
import com.domainlens.app.data.RiskScorer
import com.domainlens.app.model.ScanStatus
import com.domainlens.app.model.ScanVendorResult
import com.domainlens.app.model.SecurityScan
import com.domainlens.app.ui.i18n.AppLanguage
import com.domainlens.app.ui.i18n.Tr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 综合风险评分：权重、等级与“无证据不判安全”的口径 */
class RiskScoreTest {

    private fun scan(status: ScanStatus, extra: List<ScanVendorResult> = emptyList()) =
        SecurityScan(domain = "example.com", results = extra, overall = status, scannedAt = 1L)

    @Test
    fun `no evidence returns unknown instead of zero-risk`() {
        val risk = RiskScorer.assess(scan = null)
        assertEquals(RiskAssessment.LEVEL_UNKNOWN, risk.level)
        assertTrue(risk.isUnknown)
    }

    @Test
    fun `malicious scan is high risk`() {
        val risk = RiskScorer.assess(scan("x".let { scan(ScanStatus.MALICIOUS) }.overall))
        assertEquals(RiskAssessment.LEVEL_HIGH, risk.level)
        assertTrue(risk.score >= 60)
        assertTrue(risk.reasons.any { it.contains("恶意") })
    }

    @Test
    fun `clean scan with signed dnssec stays low`() {
        val risk = RiskScorer.assess(
            scan = scan(ScanStatus.CLEAN),
            whoisMissing = false,
            dnssecSigned = true,
            spfMissing = false,
            dmarcMissing = false
        )
        assertEquals(RiskAssessment.LEVEL_LOW, risk.level)
    }

    @Test
    fun `missing whois plus unsigned dnssec and dmarc reaches medium`() {
        val risk = RiskScorer.assess(
            scan = scan(ScanStatus.CLEAN),
            whoisMissing = true,
            dnssecSigned = false,
            spfMissing = true,
            dmarcMissing = true
        )
        assertEquals(RiskAssessment.LEVEL_MEDIUM, risk.level)
        assertTrue(risk.score in 30..59)
    }

    @Test
    fun `rate limited adds coverage penalty`() {
        val limited = ScanVendorResult(
            vendorId = "x", vendorName = "X", status = ScanStatus.RATE_LIMITED, summary = "限流"
        )
        val withLimit = RiskScorer.assess(scan(ScanStatus.CLEAN, listOf(limited)))
        val without = RiskScorer.assess(scan(ScanStatus.CLEAN))
        assertTrue(withLimit.score > without.score)
        assertTrue(withLimit.reasons.any { it.contains("限流") })
    }

    @Test
    fun `score never exceeds one hundred`() {
        val risk = RiskScorer.assess(
            scan = scan(ScanStatus.MALICIOUS),
            whoisMissing = true,
            dnssecSigned = false,
            spfMissing = true,
            dmarcMissing = true
        )
        assertEquals(100, risk.score)
    }
}

/** 应用内翻译：英文命中、未命中回退中文、语言解析 */
class TranslationTest {

    @Test
    fun `english dictionary translates known literals`() {
        val tr = Tr(AppLanguage.EN)
        assertEquals("Look up", tr.of("开始查询"))
        assertEquals("Settings", tr.of("设置"))
        assertEquals("Threat intel only (skip WHOIS)", tr.of("只查威胁情报（跳过 WHOIS）"))
    }

    @Test
    fun `unknown literal falls back to chinese`() {
        val tr = Tr(AppLanguage.EN)
        assertEquals("某条未翻译的文案", tr.of("某条未翻译的文案"))
    }

    @Test
    fun `chinese mode keeps original text`() {
        val tr = Tr(AppLanguage.ZH)
        assertEquals("开始查询", tr.of("开始查询"))
    }

    @Test
    fun `numeric patterns are translated`() {
        val tr = Tr(AppLanguage.EN)
        assertEquals("Searching 3/10", tr.of("查询中 3/10"))
        assertEquals("Done 10/10", tr.of("已完成 10/10"))
        assertEquals("Batch concurrency: 5", tr.of("批量查询并发数：5"))
    }

    @Test
    fun `language code parsing defaults to chinese`() {
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.ZH, AppLanguage.fromCode(null))
        assertEquals(AppLanguage.ZH, AppLanguage.fromCode("fr"))
    }
}
