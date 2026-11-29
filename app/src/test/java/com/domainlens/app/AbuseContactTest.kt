package com.domainlens.app

import com.domainlens.app.data.abuse.AbuseFallback
import com.domainlens.app.data.abuse.AbuseFormMap
import com.domainlens.app.data.abuse.AbuseFormRule
import com.domainlens.app.data.whois.WhoisTextParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 滥用投诉相关的纯 JVM 单测：邮箱解析 + 表单映射解析优先级。
 */
class AbuseContactTest {

    @Test
    fun `parse ARIN style org abuse email`() {
        val text = """
            Domain Name: EXAMPLE.COM
            Registrar: Example Registrar
            OrgAbuseEmail: abuse@example-registrar.net
            OrgAbusePhone: +1.5555555555
        """.trimIndent()

        val snapshot = WhoisTextParser.parse(text)

        assertEquals("abuse@example-registrar.net", snapshot.abuseEmail)
        assertTrue(snapshot.abuseEmails.contains("abuse@example-registrar.net"))
    }

    @Test
    fun `registrar abuse mailbox key is parsed`() {
        val text = """
            Registrar: Example Registrar
            Registrar Abuse Contact Email: ABUSE@EXAMPLE.COM
        """.trimIndent()

        val snapshot = WhoisTextParser.parse(text)

        assertEquals("ABUSE@EXAMPLE.COM", snapshot.abuseEmail)
        assertEquals(listOf("abuse@example.com"), snapshot.abuseEmails)
    }

    @Test
    fun `form map resolves by iana id first`() {
        val map = mapOfRules(
            AbuseFormRule(provider = "Registrar A", formUrl = "https://a.example/abuse", ianaId = "376", nameKeywords = listOf("registrar"))
        )

        val match = map.resolve(ianaId = "376", registrarName = "Registrar B")

        assertEquals("https://a.example/abuse", match?.formUrl)
        assertEquals(false, match?.isGeneric)
    }

    @Test
    fun `form map falls back to name keyword`() {
        val map = mapOfRules(
            AbuseFormRule(provider = "Cloudflare", formUrl = "https://www.cloudflare.com/abuse/", nameKeywords = listOf("cloudflare"))
        )

        val match = map.resolve(ianaId = null, registrarName = "Cloudflare, Inc.")

        assertEquals("Cloudflare", match?.provider)
        assertEquals("https://www.cloudflare.com/abuse/", match?.formUrl)
    }

    @Test
    fun `form map falls back to generic entry`() {
        val map = mapOfRules(
            AbuseFormRule(provider = "Porkbun", formUrl = "https://porkbun.com/abuse", nameKeywords = listOf("porkbun")),
            fallback = AbuseFallback(provider = "ICANN 合规投诉（通用）", formUrl = "https://www.icann.org/compliance/complaint")
        )

        val match = map.resolve(ianaId = "9999", registrarName = "Unknown Registrar LLC")

        assertTrue(match?.isGeneric == true)
        assertEquals("https://www.icann.org/compliance/complaint", match?.formUrl)
    }

    @Test
    fun `unknown registrar has no specific form but keeps generic fallback`() {
        val map = mapOfRules(
            AbuseFormRule(provider = "Porkbun", formUrl = "https://porkbun.com/abuse", nameKeywords = listOf("porkbun")),
            fallback = AbuseFallback(provider = "ICANN 合规投诉（通用）", formUrl = "https://www.icann.org/compliance/complaint")
        )

        assertNull(map.matchRegistrar(ianaId = null, registrarName = "Unknown Registrar LLC"))
        assertTrue(map.genericMatch()?.isGeneric == true)
        assertEquals("https://www.icann.org/compliance/complaint", map.genericMatch()?.formUrl)
    }

    @Test
    fun `form map returns null when nothing matches`() {
        val map = mapOfRules(
            AbuseFormRule(provider = "Porkbun", formUrl = "https://porkbun.com/abuse", nameKeywords = listOf("porkbun")),
            fallback = null
        )

        assertNull(map.resolve(ianaId = null, registrarName = "Unknown Registrar LLC"))
    }

    private fun mapOfRules(vararg rules: AbuseFormRule, fallback: AbuseFallback? = null): AbuseFormMap =
        AbuseFormMap(
            version = "test",
            rules = rules.toList(),
            fallback = fallback,
            source = "test"
        )
}