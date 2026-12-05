package eu.edzards.handyapp

import android.app.Application
import android.util.Log
import eu.edzards.handyapp.core.di.AppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class HandyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                container.notificationScheduler.rescheduleAll()
            } catch (e: Exception) { // a failed reschedule must not crash the app; the daily refresh retries
                Log.e("HandyApp", "Rescheduling notifications failed", e)
            }
        }
    }
}
