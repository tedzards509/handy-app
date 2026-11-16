package eu.edzards.handyapp

import android.app.Application
import eu.edzards.handyapp.core.di.AppContainer

class HandyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
