package com.phonecam.app

import org.webrtc.CameraEnumerator

data class CameraInfo(val id: String, val label: String)

/** Lista as câmeras com nomes que fazem sentido para uma pessoa. */
fun listCameras(enumerator: CameraEnumerator): List<CameraInfo> {
    var back = 0
    var front = 0
    var other = 0
    fun numbered(base: String, n: Int) = if (n == 1) base else "$base $n"
    return enumerator.deviceNames.map { id ->
        val label = when {
            enumerator.isBackFacing(id) -> numbered("Traseira", ++back)
            enumerator.isFrontFacing(id) -> numbered("Frontal", ++front)
            else -> numbered("Externa", ++other)
        }
        CameraInfo(id, label)
    }
}
