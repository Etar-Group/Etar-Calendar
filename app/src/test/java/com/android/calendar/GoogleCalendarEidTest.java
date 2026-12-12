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

package com.android.calendar;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.charset.StandardCharsets;

public class GoogleCalendarEidTest {

    private static GoogleCalendarEid parse(String decoded) {
        return GoogleCalendarEid.parse(decoded.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    public void selectionIsConstantAndParameterized() {
        assertEquals("_sync_id LIKE ? ESCAPE '\\' AND ownerAccount LIKE ? ESCAPE '\\'",
                GoogleCalendarEid.SELECTION);
    }

    @Test
    public void parsesShortGmailDomain() {
        GoogleCalendarEid eid = parse("abc123 user@m");
        assertEquals("abc123", eid.getSyncId());
        assertEquals("user@gmail.com", eid.getOwnerAccount());
        assertFalse(eid.hasUnknownDomain());
        assertArrayEquals(new String[] { "%abc123", "user@gmail.com" }, eid.selectionArgs());
    }

    @Test
    public void parsesAllKnownShortDomains() {
        assertEquals("u@group.calendar.google.com", parse("id u@g").getOwnerAccount());
        assertEquals("u@holiday.calendar.google.com", parse("id u@h").getOwnerAccount());
        assertEquals("u@import.calendar.google.com", parse("id u@i").getOwnerAccount());
        assertEquals("u@group.v.calendar.google.com", parse("id u@v").getOwnerAccount());
    }

    @Test
    public void parsesFullEmail() {
        GoogleCalendarEid eid = parse("abc123 victim@example.test");
        assertEquals("victim@example.test", eid.getOwnerAccount());
        assertArrayEquals(new String[] { "%abc123", "victim@example.test" },
                eid.selectionArgs());
    }

    @Test
    public void unknownShortDomainKeepsOnlyOurWildcard() {
        GoogleCalendarEid eid = parse("abc user@z");
        assertTrue(eid.hasUnknownDomain());
        // Same owner account string as the previous implementation.
        assertEquals("user@%", eid.getOwnerAccount());
        assertArrayEquals(new String[] { "%abc", "user@%" }, eid.selectionArgs());
    }

    @Test
    public void legitimateUnderscoresStillMatchLiterally() {
        GoogleCalendarEid eid = parse("abc_20260101T100000Z john_doe@m");
        assertArrayEquals(new String[] { "%abc\\_20260101T100000Z", "john\\_doe@gmail.com" },
                eid.selectionArgs());
    }

    @Test
    public void rejectsMalformedInput() {
        assertNull(GoogleCalendarEid.parse(null));
        assertNull(parse(""));
        assertNull(parse("nospace"));
        assertNull(parse(" leading@m"));
        assertNull(parse("abc ab"));
    }

    @Test
    public void wildcardSyncIdIsEscaped() {
        assertArrayEquals(new String[] { "%\\%", "victim@example.test" },
                parse("% victim@example.test").selectionArgs());
    }

    @Test
    public void wildcardEmailIsEscaped() {
        assertArrayEquals(new String[] { "%abc", "\\%\\%\\%" },
                parse("abc %%%").selectionArgs());
        assertArrayEquals(new String[] { "%abc", "\\%\\%@%" },
                parse("abc %%@z").selectionArgs());
    }

    @Test
    public void quoteInjectionStaysInArguments() {
        String payload = "x\"OR(title)LIKE\"%interview%\"OR\"x";
        GoogleCalendarEid eid = parse(payload + " victim@example.test");
        assertEquals(payload, eid.getSyncId());
        assertArrayEquals(new String[] {
                "%x\"OR(title)LIKE\"\\%interview\\%\"OR\"x", "victim@example.test" },
                eid.selectionArgs());
    }

    @Test
    public void escapeLikeEscapesBackslashPercentUnderscore() {
        assertEquals("a\\\\b\\%c\\_d", GoogleCalendarEid.escapeLike("a\\b%c_d"));
        assertEquals("plain", GoogleCalendarEid.escapeLike("plain"));
    }

    @Test
    public void decodesUtf8() {
        GoogleCalendarEid eid = parse("idé jürgen@example.test");
        assertEquals("idé", eid.getSyncId());
        assertEquals("jürgen@example.test", eid.getOwnerAccount());
    }
}
