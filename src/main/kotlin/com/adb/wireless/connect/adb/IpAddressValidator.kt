package com.adb.wireless.connect.adb

object IpAddressValidator {
    fun normalize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        return trimmed.ifEmpty { null }
    }

    fun isValidIpv4(raw: String?): Boolean {
        val ip = normalize(raw) ?: return false
        val parts = ip.split('.')
        if (parts.size != 4) {
            return false
        }
        return parts.all { part ->
            if (part.isEmpty() || part.length > 3) {
                return@all false
            }
            if (part.length > 1 && part.startsWith('0')) {
                return@all false
            }
            val value = part.toIntOrNull() ?: return@all false
            value in 0..255 && part.all { it.isDigit() }
        }
    }
}
