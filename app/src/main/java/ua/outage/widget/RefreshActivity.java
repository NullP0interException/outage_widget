package ua.outage.widget;

import android.app.Activity;
import android.content.Context;
import android.os.Bundle;
import android.widget.Toast;

/**
 * Target of a widget tap: refreshes the schedule without showing anything (Theme.NoDisplay).
 *
 * <p>A tap used to send a broadcast, but Xiaomi HyperOS/MIUI (and some other vendors) drop
 * broadcasts to an app that isn't running unless it has the "Autostart" permission. Starting an
 * activity from a tap is always allowed, so the refresh runs from here.
 */
public class RefreshActivity extends Activity {
    @Override
    @SuppressWarnings("deprecation") // overridePendingTransition: its replacement needs API 34.
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        final Context app = getApplicationContext();
        Toast.makeText(app, R.string.updating, Toast.LENGTH_SHORT).show();
        WidgetRenderer.showRefreshing(app);
        new Thread(new Runnable() {
            @Override
            public void run() {
                Updater.refresh(app); // Takes a second or two; redraws the widgets when done.
            }
        }).start();
        finish(); // Theme.NoDisplay requires finishing before onResume.
        overridePendingTransition(0, 0);
    }
}
