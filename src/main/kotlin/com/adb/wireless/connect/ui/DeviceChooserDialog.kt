package com.adb.wireless.connect.ui

import com.adb.wireless.connect.adb.AdbDevice
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.ComboBox
import com.intellij.openapi.ui.DialogWrapper
import com.intellij.ui.dsl.builder.panel
import javax.swing.JComponent

class DeviceChooserDialog(
    project: Project?,
    private val devices: List<AdbDevice>,
) : DialogWrapper(project) {
    private val comboBox = ComboBox(devices.map(::labelFor).toTypedArray())

    val selectedDevice: AdbDevice?
        get() = devices.getOrNull(comboBox.selectedIndex)

    init {
        title = "Select USB Device"
        init()
    }

    override fun createCenterPanel(): JComponent {
        return panel {
            row {
                label("Multiple USB devices are connected. Choose the device to switch to wireless debugging:")
            }
            row("Device:") {
                cell(comboBox)
            }
        }
    }

    companion object {
        fun labelFor(device: AdbDevice): String {
            val extras = device.details.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
            return "${device.serial} (${device.state})$extras"
        }
    }
}
