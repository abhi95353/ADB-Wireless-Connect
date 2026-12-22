package com.adb.wireless.connect.adb

import java.time.Duration

class AdbClient(
    val executable: String,
    private val executor: AdbCommandRunner = AdbExecutor(),
    private val sleeper: (Long) -> Unit = { millis -> Thread.sleep(millis) },
) {
    fun version(): AdbResult =
        executor.execute(AdbCommand.version(executable), VERSION_TIMEOUT)

    fun devices(): List<AdbDevice> {
        val result = executor.execute(AdbCommand.devices(executable), DEVICES_TIMEOUT)
        if (result.timedOut) {
            throw AdbException("Timed out while listing ADB devices.")
        }
        return AdbDevicesParser.parse(result.combinedOutput)
    }

    fun enableTcpip(serial: String?, port: Int = AdbDevice.DEFAULT_TCPIP_PORT): AdbResult =
        executor.execute(AdbCommand.tcpip(executable, serial, port), TCPIP_TIMEOUT)

    fun connect(ip: String, port: Int = AdbDevice.DEFAULT_TCPIP_PORT): AdbResult =
        executor.execute(AdbCommand.connect(executable, ip, port), CONNECT_TIMEOUT)

    fun detectDeviceWifiIp(serial: String): String? {
        val routeResult = runCatching {
            executor.execute(AdbCommand.ipRoute(executable, serial), SHELL_TIMEOUT)
        }.getOrNull()
        if (routeResult != null && !routeResult.timedOut) {
            DeviceIpParser.parseIpRoute(routeResult.combinedOutput)?.let { return it }
        }

        val addrResult = runCatching {
            executor.execute(AdbCommand.wlan0Addr(executable, serial), SHELL_TIMEOUT)
        }.getOrNull()
        if (addrResult != null && !addrResult.timedOut) {
            DeviceIpParser.parseIpAddr(addrResult.combinedOutput)?.let { return it }
        }

        return null
    }

    fun waitForUsbDevice(serial: String, attempts: Int = 10, delayMs: Long = 400): Boolean {
        repeat(attempts) { index ->
            val match = devices().firstOrNull { it.serial == serial }
            if (match?.isReady == true) {
                return true
            }
            if (index < attempts - 1) {
                sleeper(delayMs)
            }
        }
        return false
    }

    fun waitForWirelessDevice(
        ip: String,
        port: Int = AdbDevice.DEFAULT_TCPIP_PORT,
        attempts: Int = 10,
        delayMs: Long = 500,
    ): Boolean {
        repeat(attempts) { index ->
            if (AdbOutputValidator.isWirelessReady(devices(), ip, port)) {
                return true
            }
            if (index < attempts - 1) {
                sleeper(delayMs)
            }
        }
        return false
    }

    fun connectWirelessly(
        ip: String,
        usbSerial: String?,
        skipTcpip: Boolean,
        port: Int = AdbDevice.DEFAULT_TCPIP_PORT,
        onProgress: (String, Double) -> Unit = { _, _ -> },
    ): WirelessConnectOutcome {
        val existing = devices()
        if (AdbOutputValidator.isWirelessReady(existing, ip, port)) {
            return WirelessConnectOutcome.Success(
                ip = ip,
                alreadyConnected = true,
                message = "Already connected to ${AdbDevice.serialFor(ip, port)}.",
            )
        }

        if (!skipTcpip) {
            onProgress("Enabling TCP/IP mode on device...", 0.25)
            val tcpip = enableTcpip(usbSerial, port)
            if (!AdbOutputValidator.isTcpipSuccess(tcpip, port)) {
                return WirelessConnectOutcome.Failure(
                    "Failed to enable TCP/IP mode.\n\n${tcpip.combinedOutput.ifBlank { "adb tcpip exited with code ${tcpip.exitCode}" }}",
                )
            }

            onProgress("Waiting for the device to restart in TCP/IP mode...", 0.45)
            sleeper(TCPIP_SETTLE_MS)
            if (usbSerial != null) {
                waitForUsbDevice(usbSerial)
            } else {
                sleeper(TCPIP_SETTLE_MS)
            }
        }

        var lastConnect: AdbResult? = null
        repeat(CONNECT_ATTEMPTS) { attempt ->
            onProgress("Connecting to $ip:$port (attempt ${attempt + 1}/$CONNECT_ATTEMPTS)...", 0.6 + attempt * 0.1)
            val connectResult = connect(ip, port)
            lastConnect = connectResult
            if (AdbOutputValidator.isConnectSuccess(connectResult, ip, port) &&
                waitForWirelessDevice(ip, port, attempts = 6, delayMs = 400)
            ) {
                return WirelessConnectOutcome.Success(
                    ip = ip,
                    alreadyConnected = connectResult.combinedOutput.contains("already connected", ignoreCase = true),
                    message = connectResult.combinedOutput,
                )
            }
            if (attempt < CONNECT_ATTEMPTS - 1) {
                sleeper(CONNECT_RETRY_MS)
            }
        }

        val details = lastConnect?.combinedOutput.orEmpty().ifBlank { "No response from adb connect." }
        return WirelessConnectOutcome.Failure(
            "Could not confirm a wireless ADB connection to ${AdbDevice.serialFor(ip, port)}.\n\n$details",
        )
    }

    companion object {
        val VERSION_TIMEOUT: Duration = Duration.ofSeconds(8)
        val DEVICES_TIMEOUT: Duration = Duration.ofSeconds(10)
        val TCPIP_TIMEOUT: Duration = Duration.ofSeconds(15)
        val CONNECT_TIMEOUT: Duration = Duration.ofSeconds(20)
        val SHELL_TIMEOUT: Duration = Duration.ofSeconds(8)
        const val TCPIP_SETTLE_MS: Long = 1_500
        const val CONNECT_ATTEMPTS: Int = 3
        const val CONNECT_RETRY_MS: Long = 800
    }
}

class AdbException(message: String) : RuntimeException(message)

sealed class WirelessConnectOutcome {
    data class Success(
        val ip: String,
        val alreadyConnected: Boolean,
        val message: String,
    ) : WirelessConnectOutcome()

    data class Failure(val message: String) : WirelessConnectOutcome()
}
