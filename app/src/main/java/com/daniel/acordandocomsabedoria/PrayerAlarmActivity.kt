package com.daniel.acordandocomsabedoria

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/** Tela do alarme da oração da noite (aparece até com a tela bloqueada). */
class PrayerAlarmActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()

        val dp = { v: Int -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt() }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(48), dp(24), dp(32))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.parseColor("#0F1F38"), Color.parseColor("#22406B"))
            )
        }

        fun text(s: String, size: Float, bold: Boolean = false, color: String = "#FFFFFF", top: Int = 0) =
            TextView(this).apply {
                this.text = s
                setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
                setTextColor(Color.parseColor(color))
                gravity = Gravity.CENTER
                if (bold) setTypeface(typeface, Typeface.BOLD)
                setLineSpacing(0f, 1.25f)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(top) }
            }

        fun button(label: String, bg: String, fg: String, top: Int, onClick: () -> Unit) =
            Button(this).apply {
                text = label
                isAllCaps = false
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
                setTextColor(Color.parseColor(fg))
                background = GradientDrawable().apply {
                    cornerRadius = dp(28).toFloat(); setColor(Color.parseColor(bg))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(60)
                ).apply { topMargin = dp(top) }
                setOnClickListener { onClick() }
            }

        root.addView(text("🌙", 56f))
        root.addView(text("Oração antes de dormir", 26f, bold = true, top = 8))
        root.addView(text("Agradeça pelo dia que passou e entregue a noite a Deus.", 16f, color = "#C9D6EA", top = 8))

        val prayer = "Santo Anjo do Senhor, meu zeloso guardador,\n" +
                "se a ti me confiou a piedade divina,\n" +
                "sempre me rege, me guarda, me governa e ilumina.\nAmém."
        root.addView(text(prayer, 18f, color = "#FFF6DD", top = 28))

        root.addView(button("🙏  Rezado, posso dormir em paz", "#F2C14E", "#1B2B45", 36) {
            DailyNotificationReceiver.markEveningPrayed(this)
            finishWithGoodNight()
        })
        root.addView(button("📖  Abrir as orações no app", "#FFFFFF", "#1B2B45", 14) {
            DailyNotificationReceiver.stopEveningAlarm(this)
            AlarmScheduler.scheduleSnooze(this) // se não marcar "Rezado", lembra de novo em 10 min
            startActivity(Intent(this, MainActivity::class.java).apply {
                putExtra("open", "evening")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            })
            finish()
        })
        root.addView(button("⏰  Adiar ${AlarmScheduler.SNOOZE_MINUTES} minutos", "#33FFFFFF", "#FFFFFF", 14) {
            DailyNotificationReceiver.snoozeEvening(this)
            finish()
        })

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        })
    }

    private fun finishWithGoodNight() {
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#0F1F38"))
            addView(TextView(this@PrayerAlarmActivity).apply {
                text = "🙏\n\nRezado!\nDurma em paz.\nDeus cuida de você."
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f)
                gravity = Gravity.CENTER
            })
        })
        window.decorView.postDelayed({ finish() }, 2500)
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                        WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}
