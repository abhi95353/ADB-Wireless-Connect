package com.adb.wireless.connect.adb

data class AdbDevice(
    val serial: String,
    val state: String,
    val details: String = "",
) {
    val isReady: Boolean
        get() = state.equals("device", ignoreCase = true)

    val isUnauthorized: Boolean
        get() = state.equals("unauthorized", ignoreCase = true)

    val isOffline: Boolean
        get() = state.equals("offline", ignoreCase = true)

    val isEmulator: Boolean
        get() = serial.startsWith("emulator-", ignoreCase = true)

    val isWireless: Boolean
        get() = serial.contains(':') ||
            serial.contains("_adb-tls-", ignoreCase = true) ||
            serial.contains('.')

    val isUsb: Boolean
        get() = !isEmulator && !isWireless

    companion object {
        const val DEFAULT_TCPIP_PORT: Int = 5555

        fun serialFor(ip: String, port: Int = DEFAULT_TCPIP_PORT): String = "$ip:$port"
    }
}
