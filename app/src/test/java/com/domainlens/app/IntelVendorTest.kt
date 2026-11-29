package com.domainlens.app

import com.domainlens.app.data.intel.IntelConfig
import com.domainlens.app.data.intel.IntelEndpoint
import com.domainlens.app.data.intel.IntelInterpreter
import com.domainlens.app.data.intel.IntelRequest
import com.domainlens.app.data.intel.IntelRequestBuilder
import com.domainlens.app.data.intel.IntelTarget
import com.domainlens.app.model.ScanStatus
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 情报厂商端点模板与响应解释的单测（不依赖网络）。
 */
class IntelVendorTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `template replaces domain and key`() {
        val url = IntelRequest.build(
            "https://api.example.com/lookup?apikey={key}&q={domain}",
            "example.com",
            "secret",
            IntelConfig.AUTH_QUERY
        )
        assertEquals("https://api.example.com/lookup?apikey=secret&q=example.com", url)
    }

    @Test
    fun `query auth appends apikey when template lacks key placeholder`() {
        val url = IntelRequest.build(
            "https://api.example.com/lookup?q={domain}",
            "example.com",
            "secret",
            IntelConfig.AUTH_QUERY
        )
        assertEquals("https://api.example.com/lookup?q=example.com&apikey=secret", url)
    }

    @Test
    fun `header auth keeps key out of url`() {
        val url = IntelRequest.build(
            "https://api.example.com/lookup/{ip}",
            "1.2.3.4",
            "secret",
            IntelConfig.AUTH_HEADER
        )
        assertEquals("https://api.example.com/lookup/1.2.3.4", url)
    }

    @Test
    fun `blank template yields empty`() {
        assertTrue(IntelRequest.build("", "example.com", "k", IntelConfig.AUTH_HEADER).isEmpty())
    }

    @Test
    fun `severity three is malicious`() {
        val result = IntelInterpreter.interpret("""{"data":{"severity":3}}""", json)
        assertEquals(ScanStatus.MALICIOUS, result.status)
    }

    @Test
    fun `score thresholds map correctly`() {
        assertEquals(ScanStatus.MALICIOUS, IntelInterpreter.interpret("""{"score":85}""", json).status)
        assertEquals(ScanStatus.SUSPICIOUS, IntelInterpreter.interpret("""{"score":55}""", json).status)
        assertEquals(ScanStatus.CLEAN, IntelInterpreter.interpret("""{"score":10}""", json).status)
    }

    @Test
    fun `verdict text maps correctly`() {
        assertEquals(ScanStatus.MALICIOUS, IntelInterpreter.interpret("""{"verdict":"phishing"}""", json).status)
        assertEquals(ScanStatus.CLEAN, IntelInterpreter.interpret("""{"judgement":"benign"}""", json).status)
        assertEquals(ScanStatus.SUSPICIOUS, IntelInterpreter.interpret("""{"risk_level":"suspicious"}""", json).status)
    }

    @Test
    fun `nested arrays are walked`() {
        val body = """{"data":{"items":[{"severity":4}]}}"""
        assertEquals(ScanStatus.MALICIOUS, IntelInterpreter.interpret(body, json).status)
    }

    @Test
    fun `unknown fields yield unknown with raw snippet`() {
        val result = IntelInterpreter.interpret("""{"hello":"world"}""", json)
        assertEquals(ScanStatus.UNKNOWN, result.status)
        assertTrue(result.detail?.contains("原始片段") == true)
    }

    @Test
    fun `non json body yields unknown`() {
        val result = IntelInterpreter.interpret("<html>502</html>", json)
        assertEquals(ScanStatus.UNKNOWN, result.status)
    }
}
/**
 * 端点协议清洗与关键字判定：这两处直接对应线上反馈的两个问题
 * （山石端点少写 h、微步 tags 含 Fake 却显示“无结论”）。
 */
class IntelEndpointFixTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `missing h is repaired`() {
        assertEquals(
            "https://api.example.com/q?d={domain}",
            IntelEndpoint.normalize("ttps://api.example.com/q?d={domain}")
        )
        assertEquals(
            "https://api.example.com/q",
            IntelEndpoint.normalize("//api.example.com/q")
        )
        assertEquals(
            "https://api.example.com/q",
            IntelEndpoint.normalize("api.example.com/q")
        )
    }

    @Test
    fun `non http scheme is rejected`() {
        assertTrue(IntelEndpoint.normalize("ftp://api.example.com").isEmpty())
        assertTrue(IntelEndpoint.normalize("file:///etc/passwd").isEmpty())
    }

    @Test
    fun `endpoint without placeholder is flagged`() {
        assertEquals(
            "端点缺少占位符：{ip} 或 {target}",
            IntelEndpoint.problem("https://api.example.com/ip", IntelTarget.IP)
        )
        assertNull(IntelEndpoint.problem("https://api.example.com/ip?q={ip}", IntelTarget.IP))
    }

    @Test
    fun `request builder repairs scheme before request`() {
        val spec = IntelRequestBuilder.build(
            "ttps://api.example.com/lookup?apikey={key}&q={domain}",
            "example.com",
            IntelConfig(key = "secret", auth = IntelConfig.AUTH_QUERY)
        )
        assertEquals("https://api.example.com/lookup?apikey=secret&q=example.com", spec.url)
    }

    @Test
    fun `threatbook fake tag is malicious`() {
        val body = """
            {"data":{"domains":{"qiyueamusic.com.cn":{"severity":"info","judgments":[],
            "tags_classes":[{"tags":["FakeSoftwareDownloader"],"tags_type":"attack_method"}]}}}}
        """.trimIndent()
        val result = IntelInterpreter.interpret(body, json)
        assertEquals(ScanStatus.MALICIOUS, result.status)
        assertTrue(result.summary.contains("Fake"))
        assertTrue(result.detail?.contains("Fake") == true)
    }

    @Test
    fun `negated tag is not malicious`() {
        val result = IntelInterpreter.interpret("""{"tags":["not malicious"]}""", json)
        assertTrue(result.status != ScanStatus.MALICIOUS)
    }

    @Test
    fun `domain value does not trigger keyword guess`() {
        val result = IntelInterpreter.interpret(
            """{"url":"https://fake-shop.example.com/buy"}""",
            json
        )
        assertEquals(ScanStatus.UNKNOWN, result.status)
    }

    @Test
    fun `ip template is not taken from domain template`() {
        val config = IntelConfig(endpoint = "https://api.example.com/domain?q={domain}")
        assertFalse(config.hasTemplateFor(IntelTarget.IP))
        assertTrue(config.hasTemplateFor(IntelTarget.DOMAIN))
    }
}

/** 端点模板按“查域名 / 查 IP”分开配置后的选择逻辑 */
class IntelTemplateTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `domain and ip templates are independent`() {
        val config = IntelConfig(
            endpoint = "https://api.example.com/domain?q={domain}",
            ipEndpoint = "https://api.example.com/ip?q={ip}"
        )
        assertEquals("https://api.example.com/domain?q={domain}", config.templateFor(IntelTarget.DOMAIN))
        assertEquals("https://api.example.com/ip?q={ip}", config.templateFor(IntelTarget.IP))
    }

    @Test
    fun `blank ip template does not fall back to domain template`() {
        val config = IntelConfig(endpoint = "https://api.example.com/domain?q={domain}")
        assertTrue(config.templateFor(IntelTarget.IP).isEmpty())
        assertFalse(config.hasTemplateFor(IntelTarget.IP))
    }

    @Test
    fun `vendor templates are decoded with target`() {
        val raw = """
            {"vendors":[{"id":"v","name":"V","templates":[
              {"id":"d","label":"域名","endpoint":"https://a/{domain}","target":"domain"},
              {"id":"i","label":"IP","endpoint":"https://a/{ip}","target":"ip"}
            ]}]}
        """.trimIndent()
        val vendor = json.decodeFromString<com.domainlens.app.data.intel.IntelVendorFile>(raw).vendors.first()
        assertEquals("https://a/{domain}", vendor.domainTemplate)
        assertEquals("https://a/{ip}", vendor.ipTemplate)
        assertTrue(vendor.hasTemplate())
    }

    @Test
    fun `report channels asset is decodable`() {
        val raw = """
            {"version":1,"channels":[
              {"id":"abusix","name":"Abusix","url":"https://lookup.abusix.com/","kind":"abuse"},
              {"id":"iwf","name":"IWF","url":"https://www.iwf.org.uk/en/uk-report/","kind":"csam"}
            ]}
        """.trimIndent()
        val file = json.decodeFromString<com.domainlens.app.data.report.ReportChannelFile>(raw)
        assertEquals(2, file.channels.size)
        assertEquals("csam", file.channels.last().kind)
    }
}
