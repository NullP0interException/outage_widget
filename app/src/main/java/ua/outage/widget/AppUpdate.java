package ua.outage.widget;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Locale;

import javax.net.ssl.HttpsURLConnection;

/**
 * Self-update from GitHub Releases, no server of our own: the latest release's tag ("v1.3") is
 * compared with versionName, and its .apk asset is handed to Android's PackageInstaller, which
 * asks the user to confirm and refuses any APK not signed with the same key as this app.
 */
final class AppUpdate {
    private AppUpdate() {}

    private static final String PREFS = "update";
    private static final String KEY_CHECKED_AT = "checked_at";
    private static final String KEY_VERSION = "version";
    private static final String KEY_URL = "url";
    private static final String KEY_SIZE = "size";
    private static final String KEY_SHA256 = "sha256";

    static final class Release {
        /** Version from the tag, without the leading "v". */
        final String version;
        /** Download URL of the release's APK, or null if it has none. */
        final String url;
        /** APK size in bytes, or -1 if unknown. */
        final long size;
        /** Lowercase hex SHA-256 of the APK as GitHub reports it, or null. */
        final String sha256;

        Release(String version, String url, long size, String sha256) {
            this.version = version;
            this.url = url;
            this.size = size;
            this.sha256 = sha256;
        }
    }

    /** A failure with a ready-to-show (Ukrainian) reason as its message. */
    static final class Problem extends IOException {
        Problem(String message) {
            super(message);
        }
    }

    interface Progress {
        /** Download progress, 0..100. Called on the downloading thread. */
        void onProgress(int percent);
    }

    static boolean enabled() {
        return !BuildConfig.DEMO && !Config.UPDATE_REPO.isEmpty();
    }

    /** Asks GitHub for the latest release. Returns it if newer than this app (and remembers it), else null. */
    static Release check(Context context) throws IOException, GeneralSecurityException, JSONException {
        Release latest;
        try {
            latest = parseRelease(Net.getString(context,
                    "https://api.github.com/repos/" + Config.UPDATE_REPO + "/releases/latest",
                    "application/vnd.github+json"));
        } catch (Net.HttpStatusException e) {
            if (e.code != 404) throw e;
            latest = null; // No published release yet.
        }
        boolean newer = latest != null && compareVersions(latest.version, BuildConfig.VERSION_NAME) > 0;
        if (newer && latest.url == null) throw new Problem(context.getString(R.string.update_no_apk));

        SharedPreferences.Editor editor = prefs(context).edit()
                .putLong(KEY_CHECKED_AT, System.currentTimeMillis());
        if (newer) {
            editor.putString(KEY_VERSION, latest.version)
                    .putString(KEY_URL, latest.url)
                    .putLong(KEY_SIZE, latest.size)
                    .putString(KEY_SHA256, latest.sha256);
        } else {
            editor.remove(KEY_VERSION).remove(KEY_URL).remove(KEY_SIZE).remove(KEY_SHA256);
        }
        editor.apply();
        return newer ? latest : null;
    }

    /** Background check, at most once per {@link Config#UPDATE_CHECK_INTERVAL_MS}. Never throws. */
    static void checkIfDue(Context context) {
        if (!enabled()) return;
        long checkedAt = prefs(context).getLong(KEY_CHECKED_AT, 0);
        if (Math.abs(System.currentTimeMillis() - checkedAt) < Config.UPDATE_CHECK_INTERVAL_MS) return;
        try {
            check(context);
        } catch (Exception ignored) {
            // Tried again at the next refresh, since checked_at was not moved.
        }
    }

    /** The newer release found by the last check, or null. */
    static Release available(Context context) {
        if (!enabled()) return null;
        SharedPreferences prefs = prefs(context);
        String version = prefs.getString(KEY_VERSION, null);
        String url = prefs.getString(KEY_URL, null);
        if (version == null || url == null || compareVersions(version, BuildConfig.VERSION_NAME) <= 0) {
            return null; // Nothing found, or already installed.
        }
        return new Release(version, url, prefs.getLong(KEY_SIZE, -1), prefs.getString(KEY_SHA256, null));
    }

    /** Whether a check has ever succeeded. */
    static boolean everChecked(Context context) {
        return prefs(context).getLong(KEY_CHECKED_AT, 0) > 0;
    }

    /**
     * Downloads and verifies the APK, then hands it to the system installer. Returns once Android
     * has it; {@link InstallReceiver} then shows the confirmation screen. Call off the main thread.
     */
    static void install(Context context, Release release, Progress progress)
            throws IOException, GeneralSecurityException {
        File apk = new File(context.getCacheDir(), "update.apk");
        try {
            download(context, release, apk, progress);
            verify(context, apk);
            commit(context, apk);
        } finally {
            //noinspection ResultOfMethodCallIgnored
            apk.delete(); // The installer session holds its own copy.
        }
    }

    private static void download(Context context, Release release, File apk, Progress progress)
            throws IOException, GeneralSecurityException {
        MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
        HttpsURLConnection conn = Net.open(context, release.url, "application/octet-stream");
        long total = release.size > 0 ? release.size : conn.getContentLength();
        long done = 0;
        int lastPercent = -1;
        try (InputStream in = conn.getInputStream(); OutputStream out = new FileOutputStream(apk)) {
            byte[] buffer = new byte[16 * 1024];
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
                sha256.update(buffer, 0, n);
                done += n;
                int percent = total > 0 ? (int) Math.min(100, done * 100 / total) : 0;
                if (percent != lastPercent) {
                    lastPercent = percent;
                    progress.onProgress(percent);
                }
            }
        } finally {
            conn.disconnect();
        }

        boolean sizeOk = release.size <= 0 || done == release.size;
        boolean hashOk = release.sha256 == null || release.sha256.equals(hex(sha256.digest()));
        if (!sizeOk || !hashOk) throw new Problem(context.getString(R.string.update_bad_apk));
    }

    /** Catches a wrong or stale APK before bothering the user; the installer checks the signature. */
    @SuppressWarnings("deprecation") // versionCode: getLongVersionCode() needs API 28.
    private static void verify(Context context, File apk) throws Problem {
        PackageInfo info = context.getPackageManager().getPackageArchiveInfo(apk.getPath(), 0);
        if (info == null || !context.getPackageName().equals(info.packageName)) {
            throw new Problem(context.getString(R.string.update_bad_apk));
        }
        if (info.versionCode <= BuildConfig.VERSION_CODE) {
            throw new Problem(context.getString(R.string.update_not_newer));
        }
    }

    private static void commit(Context context, File apk) throws IOException {
        PackageInstaller installer = context.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(context.getPackageName());
        params.setSize(apk.length());

        int id = installer.createSession(params);
        PackageInstaller.Session session = installer.openSession(id);
        try {
            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = session.openWrite("update.apk", 0, apk.length())) {
                byte[] buffer = new byte[16 * 1024];
                int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                session.fsync(out);
            }
            // The installer fills in the status extras, so the PendingIntent must be mutable on 12+.
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent status = PendingIntent.getBroadcast(
                    context, id, new Intent(context, InstallReceiver.class), flags);
            session.commit(status.getIntentSender());
        } catch (IOException | RuntimeException e) {
            session.abandon();
            throw e;
        } finally {
            session.close();
        }
    }

    /** Parses a GitHub "release" object. Pure Java, for tests. */
    static Release parseRelease(String json) throws JSONException {
        JSONObject release = new JSONObject(json);
        String tag = release.getString("tag_name");
        JSONArray assets = release.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.getJSONObject(i);
                if (!asset.optString("name").toLowerCase(Locale.US).endsWith(".apk")) continue;
                String digest = asset.isNull("digest") ? "" : asset.optString("digest");
                String sha256 = digest.startsWith("sha256:")
                        ? digest.substring(7).toLowerCase(Locale.US) : null;
                return new Release(stripV(tag), asset.getString("browser_download_url"),
                        asset.optLong("size", -1), sha256);
            }
        }
        return new Release(stripV(tag), null, -1, null);
    }

    /** Compares "1.10" and "v1.9" numerically, part by part; missing parts count as 0. */
    static int compareVersions(String a, String b) {
        String[] x = stripV(a).split("\\.");
        String[] y = stripV(b).split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int c = Long.compare(number(x, i), number(y, i));
            if (c != 0) return c;
        }
        return 0;
    }

    /** Leading digits of part i ("3-beta" gives 3), or 0. */
    private static long number(String[] parts, int i) {
        if (i >= parts.length) return 0;
        String part = parts[i];
        int end = 0;
        while (end < part.length() && end < 18 && Character.isDigit(part.charAt(end))) end++;
        return end == 0 ? 0 : Long.parseLong(part.substring(0, end));
    }

    private static String stripV(String version) {
        String v = version.trim();
        return v.startsWith("v") || v.startsWith("V") ? v.substring(1) : v;
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format(Locale.US, "%02x", b & 0xff));
        return sb.toString();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
