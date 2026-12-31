package infer.aghm

import android.app.Application
import infer.aghm.data.storage.AppPreferences
import infer.aghm.data.updater.AppUpdater

class AghmApp : Application() {
    lateinit var preferences: AppPreferences
        private set

    lateinit var updater: AppUpdater
        private set

    override fun onCreate() {
        super.onCreate()
        preferences = AppPreferences(this)
        updater = AppUpdater(this)
    }
}
