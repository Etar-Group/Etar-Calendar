/*
 * Copyright (C) 2011 The Android Open Source Project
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
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View

/**
 * A custom view for a color chip for an event that can be drawn differently
 * according to the event's status.
 */
class ColorChipView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val paint = Paint().apply { style = Paint.Style.FILL_AND_STROKE }
    private val defStrokeWidth = paint.strokeWidth

    private var drawStyle = DRAW_FULL
    private var borderWidth = DEF_BORDER_WIDTH
    private var color = 0

    fun setDrawStyle(style: Int) {
        if (style != DRAW_FULL && style != DRAW_BORDER && style != DRAW_FADED) {
            return
        }
        drawStyle = style
        invalidate()
    }

    fun setBorderWidth(width: Int) {
        if (width >= 0) {
            borderWidth = width
            invalidate()
        }
    }

    fun setColor(color: Int) {
        this.color = color
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val right = (width - 1).toFloat()
        val bottom = (height - 1).toFloat()
        paint.color = if (drawStyle == DRAW_FADED) Utils.getDeclinedColorFromColor(color) else color

        when (drawStyle) {
            DRAW_FADED, DRAW_FULL -> {
                paint.strokeWidth = defStrokeWidth
                canvas.drawRect(0f, 0f, right, bottom, paint)
            }

            DRAW_BORDER -> {
                if (borderWidth <= 0) {
                    return
                }
                // Integer division on purpose, as in the original implementation.
                val half = (borderWidth / 2).toFloat()
                paint.strokeWidth = borderWidth.toFloat()

                val lines = floatArrayOf(
                    0f, half, right, half,                    // top
                    0f, bottom - half, right, bottom - half,  // bottom
                    half, 0f, half, bottom,                   // left
                    right - half, 0f, right - half, bottom,   // right
                )
                canvas.drawLines(lines, paint)
            }
        }
    }

    companion object {
        // Style of drawing:
        // Full rectangle for accepted events
        const val DRAW_FULL = 0

        // Border for tentative events
        const val DRAW_BORDER = 1

        // Faded (declined color) for declined events
        const val DRAW_FADED = 2

        private const val DEF_BORDER_WIDTH = 4
    }
}
