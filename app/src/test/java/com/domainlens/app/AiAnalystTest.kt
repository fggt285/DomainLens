package com.domainlens.app

import com.domainlens.app.data.ai.AiAnalyst
import com.domainlens.app.data.ai.AiOutcome
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** AI 解读的解析逻辑：只验纯函数，不发起网络请求 */
class AiAnalystTest {

    private val analyst = AiAnalyst(Json { ignoreUnknownKeys = true }, OkHttpClient())

    @Test
    fun `reads content from openai compatible body`() {
        val body = """
            {"choices":[{"message":{"role":"assistant","content":"{\"verdict\":\"malicious\",\"reason\":\"仿冒支付页面\"}"}}]}
        """.trimIndent()
        val outcome = analyst.parse(body)
        assertTrue(outcome is AiOutcome.Verdict)
        assertTrue((outcome as AiOutcome.Verdict).malicious)
        assertEquals("仿冒支付页面", outcome.reason)
    }

    @Test
    fun `tolerates fenced json`() {
        val outcome = analyst.interpretContent("```json\n{\"verdict\":\"clean\",\"reason\":\"无可疑迹象\"}\n```")
        assertTrue(outcome is AiOutcome.Verdict)
        assertTrue(!(outcome as AiOutcome.Verdict).malicious)
        assertTrue(!outcome.suspicious)
    }

    @Test
    fun `suspicious verdict is not treated as malicious`() {
        val outcome = analyst.interpretContent("{\"verdict\":\"suspicious\",\"reason\":\"可疑跳转\"}")
        assertTrue(outcome is AiOutcome.Verdict)
        assertTrue(!(outcome as AiOutcome.Verdict).malicious)
        assertTrue(outcome.suspicious)
    }

    @Test
    fun `unparseable content becomes failure`() {
        assertTrue(analyst.interpretContent("我觉得还行") is AiOutcome.Failure)
        assertTrue(analyst.parse("""{"choices":[]}""") is AiOutcome.Failure)
    }

    @Test
    fun `incomplete config is not called`() {
        assertEquals(AiOutcome.NotConfigured, kotlinx.coroutines.runBlocking {
            analyst.analyze(com.domainlens.app.data.ai.AiConfig(), "q")
        })
    }
}
