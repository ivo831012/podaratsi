package bg.ivo.podaratsi

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import bg.ivo.podaratsi.data.PageReader
import bg.ivo.podaratsi.data.Remind
import bg.ivo.podaratsi.data.Store
import bg.ivo.podaratsi.ui.App
import bg.ivo.podaratsi.ui.C
import bg.ivo.podaratsi.ui.Draft
import bg.ivo.podaratsi.ui.Scr
import bg.ivo.podaratsi.ui.Tab
import bg.ivo.podaratsi.ui.Ui
import org.json.JSONTokener
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        C.dark = (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
        val first = !Store.ready
        Store.init(this)
        if (first) Store.clean()
        if (Store.fresh) migrate()
        if (savedInstanceState == null) handle(intent)
        Thread { runCatching { Store.autoBackup(this) } }.start()
        setContent {
            val sys = isSystemInDarkTheme()
            val dark = when (Store.db.prefs.theme) { "light" -> false; "dark" -> true; else -> sys }
            SideEffect { C.dark = dark }
            LaunchedEffect(dark) {
                val s = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(s, s)
            }
            App()
        }
    }

    /** Версия 1.0.2 пазеше данните в браузъра вътре в приложението. Четат се веднъж, от същата страница. */
    @SuppressLint("SetJavaScriptEnabled")
    private fun migrate() {
        val old = File(applicationInfo.dataDir, "app_webview")
        if (!old.exists()) return
        runCatching {
            val w = WebView(this)
            w.settings.javaScriptEnabled = true
            w.settings.domStorageEnabled = true
            w.webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    view.evaluateJavascript("localStorage.getItem('podaratsi.v1')") { v ->
                        if (Store.fresh || Store.db.people.isEmpty()) {
                            val n = Store.migrate(runCatching { JSONTokener(v).nextValue() as? String }.getOrNull())
                            if (n > 0) { Ui.say("Прехвърлих всичко от старата версия: $n ${if (n == 1) "човек" else "души"}"); runCatching { Remind.schedule(applicationContext) } }
                        }
                        view.destroy()
                    }
                }
            }
            w.loadUrl("file:///android_asset/index.html")
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }

    private fun handle(i: Intent?) {
        i ?: return
        i.getStringExtra("open")?.let { id ->
            i.removeExtra("open"); Ui.sheet = null
            Ui.open(Tab.PEOPLE)
            if (id == "xmas") Ui.go(Scr.Christmas) else if (Store.db.person(id) != null) Ui.go(Scr.One(id))
            return
        }
        if (i.action != Intent.ACTION_SEND) return
        val text = i.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val url = PageReader.extractUrl(text).orEmpty()
        @Suppress("DEPRECATION")
        val img: Uri? = if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) else i.getParcelableExtra(Intent.EXTRA_STREAM)
        val title = i.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().ifEmpty { text.replace(url, "").trim() }.lines().first().trim().take(120)
        i.action = null
        if (url.isNotEmpty() || title.isNotEmpty() || img != null) Ui.share(Draft(url, title, img))
    }
}
