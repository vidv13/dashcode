package com.google.android.wearable.compat

import android.app.Activity
import android.os.Bundle

/** Stand-in for the class that Wear OS supplies at runtime through the com.google.android.wearable library. */
@Suppress("unused", "UNUSED_PARAMETER")
class WearableActivityController(tag: String, activity: Activity, private val callback: AmbientCallback) {

    abstract class AmbientCallback {
        open fun onEnterAmbient(ambientDetails: Bundle?) = Unit
        open fun onUpdateAmbient() = Unit
        open fun onExitAmbient() = Unit
        open fun onInvalidateAmbientOffload() = Unit
    }

    var isAmbient = false
        private set

    init {
        current = this
    }

    fun onCreate() = Unit
    fun onResume() = Unit
    fun onPause() = Unit
    fun onStop() = Unit
    fun onDestroy() = Unit
    fun setAmbientEnabled() = Unit
    fun setAutoResumeEnabled(enabled: Boolean) = Unit
    fun setAmbientOffloadEnabled(enabled: Boolean) = Unit

    fun enterAmbient() {
        isAmbient = true
        callback.onEnterAmbient(Bundle())
    }

    companion object {
        lateinit var current: WearableActivityController
    }
}
