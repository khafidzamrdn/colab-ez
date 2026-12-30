package com.colabez.app.di

import android.content.Context
import com.colabez.app.core.data.SettingsRepository
import com.colabez.app.core.runtime.LiveActivityHub
import com.colabez.app.core.runtime.MicroRuntimeManager

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val settingsRepository = SettingsRepository(appContext)
    val liveActivityHub = LiveActivityHub()
    val microRuntimeManager = MicroRuntimeManager(
        context = appContext,
        liveActivityHub = liveActivityHub,
    )
}
