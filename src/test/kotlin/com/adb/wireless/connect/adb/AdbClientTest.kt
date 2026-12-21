package com.adb.wireless.connect.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration

class AdbClientTest {

    @Test
    fun skipsTcpipWhenWirelessEndpointIsAlreadyConnected() {
        val executor = ScriptedExecutor(
            devicesOutputs = mutableListOf(
                devices("192.168.1.105:5555\tdevice"),
            ),
        )
        val client = AdbClient("adb", executor, sleeper = {})

        val outcome = client.connectWirelessly(ip = "192.168.1.105", usbSerial = "R58M123ABC", skipTcpip = false)

        assertTrue(outcome is WirelessConnectOutcome.Success)
        assertTrue((outcome as WirelessConnectOutcome.Success).alreadyConnected)
        assertEquals(listOf("devices"), executor.commands)
    }

    @Test
    fun targetsSelectedSerialAndRetriesUntilWirelessDeviceIsReady() {
        val executor = ScriptedExecutor(
            devicesOutputs = mutableListOf(
                devices("R58M123ABC\tdevice"),
                devices("R58M123ABC\tdevice"),
                devices("R58M123ABC\tdevice", "192.168.1.105:5555\toffline"),
                devices("R58M123ABC\tdevice", "192.168.1.105:5555\tdevice"),
            ),
            tcpipOutput = "restarting in TCP mode port: 5555",
            connectOutput = "connected to 192.168.1.105:5555",
        )
        val client = AdbClient("adb", executor, sleeper = {})

        val outcome = client.connectWirelessly(ip = "192.168.1.105", usbSerial = "R58M123ABC", skipTcpip = false)

        assertTrue(outcome is WirelessConnectOutcome.Success)
        assertTrue(executor.commands.contains("tcpip"))
        assertEquals("R58M123ABC", executor.tcpipSerial)
        assertTrue(executor.commands.contains("connect"))
    }

    @Test
    fun failsWhenConnectExitsZeroButOutputReportsFailure() {
        val executor = ScriptedExecutor(
            devicesOutputs = mutableListOf(
                devices(),
                devices(),
                devices(),
                devices(),
            ),
            connectOutput = "failed to connect to 192.168.1.105:5555",
        )
        val client = AdbClient("adb", executor, sleeper = {})

        val outcome = client.connectWirelessly(ip = "192.168.1.105", usbSerial = null, skipTcpip = true)

        assertTrue(outcome is WirelessConnectOutcome.Failure)
        assertTrue((outcome as WirelessConnectOutcome.Failure).message.contains("failed to connect"))
    }

    private fun devices(vararg rows: String): String {
        return buildString {
            appendLine("List of devices attached")
            rows.forEach { appendLine(it) }
        }
    }

    private class ScriptedExecutor(
        private val devicesOutputs: MutableList<String>,
        private val tcpipOutput: String = "",
        private val connectOutput: String = "",
    ) : AdbCommandRunner {
        val commands = mutableListOf<String>()
        var tcpipSerial: String? = null

        override fun execute(command: AdbCommand, timeout: Duration): AdbResult {
            val verb = command.arguments.first()
            commands += verb
            val output = when (verb) {
                "devices" -> if (devicesOutputs.isEmpty()) devicesEmpty() else devicesOutputs.removeAt(0)
                "tcpip" -> {
                    tcpipSerial = command.serial
                    tcpipOutput
                }
                "connect" -> connectOutput
                else -> ""
            }
            return AdbResult(command, exitCode = 0, stdout = output, stderr = "")
        }

        private fun devicesEmpty(): String = "List of devices attached\n"
    }
}
