package com.example.concure.ui

import android.graphics.LinearGradient
import android.graphics.Shader
import android.widget.TextView
import androidx.annotation.ColorInt

fun TextView.applyGradientText(@ColorInt startColor: Int, @ColorInt endColor: Int) {
    val textStr = text?.toString() ?: return
    if (textStr.isEmpty()) return
    post {
        val textWidth = paint.measureText(textStr)
        if (textWidth <= 0f) return@post
        val shader = LinearGradient(
            0f, 0f, textWidth, 0f,
            intArrayOf(startColor, endColor),
            null,
            Shader.TileMode.CLAMP
        )
        paint.shader = shader
        invalidate()
    }
}
