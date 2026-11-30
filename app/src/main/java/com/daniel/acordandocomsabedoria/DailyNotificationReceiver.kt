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
                if (!AlarmScheduler.isPrayed(context, AlarmScheduler.todayKey(), "morning")) {
                    showNow(
                        context, "🙏 Momento de Oração da Manhã",
                        "Reserve um instante de paz para rezar e começar o dia com sabedoria.",
                        AlarmScheduler.RC_PRAYER_MORNING, "morning"
                    )
                }
            }
            "prayer_evening" -> {
                AlarmScheduler.rescheduleType(context, "prayer_evening")
                ringEveningIfNeeded(context)
            }
            "prayer_evening_snooze" -> ringEveningIfNeeded(context)
            else -> {
                AlarmScheduler.rescheduleType(context, "quote")
                val quote = pickDailyQuote(context, category)
                showNow(context, "☀️ Bom dia! Frase do Dia", quote, AlarmScheduler.RC_QUOTE, "quote")
            }
        }
    }

    private fun ringEveningIfNeeded(context: Context) {
        // Já rezou hoje? Então não toca: durma em paz.
        if (AlarmScheduler.isPrayed(context, AlarmScheduler.todayKey(), "evening")) return
        showEveningAlarm(context)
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
            "Bom dia! Abra o Acordando com Sabedoria para ler sua frase de hoje."
        }
    }

    companion object {
        const val NOTIF_EVENING_ALARM = 303
        const val NOTIF_GOODNIGHT = 304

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

        /** Alarme da oração antes de dormir: toca até marcar "Rezado" ou adiar. */
        fun showEveningAlarm(context: Context) {
            AlarmScheduler.createNotificationChannel(context)

            val fullScreen = PendingIntent.getActivity(
                context, 950,
                Intent(context, PrayerAlarmActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val prayedPi = PendingIntent.getBroadcast(
                context, 951,
                Intent(context, PrayerActionReceiver::class.java).setAction(PrayerActionReceiver.ACTION_PRAYED),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val snoozePi = PendingIntent.getBroadcast(
                context, 952,
                Intent(context, PrayerActionReceiver::class.java).setAction(PrayerActionReceiver.ACTION_SNOOZE),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val body = "Hora de agradecer pelo dia e entregar a noite a Deus. " +
                    "Depois da oração, toque em \"Rezado\"."
            val notif = NotificationCompat.Builder(context, AlarmScheduler.CHANNEL_ALARM_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("🌙 Oração antes de dormir")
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
                .addAction(0, "🙏 Rezado, posso dormir em paz", prayedPi)
                .addAction(0, "⏰ Adiar ${AlarmScheduler.SNOOZE_MINUTES} min", snoozePi)
                .build()
            notif.flags = notif.flags or Notification.FLAG_INSISTENT // repete o som até agir

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_EVENING_ALARM, notif)
        }

        fun stopEveningAlarm(context: Context) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_EVENING_ALARM)
        }

        /** Marca a oração da noite como feita, desliga o alarme e deseja boa noite (sem som). */
        fun markEveningPrayed(context: Context) {
            AlarmScheduler.setPrayed(context, AlarmScheduler.todayKey(), "evening", true)
            AlarmScheduler.cancelSnooze(context)
            stopEveningAlarm(context)
            val body = "Oração registrada na sua meta de hoje. Durma em paz: Deus cuida de você e da sua família. 🌙"
            val n = NotificationCompat.Builder(context, AlarmScheduler.CHANNEL_ID)
                .setSmallIcon(android.R.drawable.star_on)
                .setContentTitle("🙏 Rezado! Boa noite")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setSilent(true)
                .setAutoCancel(true)
                .setTimeoutAfter(60_000L)
                .setContentIntent(openAppIntent(context, "metas", NOTIF_GOODNIGHT))
                .build()
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_GOODNIGHT, n)
        }

        fun snoozeEvening(context: Context) {
            stopEveningAlarm(context)
            AlarmScheduler.scheduleSnooze(context)
        }
    }
}
