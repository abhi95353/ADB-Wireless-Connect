package com.adb.wireless.connect.adb

enum class HostOs {
    WINDOWS,
    MACOS,
    LINUX,
    OTHER,
    ;

    val adbFileName: String
        get() = if (this == WINDOWS) "adb.exe" else "adb"

    companion object {
        fun current(osName: String = System.getProperty("os.name").orEmpty()): HostOs {
            val normalized = osName.lowercase()
            return when {
                normalized.contains("win") -> WINDOWS
                normalized.contains("mac") || normalized.contains("darwin") -> MACOS
                normalized.contains("linux") || normalized.contains("nux") -> LINUX
                else -> OTHER
            }
        }
    }
}
