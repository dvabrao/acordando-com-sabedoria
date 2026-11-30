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

/** Tela do alarme de oração — manhã ou noite (aparece até com a tela bloqueada). */
class PrayerAlarmActivity : AppCompatActivity() {

    private var slot = "evening"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showOverLockScreen()
        slot = intent?.getStringExtra("slot") ?: "evening"
        buildScreen()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        slot = intent.getStringExtra("slot") ?: "evening"
        buildScreen()
    }

    private fun dp(v: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    private fun buildScreen() {
        val morning = slot == "morning"

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(48), dp(24), dp(32))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (morning) intArrayOf(Color.parseColor("#F7B267"), Color.parseColor("#F4845F"), Color.parseColor("#3D5A80"))
                else intArrayOf(Color.parseColor("#0F1F38"), Color.parseColor("#22406B"))
            )
        }

        fun text(s: String, size: Float, bold: Boolean = false, color: String = "#FFFFFF", top: Int = 0) =
            TextView(this).apply {
                text = s
                setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
                setTextColor(Color.parseColor(color))
                gravity = Gravity.CENTER
                if (bold) setTypeface(typeface, Typeface.BOLD)
                setLineSpacing(0f, 1.25f)
                setShadowLayer(4f, 0f, 1f, Color.parseColor("#55000000"))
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

        if (morning) {
            root.addView(text("🌅", 56f))
            root.addView(text("Bom dia, graças a Deus!", 26f, bold = true, top = 8))
            root.addView(text("Antes de começar, ofereça o seu dia a Deus.", 16f, color = "#FFF4E6", top = 8))
            root.addView(text(
                "Senhor, eu vos ofereço este dia:\n" +
                        "meu trabalho, minhas alegrias e preocupações.\n" +
                        "Guiai os meus passos, protegei a minha família\n" +
                        "e fazei de mim instrumento do vosso amor.\nAmém.",
                18f, color = "#FFFFFF", top = 28
            ))
        } else {
            root.addView(text("🌙", 56f))
            root.addView(text("Oração antes de dormir", 26f, bold = true, top = 8))
            root.addView(text("Agradeça pelo dia que passou e entregue a noite a Deus.", 16f, color = "#C9D6EA", top = 8))
            root.addView(text(
                "Santo Anjo do Senhor, meu zeloso guardador,\n" +
                        "se a ti me confiou a piedade divina,\n" +
                        "sempre me rege, me guarda, me governa e ilumina.\nAmém.",
                18f, color = "#FFF6DD", top = 28
            ))
        }

        root.addView(button(DailyNotificationReceiver.prayedLabel(slot), "#F2C14E", "#1B2B45", 36) {
            DailyNotificationReceiver.markPrayed(this, slot)
            finishWithBlessing()
        })
        root.addView(button("📖  Abrir as orações no app", "#FFFFFF", "#1B2B45", 14) {
            DailyNotificationReceiver.stopPrayerAlarm(this, slot)
            AlarmScheduler.scheduleSnooze(this, slot) // se não marcar "Rezado", lembra de novo em 10 min
            startActivity(Intent(this, MainActivity::class.java).apply {
                putExtra("open", slot)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            })
            finish()
        })
        root.addView(button("⏰  Adiar ${AlarmScheduler.SNOOZE_MINUTES} minutos", "#33FFFFFF", "#FFFFFF", 14) {
            DailyNotificationReceiver.snooze(this, slot)
            finish()
        })

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            addView(root)
        })
    }

    private fun finishWithBlessing() {
        val morning = slot == "morning"
        val msg = if (morning) {
            if (DailyNotificationReceiver.isWeekend()) "🙏\n\nRezado!\nPode começar o dia.\nDeus abençoe!"
            else "🙏\n\nRezado!\nVamos trabalhar.\nDeus abençoe o seu dia!"
        } else "🙏\n\nRezado!\nDurma em paz.\nDeus cuida de você."
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor(if (morning) "#F4845F" else "#0F1F38"))
            addView(TextView(this@PrayerAlarmActivity).apply {
                text = msg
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
