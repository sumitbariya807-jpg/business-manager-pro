package com.businessmanager.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.businessmanager.data.entity.ReminderType;
import com.businessmanager.notifications.ReminderPlanner;
import com.businessmanager.notifications.ReminderPlanner.InvoiceInfo;
import com.businessmanager.notifications.ReminderPlanner.Planned;
import com.businessmanager.notifications.ReminderPlanner.Prefs;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

public class ReminderPlannerTest {

    private static final long DUE = LocalDate.of(2026, 11, 15).toEpochDay(); // a Sunday
    private static final Prefs DEFAULT = new Prefs(2, true, true, 30);
    private static final Set<Long> NONE = Collections.emptySet();

    private static List<Planned> plan(long today, Prefs prefs, Set<Long> resolved) {
        InvoiceInfo inv = new InvoiceInfo(1, "INV-2026-001", "Milan Tower", DUE, 2_000_000);
        return ReminderPlanner.plan(Collections.singletonList(inv), resolved, prefs, today);
    }

    @Test
    public void beforeDueOnlyInsideWindowAndAlwaysSameKey() {
        assertTrue(plan(DUE - 3, DEFAULT, NONE).isEmpty());
        List<Planned> p = plan(DUE - 2, DEFAULT, NONE);
        assertEquals(ReminderType.BEFORE_DUE, p.get(0).type);
        assertEquals(DUE - 2, p.get(0).scheduledDay);
        // Next day: same key -> the database refuses a second notification
        assertEquals(DUE - 2, plan(DUE - 1, DEFAULT, NONE).get(0).scheduledDay);
    }

    @Test
    public void dueToday() {
        List<Planned> p = plan(DUE, DEFAULT, NONE);
        assertEquals(ReminderType.DUE_TODAY, p.get(0).type);
        assertTrue(p.get(0).text.endsWith("is due today."));
        assertTrue(plan(DUE, new Prefs(2, false, true, 30), NONE).isEmpty());
    }

    @Test
    public void overdueDailyOrOnce() {
        List<Planned> p = plan(DUE + 5, DEFAULT, NONE);
        assertEquals(ReminderType.OVERDUE_DAILY, p.get(0).type);
        assertEquals(DUE + 5, p.get(0).scheduledDay);   // new key every day
        assertTrue(p.get(0).text.contains("15 November 2026 (5 days overdue)"));
        Prefs noDaily = new Prefs(2, true, false, 30);
        assertEquals(DUE + 1, plan(DUE + 5, noDaily, NONE).get(0).scheduledDay); // only once
    }

    @Test
    public void longPendingWeekly() {
        List<Planned> p = plan(DUE + 31, DEFAULT, NONE);
        assertEquals(ReminderType.LONG_PENDING, p.get(0).type);
        long week = p.get(0).scheduledDay;
        assertEquals(java.time.DayOfWeek.MONDAY, LocalDate.ofEpochDay(week).getDayOfWeek());
        // Same week -> same key
        assertEquals(week, plan(DUE + 32, DEFAULT, NONE).get(0).scheduledDay);
    }

    @Test
    public void resolvedAndPaidInvoicesAreSkipped() {
        Set<Long> resolved = new HashSet<>(Collections.singletonList(1L));
        assertTrue(plan(DUE + 5, DEFAULT, resolved).isEmpty());
        InvoiceInfo paid = new InvoiceInfo(2, "INV-2", "X", DUE, 0);
        assertTrue(ReminderPlanner.plan(Collections.singletonList(paid), NONE, DEFAULT, DUE + 5).isEmpty());
    }

    @Test
    public void weeklySummarySchedule() {
        long monday = LocalDate.of(2026, 11, 16).toEpochDay();
        assertTrue(ReminderPlanner.weeklySummaryDue(monday, monday - 7));
        assertFalse(ReminderPlanner.weeklySummaryDue(monday, monday));      // already sent today
        assertFalse(ReminderPlanner.weeklySummaryDue(monday + 1, monday));  // Tuesday after Monday
        assertTrue(ReminderPlanner.weeklySummaryDue(monday + 8, monday));   // missed a Monday
    }
}
