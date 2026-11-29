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

import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Events;

import java.nio.charset.StandardCharsets;

/**
 * Decoded "eid" parameter of a Google Calendar event link, and the provider
 * selection used to look the event up.
 *
 * The eid comes from an untrusted URI, so its parts are only ever passed to the
 * provider as selection arguments with LIKE wildcards escaped. This class has no
 * Android runtime dependencies so it can be unit tested on the JVM.
 */
final class GoogleCalendarEid {

    /** Wildcard used for one-letter domain abbreviations we do not know about. */
    static final String UNKNOWN_DOMAIN_WILDCARD = "%";

    /** Constant selection; all eid-derived values go into {@link #selectionArgs()}. */
    static final String SELECTION = Events._SYNC_ID + " LIKE ? ESCAPE '\\' AND "
            + Calendars.OWNER_ACCOUNT + " LIKE ? ESCAPE '\\'";

    private final String mSyncId;
    private final String mEmail;
    private final String mDomain;

    private GoogleCalendarEid(String syncId, String email, String domain) {
        mSyncId = syncId;
        mEmail = email;
        mDomain = domain;
    }

    /**
     * Parses the base64-decoded eid: an event ID, a space, then the calendar email.
     * A trailing "@x" is a one-letter domain abbreviation.
     *
     * @return the parsed eid, or null if the bytes are not in the expected format
     */
    static GoogleCalendarEid parse(byte[] decodedBytes) {
        if (decodedBytes == null) {
            return null;
        }
        for (int spacePosn = 0; spacePosn < decodedBytes.length; spacePosn++) {
            if (decodedBytes[spacePosn] == ' ') {
                int emailLen = decodedBytes.length - spacePosn - 1;
                if (spacePosn == 0 || emailLen < 3) {
                    return null;
                }

                String domain = null;
                if (decodedBytes[decodedBytes.length - 2] == '@') {
                    // Drop the special one character domain
                    emailLen--;

                    switch (decodedBytes[decodedBytes.length - 1]) {
                        case 'm':
                            domain = "gmail.com";
                            break;
                        case 'g':
                            domain = "group.calendar.google.com";
                            break;
                        case 'h':
                            domain = "holiday.calendar.google.com";
                            break;
                        case 'i':
                            domain = "import.calendar.google.com";
                            break;
                        case 'v':
                            domain = "group.v.calendar.google.com";
                            break;
                        default:
                            // Match any domain for new cases that we don't know about.
                            domain = UNKNOWN_DOMAIN_WILDCARD;
                            break;
                    }
                }

                String syncId = new String(decodedBytes, 0, spacePosn, StandardCharsets.UTF_8);
                String email = new String(decodedBytes, spacePosn + 1, emailLen,
                        StandardCharsets.UTF_8);
                return new GoogleCalendarEid(syncId, email, domain);
            }
        }
        return null;
    }

    String getSyncId() {
        return mSyncId;
    }

    /**
     * The calendar owner account as encoded in the link. For an unknown domain
     * abbreviation this ends in {@link #UNKNOWN_DOMAIN_WILDCARD}, as before.
     */
    String getOwnerAccount() {
        return mDomain == null ? mEmail : mEmail + mDomain;
    }

    boolean hasUnknownDomain() {
        return UNKNOWN_DOMAIN_WILDCARD.equals(mDomain);
    }

    /** Arguments for {@link #SELECTION}. Only the wildcards we add are unescaped. */
    String[] selectionArgs() {
        String owner;
        if (mDomain == null) {
            owner = escapeLike(mEmail);
        } else if (hasUnknownDomain()) {
            owner = escapeLike(mEmail) + UNKNOWN_DOMAIN_WILDCARD;
        } else {
            owner = escapeLike(mEmail + mDomain);
        }
        return new String[] { "%" + escapeLike(mSyncId), owner };
    }

    /** Escapes LIKE metacharacters for use with {@code ESCAPE '\'}. */
    static String escapeLike(String value) {
        StringBuilder sb = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' || c == '%' || c == '_') {
                sb.append('\\');
            }
            sb.append(c);
        }
        return sb.toString();
    }
}
