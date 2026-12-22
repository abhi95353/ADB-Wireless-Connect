package com.adb.wireless.connect

import com.adb.wireless.connect.adb.AdbClient
import com.adb.wireless.connect.adb.AdbDevice
import com.adb.wireless.connect.adb.AdbDevicesParser
import com.adb.wireless.connect.adb.AdbPathFinder
import com.adb.wireless.connect.adb.IpAddressValidator
import com.adb.wireless.connect.adb.WirelessConnectOutcome
import com.adb.wireless.connect.settings.AdbPathSettings
import com.adb.wireless.connect.ui.DeviceChooserDialog
import com.adb.wireless.connect.ui.Edt
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages

class WirelessConnectAction : AnAction("Connect Android Device Wirelessly") {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project
        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "Preparing wireless ADB connection...", true) {
            override fun run(indicator: ProgressIndicator) {
                indicator.isIndeterminate = false
                indicator.fraction = 0.05
                indicator.text = "Locating ADB..."

                val pathFinder = AdbPathFinder()
                val settings = AdbPathSettings.getInstance()
                val adbPath = resolveAdbPath(project, pathFinder, settings) ?: return
                indicator.checkCanceled()

                val client = AdbClient(adbPath)
                indicator.text = "Checking ADB..."
                indicator.fraction = 0.15
                val version = client.version()
                if (!version.succeeded) {
                    if (settings.persistedPathOrNull() == adbPath) {
                        Edt.run { settings.adbPath = "" }
                    }
                    showError(
                        project,
                        "ADB could not be started from:\n$adbPath\n\n${version.combinedOutput.ifBlank { "adb version failed." }}",
                        "ADB Unavailable",
                    )
                    return
                }
                Edt.run { settings.adbPath = adbPath }

                indicator.text = "Looking for connected devices..."
                indicator.fraction = 0.3
                val devices = try {
                    client.devices()
                } catch (ex: Exception) {
                    showError(project, "Failed to list ADB devices:\n\n${ex.message}", "Device Detection Failed")
                    return
                }

                val usbReady = AdbDevicesParser.usbReadyDevices(devices)
                val usbProblems = AdbDevicesParser.usbProblemDevices(devices)
                val wirelessReady = AdbDevicesParser.wirelessReadyDevices(devices)

                val selection = Edt.call {
                    chooseConnectionTarget(project, usbReady, usbProblems, wirelessReady)
                } ?: return

                val detectedIp = if (selection.usbSerial != null) {
                    indicator.text = "Detecting device Wi-Fi IP..."
                    indicator.fraction = 0.4
                    client.detectDeviceWifiIp(selection.usbSerial)
                } else {
                    null
                }
                indicator.checkCanceled()

                val ip = Edt.call { promptForIp(project, selection, detectedIp) } ?: return
                indicator.checkCanceled()

                indicator.text = "Connecting to $ip..."
                indicator.fraction = 0.5
                val outcome = try {
                    client.connectWirelessly(
                        ip = ip,
                        usbSerial = selection.usbSerial,
                        skipTcpip = selection.skipTcpip,
                    ) { text, fraction ->
                        indicator.checkCanceled()
                        indicator.text = text
                        indicator.fraction = fraction.coerceIn(0.0, 0.95)
                    }
                } catch (ex: Exception) {
                    WirelessConnectOutcome.Failure(ex.message ?: "Unexpected ADB error")
                }

                indicator.fraction = 1.0
                when (outcome) {
                    is WirelessConnectOutcome.Success -> showInfo(
                        project,
                        buildSuccessMessage(outcome, adbPath),
                        "Connection Successful",
                    )
                    is WirelessConnectOutcome.Failure -> showError(
                        project,
                        buildFailureMessage(outcome.message),
                        "Connection Failed",
                    )
                }
            }
        })
    }

    private fun resolveAdbPath(
        project: Project?,
        pathFinder: AdbPathFinder,
        settings: AdbPathSettings,
    ): String? {
        val discovered = pathFinder.find(
            persistedPath = settings.persistedPathOrNull(),
            projectBasePath = project?.basePath,
        )
        if (discovered != null) {
            return discovered
        }

        val customPath = Edt.call { promptForAdbPath(project) } ?: return null
        val normalized = pathFinder.normalizeUserInput(customPath)
        if (normalized == null || !pathFinder.isValidAdbPath(normalized)) {
            showError(
                project,
                "ADB executable not found at:\n$customPath\n\n" +
                    "Check that the path is complete and that the file exists.",
                "Invalid Path",
            )
            return null
        }

        return pathFinder.find(persistedPath = normalized, projectBasePath = project?.basePath)
    }

    private fun promptForAdbPath(project: Project?): String? {
        Messages.showErrorDialog(
            project,
            "ADB (Android Debug Bridge) was not found.\n\n" +
                "Install the Android SDK platform-tools, or specify the full path to adb.\n" +
                "The path is saved for later IDE sessions.",
            "ADB Not Found",
        )
        return Messages.showInputDialog(
            project,
            "Enter the full path to your ADB executable:\n\n" +
                "Windows: C:\\Users\\YourName\\AppData\\Local\\Android\\Sdk\\platform-tools\\adb.exe\n" +
                "macOS: ~/Library/Android/sdk/platform-tools/adb\n" +
                "Linux: ~/Android/Sdk/platform-tools/adb\n\n" +
                "Leave empty to cancel.",
            "Specify ADB Path",
            Messages.getQuestionIcon(),
        )
    }

    private fun chooseConnectionTarget(
        project: Project?,
        usbReady: List<AdbDevice>,
        usbProblems: List<AdbDevice>,
        wirelessReady: List<AdbDevice>,
    ): ConnectionTarget? {
        if (usbReady.size == 1) {
            return ConnectionTarget(usbSerial = usbReady.first().serial, skipTcpip = false)
        }
        if (usbReady.size > 1) {
            val dialog = DeviceChooserDialog(project, usbReady)
            if (!dialog.showAndGet()) {
                return null
            }
            val selected = dialog.selectedDevice ?: return null
            return ConnectionTarget(usbSerial = selected.serial, skipTcpip = false)
        }

        val problemHint = if (usbProblems.isNotEmpty()) {
            "\n\nUSB devices that are not ready:\n" + usbProblems.joinToString("\n") { DeviceChooserDialog.labelFor(it) } +
                "\nUnlock the phone and accept the USB debugging prompt if needed."
        } else {
            ""
        }
        val wirelessHint = if (wirelessReady.isNotEmpty()) {
            "\n\nAlready connected wireless devices:\n" + wirelessReady.joinToString("\n") { DeviceChooserDialog.labelFor(it) } +
                "\nYou can reconnect by IP without running adb tcpip."
        } else {
            ""
        }

        val proceed = Messages.showYesNoDialog(
            project,
            "No ready USB device was detected.\n\n" +
                "For the initial wireless setup:\n" +
                "1. Connect the Android device via USB\n" +
                "2. Enable USB debugging\n" +
                "3. Accept the debugging prompt on the device\n\n" +
                "If the device is already in TCP/IP mode on port 5555, you can proceed and connect by IP." +
                problemHint +
                wirelessHint +
                "\n\nProceed anyway?",
            "No USB Device Detected",
            "Proceed Anyway",
            "Cancel",
            Messages.getQuestionIcon(),
        )
        if (proceed != Messages.YES) {
            return null
        }
        return ConnectionTarget(usbSerial = null, skipTcpip = true)
    }

    private fun promptForIp(project: Project?, target: ConnectionTarget, detectedIp: String? = null): String? {
        val usbLine = target.usbSerial?.let { "Selected USB device: $it\n\n" }.orEmpty()
        val body = if (detectedIp != null) {
            usbLine +
                "Detected Wi-Fi IP address: $detectedIp\n" +
                "Press OK to connect, or edit the IP if needed.\n\n" +
                "Make sure your computer and device are on the same Wi-Fi network."
        } else {
            usbLine +
                "Enter your Android device's IP address:\n\n" +
                "Find it under Settings > About phone > Status, or in the Wi-Fi network details.\n" +
                "The computer and device must be on the same Wi-Fi network.\n\n" +
                "Example: 192.168.1.105"
        }
        val raw = Messages.showInputDialog(
            project,
            body,
            "Connect Android Device Wirelessly",
            Messages.getQuestionIcon(),
            detectedIp,
            null,
        )
        val ip = IpAddressValidator.normalize(raw) ?: return null
        if (!IpAddressValidator.isValidIpv4(ip)) {
            Messages.showErrorDialog(
                project,
                "Invalid IP address format. Enter a valid IPv4 address such as 192.168.1.105.",
                "Invalid IP Address",
            )
            return null
        }
        return ip
    }

    private fun buildSuccessMessage(outcome: WirelessConnectOutcome.Success, adbPath: String): String {
        val prefix = if (outcome.alreadyConnected) {
            "The device is connected wirelessly at ${outcome.ip}."
        } else {
            "Successfully connected to ${outcome.ip}."
        }
        return "$prefix\n\n" +
            "You can unplug USB and run or debug apps over Wi-Fi.\n\n" +
            "To disconnect later:\n$adbPath disconnect ${outcome.ip}:${AdbDevice.DEFAULT_TCPIP_PORT}"
    }

    private fun buildFailureMessage(details: String): String {
        return "Failed to connect to the device:\n\n$details\n\n" +
            "Troubleshooting tips:\n" +
            "• Keep the computer and device on the same Wi-Fi network\n" +
            "• Enable USB debugging and accept the prompt on the device\n" +
            "• For first-time setup, connect USB and try again\n" +
            "• Check that a firewall is not blocking port ${AdbDevice.DEFAULT_TCPIP_PORT}"
    }

    private fun showError(project: Project?, message: String, title: String) {
        Edt.run { Messages.showErrorDialog(project, message, title) }
    }

    private fun showInfo(project: Project?, message: String, title: String) {
        Edt.run { Messages.showInfoMessage(project, message, title) }
    }

    private data class ConnectionTarget(
        val usbSerial: String?,
        val skipTcpip: Boolean,
    )
}
