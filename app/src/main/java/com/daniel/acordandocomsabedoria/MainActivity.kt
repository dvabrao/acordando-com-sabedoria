package com.daniel.acordandocomsabedoria

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.webkit.JavascriptInterface
import java.util.Locale
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import android.graphics.Color
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var pageLoaded = false
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private fun ttsDone() {
        runOnUiThread { if (::webView.isInitialized) webView.evaluateJavascript("window.BD_TTS_DONE&&window.BD_TTS_DONE()", null) }
    }

    // Leitura em voz alta da Bíblia e da Área Kids: voz feminina em português do Brasil, quando o aparelho tiver
    private fun setupTts() {
        tts = TextToSpeech(this) { status ->
            val t = tts
            if (status == TextToSpeech.SUCCESS && t != null) {
                val br = Locale("pt", "BR")
                t.language = br
                try {
                    val vs = t.voices?.filter { it.locale.language == "pt" && it.locale.country.equals("BR", true) }.orEmpty()
                    val female = vs.filter { v -> v.name.contains("female", true) || v.name.contains("-afs", true) || v.name.contains("-pte", true) }
                    val pick = female.firstOrNull { !it.isNetworkConnectionRequired } ?: female.firstOrNull()
                    if (pick != null) t.voice = pick
                } catch (e: Exception) { }
                t.setSpeechRate(0.95f)
                t.setPitch(1.0f)
                t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { if (utteranceId == "bd_end") ttsDone() }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { if (utteranceId == "bd_end") ttsDone() }
                    override fun onError(utteranceId: String?, errorCode: Int) { if (utteranceId == "bd_end") ttsDone() }
                })
                ttsReady = true
            }
        }
    }

    private fun splitForTts(text: String): List<String> {
        val parts = Regex("[^.!?;:]+[.!?;:]*\\s*").findAll(text).map { it.value }.toList().ifEmpty { listOf(text) }
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        for (p in parts) {
            if (cur.length + p.length > 1500 && cur.isNotEmpty()) { out.add(cur.toString()); cur.setLength(0) }
            cur.append(p)
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Android 15+ desenha o app por baixo das barras do sistema.
        // Aqui o conteúdo recebe um espaço exato acima dos 3 botões e abaixo da barra de hora/bateria.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val barColor = Color.parseColor("#111A2E")
        @Suppress("DEPRECATION")
        window.statusBarColor = barColor
        @Suppress("DEPRECATION")
        window.navigationBarColor = barColor
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        requestNotificationPermissionIfNeeded()
        AlarmScheduler.createNotificationChannel(this)
        AlarmScheduler.rescheduleAllFromPrefs(this)

        webView = WebView(this)
        val container = FrameLayout(this).apply {
            setBackgroundColor(barColor)
            addView(webView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }
        ViewCompat.setOnApplyWindowInsetsListener(container) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        setContentView(container)

        val settings: WebSettings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = true

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("mailto:")) {
                    startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse(url)))
                    return true
                }
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: Exception) { }
                    return true
                }
                return false
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                pageLoaded = true
            }
        }

        setupTts()
        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
        val open = intent?.getStringExtra("open").orEmpty()
        webView.loadUrl("file:///android_asset/index.html?android=1" + if (open.isNotEmpty()) "&open=$open" else "")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val open = intent.getStringExtra("open").orEmpty()
        if (open.isNotEmpty() && pageLoaded) {
            webView.evaluateJavascript("window.acsHandleOpen && window.acsHandleOpen('$open')", null)
        }
    }

    override fun onResume() {
        super.onResume()
        // Traz para o app o que foi marcado direto na notificação ("Rezado")
        if (pageLoaded) webView.evaluateJavascript("window.acsSyncNative && window.acsSyncNative()", null)
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun speak(text: String) {
            runOnUiThread {
                val t = tts
                if (t == null || !ttsReady) { ttsDone(); return@runOnUiThread }
                t.stop()
                val chunks = splitForTts(text)
                chunks.forEachIndexed { i, c ->
                    t.speak(c, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, if (i == chunks.size - 1) "bd_end" else "bd_$i")
                }
            }
        }

        @JavascriptInterface
        fun stopSpeaking() {
            runOnUiThread { tts?.stop() }
        }

        @JavascriptInterface
        fun saveSchedule(configJson: String) {
            AlarmScheduler.saveAndSchedule(this@MainActivity, configJson)
        }

        @JavascriptInterface
        fun showTestNotification(text: String, author: String) {
            DailyNotificationReceiver.showNow(
                this@MainActivity, "☀️ Acordando com Sabedoria", "“$text” — $author", 999, "quote"
            )
        }

        /** Testa o alarme da noite na hora (som + botões Rezado/Adiar). */
        @JavascriptInterface
        fun testEveningAlarm() {
            DailyNotificationReceiver.showPrayerAlarm(this@MainActivity, "evening")
        }

        /** Testa o alarme da oração ("morning" ou "evening"). */
        @JavascriptInterface
        fun testPrayerAlarm(slot: String) {
            DailyNotificationReceiver.showPrayerAlarm(this@MainActivity, if (slot == "morning") "morning" else "evening")
        }

        /** O app avisa quando a oração foi marcada/desmarcada (o alarme da noite não toca se já rezou). */
        @JavascriptInterface
        fun setPrayed(date: String, slot: String, value: Boolean) {
            AlarmScheduler.setPrayed(this@MainActivity, date, slot, value)
            if (value && date == AlarmScheduler.todayKey() && (slot == "morning" || slot == "evening")) {
                AlarmScheduler.cancelSnooze(this@MainActivity, slot)
                DailyNotificationReceiver.stopPrayerAlarm(this@MainActivity, slot)
            }
        }

        /** Registros feitos pela notificação/tela do alarme, para o app sincronizar a meta. */
        @JavascriptInterface
        fun getPrayerLogs(): String = AlarmScheduler.getPrayerLogs(this@MainActivity).toString()

        /** Situação das permissões que fazem o aviso chegar na hora certa. */
        @JavascriptInterface
        fun getPermissionStatus(): String {
            val nm = getSystemService(NotificationManager::class.java)
            val notifOk = nm?.areNotificationsEnabled() ?: true
            val exactOk = AlarmScheduler.canScheduleExact(this@MainActivity)
            val fullOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) nm?.canUseFullScreenIntent() ?: true else true
            return "{\"notifications\":$notifOk,\"exact\":$exactOk,\"fullScreen\":$fullOk}"
        }

        @JavascriptInterface
        fun openExactAlarmSettings() {
            runOnUiThread {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
                    }
                } catch (e: Exception) { openAppSettings() }
            }
        }

        @JavascriptInterface
        fun openFullScreenSettings() {
            runOnUiThread {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
                    } else openAppSettings()
                } catch (e: Exception) { openAppSettings() }
            }
        }

        @JavascriptInterface
        fun openNotificationSettings() {
            runOnUiThread {
                try {
                    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                } catch (e: Exception) { openAppSettings() }
            }
        }

        private fun openAppSettings() {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }

        @JavascriptInterface
        fun shareText(message: String) {
            val sendIntent = Intent().apply {
                action = Intent.ACTION_SEND
                putExtra(Intent.EXTRA_TEXT, message)
                type = "text/plain"
            }
            startActivity(Intent.createChooser(sendIntent, "Compartilhar frase"))
        }
    }
}
