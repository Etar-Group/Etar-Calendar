/*
 * Copyright (C) 2026 The Etar Project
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

package com.android.calendar.icalendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;

public class VEventImportTest {

    private static LinkedList<VEvent> parse(String... lines) {
        VCalendar calendar = new VCalendar();
        calendar.populateFromString(new ArrayList<>(Arrays.asList(lines)));
        return calendar.getAllEvents();
    }

    @Test
    public void reminderTextDoesNotReplaceEventDescription() {
        VEvent event = parse(
                "BEGIN:VCALENDAR",
                "BEGIN:VEVENT",
                "SUMMARY:Project meeting",
                "DESCRIPTION:Join: https://teams.example.com/meet/1234567890",
                " abcdef",
                "DTSTART:20270111T090000Z",
                "BEGIN:VALARM",
                "DESCRIPTION:REMINDER",
                "TRIGGER;RELATED=START:-PT15M",
                "ACTION:DISPLAY",
                "END:VALARM",
                "LOCATION:Microsoft Teams Meeting",
                "END:VEVENT",
                "END:VCALENDAR").getFirst();

        assertEquals("Join: https://teams.example.com/meet/1234567890abcdef",
                event.getProperty(VEvent.DESCRIPTION));
        // Properties after the reminder still belong to the event
        assertEquals("Microsoft Teams Meeting", event.getProperty(VEvent.LOCATION));
    }

    @Test
    public void reminderTextIsNotUsedWhenEventHasNoDescription() {
        VEvent event = parse(
                "BEGIN:VEVENT",
                "SUMMARY:Dentist",
                "BEGIN:VALARM",
                "ACTION:DISPLAY",
                "DESCRIPTION:This is an event reminder",
                "END:VALARM",
                "END:VEVENT").getFirst();

        assertEquals("Dentist", event.getProperty(VEvent.SUMMARY));
        assertNull(event.getProperty(VEvent.DESCRIPTION));
    }

    @Test
    public void emailReminderDoesNotChangeTitleOrGuests() {
        VEvent event = parse(
                "BEGIN:VEVENT",
                "SUMMARY:Dentist",
                "ATTENDEE:mailto:guest@example.com",
                "BEGIN:VALARM",
                "ACTION:EMAIL",
                "SUMMARY:Alarm notification",
                "ATTENDEE:mailto:owner@example.com",
                "END:VALARM",
                "END:VEVENT").getFirst();

        assertEquals("Dentist", event.getProperty(VEvent.SUMMARY));
        assertEquals(1, event.mAttendees.size());
        assertEquals("guest@example.com", event.mAttendees.getFirst().mEmail);
    }

    @Test
    public void componentInsideReminderIsSkippedToo() {
        // A location based reminder, see RFC 9074 section 8
        VEvent event = parse(
                "BEGIN:VEVENT",
                "DESCRIPTION:Buy milk",
                "BEGIN:VALARM",
                "BEGIN:VLOCATION",
                "NAME:Office",
                "END:VLOCATION",
                "DESCRIPTION:REMINDER",
                "END:VALARM",
                "END:VEVENT").getFirst();

        assertEquals("Buy milk", event.getProperty(VEvent.DESCRIPTION));
    }

    @Test
    public void unclosedReminderDoesNotSwallowTheNextEvent() {
        LinkedList<VEvent> events = parse(
                "BEGIN:VEVENT",
                "SUMMARY:First",
                "BEGIN:VALARM",
                "DESCRIPTION:REMINDER",
                "END:VEVENT",
                "BEGIN:VEVENT",
                "SUMMARY:Second",
                "END:VEVENT");

        assertEquals(2, events.size());
        assertEquals("First", events.getFirst().getProperty(VEvent.SUMMARY));
        assertEquals("Second", events.getLast().getProperty(VEvent.SUMMARY));
    }
}
