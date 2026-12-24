package com.phonecam.app

import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import com.phonecam.app.ui.Brand
import com.phonecam.app.ui.PhoneCamTheme
import com.phonecam.app.ui.ViewerScreen

/** Modo cliente no app: abre a mesma página que o navegador abriria. */
class ViewerActivity : ComponentActivity() {

    private lateinit var web: WebView
    private var address = ""
    private var loading by mutableStateOf(true)
    private var failed by mutableStateOf(false)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val url = intent.getStringExtra(EXTRA_URL) ?: return finish()
        // O endereço com que a câmera está salva, para achar o giro dela.
        address = Uri.parse(url).encodedAuthority.orEmpty()
        web = WebView(this).apply {
            setBackgroundColor(Brand.Mist.toArgb())
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            addJavascriptInterface(Page(), "PhoneCamApp")
            // Sem um WebViewClient próprio o WebView mandaria links para o navegador externo.
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    // Fundo liso no app: os brilhos da página deixariam uma emenda junto às barras do sistema.
                    view.evaluateJavascript(FLAT_BACKGROUND, null)
                    view.evaluateJavascript(LEAVE_TO_APP, null)
                    loading = false
                }

                override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                    if (request.isForMainFrame) failed = true
                }
            }
            loadUrl(url)
        }
        setContent {
            PhoneCamTheme {
                ViewerScreen(
                    web = web,
                    loading = loading,
                    failed = failed,
                    onRetry = {
                        failed = false
                        loading = true
                        web.loadUrl(url)
                    },
                    onClose = ::finish,
                )
            }
        }
    }

    /** O que a página pode pedir ao app. */
    private inner class Page {
        @JavascriptInterface
        fun leave(reason: String) = runOnUiThread {
            if (isFinishing) return@runOnUiThread
            if (reason.isNotBlank()) {
                val message = if (reason.startsWith("Código")) "A câmera trocou de código." else reason.take(120)
                Toast.makeText(this@ViewerActivity, message, Toast.LENGTH_LONG).show()
            }
            finish()
        }

        /** Graus salvos nesta câmera para a lente, ou -1 se ainda não foi girada. */
        @JavascriptInterface
        fun turn(lens: String): Int =
            SavedCameras.turn(SavedCameras.load(this@ViewerActivity), address, lens) ?: -1

        @JavascriptInterface
        fun setTurn(lens: String, degrees: Int) {
            val list = SavedCameras.load(this@ViewerActivity)
            SavedCameras.save(this@ViewerActivity, SavedCameras.setTurn(list, address, lens, degrees))
        }
    }

    override fun onDestroy() {
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URL = "url"
        private const val FLAT_BACKGROUND = "document.head.insertAdjacentHTML('beforeend'," +
            "'<style>#login,#watch{background:#F4F8FF!important}</style>')"

        // No app, a entrada é a lista de câmeras: a tela de código da página nunca aparece. "Sair" (ou o
        // código recusado) fecha o vídeo. Feito daqui para valer também com câmeras de versão antiga.
        private const val LEAVE_TO_APP = """(() => {
            const login = document.getElementById('login');
            if (!login || window.phonecamLeave) return;
            window.phonecamLeave = true;
            login.style.visibility = 'hidden';
            document.addEventListener('click', event => {
              if (!event.target.closest('#leave')) return;
              event.stopPropagation();
              PhoneCamApp.leave('');
            }, true);
            const refused = () => {
              if (!login.hidden) PhoneCamApp.leave(document.getElementById('error')?.textContent || '');
            };
            new MutationObserver(refused).observe(login, { attributes: true, attributeFilter: ['hidden'] });
            refused();
        })()"""
    }
}
