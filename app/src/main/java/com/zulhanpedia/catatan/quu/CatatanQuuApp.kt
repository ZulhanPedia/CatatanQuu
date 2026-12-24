package com.zulhanpedia.catatan.quu

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.zulhanpedia.catatan.quu.data.prefs.AppPrefs

class CatatanQuuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val prefs = AppPrefs(this)
        val mode = if (prefs.isDarkMode) {
            AppCompatDelegate.MODE_NIGHT_YES
        } else {
            AppCompatDelegate.MODE_NIGHT_NO
        }
        AppCompatDelegate.setDefaultNightMode(mode)
    }
}
