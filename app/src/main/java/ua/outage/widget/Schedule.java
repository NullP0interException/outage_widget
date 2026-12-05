package ua.outage.widget;

import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/**
 * Today's and tomorrow's schedule for one group. Pure Java, no Android APIs.
 *
 * <p>JSON shape: {@code fact.data["<unix seconds of Kyiv midnight>"]["GPV2.1"]["1".."24"]},
 * where hour "1" is 00:00–01:00 and values are yes / no / first / second / maybe / mfirst / msecond.
 */
final class Schedule {

    enum State { ON, OFF, MAYBE, UNKNOWN }

    /** A run of half-hour slots with the same non-ON state. Slots are 0..48, {@code to} exclusive. */
    static final class Interval {
        final State state;
        final int fromSlot;
        final int toSlot;

        Interval(State state, int fromSlot, int toSlot) {
            this.state = state;
            this.fromSlot = fromSlot;
            this.toSlot = toSlot;
        }

        String from() { return slotTime(fromSlot); }
        String to() { return slotTime(toSlot); }
    }

    static final class Day {
        /** Noon of this day in Kyiv; only used for labels. */
        final Date date;
        /** 48 half-hour states, or null if DTEK has not published this day yet. */
        final State[] halves;
        final List<Interval> intervals;

        Day(Date date, State[] halves) {
            this.date = date;
            this.halves = halves;
            this.intervals = halves == null ? Collections.<Interval>emptyList() : intervals(halves);
        }

        boolean isPublished() { return halves != null; }
    }

    /** DTEK's own "last changed" stamp, e.g. "07.10.2026 11:43". */
    final String dtekUpdate;
    final Day today;
    final Day tomorrow;

    private Schedule(String dtekUpdate, Day today, Day tomorrow) {
        this.dtekUpdate = dtekUpdate;
        this.today = today;
        this.tomorrow = tomorrow;
    }

    static Schedule parse(String json, String group, long nowMillis, TimeZone tz) throws JSONException {
        JSONObject fact = new JSONObject(json).getJSONObject("fact");
        JSONObject data = fact.getJSONObject("data");

        SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        iso.setTimeZone(tz);

        Map<String, JSONObject> byDate = new HashMap<>();
        Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            try {
                byDate.put(iso.format(new Date(Long.parseLong(key) * 1000)), data.getJSONObject(key));
            } catch (NumberFormatException ignored) {
                // Not a day entry.
            }
        }

        // Calendar math at noon is safe across DST switches.
        Calendar cal = Calendar.getInstance(tz, Locale.US);
        cal.setTimeInMillis(nowMillis);
        cal.set(Calendar.HOUR_OF_DAY, 12);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        Date todayNoon = cal.getTime();
        cal.add(Calendar.DAY_OF_MONTH, 1);
        Date tomorrowNoon = cal.getTime();

        String update = fact.has("update") ? fact.getString("update") : null;
        return new Schedule(
                update,
                day(byDate.get(iso.format(todayNoon)), group, todayNoon),
                day(byDate.get(iso.format(tomorrowNoon)), group, tomorrowNoon));
    }

    private static Day day(JSONObject groups, String group, Date noon) throws JSONException {
        if (groups == null) return new Day(noon, null);
        if (!groups.has(group)) throw new JSONException("Group " + group + " not found");
        return new Day(noon, toHalves(groups.getJSONObject(group)));
    }

    static State[] toHalves(JSONObject hours) {
        State[] halves = new State[48];
        for (int h = 1; h <= 24; h++) {
            State first;
            State second;
            switch (hours.optString(String.valueOf(h), "")) {
                case "yes":     first = State.ON;    second = State.ON;    break;
                case "no":      first = State.OFF;   second = State.OFF;   break;
                case "first":   first = State.OFF;   second = State.ON;    break;
                case "second":  first = State.ON;    second = State.OFF;   break;
                case "maybe":   first = State.MAYBE; second = State.MAYBE; break;
                case "mfirst":  first = State.MAYBE; second = State.ON;    break;
                case "msecond": first = State.ON;    second = State.MAYBE; break;
                default:        first = State.UNKNOWN; second = State.UNKNOWN;
            }
            halves[2 * (h - 1)] = first;
            halves[2 * (h - 1) + 1] = second;
        }
        return halves;
    }

    /** Collapses half-hour states into runs of OFF / MAYBE / UNKNOWN. */
    static List<Interval> intervals(State[] halves) {
        List<Interval> result = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= halves.length; i++) {
            if (i < halves.length && halves[i] == halves[start]) continue;
            if (halves[start] != State.ON) result.add(new Interval(halves[start], start, i));
            start = i;
        }
        return result;
    }

    static String slotTime(int slot) {
        return String.format(Locale.US, "%02d:%02d", slot / 2, slot % 2 * 30);
    }
}
