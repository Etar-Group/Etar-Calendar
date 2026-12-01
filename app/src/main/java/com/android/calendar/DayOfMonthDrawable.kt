/*
 * Copyright (C) 2012 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.calendar

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import com.google.android.material.color.MaterialColors
import ws.xsoh.etar.R
import java.text.NumberFormat

/**
 * A custom drawable to draw the day of the month in the today button in the options menu.
 */
class DayOfMonthDrawable(context: Context) : Drawable() {

    private val paint = Paint().apply {
        alpha = 255
        color = MaterialColors.getColor(context, android.R.attr.colorControlNormal, Color.BLACK)
        typeface = Typeface.DEFAULT_BOLD
        textSize = context.resources.getDimension(R.dimen.today_icon_text_size)
        textAlign = Paint.Align.CENTER
        isAntiAlias = true
    }
    private val textBounds = Rect()
    private var dayOfMonth = "1"

    override fun draw(canvas: Canvas) {
        paint.getTextBounds(dayOfMonth, 0, dayOfMonth.length, textBounds)
        val textHeight = textBounds.bottom - textBounds.top
        // Integer division on purpose, as in the original implementation.
        val x = (bounds.right / 2).toFloat()
        val y = (bounds.bottom.toFloat() + textHeight + 1) / 1.75f
        canvas.drawText(dayOfMonth, x, y, paint)
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        // Ignore
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.UNKNOWN

    fun setDayOfMonth(day: Int) {
        dayOfMonth = NumberFormat.getInstance().format(day.toLong())
        invalidateSelf()
    }
}
