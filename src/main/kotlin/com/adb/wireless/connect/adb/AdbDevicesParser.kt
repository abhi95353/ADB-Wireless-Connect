package com.adb.wireless.connect.adb

object AdbDevicesParser {
    fun parse(output: String): List<AdbDevice> {
        return output.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .filterNot { isIgnorableLine(it) }
            .mapNotNull(::parseLine)
            .toList()
    }

    fun usbReadyDevices(devices: List<AdbDevice>): List<AdbDevice> =
        devices.filter { it.isUsb && it.isReady }

    fun usbProblemDevices(devices: List<AdbDevice>): List<AdbDevice> =
        devices.filter { it.isUsb && !it.isReady }

    fun wirelessReadyDevices(devices: List<AdbDevice>): List<AdbDevice> =
        devices.filter { it.isWireless && it.isReady }

    fun findWireless(devices: List<AdbDevice>, ip: String, port: Int = AdbDevice.DEFAULT_TCPIP_PORT): AdbDevice? {
        val serial = AdbDevice.serialFor(ip, port)
        return devices.firstOrNull { it.serial.equals(serial, ignoreCase = true) }
    }

    private fun isIgnorableLine(line: String): Boolean {
        val lower = line.lowercase()
        return lower.startsWith("list of devices") ||
            lower.startsWith("* daemon") ||
            lower.startsWith("adb server")
    }

    private fun parseLine(line: String): AdbDevice? {
        val parts = line.split(WHITESPACE)
        if (parts.size < 2) {
            return null
        }
        val serial = parts[0]
        val state = parts[1]
        if (serial.isBlank() || state.isBlank()) {
            return null
        }
        val details = parts.drop(2).joinToString(" ")
        return AdbDevice(serial = serial, state = state, details = details)
    }

    private val WHITESPACE = Regex("\\s+")
}
