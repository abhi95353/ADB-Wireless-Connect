package com.adb.wireless.connect.adb

import java.io.IOException
import java.time.Duration
import java.util.concurrent.TimeUnit

class AdbExecutor(
    private val processStarter: ProcessStarter = ProcessStarter { args ->
        ProcessBuilder(args)
            .redirectErrorStream(false)
            .start()
    },
) : AdbCommandRunner {
    fun interface ProcessStarter {
        fun start(args: List<String>): Process
    }

    override fun execute(command: AdbCommand, timeout: Duration): AdbResult {
        val process = try {
            processStarter.start(command.toProcessArgs())
        } catch (ex: IOException) {
            return AdbResult(
                command = command,
                exitCode = -1,
                stdout = "",
                stderr = ex.message ?: "Failed to start ${command.executable}",
            )
        }

        val stdout = StreamCollector(process.inputStream)
        val stderr = StreamCollector(process.errorStream)
        stdout.start()
        stderr.start()

        val finished = try {
            process.waitFor(timeout.toMillis().coerceAtLeast(1), TimeUnit.MILLISECONDS)
        } catch (ex: InterruptedException) {
            process.destroyForcibly()
            Thread.currentThread().interrupt()
            stdout.joinQuietly()
            stderr.joinQuietly()
            throw ex
        }

        if (!finished) {
            process.destroyForcibly()
            process.waitFor(2, TimeUnit.SECONDS)
            stdout.joinQuietly()
            stderr.joinQuietly()
            return AdbResult(
                command = command,
                exitCode = -1,
                stdout = stdout.text(),
                stderr = stderr.text().ifBlank { "Timed out after ${timeout.seconds}s: ${command.describe()}" },
                timedOut = true,
            )
        }

        stdout.joinQuietly()
        stderr.joinQuietly()
        return AdbResult(
            command = command,
            exitCode = process.exitValue(),
            stdout = stdout.text(),
            stderr = stderr.text(),
        )
    }

    private class StreamCollector(private val stream: java.io.InputStream) {
        private val buffer = StringBuilder()
        private val thread = Thread({
            stream.bufferedReader().use { reader ->
                buffer.append(reader.readText())
            }
        }, "adb-stream-reader").apply { isDaemon = true }

        fun start() = thread.start()

        fun joinQuietly() {
            try {
                thread.join(2_000)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
            }
        }

        fun text(): String = buffer.toString()
    }
}
