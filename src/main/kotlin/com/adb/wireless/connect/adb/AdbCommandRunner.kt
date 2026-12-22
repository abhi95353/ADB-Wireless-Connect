package com.adb.wireless.connect.adb

import java.time.Duration

fun interface AdbCommandRunner {
    fun execute(command: AdbCommand, timeout: Duration): AdbResult
}
