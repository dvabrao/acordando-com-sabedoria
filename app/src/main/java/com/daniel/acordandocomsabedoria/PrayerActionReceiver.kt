package com.daniel.acordandocomsabedoria

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Botões da notificação do alarme: "Rezado" e "Adiar". */
class PrayerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_PRAYED -> DailyNotificationReceiver.markEveningPrayed(context)
            ACTION_SNOOZE -> DailyNotificationReceiver.snoozeEvening(context)
        }
    }

    companion object {
        const val ACTION_PRAYED = "com.daniel.acordandocomsabedoria.ACTION_PRAYED"
        const val ACTION_SNOOZE = "com.daniel.acordandocomsabedoria.ACTION_SNOOZE"
    }
}
