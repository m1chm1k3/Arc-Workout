package com.michael.arcworkout

import android.app.Application
import org.osmdroid.config.Configuration
import java.io.File

class ArcApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Configuration.getInstance().apply {
            userAgentValue = packageName
            osmdroidBasePath = File(cacheDir, "osm")
            osmdroidTileCache = File(cacheDir, "osm/tiles")
        }
        Reminder.schedule(this)
        Alarms.scheduleAll(this)
    }
}
