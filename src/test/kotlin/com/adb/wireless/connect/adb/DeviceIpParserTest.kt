package com.adb.wireless.connect.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeviceIpParserTest {
    @Test
    fun `prefers wlan0 src ip from ip route output`() {
        val output = """
            10.0.0.0/8 dev rmnet_data0 proto kernel scope link src 10.24.18.5
            192.168.1.0/24 dev wlan0 proto kernel scope link src 192.168.1.42
        """.trimIndent()

        assertEquals("192.168.1.42", DeviceIpParser.parseIpRoute(output))
    }

    @Test
    fun `falls back to non-loopback route when wlan0 is absent`() {
        val output = """
            127.0.0.0/8 dev lo scope link src 127.0.0.1
            192.168.50.0/24 dev eth0 proto kernel scope link src 192.168.50.19
        """.trimIndent()

        assertEquals("192.168.50.19", DeviceIpParser.parseIpRoute(output))
    }

    @Test
    fun `parses inet address from ip addr show wlan0`() {
        val output = """
            24: wlan0: <BROADCAST,MULTICAST,UP,LOWER_UP> mtu 1500 qdisc mq state UP group default qlen 3000
                inet 192.168.1.87/24 brd 192.168.1.255 scope global wlan0
                   valid_lft forever preferred_lft forever
        """.trimIndent()

        assertEquals("192.168.1.87", DeviceIpParser.parseIpAddr(output))
    }

    @Test
    fun `returns null when no valid lan ip is present`() {
        assertNull(DeviceIpParser.parseIpRoute("127.0.0.0/8 dev lo src 127.0.0.1"))
        assertNull(DeviceIpParser.parseIpAddr("Device wlan0 does not exist."))
    }
}
