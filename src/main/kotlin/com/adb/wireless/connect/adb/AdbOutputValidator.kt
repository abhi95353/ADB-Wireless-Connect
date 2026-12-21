package com.adb.wireless.connect.adb

object AdbOutputValidator {
    fun isTcpipSuccess(result: AdbResult, port: Int = AdbDevice.DEFAULT_TCPIP_PORT): Boolean {
        if (result.timedOut) {
            return false
        }
        val output = result.combinedOutput.lowercase()
        if (containsFailureMarker(output)) {
            return false
        }
        return output.contains("restarting in tcp mode port: $port")
    }

    fun isConnectSuccess(result: AdbResult, ip: String, port: Int = AdbDevice.DEFAULT_TCPIP_PORT): Boolean {
        if (result.timedOut) {
            return false
        }
        val output = result.combinedOutput.lowercase()
        if (containsFailureMarker(output) || output.contains("failed to connect") || output.contains("unable to connect")) {
            return false
        }
        val endpoint = AdbDevice.serialFor(ip, port).lowercase()
        return output.contains("connected to $endpoint") || output.contains("already connected to $endpoint")
    }

    fun isWirelessReady(devices: List<AdbDevice>, ip: String, port: Int = AdbDevice.DEFAULT_TCPIP_PORT): Boolean {
        val device = AdbDevicesParser.findWireless(devices, ip, port)
        return device?.isReady == true
    }

    fun containsFailureMarker(output: String): Boolean {
        val lower = output.lowercase()
        return FAILURE_MARKERS.any { lower.contains(it) }
    }

    private val FAILURE_MARKERS = listOf(
        "error:",
        "failed",
        "cannot",
        "unable to",
        "no devices",
        "more than one device",
        "device unauthorized",
        "device offline",
        "connection refused",
        "timed out",
    )
}
