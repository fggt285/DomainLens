package com.domainlens.app

import com.domainlens.app.data.whois.WhoisTextParser
import com.domainlens.app.util.DomainUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 纯 JVM 单测：只覆盖无网络依赖的解析逻辑，可在 Android Studio 里直接跑。
 */
class ParserTest {

    @Test
    fun `normalize strips scheme path and www`() {
        val parsed = DomainUtil.normalize("https://www.Example.COM/whois?id=1")
        assertEquals("example.com", parsed?.domain)
        assertEquals("com", parsed?.tld)
    }

    @Test
    fun `https url completion adds scheme and strips www`() {
        assertEquals("https://example.com/", DomainUtil.httpsUrl("https://www.Example.com/path?x=1"))
        assertEquals("https://example.com/", DomainUtil.httpsUrl("example.com"))
        assertEquals("http://example.com/a", DomainUtil.ensureHttps("http://example.com/a"))
    }

    @Test
    fun `normalize keeps second level suffix`() {
        val parsed = DomainUtil.normalize("example.com.cn")
        assertEquals("com.cn", parsed?.tld)
        assertEquals("example", parsed?.registrableLabel)
    }

    @Test
    fun `normalize converts idn to punycode`() {
        val parsed = DomainUtil.normalize("例子.测试")
        assertTrue(parsed?.domain?.startsWith("xn--") == true)
    }

    @Test
    fun `normalize rejects plain hostname`() {
        assertNull(DomainUtil.normalize("localhost"))
    }

    @Test
    fun `split batch handles mixed separators and duplicates`() {
        val domains = DomainUtil.splitBatch("a.com b.com\nc.com, a.com\n\n")
        assertEquals(listOf("a.com", "b.com", "c.com"), domains)
    }

    @Test
    fun `parse verisign style text`() {
        val text = """
            Domain Name: EXAMPLE.COM
            Registrar: RESERVED-Internet Assigned Numbers Authority
            Creation Date: 1995-08-14T04:00:00Z
            Registry Expiry Date: 2025-08-13T04:00:00Z
            Updated Date: 2024-08-14T07:01:38Z
            Domain Status: clientDeleteProhibited https://icann.org/epp#clientDeleteProhibited
            Name Server: A.IANA-SERVERS.NET
            Name Server: B.IANA-SERVERS.NET
        """.trimIndent()

        val snapshot = WhoisTextParser.parse(text)

        assertEquals("RESERVED-Internet Assigned Numbers Authority", snapshot.registrarName)
        assertEquals("1995-08-14T04:00:00Z", snapshot.registered)
        assertEquals("2025-08-13T04:00:00Z", snapshot.expires)
        assertEquals("2024-08-14T07:01:38Z", snapshot.updated)
        assertEquals(listOf("clientDeleteProhibited"), snapshot.statuses)
        assertEquals(listOf("a.iana-servers.net", "b.iana-servers.net"), snapshot.nameServers)
    }

    @Test
    fun `registrar text overrides registry registrar fields`() {
        val registry = """
            Registrar: Example Registrar Inc.
            Creation Date: 2020-01-01T00:00:00Z
        """.trimIndent()
        val registrar = """
            Registrar: Example Registrar Inc.
            Registrar IANA ID: 376
            Registrar Abuse Contact Email: abuse@example.com
        """.trimIndent()

        val snapshot = WhoisTextParser.parse(registry, registrar)

        assertEquals("376", snapshot.registrarIanaId)
        assertEquals("abuse@example.com", snapshot.abuseEmail)
        assertEquals("2020-01-01T00:00:00Z", snapshot.registered)
    }

    @Test
    fun `detect not found and rate limited text`() {
        assertTrue(WhoisTextParser.isNotFound("No match for \"NOT-EXIST.COM\"."))
        assertTrue(WhoisTextParser.isRateLimited("Query rate limit exceeded, try again later"))
    }

    @Test
    fun `extract referral server`() {
        val text = """
            Registrar WHOIS Server: whois.example-registrar.com
            ReferralServer: whois://whois.other.net
        """.trimIndent()
        assertEquals("whois.example-registrar.com", WhoisTextParser.extractReferral(text))
    }
}