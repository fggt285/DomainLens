package com.domainlens.app

import com.domainlens.app.data.scan.BlocklistParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 公开黑名单解析与匹配的纯逻辑单测（哈希 + 后缀匹配 + 多种真实格式）。
 */
class BlocklistParserTest {

    @Test
    fun `parses plain domain list and matches exact`() {
        val hashes = BlocklistParser.parse("bad.example\nphish.test\n")
        assertTrue(BlocklistParser.match(hashes, "bad.example"))
        assertTrue(BlocklistParser.match(hashes, "phish.test"))
        assertFalse(BlocklistParser.match(hashes, "good.example"))
    }

    @Test
    fun `parses hosts style entries`() {
        val hashes = BlocklistParser.parse("0.0.0.0 tracker.example\n127.0.0.1 malware.test\n")
        assertTrue(BlocklistParser.match(hashes, "tracker.example"))
        assertTrue(BlocklistParser.match(hashes, "malware.test"))
    }

    @Test
    fun `skips csv header and comments`() {
        val text = """
            value,decay_sore,value_type,event_id,event_info
            getcoronavirusalert.com
            # comment line
            not a domain line
        """.trimIndent()
        val hashes = BlocklistParser.parse(text)
        assertTrue(BlocklistParser.match(hashes, "getcoronavirusalert.com"))
        assertEquals(1, hashes.size)
    }

    @Test
    fun `subdomain matches listed parent domain`() {
        val hashes = BlocklistParser.parse("evil.example\n")
        assertTrue(BlocklistParser.match(hashes, "www.evil.example"))
        assertTrue(BlocklistParser.match(hashes, "a.b.evil.example"))
        assertFalse(BlocklistParser.match(hashes, "notevil.example"))
    }

    @Test
    fun `case and trailing dot are normalized`() {
        val hashes = BlocklistParser.parse("Bad.Example.\n")
        assertTrue(BlocklistParser.match(hashes, "BAD.EXAMPLE."))
    }

    @Test
    fun `max entries limits parsed size`() {
        val text = (1..100).joinToString("\n") { "d$it.example" }
        val hashes = BlocklistParser.parse(text, maxEntries = 10)
        assertEquals(10, hashes.size)
    }

    @Test
    fun `empty input produces empty array`() {
        assertEquals(0, BlocklistParser.parse("").size)
        assertFalse(BlocklistParser.match(BlocklistParser.parse(""), "example.com"))
    }

    @Test
    fun `candidates cover suffix chain`() {
        assertEquals(
            listOf("www.a.example.com", "a.example.com", "example.com"),
            BlocklistParser.candidates("www.a.example.com")
        )
    }
}