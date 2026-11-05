package com.petebuilds.dualsimmonitor.notify

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.content.Context
import com.petebuilds.dualsimmonitor.R
import com.petebuilds.dualsimmonitor.model.Indicator

/**
 * Status-bar icons must be a single-colour silhouette: Android ignores colour and uses only alpha,
 * then tints it. F, A and ? ship as vector drawables; any other user-chosen letter is drawn into an
 * alpha bitmap at runtime.
 */
object IconFactory {
    fun forIndicator(context: Context, indicator: Indicator): Icon = when (indicator) {
        Indicator.Unknown -> Icon.createWithResource(context, R.drawable.ic_sim_unknown)
        is Indicator.Sim -> when (indicator.badge) {
            'F' -> Icon.createWithResource(context, R.drawable.ic_sim_f)
            'A' -> Icon.createWithResource(context, R.drawable.ic_sim_a)
            else -> Icon.createWithBitmap(letterBitmap(indicator.badge))
        }
    }

    private fun letterBitmap(letter: Char, size: Int = 96): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = size * 0.9f
            textAlign = Paint.Align.CENTER
        }
        val y = size / 2f - (paint.descent() + paint.ascent()) / 2f
        Canvas(bmp).drawText(letter.toString(), size / 2f, y, paint)
        return bmp
    }
}
