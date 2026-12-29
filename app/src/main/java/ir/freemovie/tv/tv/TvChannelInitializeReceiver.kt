package ir.freemovie.tv.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Triggered by the Android TV launcher after install or channel initialization
 * so FreeMovie TV channels populate immediately on the Home Screen.
 */
class TvChannelInitializeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val action = intent?.action ?: return
        if (action == "android.media.tv.action.INITIALIZE_PROGRAMS") {
            TvChannelRefreshWorker.enqueueOneTime(context.applicationContext)
        }
    }
}
