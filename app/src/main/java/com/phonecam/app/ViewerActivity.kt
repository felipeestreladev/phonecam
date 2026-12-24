package com.phonecam.app

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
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
    private var loading by mutableStateOf(true)
    private var failed by mutableStateOf(false)

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val url = intent.getStringExtra(EXTRA_URL) ?: return finish()
        web = WebView(this).apply {
            setBackgroundColor(Brand.Mist.toArgb())
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = false
            // Sem um WebViewClient próprio o WebView mandaria links para o navegador externo.
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String?) {
                    // Fundo liso no app: os brilhos da página deixariam uma emenda junto às barras do sistema.
                    view.evaluateJavascript(FLAT_BACKGROUND, null)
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

    override fun onDestroy() {
        if (::web.isInitialized) web.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URL = "url"
        private const val FLAT_BACKGROUND = "document.head.insertAdjacentHTML('beforeend'," +
            "'<style>#login,#watch{background:#F4F8FF!important}</style>')"
    }
}
