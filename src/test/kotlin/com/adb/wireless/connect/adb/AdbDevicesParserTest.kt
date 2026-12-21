package com.adb.wireless.connect.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbDevicesParserTest {

    @Test
    fun parsesReadyUsbEmulatorAndWirelessDevices() {
        val output = """
            List of devices attached
            R58M123ABC	device
            emulator-5554	device
            192.168.1.105:5555	device
            ZX1G22	unauthorized
            OFFLINE1	offline

        """.trimIndent()

        val devices = AdbDevicesParser.parse(output)

        assertEquals(5, devices.size)
        assertEquals(listOf("R58M123ABC"), AdbDevicesParser.usbReadyDevices(devices).map { it.serial })
        assertEquals(listOf("ZX1G22", "OFFLINE1"), AdbDevicesParser.usbProblemDevices(devices).map { it.serial })
        assertEquals(listOf("192.168.1.105:5555"), AdbDevicesParser.wirelessReadyDevices(devices).map { it.serial })
        assertTrue(devices.first { it.serial == "emulator-5554" }.isEmulator)
        assertFalse(devices.first { it.serial == "emulator-5554" }.isUsb)
    }

    @Test
    fun ignoresDaemonStartupLinesAndBlankRows() {
        val output = """
            * daemon not running; starting now at tcp:5037
            * daemon started successfully
            List of devices attached
            
            R58M123ABC             device usb:1-1 product:pixel model:Pixel_6 device:oriole transport_id:1
        """.trimIndent()

        val devices = AdbDevicesParser.parse(output)

        assertEquals(1, devices.size)
        assertEquals("R58M123ABC", devices[0].serial)
        assertEquals("device", devices[0].state)
        assertTrue(devices[0].details.contains("model:Pixel_6"))
        assertTrue(devices[0].isUsb)
        assertTrue(devices[0].isReady)
    }

    @Test
    fun treatsTlsWirelessSerialsAsWireless() {
        val output = """
            List of devices attached
            adb-28071FDH200789-0gJqXY._adb-tls-connect._tcp	device
        """.trimIndent()

        val devices = AdbDevicesParser.parse(output)

        assertEquals(1, devices.size)
        assertTrue(devices[0].isWireless)
        assertFalse(devices[0].isUsb)
        assertTrue(AdbDevicesParser.usbReadyDevices(devices).isEmpty())
    }

    @Test
    fun findsWirelessEndpointByIpAndPort() {
        val devices = AdbDevicesParser.parse(
            """
            List of devices attached
            10.0.0.8:5555	device
            """.trimIndent(),
        )

        val match = AdbDevicesParser.findWireless(devices, "10.0.0.8")
        assertEquals("10.0.0.8:5555", match?.serial)
        assertTrue(match?.isReady == true)
        assertNull(AdbDevicesParser.findWireless(devices, "10.0.0.9"))
    }
}
