package com.example.gesturelauncher

import android.content.Context
import androidx.core.graphics.ColorUtils

fun Int.dp(ctx: Context): Int = (this * ctx.resources.displayMetrics.density).toInt()

/** Ganti alpha warna (0..1). */
fun withAlpha(color: Int, a: Float): Int =
    ColorUtils.setAlphaComponent(color, (a.coerceIn(0f, 1f) * 255f).toInt())
