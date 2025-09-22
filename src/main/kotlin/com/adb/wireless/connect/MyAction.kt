package com.adb.wireless.connect

import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.progress.ProgressIndicator
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.progress.Task
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.util.SystemInfo
import java.io.File
import java.util.regex.Pattern

class MyAction : AnAction("Connect Android Device Wirelessly") {

    override fun actionPerformed(e: AnActionEvent) {
        // Find ADB executable
        val adbPath = findAdbPath()
        if (adbPath == null) {
            Messages.showErrorDialog(
                "ADB (Android Debug Bridge) is not found.\n\n" +
                "Please ensure:\n" +
                "• Android SDK is installed\n" +
                "• ADB is in your system PATH, or\n" +
                "• Android Studio SDK is properly configured\n\n" +
                "You can also manually specify the ADB path in the next dialog.",
                "ADB Not Found"
            )
            
            // Ask user to manually specify ADB path
            val customAdbPath = Messages.showInputDialog(
                e.project,
                "Please enter the full path to your ADB executable:\n\n" +
                "Common locations:\n" +
                "• Windows: C:\\Users\\YourName\\AppData\\Local\\Android\\Sdk\\platform-tools\\adb.exe\n" +
                "• macOS: ~/Library/Android/sdk/platform-tools/adb\n" +
                "• Linux: ~/Android/Sdk/platform-tools/adb\n\n" +
                "💡 Tip: You can also try running 'which adb' in terminal to find the path\n" +
                "Or leave empty to cancel.",
                "Specify ADB Path",
                Messages.getQuestionIcon()
            )
            
            if (customAdbPath.isNullOrBlank()) {
                return
            }
            
            if (!File(customAdbPath).exists()) {
                Messages.showErrorDialog(
                    "ADB executable not found at: $customAdbPath\n\n" +
                    "Please check:\n" +
                    "• The path is correct and complete\n" +
                    "• The file exists at that location\n" +
                    "• You have permission to access the file\n\n" +
                    "💡 Try running 'which adb' in terminal to find the correct path",
                    "Invalid Path"
                )
                return
            }
            
            // Use custom ADB path
            performConnection(e.project, customAdbPath)
        } else {
            // Use found ADB path
            performConnection(e.project, adbPath)
        }
    }
    
    private fun performConnection(project: Project?, adbPath: String) {
        // Check if any devices are connected via USB first
        if (!isDeviceConnectedViaUSB(adbPath)) {
            val proceed = Messages.showYesNoDialog(
                "⚠️ No USB device detected!\n\n" +
                "For wireless connection, you need to:\n" +
                "1. Connect your Android device via USB cable\n" +
                "2. Enable USB Debugging in Developer Options\n" +
                "3. Allow USB Debugging when prompted\n" +
                "4. Then run this plugin again\n\n" +
                "Do you want to proceed anyway? (This might fail)",
                "No USB Device Detected",
                "Proceed Anyway",
                "Cancel",
                Messages.getQuestionIcon()
            )
            
            if (proceed != Messages.YES) {
                return
            }
        }
        
        // Ask for device IP with validation
        val ip = Messages.showInputDialog(
            project,
            "Enter your Android device's IP address:\n\n" +
            "📱 To find your device IP:\n" +
            "• Go to Settings > About Phone > Status > IP Address\n" +
            "• Or Settings > Wi-Fi > Connected Network > IP Address\n\n" +
            "⚠️ IMPORTANT: Your device must be connected via USB first!\n" +
            "• Connect your Android device with USB cable\n" +
            "• Enable USB Debugging in Developer Options\n" +
            "• Then run this plugin to enable wireless connection\n\n" +
            "Example: 192.168.1.105",
            "Connect Android Device Wirelessly",
            Messages.getQuestionIcon()
        ) ?: return

        // Validate IP address
        if (!isValidIpAddress(ip)) {
            Messages.showErrorDialog(
                "Invalid IP address format. Please enter a valid IP address (e.g., 192.168.1.105)",
                "Invalid IP Address"
            )
            return
        }

        // Show progress dialog and execute connection
        ProgressManager.getInstance().run(object : Task.Backgroundable(project, "Connecting to Android Device...", true) {
            override fun run(indicator: ProgressIndicator) {
                try {
                    indicator.text = "Enabling TCP/IP mode on device..."
                    indicator.fraction = 0.3
                    
                    // Step 1: Enable TCP/IP mode on standard port 5555
                    val tcpipProcess = Runtime.getRuntime().exec("$adbPath tcpip 5555")
                    val tcpipExitCode = tcpipProcess.waitFor()
                    
                    if (tcpipExitCode != 0) {
                        val error = tcpipProcess.errorStream.bufferedReader().readText()
                        throw Exception("Failed to enable TCP/IP mode: $error")
                    }

                    indicator.text = "Connecting to device at $ip..."
                    indicator.fraction = 0.7

                    // Step 2: Connect to the device using the given IP
                    val connectProcess = Runtime.getRuntime().exec("$adbPath connect $ip:5555")
                    val result = connectProcess.inputStream.bufferedReader().readText()
                    val connectExitCode = connectProcess.waitFor()

                    indicator.fraction = 1.0

                    if (connectExitCode == 0 && result.contains("connected", ignoreCase = true)) {
                        Messages.showInfoMessage(
                            "🎉 Successfully connected to $ip!\n\n" +
                            "Your Android device is now connected wirelessly.\n" +
                            "You can now run and debug your apps without a USB cable.\n\n" +
                            "To disconnect later, use: $adbPath disconnect $ip:5555",
                            "Connection Successful"
                        )
                    } else {
                        val errorOutput = connectProcess.errorStream.bufferedReader().readText()
                        throw Exception("Connection failed: $result $errorOutput")
                    }

                } catch (ex: Exception) {
                    Messages.showErrorDialog(
                        "Failed to connect to device:\n\n${ex.message}\n\n" +
                        "Troubleshooting tips:\n" +
                        "• Ensure your device and computer are on the same Wi-Fi network\n" +
                        "• Make sure USB debugging is enabled on your device\n" +
                        "• Try connecting via USB first, then run this command\n" +
                        "• Check if your firewall is blocking the connection",
                        "Connection Failed"
                    )
                }
            }
        })
    }

    private fun findAdbPath(): String? {
        // First, try system PATH
        if (isAdbInPath()) {
            return "adb"
        }
        
        // Try common Android SDK locations
        val commonPaths = getCommonAdbPaths()
        for (path in commonPaths) {
            if (File(path).exists()) {
                return path
            }
        }
        
        return null
    }
    
    private fun isAdbInPath(): Boolean {
        return try {
            val process = Runtime.getRuntime().exec("adb version")
            process.waitFor() == 0
        } catch (e: Exception) {
            false
        }
    }
    
    private fun getCommonAdbPaths(): List<String> {
        val paths = mutableListOf<String>()
        
        when {
            SystemInfo.isWindows -> {
                // Windows paths
                val userHome = System.getProperty("user.home")
                paths.add("$userHome\\AppData\\Local\\Android\\Sdk\\platform-tools\\adb.exe")
                paths.add("$userHome\\Android\\Sdk\\platform-tools\\adb.exe")
                paths.add("C:\\Android\\Sdk\\platform-tools\\adb.exe")
                paths.add("C:\\Program Files\\Android\\Android Studio\\sdk\\platform-tools\\adb.exe")
            }
            SystemInfo.isMac -> {
                // macOS paths
                val userHome = System.getProperty("user.home")
                paths.add("$userHome/Library/Android/sdk/platform-tools/adb")
                paths.add("$userHome/Android/Sdk/platform-tools/adb")
                paths.add("/Applications/Android Studio.app/Contents/sdk/platform-tools/adb")
            }
            SystemInfo.isLinux -> {
                // Linux paths
                val userHome = System.getProperty("user.home")
                paths.add("$userHome/Android/Sdk/platform-tools/adb")
                paths.add("$userHome/.local/share/Android/Sdk/platform-tools/adb")
                paths.add("/opt/android-sdk/platform-tools/adb")
                paths.add("/usr/local/android-sdk/platform-tools/adb")
            }
        }
        
        return paths
    }

    private fun isDeviceConnectedViaUSB(adbPath: String): Boolean {
        return try {
            val process = Runtime.getRuntime().exec("$adbPath devices")
            val output = process.inputStream.bufferedReader().readText()
            val exitCode = process.waitFor()
            
            // Check if any devices are listed (excluding the header line)
            val lines = output.lines().filter { it.isNotBlank() && !it.startsWith("List of devices") }
            lines.isNotEmpty()
        } catch (e: Exception) {
            false
        }
    }

    private fun isValidIpAddress(ip: String): Boolean {
        val ipPattern = Pattern.compile(
            "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$"
        )
        return ipPattern.matcher(ip).matches()
    }
}