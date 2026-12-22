package com.adb.wireless.connect.settings

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.util.xmlb.XmlSerializerUtil

@Service(Service.Level.APP)
@State(
    name = "WirelessAndroidDebugAdbSettings",
    storages = [Storage("wirelessAndroidDebug.xml")],
)
class AdbPathSettings : PersistentStateComponent<AdbPathSettings.State> {
    class State {
        var adbPath: String = ""
    }

    private var state = State()

    override fun getState(): State = state

    override fun loadState(state: State) {
        XmlSerializerUtil.copyBean(state, this.state)
    }

    var adbPath: String
        get() = state.adbPath
        set(value) {
            state.adbPath = value.trim()
        }

    fun persistedPathOrNull(): String? = state.adbPath.takeIf { it.isNotBlank() }

    companion object {
        fun getInstance(): AdbPathSettings =
            ApplicationManager.getApplication().getService(AdbPathSettings::class.java)
    }
}
