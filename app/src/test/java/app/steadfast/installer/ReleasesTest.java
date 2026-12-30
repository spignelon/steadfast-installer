package app.steadfast.installer;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class ReleasesTest {
    private static Releases.Release r(String tag, String published, boolean pre) {
        return new Releases.Release(tag, published, Releases.DOWNLOADS + tag + "/a.apk", pre, false);
    }

    @Test public void picksTheNewestOfEachKind() {
        java.util.List<Releases.Release> all = Arrays.asList(
                r("v1.4.5", "2026-12-24", false), r("v1.4.6-beta.1", "2026-12-26", true),
                r("v1.4.3", "2026-12-20", false), r("v1.4.6-beta.2", "2026-12-31", true));
        assertEquals("1.4.5", Releases.stable(all).version());
        assertEquals("1.4.6-beta.2", Releases.nightly(all).version());
    }

    @Test public void aNightlyOlderThanStableIsNotOffered() {
        assertNull(Releases.nightly(Arrays.asList(r("v1.5.0", "2027-01-05", false), r("v1.4.6-beta.2", "2026-12-31", true))));
    }

    @Test public void draftsAndForeignDownloadsAreIgnored() {
        assertNull(Releases.stable(Arrays.asList(
                new Releases.Release("v9", "2027-01-01", "https://example.com/a.apk", false, false),
                new Releases.Release("v9", "2027-01-01", Releases.DOWNLOADS + "v9/a.apk", false, true),
                new Releases.Release("v9", "2027-01-01", null, false, false))));
        assertNull(Releases.stable(Collections.<Releases.Release>emptyList()));
    }

    @Test public void hexIsLowerCaseAndPadded() {
        assertEquals("000fa0ff", Releases.hex(new byte[] {0, 15, (byte) 160, (byte) 255}));
    }
}
