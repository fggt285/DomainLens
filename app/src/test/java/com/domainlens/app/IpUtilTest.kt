package com.domainlens.app

import com.domainlens.app.util.IpUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** IP 输入校验：IPv4 / IPv6 都要拦住乱填 */
class IpUtilTest {

    @Test
    fun `valid v4`() {
        assertTrue(IpUtil.isValid("8.8.8.8"))
        assertTrue(IpUtil.isValid("192.168.1.1"))
    }

    @Test
    fun `invalid v4`() {
        assertFalse(IpUtil.isValid("256.1.1.1"))
        assertFalse(IpUtil.isValid("1.2.3"))
        assertFalse(IpUtil.isValid("example.com"))
        assertFalse(IpUtil.isValid("01.2.3.4"))
    }

    @Test
    fun `v6 compressed and full`() {
        assertTrue(IpUtil.isValid("2001:db8::1"))
        assertTrue(IpUtil.isValid("::1"))
        assertTrue(IpUtil.isValid("2001:db8:0:0:0:0:0:1"))
        assertFalse(IpUtil.isValid("2001:db8:::1"))
        assertFalse(IpUtil.isValid("zz::1"))
    }

    @Test
    fun `normalize lowercases v6 only`() {
        assertEquals("2001:db8::1", IpUtil.normalize("2001:DB8::1"))
        assertEquals("8.8.8.8", IpUtil.normalize(" 8.8.8.8 "))
    }
}
