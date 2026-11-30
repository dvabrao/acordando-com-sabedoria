package com.daniel.acordandocomsabedoria

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Botões da notificação do alarme de oração: "Rezado" e "Adiar". */
class PrayerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val slot = intent.getStringExtra("slot") ?: "evening"
        when (intent.action) {
            ACTION_PRAYED -> DailyNotificationReceiver.markPrayed(context, slot)
            ACTION_SNOOZE -> DailyNotificationReceiver.snooze(context, slot)
        }
    }

    companion object {
        const val ACTION_PRAYED = "com.daniel.acordandocomsabedoria.ACTION_PRAYED"
        const val ACTION_SNOOZE = "com.daniel.acordandocomsabedoria.ACTION_SNOOZE"
    }
}
