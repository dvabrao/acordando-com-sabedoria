package com.daniel.acordandocomsabedoria

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Reagenda os avisos após reiniciar o celular, mudar o horário/fuso ou liberar "alarmes exatos". */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED" ->
                AlarmScheduler.rescheduleAllFromPrefs(context)
        }
    }
}
