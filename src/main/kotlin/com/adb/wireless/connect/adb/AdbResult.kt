package com.adb.wireless.connect.adb

data class AdbResult(
    val command: AdbCommand,
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val timedOut: Boolean = false,
) {
    val combinedOutput: String
        get() = listOf(stdout, stderr)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")

    val succeeded: Boolean
        get() = !timedOut && exitCode == 0
}
