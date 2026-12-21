package com.adb.wireless.connect.ui

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.ModalityState

object Edt {
    fun <T> call(block: () -> T): T {
        val application = ApplicationManager.getApplication()
        if (application.isDispatchThread) {
            return block()
        }
        var value: T? = null
        var error: Throwable? = null
        var completed = false
        application.invokeAndWait({
            try {
                value = block()
                completed = true
            } catch (t: Throwable) {
                error = t
            }
        }, ModalityState.any())
        error?.let { throw it }
        if (!completed) {
            throw IllegalStateException("EDT action did not complete")
        }
        @Suppress("UNCHECKED_CAST")
        return value as T
    }

    fun run(block: () -> Unit) {
        call(block)
    }

    fun later(block: () -> Unit) {
        val application = ApplicationManager.getApplication()
        if (application.isDispatchThread) {
            block()
        } else {
            application.invokeLater(block, ModalityState.any())
        }
    }
}
