package com.daniel.acordandocomsabedoria

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import java.util.Calendar

class DailyNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val type = intent.getStringExtra("type") ?: "quote"
        val category = intent.getStringExtra("category") ?: "Bom Dia"

        when (type) {
            "prayer_morning" -> {
                AlarmScheduler.rescheduleType(context, "prayer_morning")
                ringIfNeeded(context, "morning")
            }
            "prayer_morning_snooze" -> ringIfNeeded(context, "morning")
            "prayer_evening" -> {
                AlarmScheduler.rescheduleType(context, "prayer_evening")
                ringIfNeeded(context, "evening")
            }
            "prayer_evening_snooze" -> ringIfNeeded(context, "evening")
            else -> {
                AlarmScheduler.rescheduleType(context, "quote")
                val quote = pickDailyQuote(context, category)
                showNow(context, "☀️ Acordando com Sabedoria", quote, AlarmScheduler.RC_QUOTE, "quote")
            }
        }
    }

    private fun ringIfNeeded(context: Context, slot: String) {
        // Já rezou? Então o alarme não toca.
        if (AlarmScheduler.isPrayed(context, AlarmScheduler.todayKey(), slot)) return
        showPrayerAlarm(context, slot)
    }

    private fun pickDailyQuote(context: Context, category: String): String {
        return try {
            val raw = context.assets.open("quotes.json").bufferedReader().use { it.readText() }
            val arr = JSONArray(raw)
            val matches = mutableListOf<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (category == "Todas" || obj.optString("category") == category) {
                    matches.add("“${obj.optString("text")}” — ${obj.optString("author")}")
                }
            }
            val pool = if (matches.isNotEmpty()) matches else listOf("Bom dia! Que a paz acompanhe seu dia.")
            val cal = Calendar.getInstance()
            val idx = (cal.get(Calendar.YEAR) * 366 + cal.get(Calendar.DAY_OF_YEAR)) % pool.size
            pool[idx]
        } catch (e: Exception) {
            "Bom dia! Abra o app Bom Dia, Graças a Deus para ler sua frase de hoje."
        }
    }

    companion object {
        const val NOTIF_EVENING_ALARM = 303
        const val NOTIF_GOODNIGHT = 304
        const val NOTIF_MORNING_ALARM = 305
        const val NOTIF_GOODMORNING = 306

        fun isWeekend(): Boolean {
            val d = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
            return d == Calendar.SATURDAY || d == Calendar.SUNDAY
        }

        /** Texto do botão "Rezado" conforme o horário e o dia. */
        fun prayedLabel(slot: String): String = when {
            slot == "evening" -> "🙏 Rezado, posso dormir em paz"
            isWeekend() -> "🙏 Rezado, pode começar o dia!"
            else -> "🙏 Rezado, vamos trabalhar!"
        }

        fun openAppIntent(context: Context, open: String, reqCode: Int): PendingIntent {
            val i = Intent(context, MainActivity::class.java).apply {
                putExtra("open", open)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            return PendingIntent.getActivity(
                context, reqCode, i,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun showNow(context: Context, title: String, body: String, notifId: Int, open: String = "") {
            AlarmScheduler.createNotificationChannel(context)
            val notif = NotificationCompat.Builder(context, AlarmScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openAppIntent(context, open, notifId))
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(notifId, notif)
        }

        private fun alarmNotifId(slot: String) = if (slot == "morning") NOTIF_MORNING_ALARM else NOTIF_EVENING_ALARM

        /** Alarme de oração (manhã ou noite): toca até marcar "Rezado" ou adiar. */
        fun showPrayerAlarm(context: Context, slot: String) {
            AlarmScheduler.createNotificationChannel(context)
            val morning = slot == "morning"
            val base = if (morning) 960 else 950

            val fullScreen = PendingIntent.getActivity(
                context, base,
                Intent(context, PrayerAlarmActivity::class.java).apply {
                    putExtra("slot", slot)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val prayedPi = PendingIntent.getBroadcast(
                context, base + 1,
                Intent(context, PrayerActionReceiver::class.java)
                    .setAction(PrayerActionReceiver.ACTION_PRAYED).putExtra("slot", slot),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozePi = PendingIntent.getBroadcast(
                context, base + 2,
                Intent(context, PrayerActionReceiver::class.java)
                    .setAction(PrayerActionReceiver.ACTION_SNOOZE).putExtra("slot", slot),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (morning) "🌅 Bom dia, graças a Deus! Hora de rezar" else "🌙 Oração antes de dormir"
            val body = if (morning)
                "Ofereça o seu dia a Deus antes de começar. Depois da oração, toque em \"Rezado\"."
            else
                "Hora de agradecer pelo dia e entregar a noite a Deus. Depois da oração, toque em \"Rezado\"."

            val notif = NotificationCompat.Builder(context, AlarmScheduler.CHANNEL_ALARM_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setTimeoutAfter(10 * 60_000L) // para de tocar sozinho após 10 min
                .setFullScreenIntent(fullScreen, true)
                .setContentIntent(fullScreen)
                .addAction(0, prayedLabel(slot), prayedPi)
                .addAction(0, "⏰ Adiar ${AlarmScheduler.SNOOZE_MINUTES} min", snoozePi)
                .build()
            notif.flags = notif.flags or Notification.FLAG_INSISTENT // repete o som até agir

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(alarmNotifId(slot), notif)
        }

        fun stopPrayerAlarm(context: Context, slot: String) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(alarmNotifId(slot))
        }

        /** Marca a oração como feita, desliga o alarme e manda uma mensagem curta (sem som). */
        fun markPrayed(context: Context, slot: String) {
            AlarmScheduler.setPrayed(context, AlarmScheduler.todayKey(), slot, true)
            AlarmScheduler.cancelSnooze(context, slot)
            stopPrayerAlarm(context, slot)
            val morning = slot == "morning"
            val title = if (morning) prayedLabel("morning") else "🙏 Rezado! Boa noite"
            val body = if (morning)
                "Oração da manhã registrada na sua meta. Que Deus abençoe o seu dia! ☀️"
            else
                "Oração registrada na sua meta de hoje. Durma em paz: Deus cuida de você e da sua família. 🌙"
            val id = if (morning) NOTIF_GOODMORNING else NOTIF_GOODNIGHT
            val n = NotificationCompat.Builder(context, AlarmScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.star_on)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setSilent(true)
                .setAutoCancel(true)
                .setTimeoutAfter(60_000L)
                .setContentIntent(openAppIntent(context, if (morning) "metas_manha" else "metas", id))
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(id, n)
        }

        fun snooze(context: Context, slot: String) {
            stopPrayerAlarm(context, slot)
            AlarmScheduler.scheduleSnooze(context, slot)
        }

        // Compatibilidade com a v2.0.1
        fun showEveningAlarm(context: Context) = showPrayerAlarm(context, "evening")
        fun stopEveningAlarm(context: Context) = stopPrayerAlarm(context, "evening")
    }
}
