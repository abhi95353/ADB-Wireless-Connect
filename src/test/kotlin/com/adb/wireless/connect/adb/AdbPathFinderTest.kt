package com.adb.wireless.connect.adb

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.nio.file.Files
import java.nio.file.Path

class AdbPathFinderTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun prefersPersistedPathWhenItExists() {
        val persisted = writeAdb("custom sdk/platform-tools")
        val sdk = writeSdk("env-sdk")
        val finder = finder(
            existing = setOf(persisted, sdk.resolve("platform-tools").resolve("adb")),
            env = mapOf("ANDROID_HOME" to sdk.toString()),
        )

        assertEquals(persisted.toAbsolutePath().toString(), finder.find(persistedPath = persisted.toString()))
    }

    @Test
    fun readsSdkDirFromProjectLocalProperties() {
        val project = temporaryFolder.newFolder("project with spaces").toPath()
        val sdk = writeSdk("project-sdk")
        Files.writeString(project.resolve("local.properties"), "sdk.dir=${sdk.toAbsolutePath()}\n")
        val adb = sdk.resolve("platform-tools").resolve("adb")

        val finder = finder(existing = setOf(adb))

        assertEquals(adb.toAbsolutePath().toString(), finder.find(projectBasePath = project.toString()))
    }

    @Test
    fun searchesAndroidHomeThenPathThenDefaults() {
        val sdk = writeSdk("home-sdk")
        val adbFromHome = sdk.resolve("platform-tools").resolve("adb")
        val pathDir = temporaryFolder.newFolder("bin with spaces").toPath()
        val adbFromPath = pathDir.resolve("adb")
        Files.writeString(adbFromPath, "")

        val fromHome = finder(
            existing = setOf(adbFromHome, adbFromPath),
            env = mapOf(
                "ANDROID_HOME" to sdk.toString(),
                "PATH" to pathDir.toString(),
            ),
        )
        assertEquals(adbFromHome.toAbsolutePath().toString(), fromHome.find())

        val fromPath = finder(
            existing = setOf(adbFromPath),
            env = mapOf("PATH" to pathDir.toString()),
        )
        assertEquals(adbFromPath.toAbsolutePath().toString(), fromPath.find())
    }

    @Test
    fun expandsHomeAndStripsQuotesFromManualInput() {
        val finder = finder(existing = emptySet(), userHome = "/Users/jane doe")
        assertEquals("/Users/jane doe/Library/Android/sdk/platform-tools/adb", finder.normalizeUserInput("\"~/Library/Android/sdk/platform-tools/adb\""))
        assertNull(finder.normalizeUserInput("   "))
        assertTrue(finder.sdkRoots(null).isEmpty())
    }

    private fun finder(
        existing: Set<Path>,
        env: Map<String, String> = emptyMap(),
        userHome: String = temporaryFolder.root.absolutePath,
    ): AdbPathFinder {
        val existingAbsolute = existing.map { it.toAbsolutePath().normalize() }.toSet()
        return AdbPathFinder(
            os = HostOs.MACOS,
            env = { key -> env[key] },
            userHome = userHome,
            fileExists = { path -> existingAbsolute.contains(path.toAbsolutePath().normalize()) || Files.isRegularFile(path) },
        )
    }

    private fun writeSdk(name: String): Path {
        val sdk = temporaryFolder.newFolder(name).toPath()
        val platformTools = sdk.resolve("platform-tools")
        Files.createDirectories(platformTools)
        Files.writeString(platformTools.resolve("adb"), "")
        return sdk
    }

    private fun writeAdb(relativeDir: String): Path {
        val dir = temporaryFolder.root.toPath().resolve(relativeDir)
        Files.createDirectories(dir)
        val adb = dir.resolve("adb")
        Files.writeString(adb, "")
        return adb
    }
}
