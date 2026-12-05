package ua.outage.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.json.JSONException;
import org.json.JSONObject;
import org.junit.Test;

import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class ScheduleTest {
    private static final TimeZone KYIV = TimeZone.getTimeZone("Europe/Kiev");

    // Unix seconds of Kyiv midnight (EEST, UTC+3) for 2026-10-07 and 2026-10-08.
    private static final long OCT_7 = 1791320400L;
    private static final long OCT_8 = OCT_7 + 86400;

    /** 24 hourly statuses: "yes" except the given (hour, status) pairs. */
    private static JSONObject hours(Object... overrides) throws JSONException {
        JSONObject hours = new JSONObject();
        for (int h = 1; h <= 24; h++) hours.put(String.valueOf(h), "yes");
        for (int i = 0; i < overrides.length; i += 2) hours.put(String.valueOf(overrides[i]), overrides[i + 1]);
        return hours;
    }

    private static String json(long day1, JSONObject hours1, long day2, JSONObject hours2) throws JSONException {
        JSONObject data = new JSONObject();
        if (hours1 != null) data.put(String.valueOf(day1), new JSONObject().put("GPV2.1", hours1));
        if (hours2 != null) data.put(String.valueOf(day2), new JSONObject().put("GPV2.1", hours2));
        JSONObject fact = new JSONObject().put("data", data).put("update", "07.10.2026 11:43");
        return new JSONObject().put("fact", fact).toString();
    }

    private static String sample() throws JSONException {
        return json(OCT_7, hours(14, "second", 15, "no", 16, "no", 17, "no", 18, "first"),
                OCT_8, hours(11, "second", 12, "no", 13, "no", 14, "no", 15, "first"));
    }

    private static long at(String isoUtc) throws Exception {
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        return f.parse(isoUtc).getTime();
    }

    private static void assertInterval(Schedule.Interval i, Schedule.State state, String from, String to) {
        assertEquals(state, i.state);
        assertEquals(from, i.from());
        assertEquals(to, i.to());
    }

    @Test
    public void picksTodayAndTomorrowRelativeToNow() throws Exception {
        Schedule s = Schedule.parse(sample(), "GPV2.1", at("2026-10-07T09:00"), KYIV);

        assertEquals("07.10.2026 11:43", s.dtekUpdate);
        assertEquals(1, s.today.intervals.size());
        assertInterval(s.today.intervals.get(0), Schedule.State.OFF, "13:30", "17:30");
        assertEquals(1, s.tomorrow.intervals.size());
        assertInterval(s.tomorrow.intervals.get(0), Schedule.State.OFF, "10:30", "14:30");
    }

    @Test
    public void usesKyivDateNotUtc() throws Exception {
        // 22:30 UTC on Oct 6 is already 01:30 on Oct 7 in Kyiv.
        Schedule s = Schedule.parse(sample(), "GPV2.1", at("2026-10-06T22:30"), KYIV);

        assertInterval(s.today.intervals.get(0), Schedule.State.OFF, "13:30", "17:30");
    }

    @Test
    public void tomorrowNotPublishedYet() throws Exception {
        Schedule s = Schedule.parse(sample(), "GPV2.1", at("2026-10-08T09:00"), KYIV);

        assertTrue(s.today.isPublished());
        assertInterval(s.today.intervals.get(0), Schedule.State.OFF, "10:30", "14:30");
        assertFalse(s.tomorrow.isPublished());
        assertTrue(s.tomorrow.intervals.isEmpty());
    }

    @Test
    public void handlesMaybeAndEndOfDay() throws Exception {
        String json = json(OCT_7, hours(1, "mfirst", 24, "no"), OCT_8, null);
        List<Schedule.Interval> intervals =
                Schedule.parse(json, "GPV2.1", at("2026-10-07T09:00"), KYIV).today.intervals;

        assertEquals(2, intervals.size());
        assertInterval(intervals.get(0), Schedule.State.MAYBE, "00:00", "00:30");
        assertInterval(intervals.get(1), Schedule.State.OFF, "23:00", "24:00");
    }

    @Test
    public void dayWithoutOutages() throws Exception {
        String json = json(OCT_7, hours(), OCT_8, null);

        assertTrue(Schedule.parse(json, "GPV2.1", at("2026-10-07T09:00"), KYIV).today.intervals.isEmpty());
    }

    @Test
    public void demoDataHasFourOutagesTodayAndTomorrow() throws Exception {
        long now = at("2026-10-07T09:00");
        Schedule s = Schedule.parse(DemoData.json(now), Config.GROUP, now, KYIV);

        for (Schedule.Day day : new Schedule.Day[] {s.today, s.tomorrow}) {
            assertEquals(4, day.intervals.size());
            assertInterval(day.intervals.get(0), Schedule.State.OFF, "07:30", "10:30");
            assertInterval(day.intervals.get(1), Schedule.State.OFF, "12:00", "15:30");
            assertInterval(day.intervals.get(2), Schedule.State.OFF, "17:00", "18:00");
            assertInterval(day.intervals.get(3), Schedule.State.OFF, "21:00", "23:00");
        }
    }

    @Test(expected = JSONException.class)
    public void unknownGroupFails() throws Exception {
        Schedule.parse(sample(), "GPV9.9", at("2026-10-07T09:00"), KYIV);
    }
}
