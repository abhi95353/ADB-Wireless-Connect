package com.adb.wireless.connect.adb

object DeviceIpParser {
    private val SRC_IP_REGEX = Regex("""\bsrc\s+(\d{1,3}(?:\.\d{1,3}){3})\b""")
    private val INET_IP_REGEX = Regex("""\binet\s+(\d{1,3}(?:\.\d{1,3}){3})(?:/\d+)?\b""")
    private val WLAN_DEV_REGEX = Regex("""\bdev\s+wlan\w*\b""", RegexOption.IGNORE_CASE)

    fun parseIpRoute(output: String): String? {
        val lines = output.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        // Prefer Wi-Fi interface routes (dev wlan0, wlan1, etc.)
        for (line in lines) {
            if (WLAN_DEV_REGEX.containsMatchIn(line)) {
                extractValidLanIp(SRC_IP_REGEX, line)?.let { return it }
            }
        }

        // Fall back to any non-loopback route with a source IP
        for (line in lines) {
            extractValidLanIp(SRC_IP_REGEX, line)?.let { return it }
        }
        return null
    }

    fun parseIpAddr(output: String): String? {
        for (line in output.lineSequence()) {
            extractValidLanIp(INET_IP_REGEX, line)?.let { return it }
        }
        return null
    }

    private fun extractValidLanIp(regex: Regex, line: String): String? {
        val candidate = regex.find(line)?.groupValues?.getOrNull(1) ?: return null
        if (!IpAddressValidator.isValidIpv4(candidate)) {
            return null
        }
        if (candidate.startsWith("127.") || candidate == "0.0.0.0") {
            return null
        }
        return candidate
    }
}
