package ua.outage.widget;

import java.util.TimeZone;

/** Everything specific to "DTEK KREM, group 2.1" lives here. */
final class Config {
    private Config() {}

    /** Key of the group in the JSON ("GPV" + group number). */
    static final String GROUP = "GPV2.1";
    static final String GROUP_LABEL = "2.1";

    /**
     * Unofficial mirror of DTEK data (github.com/uapowerguardkit/outage-data-ua).
     * jsDelivr is only a fallback: it caches branch files for hours.
     */
    static final String[] SOURCE_URLS = {
        "https://raw.githubusercontent.com/uapowerguardkit/outage-data-ua/main/data/kyiv-region.json",
        "https://cdn.jsdelivr.net/gh/uapowerguardkit/outage-data-ua@main/data/kyiv-region.json",
    };

    static final String OFFICIAL_URL = "https://www.dtek-krem.com.ua/ua/shutdowns";

    /** "Europe/Kiev" rather than "Europe/Kyiv": old devices' tz databases only know the former. */
    static final TimeZone KYIV = TimeZone.getTimeZone("Europe/Kiev");

    static final long REFRESH_INTERVAL_MS = 30 * 60 * 1000L;

    /**
     * Public GitHub repository ("owner/name") whose releases carry new APKs: tag "v1.3" (the new
     * versionName) with the signed release APK attached. Empty turns update checks off.
     */
    static final String UPDATE_REPO = "NullP0interException/outage_widget";

    static final long UPDATE_CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L;
}
