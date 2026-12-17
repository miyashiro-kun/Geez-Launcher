package com.example.gesturelauncher

import android.content.Context

fun Int.dp(ctx: Context): Int = (this * ctx.resources.displayMetrics.density).toInt()
