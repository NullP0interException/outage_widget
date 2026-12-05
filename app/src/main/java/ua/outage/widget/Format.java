package ua.outage.widget;

import android.content.Context;
import android.text.TextUtils;

import org.json.JSONException;

import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.security.GeneralSecurityException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import javax.net.ssl.SSLException;

/** User-visible texts shared by the widget and the app screen. */
final class Format {
    private Format() {}

    /** The app is Ukrainian only, whatever the phone's language. */
    private static final Locale UKRAINIAN = new Locale("uk", "UA");

    /** "Сьогодні · ср, 07 жовтня" ("MMMM" with a day gives the genitive month name). */
    static String dayTitle(Context context, Schedule.Day day, boolean isToday) {
        return context.getString(R.string.day_title,
                context.getString(isToday ? R.string.today : R.string.tomorrow),
                kyiv("EEE, dd MMMM").format(day.date));
    }

    /** "Без світла: 13:30–17:30 · Можливо: 20:00–21:00" */
    static String describe(Context context, Schedule.Day day) {
        if (!day.isPublished()) return context.getString(R.string.not_published);
        if (day.intervals.isEmpty()) return context.getString(R.string.no_outages);

        List<String> parts = new ArrayList<>();
        addPart(context, parts, day, Schedule.State.OFF, R.string.no_power);
        addPart(context, parts, day, Schedule.State.MAYBE, R.string.maybe_off);
        addPart(context, parts, day, Schedule.State.UNKNOWN, R.string.unknown_state);
        return TextUtils.join(" · ", parts);
    }

    private static void addPart(Context context, List<String> parts, Schedule.Day day,
                                Schedule.State state, int format) {
        List<String> ranges = new ArrayList<>();
        for (Schedule.Interval i : day.intervals) {
            if (i.state == state) ranges.add(i.from() + "–" + i.to());
        }
        if (!ranges.isEmpty()) parts.add(context.getString(format, TextUtils.join(", ", ranges)));
    }

    /** Text color for {@link #describe} on the widget's dark background. */
    static int widgetColor(Schedule.Day day) {
        if (!day.isPublished()) return 0xFFBDBDBD;
        boolean maybe = false;
        for (Schedule.Interval i : day.intervals) {
            if (i.state == Schedule.State.OFF) return 0xFFFF8A80;
            maybe = true;
        }
        return maybe ? 0xFFFFE082 : 0xFFA5D6A7;
    }

    /** "ДТЕК 07.10 11:43 · перевірено 17:52", or the last error. */
    static String status(Context context, Schedule schedule) {
        long fetchedAt = Store.fetchedAt(context);
        String checked = fetchedAt > 0 ? checkedTime(fetchedAt) : null;
        String error = Store.error(context);

        if (error != null) {
            return checked == null
                    ? context.getString(R.string.status_error_never, error)
                    : context.getString(R.string.status_error, error, checked);
        }
        if (schedule == null || checked == null) return context.getString(R.string.no_data);
        String update = schedule.dtekUpdate == null ? "?"
                : schedule.dtekUpdate.replaceFirst("^(\\d{2}\\.\\d{2})\\.\\d{4}", "$1");
        return context.getString(R.string.status_ok, update, checked);
    }

    /** Short reason for a failed refresh. */
    static String error(Context context, Exception e) {
        if (e instanceof UnknownHostException || e instanceof SocketException
                || e instanceof SocketTimeoutException) {
            return context.getString(R.string.error_network);
        }
        if (e instanceof SSLException || e instanceof GeneralSecurityException) {
            return context.getString(R.string.error_tls);
        }
        if (e instanceof Net.HttpStatusException) {
            return context.getString(R.string.error_http, ((Net.HttpStatusException) e).code);
        }
        if (e instanceof JSONException) return context.getString(R.string.error_data);
        return e.getClass().getSimpleName();
    }

    /** Position of {@code now} within the Kyiv day, 0..1. */
    static float dayFraction(long now) {
        Calendar cal = Calendar.getInstance(Config.KYIV);
        cal.setTimeInMillis(now);
        return (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)) / 1440f;
    }

    private static String checkedTime(long millis) {
        SimpleDateFormat day = kyiv("yyyyMMdd");
        boolean today = day.format(new Date(millis)).equals(day.format(new Date()));
        return kyiv(today ? "HH:mm" : "dd.MM HH:mm").format(new Date(millis));
    }

    private static SimpleDateFormat kyiv(String pattern) {
        SimpleDateFormat format = new SimpleDateFormat(pattern, UKRAINIAN);
        format.setTimeZone(Config.KYIV);
        return format;
    }
}
