package com.zulhanpedia.catatan.quu

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class CatatanQuuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
    }
}
