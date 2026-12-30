package com.colabez.app

import android.app.Application
import com.colabez.app.di.AppContainer

class ColabEzApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
