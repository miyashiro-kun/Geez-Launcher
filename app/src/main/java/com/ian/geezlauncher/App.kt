package com.ian.geezlauncher

import android.app.Application
import com.google.android.material.color.DynamicColors

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        I18n.init(this)
        PaimonAssets.init(this)
        JellyAssets.init(this)
        YugiohAssets.init(this)
        // Material You: warna mengikuti wallpaper (Android 12+). Di bawahnya memakai palet baseline M3.
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}
