package com.phonecam.lite

import android.content.Context
import com.phonecam.app.AccessGuard

object Prefs {
    private fun of(context: Context) = context.getSharedPreferences("lite", Context.MODE_PRIVATE)

    fun code(context: Context): String =
        of(context).getString("code", null) ?: AccessGuard.newCode().also { setCode(context, it) }

    fun setCode(context: Context, value: String) = of(context).edit().putString("code", value).apply()

    fun restart(context: Context) = of(context).getBoolean("restart", false)
    fun setRestart(context: Context, value: Boolean) = of(context).edit().putBoolean("restart", value).apply()

    fun wanted(context: Context) = of(context).getBoolean("wanted", false)
    fun setWanted(context: Context, value: Boolean) = of(context).edit().putBoolean("wanted", value).apply()

    fun camera(context: Context) = of(context).getInt("camera", 0)
    fun setCamera(context: Context, value: Int) = of(context).edit().putInt("camera", value).apply()

    /** Giro que este aparelho escolheu para assistir uma câmera (não mexe no que ela transmite). */
    fun view(context: Context, camera: String) = of(context).getInt("view:$camera", 0)
    fun setView(context: Context, camera: String, value: Int) = of(context).edit().putInt("view:$camera", value).apply()

    fun turn(context: Context) = of(context).getInt("turn", 0)
    fun setTurn(context: Context, value: Int) = of(context).edit().putInt("turn", value).apply()
}
