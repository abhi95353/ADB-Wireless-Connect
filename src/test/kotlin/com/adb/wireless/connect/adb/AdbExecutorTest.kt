package com.adb.wireless.connect.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.time.Duration

class AdbExecutorTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun executesBinaryWhosePathContainsSpaces() {
        assumeFalse(HostOs.current() == HostOs.WINDOWS)

        val dir = temporaryFolder.newFolder("Android Studio", "platform tools")
        val script = dir.toPath().resolve("adb")
        Files.writeString(
            script,
            """
            #!/bin/sh
            printf 'args:%s\n' "$*"
            """.trimIndent() + "\n",
        )
        script.toFile().setExecutable(true)

        val command = AdbCommand.tcpip(script.toAbsolutePath().toString(), serial = "R58M123ABC")
        val result = AdbExecutor().execute(command, Duration.ofSeconds(5))

        assertEquals(result.combinedOutput, 0, result.exitCode)
        assertTrue(result.stdout.contains("args:-s R58M123ABC tcpip 5555"))
        assertTrue(!result.timedOut)
    }

    @Test
    fun timesOutLongRunningCommands() {
        assumeFalse(HostOs.current() == HostOs.WINDOWS)

        val dir = temporaryFolder.newFolder("slow adb")
        val script = dir.toPath().resolve("adb")
        Files.writeString(
            script,
            """
            #!/bin/sh
            sleep 10
            """.trimIndent() + "\n",
        )
        script.toFile().setExecutable(true)

        val result = AdbExecutor().execute(
            AdbCommand.devices(script.toAbsolutePath().toString()),
            Duration.ofMillis(400),
        )

        assertTrue(result.timedOut)
        assertEquals(-1, result.exitCode)
    }
}
