package com.phonecam.app.ui

import android.content.Context
import android.graphics.SurfaceTexture
import android.view.TextureView
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.phonecam.app.Streamer
import org.webrtc.EglBase
import org.webrtc.EglRenderer
import org.webrtc.GlRectDrawer
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import java.util.concurrent.CountDownLatch

/** Prévia da câmera numa moldura branca de cantos arredondados, sem cortar a imagem. */
@Composable
fun VideoPreview(streamer: Streamer, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // 0 enquanto não chega o primeiro quadro.
    var ratio by remember(streamer) { mutableFloatStateOf(0f) }
    val view = remember(streamer) {
        VideoTextureView(context, streamer.egl.eglBaseContext) { ratio = it }
    }
    DisposableEffect(streamer) {
        streamer.addPreview(view)
        onDispose {
            streamer.removePreview(view)
            view.release()
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(360.dp)
            .softShadow(CardShape, radius = 28.dp, y = 10.dp, alpha = 0.22f)
            .clip(CardShape)
            .background(Brand.White),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { view },
            // Mesma sobra branca dos quatro lados e a imagem com cantos arredondados.
            modifier = Modifier.padding(12.dp).aspectRatio(if (ratio > 0f) ratio else 3f / 4f).clip(ButtonShape),
        )
        // Nome completo para não cair na variante de ColumnScope.
        androidx.compose.animation.AnimatedVisibility(visible = ratio == 0f, exit = fadeOut(tween(Motion.SLOW))) {
            Box(Modifier.fillMaxSize().background(Brand.White), contentAlignment = Alignment.Center) {
                Radar(size = 140.dp, coreSize = 56.dp, color = Brand.Sky400) {
                    LensLogo(Modifier.size(56.dp), animate = false)
                }
            }
        }
    }
}

/**
 * Como o SurfaceViewRenderer do WebRTC, mas em TextureView: aceita cantos arredondados,
 * transparência e acompanha as transições de tela.
 */
private class VideoTextureView(
    context: Context,
    eglContext: EglBase.Context,
    private val onRatio: (Float) -> Unit,
) : TextureView(context), TextureView.SurfaceTextureListener, VideoSink {

    private val renderer = EglRenderer("preview").apply { init(eglContext, EglBase.CONFIG_PLAIN, GlRectDrawer()) }
    private var lastRatio = 0f

    init {
        surfaceTextureListener = this
    }

    override fun onFrame(frame: VideoFrame) {
        val ratio = frame.rotatedWidth.toFloat() / frame.rotatedHeight
        if (ratio != lastRatio) {
            lastRatio = ratio
            post { onRatio(ratio) }
        }
        renderer.onFrame(frame)
    }

    fun release() = renderer.release()

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        renderer.createEglSurface(surface)
        layoutRatio(width, height)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) =
        layoutRatio(width, height)

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        // Espera o render soltar a superfície antes de o sistema destruí-la.
        val done = CountDownLatch(1)
        renderer.releaseEglSurface { done.countDown() }
        runCatching { done.await(1, java.util.concurrent.TimeUnit.SECONDS) }
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    private fun layoutRatio(width: Int, height: Int) {
        if (height > 0) renderer.setLayoutAspectRatio(width.toFloat() / height)
    }
}
