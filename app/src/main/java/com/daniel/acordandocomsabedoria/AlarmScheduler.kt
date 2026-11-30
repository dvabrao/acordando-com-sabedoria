package com.daniel.acordandocomsabedoria

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Agendamento EXATO dos avisos (v2.0.1).
 * Cada aviso é agendado uma única vez e, ao disparar, agenda o do dia seguinte.
 * Assim o horário escolhido é respeitado mesmo com o celular em repouso (Doze).
 */
object AlarmScheduler {
    const val CHANNEL_ID = "acordando_sabedoria_daily"
    const val CHANNEL_ALARM_ID = "acordando_sabedoria_alarme_noite_v1"
    const val PREFS = "acs_prefs"

    const val RC_QUOTE = 101
    const val RC_PRAYER_MORNING = 102
    const val RC_PRAYER_EVENING = 103
    const val RC_SNOOZE = 104
    const val RC_SNOOZE_MORNING = 105

    const val SNOOZE_MINUTES = 10

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return

            val daily = NotificationChannel(
                CHANNEL_ID,
                "Frase do Dia e Lembretes",
                NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Frase da manhã e lembrete da oração da manhã" }
            nm.createNotificationChannel(daily)

            val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val alarm = NotificationChannel(
                CHANNEL_ALARM_ID,
                "Alarmes de Oração (manhã e noite)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Toca como alarme até você marcar \"Rezado\" ou adiar"
                setSound(
                    alarmSound,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 600, 400, 600)
                setBypassDnd(true)
            }
            nm.createNotificationChannel(alarm)
        }
    }

    // ---------- Configuração ----------

    fun saveAndSchedule(context: Context, configJson: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("schedule_json", configJson).apply()
        rescheduleAllFromPrefs(context)
    }

    fun loadConfig(context: Context): JSONObject {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("schedule_json", null)
        return try {
            if (raw != null) JSONObject(raw) else defaultConfig()
        } catch (e: Exception) {
            defaultConfig()
        }
    }

    private fun defaultConfig() = JSONObject().apply {
        put("morningQuoteEnabled", true)
        put("morningQuoteTime", "07:00")
        put("morningQuoteCat", "Bom Dia")
        put("morningPrayerEnabled", true)
        put("morningPrayerTime", "07:30")
        put("eveningPrayerEnabled", true)
        put("eveningPrayerTime", "21:00")
    }

    fun rescheduleAllFromPrefs(context: Context) {
        val c = loadConfig(context)
        scheduleOrCancel(context, RC_QUOTE, c.optBoolean("morningQuoteEnabled", true),
            c.optString("morningQuoteTime", "07:00"), "quote", c.optString("morningQuoteCat", "Bom Dia"))
        scheduleOrCancel(context, RC_PRAYER_MORNING, c.optBoolean("morningPrayerEnabled", true),
            c.optString("morningPrayerTime", "07:30"), "prayer_morning", "")
        scheduleOrCancel(context, RC_PRAYER_EVENING, c.optBoolean("eveningPrayerEnabled", true),
            c.optString("eveningPrayerTime", "21:00"), "prayer_evening", "")
    }

    /** Reagenda somente um tipo (chamado quando o aviso dispara). */
    fun rescheduleType(context: Context, type: String) {
        val c = loadConfig(context)
        when (type) {
            "quote" -> scheduleOrCancel(context, RC_QUOTE, c.optBoolean("morningQuoteEnabled", true),
                c.optString("morningQuoteTime", "07:00"), "quote", c.optString("morningQuoteCat", "Bom Dia"))
            "prayer_morning" -> scheduleOrCancel(context, RC_PRAYER_MORNING, c.optBoolean("morningPrayerEnabled", true),
                c.optString("morningPrayerTime", "07:30"), "prayer_morning", "")
            "prayer_evening" -> scheduleOrCancel(context, RC_PRAYER_EVENING, c.optBoolean("eveningPrayerEnabled", true),
                c.optString("eveningPrayerTime", "21:00"), "prayer_evening", "")
        }
    }

    private fun pendingFor(context: Context, requestCode: Int, type: String, category: String): PendingIntent {
        val intent = Intent(context, DailyNotificationReceiver::class.java).apply {
            action = "com.daniel.acordandocomsabedoria.ALARM_$requestCode"
            putExtra("type", type)
            putExtra("category", category)
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleOrCancel(
        context: Context, requestCode: Int, enabled: Boolean,
        hhmm: String, type: String, category: String
    ) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pendingFor(context, requestCode, type, category)
        am.cancel(pi)
        if (!enabled) return

        val parts = hhmm.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: 7
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(Calendar.getInstance())) add(Calendar.DAY_OF_YEAR, 1)
        }
        setExact(context, am, cal.timeInMillis, pi, type == "prayer_evening" || type == "prayer_morning")
    }

    private fun snoozePending(context: Context, slot: String): PendingIntent =
        if (slot == "morning") pendingFor(context, RC_SNOOZE_MORNING, "prayer_morning_snooze", "")
        else pendingFor(context, RC_SNOOZE, "prayer_evening_snooze", "")

    /** Adiar o alarme da oração (manhã ou noite) por alguns minutos. */
    fun scheduleSnooze(context: Context, slot: String = "evening") {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = snoozePending(context, slot)
        am.cancel(pi)
        setExact(context, am, System.currentTimeMillis() + SNOOZE_MINUTES * 60_000L, pi, true)
    }

    fun cancelSnooze(context: Context, slot: String = "evening") {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(snoozePending(context, slot))
    }

    private fun setExact(context: Context, am: AlarmManager, at: Long, pi: PendingIntent, asAlarmClock: Boolean) {
        val canExact = canExactInternal(am)
        try {
            if (canExact && asAlarmClock) {
                // Alarme "de despertador": o mais confiável do Android, mostra o ícone de alarme.
                val show = PendingIntent.getActivity(
                    context, 900, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
            } else if (canExact) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }

    fun canScheduleExact(context: Context): Boolean {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return canExactInternal(am)
    }

    private fun canExactInternal(am: AlarmManager): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
    }

    // ---------- Registro de "Rezado" (compartilhado com o app) ----------

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

    fun getPrayerLogs(context: Context): JSONObject {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("prayer_logs", null)
        return try { if (raw != null) JSONObject(raw) else JSONObject() } catch (e: Exception) { JSONObject() }
    }

    fun setPrayed(context: Context, date: String, slot: String, value: Boolean) {
        val logs = getPrayerLogs(context)
        val day = logs.optJSONObject(date) ?: JSONObject().apply {
            put("morning", false); put("evening", false)
        }
        day.put(slot, value)
        logs.put(date, day)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("prayer_logs", logs.toString()).apply()
    }

    fun isPrayed(context: Context, date: String, slot: String): Boolean =
        getPrayerLogs(context).optJSONObject(date)?.optBoolean(slot, false) ?: false
}
