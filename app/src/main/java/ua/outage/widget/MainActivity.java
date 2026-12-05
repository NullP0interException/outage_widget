package ua.outage.widget;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

/** Shows the same schedule as the widget, plus how to add the widget. */
public class MainActivity extends Activity {
    private View days;
    private TextView todayTitle;
    private TextView todayText;
    private ImageView todayBar;
    private TextView tomorrowTitle;
    private TextView tomorrowText;
    private ImageView tomorrowBar;
    private TextView status;
    private Button refresh;
    private TextView updateStatus;
    private Button update;
    /** An update check or install is running. */
    private boolean updateBusy;
    /** Result of the last update action, shown instead of the default line; null for the default. */
    private String updateMessage;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        days = findViewById(R.id.days);
        todayTitle = (TextView) findViewById(R.id.today_title);
        todayText = (TextView) findViewById(R.id.today_text);
        todayBar = (ImageView) findViewById(R.id.today_bar);
        tomorrowTitle = (TextView) findViewById(R.id.tomorrow_title);
        tomorrowText = (TextView) findViewById(R.id.tomorrow_text);
        tomorrowBar = (ImageView) findViewById(R.id.tomorrow_bar);
        status = (TextView) findViewById(R.id.status);
        refresh = (Button) findViewById(R.id.refresh);
        updateStatus = (TextView) findViewById(R.id.update_status);
        update = (Button) findViewById(R.id.update);

        ((TextView) findViewById(R.id.heading)).setText(getString(R.string.widget_title, Config.GROUP_LABEL));
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refresh();
            }
        });
        update.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AppUpdate.Release available = AppUpdate.available(MainActivity.this);
                if (available == null) checkForUpdate(); else installUpdate(available);
            }
        });
        if (needsAutostart()) {
            findViewById(R.id.vendor_hint).setVisibility(View.VISIBLE);
            View settings = findViewById(R.id.open_app_settings);
            settings.setVisibility(View.VISIBLE);
            settings.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    // App info: on HyperOS/MIUI it holds "Autostart" and the battery restriction.
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", getPackageName(), null)));
                }
            });
        }
        findViewById(R.id.open_dtek).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Config.OFFICIAL_URL)));
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        show();
        if (System.currentTimeMillis() - Store.fetchedAt(this) > Config.REFRESH_INTERVAL_MS) refresh();
    }

    @Override
    protected void onPause() {
        super.onPause();
        updateMessage = null; // E.g. "confirm the install" is stale once the installer screen opens.
    }

    /** Vendors whose battery manager blocks background work unless the user allows "Autostart". */
    private static boolean needsAutostart() {
        String maker = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.toLowerCase(java.util.Locale.US);
        return maker.contains("xiaomi") || maker.contains("redmi") || maker.contains("poco");
    }

    private void refresh() {
        refresh.setEnabled(false);
        status.setText(R.string.updating);
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                Updater.refresh(app);
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isDestroyed()) return;
                        refresh.setEnabled(true);
                        show();
                    }
                });
            }
        }).start();
    }

    private void show() {
        long now = System.currentTimeMillis();
        Schedule schedule = Updater.current(this, now);
        days.setVisibility(schedule == null ? View.GONE : View.VISIBLE);
        if (schedule != null) {
            int width = getResources().getDisplayMetrics().widthPixels
                    - 2 * getResources().getDimensionPixelSize(R.dimen.screen_padding);
            bind(schedule.today, true, now, width, todayTitle, todayText, todayBar);
            bind(schedule.tomorrow, false, now, width, tomorrowTitle, tomorrowText, tomorrowBar);
        }
        status.setText(Format.status(this, schedule));
        showUpdate();
    }

    private void showUpdate() {
        boolean enabled = AppUpdate.enabled();
        updateStatus.setVisibility(enabled ? View.VISIBLE : View.GONE);
        update.setVisibility(enabled ? View.VISIBLE : View.GONE);
        if (!enabled || updateBusy) return;

        AppUpdate.Release available = AppUpdate.available(this);
        if (available != null) {
            update.setText(getString(R.string.update_install, available.version));
            updateStatus.setText(updateMessage != null ? updateMessage
                    : getString(R.string.update_available, available.version, BuildConfig.VERSION_NAME));
        } else {
            update.setText(R.string.update_check);
            updateStatus.setText(updateMessage != null ? updateMessage : getString(
                    AppUpdate.everChecked(this) ? R.string.update_latest : R.string.update_version,
                    BuildConfig.VERSION_NAME));
        }
    }

    private void checkForUpdate() {
        final Context app = getApplicationContext();
        runUpdateTask(getString(R.string.update_checking), new Task() {
            @Override
            public String run() throws Exception {
                AppUpdate.check(app);
                WidgetRenderer.updateAll(app);
                return null;
            }
        }, R.string.update_check_failed);
    }

    private void installUpdate(final AppUpdate.Release release) {
        final Context app = getApplicationContext();
        runUpdateTask(getString(R.string.update_downloading, 0), new Task() {
            @Override
            public String run() throws Exception {
                AppUpdate.install(app, release, new AppUpdate.Progress() {
                    @Override
                    public void onProgress(final int percent) {
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                updateStatus.setText(getString(R.string.update_downloading, percent));
                            }
                        });
                    }
                });
                return getString(R.string.update_confirm);
            }
        }, R.string.update_failed);
    }

    private interface Task {
        /** Runs off the main thread; returns the message to show, or null for the default line. */
        String run() throws Exception;
    }

    private void runUpdateTask(String busyText, final Task task, final int errorFormat) {
        if (updateBusy) return;
        updateBusy = true;
        update.setEnabled(false);
        updateStatus.setText(busyText);
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                String message;
                try {
                    message = task.run();
                } catch (Exception e) {
                    String reason = e instanceof AppUpdate.Problem ? e.getMessage() : Format.error(app, e);
                    message = app.getString(errorFormat, reason);
                }
                final String result = message;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (isDestroyed()) return;
                        updateBusy = false;
                        updateMessage = result;
                        update.setEnabled(true);
                        showUpdate();
                    }
                });
            }
        }).start();
    }

    private void bind(Schedule.Day day, boolean isToday, long now, int width,
                      TextView title, TextView text, ImageView bar) {
        title.setText(Format.dayTitle(this, day, isToday));
        text.setText(Format.describe(this, day));
        bar.setImageBitmap(BarRenderer.draw(
                this, day.halves, width, isToday ? Format.dayFraction(now) : -1, 0x8A000000));
    }
}
