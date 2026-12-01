/*
 * Copyright (C) 2006 The Android Open Source Project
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

import android.text.format.DateUtils
import java.util.Calendar
import java.util.Locale

object CalendarData {

    private val am = DateUtils.getAMPMString(Calendar.AM).uppercase(Locale.getDefault())
    private val pm = DateUtils.getAMPMString(Calendar.PM).uppercase(Locale.getDefault())

    /** Hour labels "00:00" … "23:00", followed by "00:00" for the end of the day. */
    @JvmField
    val s24Hours: Array<String> = Array(25) {format24Hours(it % 24)}

    /** Hour labels "12 AM" … "11 PM", followed by "12 PM" for the end of the day. */
    @JvmField
    val s12Hours: Array<String> = Array(25) { i ->
        val hour = (i % 12).let { if (it == 0) 12 else it }
        format12Hours(hour, if (i < 12) am else pm)
    }

    private fun format12Hours(hour: Int, amPm: String): String =
        String.format(Locale.getDefault(), "%d %s", hour, amPm)

    private fun format24Hours(hour: Int): String =
        String.format(Locale.getDefault(), "%02d:%02d", hour, 0)
}
