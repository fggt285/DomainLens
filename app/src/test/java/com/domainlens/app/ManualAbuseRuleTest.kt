package com.domainlens.app

import com.domainlens.app.data.abuse.AbuseFormFile
import com.domainlens.app.data.abuse.AbuseFormRule
import com.domainlens.app.data.abuse.AbuseRuleEditor
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 设置页手动补录投诉表单的纯逻辑 */
class ManualAbuseRuleTest {

    @Test
    fun `validation rejects blank name and bad scheme`() {
        assertEquals("厂商名不能为空", AbuseRuleEditor.problem("", "https://a.com/form", ""))
        assertEquals("请填写投诉表单网址", AbuseRuleEditor.problem("A", "", ""))
        assertEquals(
            "表单网址必须以 http:// 或 https:// 开头",
            AbuseRuleEditor.problem("A", "a.com/form", "")
        )
        assertEquals("IANA ID 只能是数字", AbuseRuleEditor.problem("A", "https://a.com", "12ab"))
        assertNull(AbuseRuleEditor.problem("A", "http://a.com/form", "1599"))
    }

    @Test
    fun `upsert replaces same provider ignoring case`() {
        val existing = AbuseFormFile(
            version = 1,
            rules = listOf(
                AbuseFormRule("Example Registrar", "https://old.example/abuse"),
                AbuseFormRule("Other", "https://other.example/abuse")
            )
        )
        val next = AbuseRuleEditor.upsert(
            existing,
            AbuseFormRule("example registrar", " https://new.example/abuse "),
            "2026-11-18"
        )
        assertEquals(2, next.rules.size)
        val hit = next.rules.first { it.provider.equals("Example Registrar", true) }
        assertEquals("https://new.example/abuse", hit.formUrl)
        assertTrue(next.rules.any { it.provider == "Other" })
        assertEquals("2026-11-18", next.updatedAt)
    }

    @Test
    fun `upsert keeps fallback and adds first rule`() {
        val existing = AbuseFormFile()
        val next = AbuseRuleEditor.upsert(
            existing.copy(fallback = com.domainlens.app.data.abuse.AbuseFallback("ICANN", "https://icann.org/x")),
            AbuseFormRule("新注册商", "https://new.example/abuse"),
            "2026-11-18"
        )
        assertEquals(1, next.rules.size)
        assertEquals("ICANN", next.fallback?.provider)
    }

    @Test
    fun `keywords are split on common separators`() {
        assertEquals(
            listOf("cloud", "flare", "cdn"),
            AbuseRuleEditor.parseKeywords("cloud, flare，cdn")
        )
    }

    @Test
    fun `added rule is matched after merge`() {
        // 手动补录后的规则进入合并结果，查询时按名称关键词即可命中
        val file = AbuseRuleEditor.upsert(
            AbuseFormFile(),
            AbuseFormRule("Acme Hosting", "https://acme.example/abuse", nameKeywords = listOf("acme")),
            "2026-11-18"
        )
        val map = com.domainlens.app.data.abuse.AbuseFormMap(
            version = "自定义 v1",
            rules = file.rules,
            fallback = null,
            source = "abuse_forms_override.json"
        )
        val match = map.matchRegistrar(null, "ACME HOSTING LLC")
        assertEquals("https://acme.example/abuse", match?.formUrl)
    }

    @Test
    fun `written override file round trips through same json`() {
        // addRule 写盘的 JSON 必须能被下一次 load() 用同一个 Json 实例读回
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; explicitNulls = false }
        val file = AbuseRuleEditor.upsert(
            AbuseFormFile(),
            AbuseFormRule(
                provider = "Acme Hosting",
                formUrl = "https://acme.example/abuse",
                ianaId = "1599",
                nameKeywords = listOf("acme")
            ),
            "2026-11-18"
        )
        val text = json.encodeToString(file)
        val back = json.decodeFromString<AbuseFormFile>(text)
        assertEquals(1, back.rules.size)
        assertEquals("1599", back.rules.first().ianaId)
        assertEquals("https://acme.example/abuse", back.rules.first().formUrl)
    }
}
