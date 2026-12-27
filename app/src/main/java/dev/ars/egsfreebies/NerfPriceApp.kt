package dev.ars.egsfreebies

import android.app.Application
import android.content.Context

class NerfPriceApp : Application() {
    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
    }

    companion object {
        lateinit var appContext: Context
            private set
    }
}
