plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.1.0"
    id("org.jetbrains.intellij.platform") version "2.7.1"
}

group = "com.popup.plugin"
version = "1.3.0"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        create("IC", "2025.1.4.1")
        testFramework(org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform)
    }

    testImplementation("junit:junit:4.13.2")
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "242"
        }

        changeNotes = """
            <ul>
                <li>Run ADB with argument lists so paths that contain spaces work on Windows, macOS, and Linux</li>
                <li>Move ADB work off the UI thread, add command timeouts, and show dialogs on the EDT</li>
                <li>Parse <code>adb devices</code> correctly, ignore emulators and wireless endpoints, and target a selected USB serial</li>
                <li>Verify <code>adb tcpip</code> / <code>adb connect</code> output and confirm the wireless device is listed as connected</li>
                <li>Improve ADB discovery and persist a manually entered ADB path</li>
                <li>Remove deprecated OS checks and unused Java plugin dependency; align compatibility metadata</li>
            </ul>
        """.trimIndent()
    }

    pluginVerification {
        ides {
            create("IC", "2024.2.6")
            create("IC", "2025.1.4.1")
        }
    }
}

tasks {
    withType<JavaCompile> {
        sourceCompatibility = "21"
        targetCompatibility = "21"
    }

    test {
        useJUnit()
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}
