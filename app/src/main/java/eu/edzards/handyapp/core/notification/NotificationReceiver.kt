package eu.edzards.handyapp.core.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import eu.edzards.handyapp.HandyApp
import eu.edzards.handyapp.core.notification.domain.NotificationTarget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val scheduler = (context.applicationContext as HandyApp).container.notificationScheduler
        val id = intent.getStringExtra(EXTRA_ID)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_FIRE -> scheduler.onFire(NotificationTarget.valueOf(intent.getStringExtra(EXTRA_TARGET)!!), id!!)
                    ACTION_COMPLETE -> scheduler.complete(id!!)
                    ACTION_REFRESH, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
                    Intent.ACTION_TIMEZONE_CHANGED, Intent.ACTION_TIME_CHANGED,
                    -> scheduler.rescheduleAll()
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE = "eu.edzards.handyapp.FIRE"
        const val ACTION_COMPLETE = "eu.edzards.handyapp.COMPLETE"
        const val ACTION_REFRESH = "eu.edzards.handyapp.REFRESH"
        const val EXTRA_TARGET = "target"
        const val EXTRA_ID = "id"
    }
}
