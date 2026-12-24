package com.phonecam.app

import android.content.Context
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.CapturerObserver
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import org.webrtc.audio.JavaAudioDeviceModule
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Captura câmera e microfone uma vez só e abre uma conexão WebRTC por cliente.
 * Tudo que mexe no WebRTC roda na mesma thread ([executor]).
 */
class Streamer(
    private val context: Context,
    private val compat: Compat,
    private val onViewerCount: (Int) -> Unit,
    private val onCameraChanged: (CameraInfo) -> Unit,
    private val onError: (String) -> Unit,
    private val onCameraBack: () -> Unit,
) : WebServer.Listener {

    private class Peer(val viewer: WebServer.Viewer, val connection: PeerConnection)

    private val executor = Executors.newSingleThreadScheduledExecutor()
    // Só para os aparelhos antigos, quando não há conexão WebRTC usando o microfone.
    private val mic = Mic { data, rate -> compat.audio.publish(data, rate) }
    private var shownViewers = 0
    private var lastPicture = 0L
    private val peers = HashMap<Int, Peer>()
    private val reopening = AtomicBoolean()

    val egl: EglBase = EglBase.create()
    private val enumerator: Camera2Enumerator
    val cameras: List<CameraInfo>

    @Volatile
    var current: CameraInfo
        private set

    private val prefs = context.getSharedPreferences("camera", Context.MODE_PRIVATE)

    // Giro escolhido no celular-câmera, para quando ele fica preso deitado ou de cabeça para baixo.
    // Vale para quem assiste, para as fotos e para a prévia; cada lente guarda o dela.
    @Volatile
    private var turn = 0

    private lateinit var factory: PeerConnectionFactory
    private lateinit var capturer: CameraVideoCapturer
    private lateinit var textureHelper: SurfaceTextureHelper
    private lateinit var videoSource: VideoSource
    private lateinit var videoTrack: VideoTrack
    private lateinit var audioSource: AudioSource
    private lateinit var audioTrack: AudioTrack

    init {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context).createInitializationOptions(),
        )
        enumerator = Camera2Enumerator(context)
        cameras = listCameras(enumerator)
        check(cameras.isNotEmpty()) { "Nenhuma câmera encontrada" }
        current = cameras.firstOrNull { enumerator.isBackFacing(it.id) } ?: cameras.first()
    }

    fun start() {
        executor.submit(::open).get()
    }

    private fun open() {
        val audioModule = JavaAudioDeviceModule.builder(context)
            .setAudioSource(MediaRecorder.AudioSource.MIC)
            // Vigia precisa ouvir o ambiente: supressor de ruído apagaria os sons baixos.
            .setUseHardwareAcousticEchoCanceler(false)
            .setUseHardwareNoiseSuppressor(false)
            // Com conexões WebRTC abertas o som dos aparelhos antigos vem daqui.
            .setSamplesReadyCallback { compat.audio.publish(it.data, it.sampleRate, it.channelCount) }
            .createAudioDeviceModule()
        factory = PeerConnectionFactory.builder()
            // Sem o monitor de rede o WebRTC enxerga também a interface do roteador do próprio celular (hotspot).
            .setOptions(PeerConnectionFactory.Options().apply { disableNetworkMonitor = true })
            .setAudioDeviceModule(audioModule)
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
        audioModule.release()

        capturer = enumerator.createCapturer(current.id, cameraEvents)
        textureHelper = SurfaceTextureHelper.create("capture", egl.eglBaseContext)
        videoSource = factory.createVideoSource(false)
        turn = savedTurn(current)
        capturer.initialize(textureHelper, context, turned(videoSource.capturerObserver))
        capturer.startCapture(WIDTH, HEIGHT, FPS)
        videoTrack = factory.createVideoTrack("video", videoSource)

        audioSource = factory.createAudioSource(
            MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "false"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "false"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
            },
        )
        audioTrack = factory.createAudioTrack("audio", audioSource)
        videoTrack.addSink(compatPictures)
        executor.scheduleWithFixedDelay({ runCatching(::watchOldViewers) }, 1, 1, TimeUnit.SECONDS)
    }

    private fun savedTurn(camera: CameraInfo) = prefs.getInt("turn:${camera.id}", 0)

    /** Soma o giro à rotação que a câmera já informa em cada quadro, sem copiar a imagem. */
    private fun turned(target: CapturerObserver) = object : CapturerObserver by target {
        override fun onFrameCaptured(frame: VideoFrame) {
            val extra = turn
            val out = if (extra == 0) frame else VideoFrame(frame.buffer, (frame.rotation + extra) % 360, frame.timestampNs)
            target.onFrameCaptured(out)
        }
    }

    fun rotate() = onRtc {
        turn = (turn + 90) % 360
        prefs.edit().putInt("turn:${current.id}", turn).apply()
    }

    private fun watchOldViewers() {
        if (compat.audio.listening && peers.isEmpty()) mic.start() else mic.stop()
        reportViewers()
    }

    private fun reportViewers() {
        val count = peers.size + compat.frames.viewers
        if (count == shownViewers) return
        shownViewers = count
        onViewerCount(count)
    }

    /** Gera as fotos dos aparelhos antigos, só enquanto algum estiver assistindo. */
    private val compatPictures = VideoSink { frame ->
        val now = System.currentTimeMillis()
        if (!compat.frames.wanted || now - lastPicture < PICTURE_EVERY_MS) return@VideoSink
        lastPicture = now
        val buffer = frame.buffer
        val half = buffer.cropAndScale(0, 0, buffer.width, buffer.height, buffer.width / 4 * 2, buffer.height / 4 * 2)
        val yuv = half.toI420()
        half.release()
        if (yuv == null) return@VideoSink
        val image = Nv21.Image(nv21(yuv), yuv.width, yuv.height)
        yuv.release()
        val upright = Nv21.rotate(image.data, image.width, image.height, frame.rotation)
        compat.frames.publish(Nv21.jpeg(upright))
    }

    private fun nv21(source: VideoFrame.I420Buffer): ByteArray {
        val width = source.width
        val height = source.height
        val out = ByteArray(width * height * 3 / 2)
        for (row in 0 until height) {
            for (column in 0 until width) out[row * width + column] = source.dataY.get(row * source.strideY + column)
        }
        var at = width * height
        for (row in 0 until height / 2) {
            for (column in 0 until width / 2) {
                out[at++] = source.dataV.get(row * source.strideV + column)
                out[at++] = source.dataU.get(row * source.strideU + column)
            }
        }
        return out
    }

    fun addPreview(sink: VideoSink) = onRtc { videoTrack.addSink(sink) }

    fun removePreview(sink: VideoSink) = onRtc { videoTrack.removeSink(sink) }

    fun selectCamera(camera: CameraInfo) = onRtc {
        if (camera.id == current.id) return@onRtc
        capturer.switchCamera(
            object : CameraVideoCapturer.CameraSwitchHandler {
                override fun onCameraSwitchDone(isFrontCamera: Boolean) = onRtc {
                    current = camera
                    turn = savedTurn(camera)
                    onCameraChanged(camera)
                    peers.values.forEach { it.viewer.send(cameraMessage()) }
                }

                override fun onCameraSwitchError(error: String) = onError("Não deu para trocar de câmera: $error")
            },
            camera.id,
        )
    }

    fun disconnectAll() = onRtc { kickAll() }

    private fun kickAll() {
        peers.values.toList().forEach {
            it.viewer.kick("encerrado")
            drop(it.viewer.id)
        }
    }

    fun stop() {
        onRtc {
            kickAll()
            mic.stop()
            // Cada passo isolado: se o start falhou no meio, o resto ainda é liberado.
            listOf<() -> Unit>(
                { capturer.stopCapture() },
                { capturer.dispose() },
                { videoTrack.dispose() },
                { videoSource.dispose() },
                { audioTrack.dispose() },
                { audioSource.dispose() },
                { textureHelper.dispose() },
                { factory.dispose() },
                { egl.release() },
            ).forEach { runCatching(it) }
        }
        executor.shutdown()
        executor.awaitTermination(3, TimeUnit.SECONDS)
    }

    override fun onViewerJoined(viewer: WebServer.Viewer) = onRtc {
        if (peers.size >= MAX_VIEWERS) {
            viewer.send(JSONObject().put("type", "denied").put("reason", "Limite de $MAX_VIEWERS clientes."))
            viewer.kick("lotado")
            return@onRtc
        }
        val config = PeerConnection.RTCConfiguration(emptyList()).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        mic.stop()
        val connection = factory.createPeerConnection(config, observer(viewer)) ?: run {
            viewer.kick("erro")
            return@onRtc
        }
        val sendOnly = RtpTransceiver.RtpTransceiverInit(
            RtpTransceiver.RtpTransceiverDirection.SEND_ONLY,
            listOf("cam"),
        )
        val video = connection.addTransceiver(videoTrack, sendOnly)
        connection.addTransceiver(audioTrack, sendOnly)
        video.sender.parameters.let { parameters ->
            parameters.encodings.forEach { it.maxBitrateBps = MAX_BITRATE }
            video.sender.parameters = parameters
        }
        peers[viewer.id] = Peer(viewer, connection)
        reportViewers()

        viewer.send(cameraMessage())
        connection.createOffer(
            object : SimpleSdpObserver() {
                override fun onCreateSuccess(description: SessionDescription) = onRtc {
                    if (peers[viewer.id]?.connection !== connection) return@onRtc
                    connection.setLocalDescription(SimpleSdpObserver(), description)
                    viewer.send(JSONObject().put("type", "offer").put("sdp", description.description))
                }
            },
            MediaConstraints(),
        )
    }

    override fun onViewerMessage(viewer: WebServer.Viewer, message: JSONObject) = onRtc {
        val connection = peers[viewer.id]?.connection ?: return@onRtc
        when (message.optString("type")) {
            "answer" -> connection.setRemoteDescription(
                SimpleSdpObserver(),
                SessionDescription(SessionDescription.Type.ANSWER, message.getString("sdp")),
            )
            "candidate" -> connection.addIceCandidate(
                IceCandidate(
                    message.optString("sdpMid"),
                    message.optInt("sdpMLineIndex"),
                    message.getString("candidate"),
                ),
            )
        }
    }

    override fun onViewerLeft(viewer: WebServer.Viewer) = onRtc { drop(viewer.id) }

    private fun drop(id: Int) {
        val peer = peers.remove(id) ?: return
        peer.connection.dispose()
        reportViewers()
    }

    private fun cameraMessage() = JSONObject().put("type", "camera").put("label", current.label)

    private fun observer(viewer: WebServer.Viewer) = object : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) {
            viewer.send(
                JSONObject()
                    .put("type", "candidate")
                    .put("candidate", candidate.sdp)
                    .put("sdpMid", candidate.sdpMid)
                    .put("sdpMLineIndex", candidate.sdpMLineIndex),
            )
        }

        override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
            Log.i(TAG, "Cliente ${viewer.id}: $newState")
            if (newState == PeerConnection.PeerConnectionState.FAILED) viewer.kick("falhou")
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState) = Unit
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) = Unit
        override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) = Unit
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) = Unit
        override fun onAddStream(stream: MediaStream) = Unit
        override fun onRemoveStream(stream: MediaStream) = Unit
        override fun onDataChannel(channel: org.webrtc.DataChannel) = Unit
        override fun onRenegotiationNeeded() = Unit
        override fun onTrack(transceiver: RtpTransceiver) = Unit
    }

    private val cameraEvents = object : CameraVideoCapturer.CameraEventsHandler {
        override fun onCameraError(error: String) = cameraLost("Erro na câmera: $error")
        override fun onCameraDisconnected() = cameraLost("Outro app assumiu a câmera.")
        override fun onCameraFreezed(error: String) = cameraLost("A câmera travou: $error")
        override fun onCameraOpening(cameraName: String) = Unit
        override fun onFirstFrameAvailable() = onCameraBack()
        override fun onCameraClosed() = Unit
    }

    /** Com "religar sozinho", insiste até a câmera voltar (outro app pode estar usando). */
    private fun cameraLost(message: String) {
        onError(message)
        if (!Reconnect.isEnabled(context) || !reopening.compareAndSet(false, true)) return
        Handler(Looper.getMainLooper()).postDelayed({
            onRtc {
                reopening.set(false)
                capturer.stopCapture()
                capturer.startCapture(WIDTH, HEIGHT, FPS)
            }
        }, REOPEN_DELAY_MS)
    }

    private open class SimpleSdpObserver : SdpObserver {
        override fun onCreateSuccess(description: SessionDescription) = Unit
        override fun onSetSuccess() = Unit
        override fun onCreateFailure(error: String) {
            Log.e(TAG, "createOffer: $error")
        }
        override fun onSetFailure(error: String) {
            Log.e(TAG, "setDescription: $error")
        }
    }

    /** Executa na thread do WebRTC; depois de [stop] as chamadas atrasadas são ignoradas. */
    private fun onRtc(block: () -> Unit) {
        if (executor.isShutdown) return
        runCatching {
            executor.execute {
                runCatching(block).onFailure {
                    Log.e(TAG, "Erro no WebRTC", it)
                    onError(it.message ?: "Erro no WebRTC")
                }
            }
        }
    }

    private companion object {
        const val TAG = "Streamer"
        const val WIDTH = 1280
        const val HEIGHT = 720
        const val FPS = 30
        const val MAX_BITRATE = 2_500_000
        const val MAX_VIEWERS = 6
        const val PICTURE_EVERY_MS = 80L
        const val REOPEN_DELAY_MS = 4_000L
    }
}
