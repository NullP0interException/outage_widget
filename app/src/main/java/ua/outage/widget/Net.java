package ua.outage.widget;

import android.content.Context;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.security.GeneralSecurityException;

import javax.net.ssl.HttpsURLConnection;

final class Net {
    private Net() {}

    private static final int MAX_REDIRECTS = 5;

    static final class HttpStatusException extends IOException {
        final int code;

        HttpStatusException(int code) {
            super("HTTP " + code);
            this.code = code;
        }
    }

    /** Downloads the schedule JSON, trying each source in order. */
    static String download(Context context) throws IOException, GeneralSecurityException, JSONException {
        if (BuildConfig.DEMO) return DemoData.json(System.currentTimeMillis());

        IOException last = null;
        for (String url : Config.SOURCE_URLS) {
            try {
                return getString(context, url, "application/json");
            } catch (IOException e) {
                last = e;
            }
        }
        throw last;
    }

    static String getString(Context context, String url, String accept)
            throws IOException, GeneralSecurityException {
        HttpsURLConnection conn = open(context, url, accept);
        try (InputStream in = conn.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
            return out.toString("UTF-8");
        } finally {
            conn.disconnect();
        }
    }

    /**
     * Opens an HTTPS GET that answered 200, following redirects ourselves: that way every hop
     * (GitHub release downloads redirect to another host) uses our TLS setup, and never plain HTTP.
     * The caller must disconnect it.
     */
    static HttpsURLConnection open(Context context, String url, String accept)
            throws IOException, GeneralSecurityException {
        URL current = new URL(url);
        for (int i = 0; i <= MAX_REDIRECTS; i++) {
            if (!"https".equals(current.getProtocol())) throw new IOException("Not HTTPS: " + current);
            HttpsURLConnection conn = (HttpsURLConnection) current.openConnection();
            conn.setSSLSocketFactory(Tls.socketFactory(context));
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(15_000);
            conn.setReadTimeout(20_000);
            conn.setUseCaches(false);
            conn.setRequestProperty("Accept", accept);
            conn.setRequestProperty("User-Agent", "outage-widget/" + BuildConfig.VERSION_NAME);
            int code = conn.getResponseCode();
            if (code == HttpsURLConnection.HTTP_OK) return conn;

            String location = conn.getHeaderField("Location");
            conn.disconnect();
            boolean redirect = code == 301 || code == 302 || code == 303 || code == 307 || code == 308;
            if (!redirect || location == null) throw new HttpStatusException(code);
            current = new URL(current, location);
        }
        throw new IOException("Too many redirects");
    }
}
