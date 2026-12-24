package com.phonecam.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Ícones de traço, 24 x 24, no mesmo peso do logo. */
object AppIcons {
    val Back = icon("Back", "M19,12H5 M11,6l-6,6 6,6")
    val Plus = icon("Plus", "M12,5v14 M5,12h14")
    val Edit = icon("Edit", "M4.5,19.500l1,-4L15.500,5.500a2.1,2.1 0 0 1 3,3L8.500,18.500l-4,1z M13.500,7.500l3,3")
    val Chevron = icon("Chevron", "M9,6l6,6 -6,6")
    val Video = icon(
        "Video",
        "M5,6h8a2.5,2.5 0 0 1 2.5,2.5v7a2.5,2.5 0 0 1 -2.5,2.5H5a2.5,2.5 0 0 1 -2.5,-2.5v-7A2.5,2.5 0 0 1 5,6z " +
            "M15.5,10.5l6,-3.2v9.4l-6,-3.2",
    )
    val Eye = icon(
        "Eye",
        "M2.5,12c0,0 3.4,-6.5 9.5,-6.5s9.5,6.5 9.5,6.5s-3.4,6.5 -9.5,6.5S2.5,12 2.5,12z " +
            "M12,9a3,3 0 1 0 0,6a3,3 0 1 0 0,-6z",
    )
    val Refresh = icon(
        "Refresh",
        "M19.5,10.5a7.8,7.8 0 0 0 -13.6,-3 M5,4v4h4 M4.5,13.500a7.8,7.8 0 0 0 13.6,3 M19,20v-4h-4",
    )
    val Battery = icon(
        "Battery",
        "M4.500,7.500h12a2,2 0 0 1 2,2v5a2,2 0 0 1 -2,2h-12a2,2 0 0 1 -2,-2v-5a2,2 0 0 1 2,-2z M21.500,10.500v3 " +
            "M11.500,9.500l-2,2.5h3l-2,2.5",
    )
    val OpenApp = icon(
        "OpenApp",
        "M14,4.500h5.5V10 M19.500,4.500l-8,8 M17.500,13.500v4a2,2 0 0 1 -2,2h-9a2,2 0 0 1 -2,-2v-9a2,2 0 0 1 2,-2h4",
    )
    val Sliders = icon("Sliders", "M4,7.500h9 M18,7.500h2 M4,16.500h2 M11,16.500h9 M15.500,5v5 M8.500,14v5")
    val Wifi = icon(
        "Wifi",
        "M2.5,9a14.5,14.5 0 0 1 19,0 M5.5,12.500a10,10 0 0 1 13,0 M8.8,16a4.6,4.6 0 0 1 6.4,0 M12,19.500h0.01",
    )
    val Rotate = icon("Rotate", "M19.500,12a7.500,7.500 0 1 1 -2.200,-5.300 M17.500,2.500v4.500h-4.500")
    val Power = icon("Power", "M12,3.5v8 M7.2,6.6a7.8,7.8 0 1 0 9.6,0")
    val Search = icon("Search", "M11,4.5a6.5,6.5 0 1 0 0,13a6.5,6.5 0 1 0 0,-13z M20,20l-4.4,-4.4")
    val WifiOff = icon(
        "WifiOff",
        "M3,3l18,18 M8.8,16a4.6,4.6 0 0 1 6.4,0 M5.3,12.500a10,10 0 0 1 4.8,-2.6 M2.2,9a15,15 0 0 1 4,-2.6 " +
            "M10.5,5.6a14.5,14.5 0 0 1 11.3,3.4 M16.5,11.200a10,10 0 0 1 2.2,1.4 M12,19.500h0.01",
    )
    val Lock = icon(
        "Lock",
        "M7,10.5h10a2,2 0 0 1 2,2v6a2,2 0 0 1 -2,2H7a2,2 0 0 1 -2,-2v-6a2,2 0 0 1 2,-2z M8,10.500V8a4,4 0 0 1 8,0v2.500",
    )
    val Alert = icon("Alert", "M12,3.5a8.5,8.5 0 1 0 0,17a8.5,8.5 0 1 0 0,-17z M12,8v4.500 M12,16h0.01")
    val Mic = icon(
        "Mic",
        "M12,3.500a3,3 0 0 1 3,3v5a3,3 0 0 1 -6,0v-5a3,3 0 0 1 3,-3z M6,11a6,6 0 0 0 12,0 M12,17v3.500",
    )
    val Globe = icon(
        "Globe",
        "M12,3.500a8.5,8.500 0 1 0 0,17a8.5,8.500 0 1 0 0,-17z M3.500,12h17 " +
            "M12,3.500c5,5 5,12 0,17 M12,3.500c-5,5 -5,12 0,17",
    )
    val Check = icon("Check", "M5.500,12.500l4.3,4.3L18.500,8")
    val Shield = icon(
        "Shield",
        "M12,3.500l7,2.8v5.2c0,4.3 -2.9,7.600 -7,9c-4.1,-1.4 -7,-4.700 -7,-9V6.300z M9,12l2.2,2.2L15.200,10",
    )

    val Copy = icon(
        "Copy",
        "M10,8.500h8a1.5,1.5 0 0 1 1.5,1.500v9a1.5,1.5 0 0 1 -1.5,1.500h-8a1.5,1.5 0 0 1 -1.5,-1.500v-9" +
            "a1.5,1.5 0 0 1 1.5,-1.500z M15.500,5V4.500a1,1 0 0 0 -1,-1H5.500a1,1 0 0 0 -1,1v10a1,1 0 0 0 1,1H6",
    )
    val Share = icon(
        "Share",
        "M17.500,3.500a2.5,2.5 0 1 0 0,5a2.5,2.5 0 1 0 0,-5z M6.500,9.500a2.5,2.5 0 1 0 0,5a2.5,2.5 0 1 0 0,-5z " +
            "M17.500,15.500a2.5,2.5 0 1 0 0,5a2.5,2.5 0 1 0 0,-5z M8.700,10.800l6.6,-3.600 M8.700,13.200l6.6,3.600",
    )

    private fun icon(name: String, path: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).addPath(
            pathData = PathParser().parsePathString(path).toNodes(),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()
}
