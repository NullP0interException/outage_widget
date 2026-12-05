package ua.outage.widget;

import android.content.Context;

import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;

import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManager;
import javax.net.ssl.TrustManagerFactory;
import javax.net.ssl.X509TrustManager;

/**
 * raw.githubusercontent.com uses a Let's Encrypt certificate chaining to ISRG Root X1, which
 * Android 6.0–7.0 do not trust. We trust the system CAs plus the bundled ISRG roots
 * (res/raw). Certificates are still fully validated and hostnames still verified.
 */
final class Tls {
    private Tls() {}

    private static final int[] BUNDLED_ROOTS = {R.raw.isrg_root_x1, R.raw.isrg_root_x2};

    private static SSLSocketFactory factory;

    static synchronized SSLSocketFactory socketFactory(Context context)
            throws GeneralSecurityException, IOException {
        if (factory == null) {
            final X509TrustManager system = trustManager(null);
            final X509TrustManager bundled = trustManager(bundledRoots(context));

            X509TrustManager combined = new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType)
                        throws CertificateException {
                    system.checkClientTrusted(chain, authType);
                }

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType)
                        throws CertificateException {
                    try {
                        system.checkServerTrusted(chain, authType);
                    } catch (CertificateException e) {
                        bundled.checkServerTrusted(chain, authType);
                    }
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    X509Certificate[] a = system.getAcceptedIssuers();
                    X509Certificate[] b = bundled.getAcceptedIssuers();
                    X509Certificate[] all = new X509Certificate[a.length + b.length];
                    System.arraycopy(a, 0, all, 0, a.length);
                    System.arraycopy(b, 0, all, a.length, b.length);
                    return all;
                }
            };

            SSLContext ssl = SSLContext.getInstance("TLS");
            ssl.init(null, new TrustManager[] {combined}, null);
            factory = ssl.getSocketFactory();
        }
        return factory;
    }

    private static KeyStore bundledRoots(Context context) throws GeneralSecurityException, IOException {
        KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
        store.load(null, null);
        CertificateFactory certs = CertificateFactory.getInstance("X.509");
        for (int i = 0; i < BUNDLED_ROOTS.length; i++) {
            try (InputStream in = context.getResources().openRawResource(BUNDLED_ROOTS[i])) {
                store.setCertificateEntry("bundled-root-" + i, certs.generateCertificate(in));
            }
        }
        return store;
    }

    /** {@code store == null} gives the system trust manager. */
    private static X509TrustManager trustManager(KeyStore store) throws GeneralSecurityException {
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(store);
        for (TrustManager tm : tmf.getTrustManagers()) {
            if (tm instanceof X509TrustManager) return (X509TrustManager) tm;
        }
        throw new GeneralSecurityException("No X509TrustManager available");
    }
}
