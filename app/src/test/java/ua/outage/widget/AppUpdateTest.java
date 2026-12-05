package ua.outage.widget;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class AppUpdateTest {
    @Test
    public void comparesVersionsNumerically() {
        assertTrue(AppUpdate.compareVersions("1.3", "1.2") > 0);
        assertTrue(AppUpdate.compareVersions("v1.10", "1.9") > 0);
        assertTrue(AppUpdate.compareVersions("1.2", "v1.2.1") < 0);
        assertEquals(0, AppUpdate.compareVersions("V1.2.0", "1.2"));
        assertEquals(0, AppUpdate.compareVersions("2.0-beta", "2.0"));
        assertTrue(AppUpdate.compareVersions("2", "1.99") > 0);
    }

    @Test
    public void parsesReleaseWithApk() throws Exception {
        String json = "{\"tag_name\":\"v1.3\",\"assets\":["
                + "{\"name\":\"notes.txt\",\"size\":5,\"browser_download_url\":\"https://x/notes.txt\"},"
                + "{\"name\":\"app-release.APK\",\"size\":55735,\"digest\":\"sha256:ABCdef\","
                + "\"browser_download_url\":\"https://github.com/o/r/releases/download/v1.3/app-release.apk\"}]}";
        AppUpdate.Release r = AppUpdate.parseRelease(json);
        assertEquals("1.3", r.version);
        assertEquals("https://github.com/o/r/releases/download/v1.3/app-release.apk", r.url);
        assertEquals(55735, r.size);
        assertEquals("abcdef", r.sha256);
    }

    @Test
    public void parsesReleaseWithoutApkOrDigest() throws Exception {
        AppUpdate.Release none = AppUpdate.parseRelease("{\"tag_name\":\"v2.0\",\"assets\":[]}");
        assertEquals("2.0", none.version);
        assertNull(none.url);

        AppUpdate.Release noDigest = AppUpdate.parseRelease("{\"tag_name\":\"1.4\",\"assets\":["
                + "{\"name\":\"a.apk\",\"size\":1,\"digest\":null,\"browser_download_url\":\"https://x/a.apk\"}]}");
        assertNull(noDigest.sha256);
    }
}
