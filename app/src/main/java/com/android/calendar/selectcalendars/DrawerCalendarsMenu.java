/*
 * Copyright (C) 2026 The Etar Project
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.android.calendar.selectcalendars;

import android.app.Activity;
import android.content.AsyncQueryHandler;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.res.ColorStateList;
import android.database.ContentObserver;
import android.database.Cursor;
import android.graphics.PorterDuff;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.os.Handler;
import android.os.Looper;
import android.provider.CalendarContract.Calendars;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.view.MenuItemCompat;

import com.android.calendar.Utils;
import com.google.android.material.navigation.NavigationView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import ws.xsoh.etar.R;

/**
 * Lists the synced calendars in the navigation drawer, grouped by account, so their
 * visibility can be toggled without leaving the current view. Used on phones, where the
 * calendar list that tablets show next to the main view is not available.
 */
public class DrawerCalendarsMenu {

    private static final String[] PROJECTION = new String[]{
            Calendars._ID,
            Calendars.ACCOUNT_NAME,
            Calendars.CALENDAR_DISPLAY_NAME,
            Calendars.CALENDAR_COLOR,
            Calendars.VISIBLE,
    };
    private static final int COLUMN_ID = 0;
    private static final int COLUMN_ACCOUNT_NAME = 1;
    private static final int COLUMN_DISPLAY_NAME = 2;
    private static final int COLUMN_COLOR = 3;
    private static final int COLUMN_VISIBLE = 4;

    // Separate tokens, so canceling a stale query never drops a pending visibility change.
    private static final int TOKEN_QUERY = 0;
    private static final int TOKEN_UPDATE = 1;

    private static final String SELECTION = Calendars.SYNC_EVENTS + "=1";
    // Case-insensitive, so "ICSx5" does not sort ahead of "alex@example.org".
    private static final String SORT_ORDER = Calendars.ACCOUNT_NAME + " COLLATE NOCASE, "
            + Calendars.CALENDAR_DISPLAY_NAME + " COLLATE NOCASE";

    // Between the view switcher (order 0) and settings/about (order 100) in
    // res/menu/calendar_view.xml. Items with the same order keep the order they are added in.
    private static final int ORDER = 1;

    private final Activity mActivity;
    private final NavigationView mNavigationView;
    private final AsyncQueryHandler mQueryHandler;
    private final ContentObserver mObserver;

    private final List<Integer> mGroupIds = new ArrayList<>();
    private final Set<Integer> mAccountItemIds = new HashSet<>();
    private final Map<Integer, Long> mCalendarIdByItemId = new HashMap<>();
    private final Map<Integer, Integer> mColorByItemId = new HashMap<>();
    private final Map<Integer, Boolean> mVisibleByItemId = new HashMap<>();

    public DrawerCalendarsMenu(Activity activity, NavigationView navigationView) {
        mActivity = activity;
        mNavigationView = navigationView;
        mQueryHandler = new AsyncQueryHandler(activity.getContentResolver()) {
            @Override
            protected void onQueryComplete(int token, Object cookie, Cursor cursor) {
                if (cursor == null) {
                    return;
                }
                try {
                    rebuildMenu(cursor);
                } finally {
                    cursor.close();
                }
            }
        };
        mObserver = new ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override
            public void onChange(boolean selfChange) {
                refresh();
            }
        };
    }

    /** Starts listing calendars and following changes to them. Call from onResume(). */
    public void start() {
        mActivity.getContentResolver().registerContentObserver(
                Calendars.CONTENT_URI, true, mObserver);
        refresh();
    }

    /** Stops following changes. Call from onPause(). */
    public void stop() {
        mActivity.getContentResolver().unregisterContentObserver(mObserver);
        mQueryHandler.cancelOperation(TOKEN_QUERY);
    }

    /**
     * Toggles the calendar behind a drawer item.
     *
     * @return true if the item belongs to the calendar list, false if it belongs to the rest
     * of the menu
     */
    public boolean onItemSelected(MenuItem item) {
        int itemId = item.getItemId();
        if (mAccountItemIds.contains(itemId)) {
            return true;
        }
        Long calendarId = mCalendarIdByItemId.get(itemId);
        if (calendarId == null) {
            return false;
        }
        boolean visible = !Boolean.TRUE.equals(mVisibleByItemId.get(itemId));
        // Show the change at once; the observer rebuilds the list when the provider has it.
        mVisibleByItemId.put(itemId, visible);
        showVisibility(item, mColorByItemId.get(itemId), visible);

        ContentValues values = new ContentValues();
        values.put(Calendars.VISIBLE, visible ? 1 : 0);
        mQueryHandler.startUpdate(TOKEN_UPDATE, null,
                ContentUris.withAppendedId(Calendars.CONTENT_URI, calendarId),
                values, null, null);
        return true;
    }

    private void refresh() {
        mQueryHandler.cancelOperation(TOKEN_QUERY);
        mQueryHandler.startQuery(TOKEN_QUERY, null, Calendars.CONTENT_URI, PROJECTION,
                SELECTION, null, SORT_ORDER);
    }

    private void rebuildMenu(Cursor cursor) {
        Menu menu = mNavigationView.getMenu();
        for (int groupId : mGroupIds) {
            menu.removeGroup(groupId);
        }
        mGroupIds.clear();
        mAccountItemIds.clear();
        mCalendarIdByItemId.clear();
        mColorByItemId.clear();
        mVisibleByItemId.clear();

        // One group per account, so the drawer draws a divider between accounts.
        String currentAccount = null;
        int groupId = 0;
        while (cursor.moveToNext()) {
            String account = cursor.getString(COLUMN_ACCOUNT_NAME);
            if (groupId == 0 || !Objects.equals(account, currentAccount)) {
                currentAccount = account;
                groupId = View.generateViewId();
                mGroupIds.add(groupId);
                int accountItemId = View.generateViewId();
                menu.add(groupId, accountItemId, ORDER, account)
                        .setIcon(R.drawable.outline_account_circle);
                mAccountItemIds.add(accountItemId);
            }

            int itemId = View.generateViewId();
            boolean visible = cursor.getInt(COLUMN_VISIBLE) != 0;
            // Same color adjustment as the calendar's events, so the box matches them.
            int color = Utils.getDisplayColorFromColor(mActivity, cursor.getInt(COLUMN_COLOR));
            MenuItem item = menu.add(groupId, itemId, ORDER, cursor.getString(COLUMN_DISPLAY_NAME));
            showVisibility(item, color, visible);

            mCalendarIdByItemId.put(itemId, cursor.getLong(COLUMN_ID));
            mColorByItemId.put(itemId, color);
            mVisibleByItemId.put(itemId, visible);
        }
    }

    /** Shows a checked or empty box in the calendar's color as the item's icon. */
    private void showVisibility(MenuItem item, int color, boolean visible) {
        Drawable icon = ContextCompat.getDrawable(mActivity, visible
                ? R.drawable.ic_check_box : R.drawable.ic_check_box_outline_blank);
        icon.mutate().setColorFilter(color, PorterDuff.Mode.SRC_IN);
        item.setIcon(new FixedColorDrawable(icon));
        MenuItemCompat.setContentDescription(item, visible ? item.getTitle()
                : item.getTitle() + ", "
                + mActivity.getString(R.string.preferences_list_calendar_summary_invisible));
    }

    /**
     * Keeps a calendar's color on its icon. The drawer tints all icons alike and draws a copy
     * made from the icon's constant state, which would drop the color filter.
     */
    private static class FixedColorDrawable extends DrawableWrapper {
        FixedColorDrawable(Drawable drawable) {
            super(drawable);
        }

        @Override
        public void setTintList(ColorStateList tint) {
        }

        @Override
        public void setTintMode(PorterDuff.Mode tintMode) {
        }

        @Override
        public ConstantState getConstantState() {
            return null;
        }
    }
}
