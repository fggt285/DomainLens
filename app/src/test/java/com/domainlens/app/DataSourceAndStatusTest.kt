package com.domainlens.app

import com.domainlens.app.data.source.DataSourceCatalog
import com.domainlens.app.data.source.DataSourceProvider
import com.domainlens.app.util.DomainStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 数据源解析与状态翻译的纯 JVM 单测。
 */
class DataSourceAndStatusTest {

    private fun catalog() = DataSourceCatalog(
        listOf(
            DataSourceProvider(
                id = "auto",
                name = "自动",
                endpoints = mapOf("*" to "https://rdap.org/domain")
            ),
            DataSourceProvider(
                id = "verisign",
                name = "Verisign",
                endpoints = mapOf("com" to "https://rdap.verisign.com/com/v1")
            ),
            DataSourceProvider(
                id = "custom",
                name = "自定义",
                supportsCustomEndpoint = true
            )
        )
    )

    @Test
    fun `auto provider builds bootstrap url`() {
        val resolved = catalog().resolve("auto", "", "example.com", "com")
        assertEquals("https://rdap.org/domain/example.com", resolved.url)
        assertEquals(false, resolved.fellBack)
    }

    @Test
    fun `selected provider uses tld endpoint`() {
        val resolved = catalog().resolve("verisign", "", "example.com", "com")
        assertEquals("https://rdap.verisign.com/com/v1/example.com", resolved.url)
        assertEquals("verisign", resolved.providerId)
    }

    @Test
    fun `unsupported tld falls back to auto with note`() {
        val resolved = catalog().resolve("verisign", "", "example.org", "org")
        assertEquals("https://rdap.org/domain/example.org", resolved.url)
        assertTrue(resolved.fellBack)
        assertTrue(resolved.note?.contains("不覆盖") == true)
    }

    @Test
    fun `custom endpoint supports domain placeholder`() {
        val resolved = catalog().resolve("custom", "https://rdap.example.net/{domain}", "example.com", "com")
        assertEquals("https://rdap.example.net/example.com", resolved.url)
        assertEquals(false, resolved.fellBack)
    }

    @Test
    fun `blank custom endpoint falls back`() {
        val resolved = catalog().resolve("custom", "   ", "example.com", "com")
        assertTrue(resolved.fellBack)
        assertEquals("auto", resolved.providerId)
    }

    @Test
    fun `unknown provider id uses auto`() {
        val resolved = catalog().resolve("not-exist", "", "example.com", "com")
        assertEquals("https://rdap.org/domain/example.com", resolved.url)
        assertEquals(false, resolved.fellBack)
    }

    @Test
    fun `status translation covers client and server locks`() {
        assertEquals("客户端禁止转移（防未授权转出）", DomainStatus.zh("clientTransferProhibited"))
        assertEquals("注册局暂停解析", DomainStatus.zh("serverHold"))
        assertEquals("未激活（无 NS 记录，无法解析）", DomainStatus.zh("inactive"))
    }

    @Test
    fun `status translation tolerates spacing case`() {
        assertEquals("客户端禁止转移（防未授权转出）", DomainStatus.zh("client transfer prohibited"))
        assertEquals("正常", DomainStatus.zh("OK"))
    }

    @Test
    fun `unknown status returns null and marked raw`() {
        assertNull(DomainStatus.zh("someRegistryOnlyStatus"))
        assertEquals("someRegistryOnlyStatus（未收录释义）", DomainStatus.zhOrRaw("someRegistryOnlyStatus"))
    }
}