package com.phonecam.lite

import android.graphics.SurfaceTexture
import android.hardware.Camera
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import com.phonecam.app.FrameHub
import com.phonecam.app.Nv21
import java.io.IOException
import kotlin.math.abs

/** Câmera pela API antiga, sem precisar de tela: os quadros viram fotos só quando alguém vê. */
@Suppress("DEPRECATION")
class Cam(private val frames: FrameHub, private val onError: (String?) -> Unit) {
    private val thread = HandlerThread("camera").apply { start() }
    private val handler = Handler(thread.looper)
    private var camera: Camera? = null
    private var surface: SurfaceTexture? = null
    private var lastPicture = 0L

    @Volatile
    var id = 0
        private set

    /** "Traseira" ou "Frontal". */
    @Volatile
    var label = "Traseira"
        private set

    /** Giro extra escolhido no botão, somado ao do sensor. */
    @Volatile
    var turn = 0

    val count: Int
        get() = Camera.getNumberOfCameras()

    fun start(cameraId: Int) {
        id = cameraId
        handler.post(::open)
    }

    fun next() {
        if (count < 2) return
        handler.post {
            release()
            id = (id + 1) % count
            frames.clear()
            open()
        }
    }

    fun stop() {
        handler.post {
            release()
            thread.quit()
        }
        thread.join(3000)
    }

    private fun open() {
        try {
            val info = Camera.CameraInfo().also { Camera.getCameraInfo(id, it) }
            val opened = Camera.open(id)
            label = if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) "Frontal" else "Traseira"
            camera = opened
            val parameters = opened.parameters
            val size = parameters.supportedPreviewSizes.minByOrNull { abs(it.width * it.height - 640 * 480) }!!
            parameters.setPreviewSize(size.width, size.height)
            if (parameters.supportedFocusModes?.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO) == true) {
                parameters.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO
            }
            opened.parameters = parameters
            surface = SurfaceTexture(10).also(opened::setPreviewTexture)
            val bytes = size.width * size.height * 3 / 2
            opened.addCallbackBuffer(ByteArray(bytes))
            opened.setPreviewCallbackWithBuffer { data, source ->
                val now = System.currentTimeMillis()
                if (data != null && frames.wanted && now - lastPicture >= PICTURE_EVERY_MS) {
                    lastPicture = now
                    val upright = Nv21.rotate(data, size.width, size.height, info.orientation + turn)
                    frames.publish(Nv21.jpeg(upright))
                }
                if (data != null) source.addCallbackBuffer(data)
            }
            opened.setErrorCallback { error, _ -> retry("Erro na câmera ($error)") }
            opened.startPreview()
            onError(null)
        } catch (e: RuntimeException) {
            retry("Não deu para abrir a câmera", e)
        } catch (e: IOException) {
            retry("Não deu para abrir a câmera", e)
        }
    }

    /** Outro app pode estar com a câmera: insiste até ela voltar. */
    private fun retry(message: String, cause: Exception? = null) {
        Log.w("Cam", message, cause)
        onError(message)
        handler.postDelayed({
            release()
            open()
        }, RETRY_MS)
    }

    private fun release() {
        handler.removeCallbacksAndMessages(null)
        camera?.let {
            runCatching { it.setPreviewCallbackWithBuffer(null) }
            runCatching { it.stopPreview() }
            it.release()
        }
        camera = null
        surface?.release()
        surface = null
    }

    private companion object {
        const val PICTURE_EVERY_MS = 80L
        const val RETRY_MS = 4_000L
    }
}
