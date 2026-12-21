package com.adb.wireless.connect.adb

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdbOutputValidatorTest {

    @Test
    fun acceptsTcpipRestartMessageEvenWhenExitCodeIsZeroOnFailureLikeOutput() {
        val success = result(stdout = "restarting in TCP mode port: 5555")
        assertTrue(AdbOutputValidator.isTcpipSuccess(success))

        val silentFailure = result(stdout = "error: no devices/emulators found")
        assertFalse(AdbOutputValidator.isTcpipSuccess(silentFailure))

        val multiple = result(stderr = "error: more than one device/emulator")
        assertFalse(AdbOutputValidator.isTcpipSuccess(multiple))
    }

    @Test
    fun requiresConnectOutputToNameTheEndpoint() {
        val connected = result(stdout = "connected to 192.168.1.105:5555")
        assertTrue(AdbOutputValidator.isConnectSuccess(connected, "192.168.1.105"))

        val already = result(stdout = "already connected to 192.168.1.105:5555")
        assertTrue(AdbOutputValidator.isConnectSuccess(already, "192.168.1.105"))

        val failed = result(stdout = "failed to connect to 192.168.1.105:5555")
        assertFalse(AdbOutputValidator.isConnectSuccess(failed, "192.168.1.105"))

        val wrongHost = result(stdout = "connected to 10.0.0.8:5555")
        assertFalse(AdbOutputValidator.isConnectSuccess(wrongHost, "192.168.1.105"))
    }

    @Test
    fun confirmsWirelessDeviceIsReadyInDeviceList() {
        val ready = listOf(AdbDevice("192.168.1.105:5555", "device"))
        val offline = listOf(AdbDevice("192.168.1.105:5555", "offline"))

        assertTrue(AdbOutputValidator.isWirelessReady(ready, "192.168.1.105"))
        assertFalse(AdbOutputValidator.isWirelessReady(offline, "192.168.1.105"))
        assertFalse(AdbOutputValidator.isWirelessReady(emptyList(), "192.168.1.105"))
    }

    private fun result(
        stdout: String = "",
        stderr: String = "",
        exitCode: Int = 0,
        timedOut: Boolean = false,
    ): AdbResult {
        return AdbResult(
            command = AdbCommand.devices("adb"),
            exitCode = exitCode,
            stdout = stdout,
            stderr = stderr,
            timedOut = timedOut,
        )
    }
}
