package com.adb.wireless.connect.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AdbCommandTest {

    @Test
    fun buildsTcpipCommandWithSerialWithoutJoiningArguments() {
        val command = AdbCommand.tcpip(
            executable = "/Applications/Android Studio.app/Contents/sdk/platform-tools/adb",
            serial = "R58M123ABC",
        )

        assertEquals(
            listOf(
                "/Applications/Android Studio.app/Contents/sdk/platform-tools/adb",
                "-s",
                "R58M123ABC",
                "tcpip",
                "5555",
            ),
            command.toProcessArgs(),
        )
    }

    @Test
    fun keepsWindowsPathWithSpacesAsASingleArgument() {
        val executable = "C:\\Program Files\\Android\\Sdk\\platform-tools\\adb.exe"
        val command = AdbCommand.connect(executable, "192.168.1.105")

        val args = command.toProcessArgs()
        assertEquals(executable, args[0])
        assertEquals(listOf(executable, "connect", "192.168.1.105:5555"), args)
        assertFalse(args[0].contains("connect"))
    }

    @Test
    fun omitsSerialSelectorWhenNoDeviceIsSelected() {
        val command = AdbCommand.tcpip("adb", serial = null)
        assertEquals(listOf("adb", "tcpip", "5555"), command.toProcessArgs())
    }
}
