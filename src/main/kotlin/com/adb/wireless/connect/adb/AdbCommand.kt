package com.adb.wireless.connect.adb

data class AdbCommand(
    val executable: String,
    val arguments: List<String>,
    val serial: String? = null,
) {
    fun toProcessArgs(): List<String> {
        val args = ArrayList<String>(arguments.size + 3)
        args += executable
        if (!serial.isNullOrBlank()) {
            args += "-s"
            args += serial
        }
        args += arguments
        return args
    }

    fun describe(): String = toProcessArgs().joinToString(" ") { arg ->
        if (arg.any { it.isWhitespace() }) "\"$arg\"" else arg
    }

    companion object {
        fun version(executable: String): AdbCommand =
            AdbCommand(executable, listOf("version"))

        fun devices(executable: String): AdbCommand =
            AdbCommand(executable, listOf("devices"))

        fun tcpip(executable: String, serial: String?, port: Int = AdbDevice.DEFAULT_TCPIP_PORT): AdbCommand =
            AdbCommand(executable, listOf("tcpip", port.toString()), serial)

        fun connect(executable: String, ip: String, port: Int = AdbDevice.DEFAULT_TCPIP_PORT): AdbCommand =
            AdbCommand(executable, listOf("connect", AdbDevice.serialFor(ip, port)))

        fun ipRoute(executable: String, serial: String): AdbCommand =
            AdbCommand(executable, listOf("shell", "ip", "route"), serial)

        fun wlan0Addr(executable: String, serial: String): AdbCommand =
            AdbCommand(executable, listOf("shell", "ip", "-f", "inet", "addr", "show", "wlan0"), serial)
    }
}
