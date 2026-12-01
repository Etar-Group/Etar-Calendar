/*
 * Copyright (C) 2008 The Android Open Source Project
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

import android.graphics.Rect
import kotlin.math.sqrt

class EventGeometry {
    // This is the space from the grid line to the event rectangle.
    private var cellMargin = 0
    private var minuteHeight = 0f
    private var hourGap = 0f
    private var minEventHeight = 0f

    fun setCellMargin(cellMargin: Int) {
        this.cellMargin = cellMargin
    }

    fun setHourGap(gap: Float) {
        hourGap = gap
    }

    fun setMinEventHeight(height: Float) {
        minEventHeight = height
    }

    fun setHourHeight(height: Float) {
        minuteHeight = height / 60.0f
    }

    /**
     * Computes the rectangle coordinates of the given event on the screen.
     * Returns true if the rectangle is visible on the screen.
     */
    fun computeEventRect(date: Int, left: Int, top: Int, cellWidth: Int, event: Event): Boolean {
        if (event.drawAsAllday()) {
            return false
        }

        val startDay = event.startDay
        val endDay = event.endDay
        if (startDay > date || endDay < date) {
            return false
        }

        // If the event started on a previous day, then show it starting
        // at the beginning of this day.
        val startTime = if (startDay < date) 0 else event.startTime

        // If the event ends on a future day, then show it extending to
        // the end of this day.
        val endTime = if (endDay > date) DayView.MINUTES_PER_DAY else event.endTime

        val col = event.column
        val maxCols = event.maxColumns
        val startHour = startTime / 60
        var endHour = endTime / 60

        // If the end point aligns on a cell boundary then count it as
        // ending in the previous cell so that we don't cross the border
        // between hours.
        if (endHour * 60 == endTime) {
            endHour -= 1
        }

        event.top = top.toFloat()
        event.top += (startTime * minuteHeight).toInt()
        event.top += startHour * hourGap

        val millisPerMin = DayView.MILLIS_PER_MINUTE.toFloat()
        event.textTop = event.top + event.textOffsetMillis / millisPerMin * minuteHeight

        event.bottom = top.toFloat()
        event.bottom += (endTime * minuteHeight).toInt()
        event.bottom += endHour * hourGap - 1

        // Make the rectangle be at least minEventHeight pixels high
        if (event.bottom < event.top + minEventHeight) {
            event.bottom = event.top + minEventHeight
        }

        if (event.isDrawStaggered) {
            val colWidth = (cellWidth - 2 * cellMargin).toFloat()
            // Compute offset of staggered events based on maxCols
            val offset = colWidth / (maxCols * 2 + 4)
            event.left = left + cellMargin + col * offset
            event.right = if (col == 0) {
                // Draw events in column 0 at full width
                left + cellMargin + colWidth
            } else {
                left + cellMargin + colWidth - (maxCols - 1 - col) * offset
            }
        } else {
            val colWidth = (cellWidth - (maxCols + 1) * cellMargin).toFloat() / maxCols.toFloat()
            event.left = left + col * (colWidth + cellMargin)
            event.right = event.left + colWidth
        }
        return true
    }

    /**
     * Returns true if this event intersects the selection region.
     */
    fun eventIntersectsSelection(event: Event, selection: Rect): Boolean =
        event.left < selection.right && event.right >= selection.left &&
            event.top < selection.bottom && event.bottom >= selection.top

    /**
     * Computes the distance from the given point to the given event.
     */
    fun pointToEvent(x: Float, y: Float, event: Event): Float {
        // Horizontal and vertical distance to the rectangle, 0 when inside on that axis.
        val dx = when {
            x < event.left -> event.left - x
            x > event.right -> x - event.right
            else -> 0f
        }
        val dy = when {
            y < event.top -> event.top - y
            y > event.bottom -> y - event.bottom
            else -> 0f
        }
        return when {
            dx == 0f -> dy
            dy == 0f -> dx
            else -> sqrt(dx * dx + dy * dy)
        }
    }
}
