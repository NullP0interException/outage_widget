package ua.outage.widget;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.AtomicFile;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;

/** Last downloaded JSON (a file) plus fetch status (preferences). */
final class Store {
    private Store() {}

    private static final Charset UTF_8 = Charset.forName("UTF-8");
    private static final String FILE = "schedule.json";
    private static final String PREFS = "store";
    private static final String KEY_FETCHED_AT = "fetched_at";
    private static final String KEY_ERROR = "error";

    static String loadJson(Context context) {
        try {
            return new String(file(context).readFully(), UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    static void saveJson(Context context, String json) throws IOException {
        AtomicFile file = file(context);
        FileOutputStream out = file.startWrite();
        try {
            out.write(json.getBytes(UTF_8));
            file.finishWrite(out);
        } catch (IOException e) {
            file.failWrite(out);
            throw e;
        }
    }

    /** Records a refresh attempt: {@code error == null} means it succeeded. */
    static void setResult(Context context, String error) {
        SharedPreferences.Editor editor = prefs(context).edit().putString(KEY_ERROR, error);
        if (error == null) editor.putLong(KEY_FETCHED_AT, System.currentTimeMillis());
        editor.apply();
    }

    /** Time of the last successful refresh, or 0. */
    static long fetchedAt(Context context) {
        return prefs(context).getLong(KEY_FETCHED_AT, 0);
    }

    /** Error of the last refresh attempt, or null if it succeeded. */
    static String error(Context context) {
        return prefs(context).getString(KEY_ERROR, null);
    }

    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getFilesDir(), FILE));
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
