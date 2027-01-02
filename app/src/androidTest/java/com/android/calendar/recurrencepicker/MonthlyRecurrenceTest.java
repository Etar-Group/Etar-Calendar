package com.android.calendar.recurrencepicker;

import android.content.Context;
import android.content.res.Resources;

import androidx.test.platform.app.InstrumentationRegistry;

import com.android.calendar.EventRecurrenceFormatter;
import com.android.calendar.calendarcommon2.EventRecurrence;
import com.android.calendar.calendarcommon2.Time;

import org.junit.Test;

import ws.xsoh.etar.R;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MonthlyRecurrenceTest {
    @Test
    public void lastFridayCanBeTheFourthOrFifth() {
        assertTrue(RecurrencePickerDialog.isLastWeekdayOfMonth(date("20260626")));
        assertFalse(RecurrencePickerDialog.isLastWeekdayOfMonth(date("20260724")));
        assertTrue(RecurrencePickerDialog.isLastWeekdayOfMonth(date("20260731")));
    }

    @Test
    public void leapDayCanBeAnotherOccurrence() {
        assertFalse(RecurrencePickerDialog.isLastWeekdayOfMonth(date("20240222")));
        assertTrue(RecurrencePickerDialog.isLastWeekdayOfMonth(date("20240229")));
        assertTrue(RecurrencePickerDialog.isLastWeekdayOfMonth(date("20250222")));
    }

    @Test
    public void unsupportedMonthlyWeekdaysStayOutOfThePicker() {
        for (String byDay : new String[] {"-2FR", "FR", "MO,FR", "1MO,FR", "FR,-1MO"}) {
            EventRecurrence rule = new EventRecurrence();
            rule.parse("FREQ=MONTHLY;BYDAY=" + byDay);
            assertFalse(byDay, RecurrencePickerDialog.canHandleRecurrenceRule(rule));
        }
    }

    @Test
    public void summaryUsesTheRuleRatherThanTheOccurrence() {
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Resources resources = context.getResources();
        String[] fridays = resources.getStringArray(R.array.repeat_by_nth_fri);
        String fifthFriday = resources.getStringArray(R.array.repeat_by_fifth_weekday)[5];

        assertSummary(context, "20260626", "4FR", fridays[3]);
        assertSummary(context, "20260626", "-1FR", fridays[4]);
        assertSummary(context, "20260731", "-1FR", fridays[4]);
        assertSummary(context, "20260731", "5FR", fifthFriday);
    }

    private static void assertSummary(Context context, String start, String byDay, String label) {
        EventRecurrence rule = new EventRecurrence();
        rule.parse("FREQ=MONTHLY;BYDAY=" + byDay);
        rule.setStartDate(date(start));
        assertTrue(RecurrencePickerDialog.canHandleRecurrenceRule(rule));
        assertTrue(EventRecurrenceFormatter.getRepeatString(
                context, context.getResources(), rule, false).contains(label));
    }

    private static Time date(String yyyymmdd) {
        Time time = new Time("UTC");
        time.parse(yyyymmdd);
        return time;
    }
}
