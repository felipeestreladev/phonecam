package com.phonecam.app.ui

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter

/** QR em ink sobre branco, com a margem padrão do zxing (zona de silêncio) mais a moldura. */
@Composable
fun QrCode(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    // A moldura fica parada; só o desenho troca.
    Box(modifier.background(Brand.White, shape).border(2.dp, Brand.Blue100, shape).padding(8.dp)) {
        AnimatedContent(
            text,
            transitionSpec = {
                (fadeIn(tween(Motion.SLOW)) + scaleIn(tween(Motion.SLOW), 0.9f)) togetherWith fadeOut(tween(Motion.MEDIUM))
            },
            label = "qr",
        ) { shown -> QrImage(shown) }
    }
}

@Composable
private fun QrImage(text: String) {
    val image = remember(text) {
        // Um pixel por quadradinho, ampliado sem filtro na tela: gerar grande travava a animação.
        val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, 1, 1)
        val size = matrix.width
        val dark = Brand.Ink.toArgb()
        val light = Brand.White.toArgb()
        val pixels = IntArray(size * size) { if (matrix.get(it % size, it / size)) dark else light }
        Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    Image(
        image,
        contentDescription = "QR code de acesso",
        filterQuality = FilterQuality.None,
        modifier = Modifier.size(208.dp),
    )
}
