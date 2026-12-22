package com.adb.wireless.connect.adb

import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties

class AdbPathFinder(
    private val os: HostOs = HostOs.current(),
    private val env: (String) -> String? = { key -> System.getenv(key) },
    private val userHome: String = System.getProperty("user.home").orEmpty(),
    private val fileExists: (Path) -> Boolean = { path -> Files.isRegularFile(path) },
) {
    fun find(
        persistedPath: String? = null,
        projectBasePath: String? = null,
    ): String? {
        persistedPath?.let { candidate ->
            normalizeCandidate(candidate)?.let { return it }
        }

        sdkRoots(projectBasePath).forEach { sdkRoot ->
            candidateFromSdk(sdkRoot)?.let { return it }
        }

        findOnPath()?.let { return it }

        defaultSdkRoots().forEach { sdkRoot ->
            candidateFromSdk(sdkRoot)?.let { return it }
        }

        defaultStandalonePaths().forEach { path ->
            normalizeCandidate(path)?.let { return it }
        }

        return null
    }

    fun isValidAdbPath(path: String?): Boolean = normalizeCandidate(path) != null

    fun normalizeUserInput(raw: String?): String? {
        val trimmed = raw?.trim()?.trim('"', '\'')?.trim().orEmpty()
        if (trimmed.isEmpty()) {
            return null
        }
        val expanded = expandHome(trimmed)
        return expanded
    }

    fun sdkRoots(projectBasePath: String?): List<String> {
        val roots = LinkedHashSet<String>()
        readSdkDir(projectBasePath)?.let { roots += it }
        env("ANDROID_HOME")?.takeIf { it.isNotBlank() }?.let { roots += expandHome(it.trim()) }
        env("ANDROID_SDK_ROOT")?.takeIf { it.isNotBlank() }?.let { roots += expandHome(it.trim()) }
        return roots.toList()
    }

    private fun findOnPath(): String? {
        val pathValue = env("PATH") ?: env("Path") ?: return null
        val executable = os.adbFileName
        return pathValue.split(File.pathSeparator)
            .map { it.trim().trim('"') }
            .filter { it.isNotEmpty() }
            .map { Path.of(it, executable) }
            .firstOrNull { fileExists(it) }
            ?.toAbsolutePath()
            ?.toString()
    }

    private fun defaultSdkRoots(): List<String> {
        val roots = mutableListOf<String>()
        when (os) {
            HostOs.WINDOWS -> {
                val localAppData = env("LOCALAPPDATA") ?: "$userHome\\AppData\\Local"
                roots += "$localAppData\\Android\\Sdk"
                roots += "$userHome\\Android\\Sdk"
                roots += "C:\\Android\\Sdk"
            }
            HostOs.MACOS -> {
                roots += "$userHome/Library/Android/sdk"
                roots += "$userHome/Android/Sdk"
            }
            HostOs.LINUX, HostOs.OTHER -> {
                roots += "$userHome/Android/Sdk"
                roots += "$userHome/Android/sdk"
                roots += "$userHome/.local/share/Android/Sdk"
                roots += "/opt/android-sdk"
                roots += "/usr/local/android-sdk"
                roots += "/usr/lib/android-sdk"
            }
        }
        return roots
    }

    private fun defaultStandalonePaths(): List<String> {
        return when (os) {
            HostOs.WINDOWS -> listOf(
                "C:\\Program Files\\Android\\Android Studio\\sdk\\platform-tools\\adb.exe",
                "C:\\Program Files (x86)\\Android\\android-sdk\\platform-tools\\adb.exe",
            )
            HostOs.MACOS -> listOf(
                "/Applications/Android Studio.app/Contents/sdk/platform-tools/adb",
                "$userHome/Applications/Android Studio.app/Contents/sdk/platform-tools/adb",
            )
            HostOs.LINUX, HostOs.OTHER -> listOf(
                "/usr/bin/adb",
                "/usr/local/bin/adb",
            )
        }
    }

    private fun candidateFromSdk(sdkRoot: String): String? {
        val root = expandHome(sdkRoot.trim().trim('"', '\''))
        if (root.isEmpty()) {
            return null
        }
        val candidate = Path.of(root, "platform-tools", os.adbFileName)
        return if (fileExists(candidate)) candidate.toAbsolutePath().toString() else null
    }

    private fun normalizeCandidate(raw: String?): String? {
        val normalized = normalizeUserInput(raw) ?: return null
        val path = Path.of(normalized)
        if (fileExists(path)) {
            return path.toAbsolutePath().toString()
        }
        if (!normalized.contains(File.separator) && !normalized.contains('/') && !normalized.contains('\\')) {
            val onPath = findOnPath()
            if (onPath != null && Path.of(onPath).fileName.toString().equals(os.adbFileName, ignoreCase = os == HostOs.WINDOWS)) {
                return onPath
            }
        }
        return null
    }

    private fun readSdkDir(projectBasePath: String?): String? {
        if (projectBasePath.isNullOrBlank()) {
            return null
        }
        val localProperties = Path.of(projectBasePath, "local.properties")
        if (!Files.isRegularFile(localProperties)) {
            return null
        }
        return try {
            val properties = Properties()
            Files.newInputStream(localProperties).use { properties.load(it) }
            properties.getProperty("sdk.dir")?.takeIf { it.isNotBlank() }?.let { expandHome(it.trim()) }
        } catch (_: Exception) {
            null
        }
    }

    private fun expandHome(path: String): String {
        return when {
            path == "~" -> userHome
            path.startsWith("~/") || path.startsWith("~\\") -> userHome + path.substring(1)
            else -> path
        }
    }
}
