package com.vkb.app

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator

object Look {
    fun dp(c: Context, v: Float) = v * c.resources.displayMetrics.density

    val fonts = linkedMapOf(
        "sans" to "Системный", "condensed" to "Узкий", "light" to "Тонкий", "black" to "Жирный",
        "mono" to "Моно", "serif" to "С засечками", "cursive" to "Рукописный", "medium" to "Средний"
    )

    fun typeface(): Typeface = when (Settings.font) {
        "condensed" -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
        "light" -> Typeface.create("sans-serif-light", Typeface.NORMAL)
        "black" -> Typeface.create("sans-serif-black", Typeface.NORMAL)
        "mono" -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        "serif" -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
        "cursive" -> Typeface.create("cursive", Typeface.NORMAL)
        "medium" -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
        else -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }

    val themes = linkedMapOf("glass" to "Liquid Glass", "matte" to "Матовый", "clear" to "Прозрачный", "neon" to "Неон", "light" to "Светлый")

    fun a(alpha: Float, rgb: Int) = Color.argb((alpha.coerceIn(0f, 1f) * 255).toInt(), Color.red(rgb), Color.green(rgb), Color.blue(rgb))

    fun textColor() = if (Settings.theme == "light") 0xFF14161C.toInt() else Color.WHITE

    fun vibrate(c: Context, ms: Long) {
        if (!Settings.haptic) return
        try {
            val v = c.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
            else @Suppress("DEPRECATION") v.vibrate(ms)
        } catch (_: Throwable) { }
    }
}
