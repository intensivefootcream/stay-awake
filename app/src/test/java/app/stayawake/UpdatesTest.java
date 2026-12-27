package app.stayawake;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Version comparison and GitHub release parsing for the updater. */
public class UpdatesTest {
    private static final String DL = "https://github.com/intensivefootcream/stay-awake/releases/download/";
    private static final String SHA = "0c82fc0a098ff115aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

    private static String release(String tag, boolean pre, boolean draft, String assetName, String url, String digest) {
        return "{\"tag_name\":\"" + tag + "\",\"prerelease\":" + pre + ",\"draft\":" + draft
                + ",\"html_url\":\"https://github.com/intensivefootcream/stay-awake/releases/tag/" + tag + "\","
                + "\"assets\":[{\"name\":\"notes.txt\",\"size\":3,\"browser_download_url\":\"" + DL + tag + "/notes.txt\"},"
                + "{\"name\":\"" + assetName + "\",\"size\":49472,\"browser_download_url\":\"" + url + "\""
                + (digest == null ? "" : ",\"digest\":\"" + digest + "\"") + "}]}";
    }

    // ---- Versions ----

    @Test public void newer() {
        assertTrue(Updates.isNewer("1.5", "1.4"));
        assertTrue(Updates.isNewer("1.10", "1.9"));
        assertTrue(Updates.isNewer("2.0", "1.99"));
        assertTrue(Updates.isNewer("1.4.1", "1.4"));
    }

    @Test public void notNewer() {
        assertFalse(Updates.isNewer("1.4", "1.4"));
        assertFalse(Updates.isNewer("1.4.0", "1.4"));
        assertFalse(Updates.isNewer("1.3", "1.4"));
        assertFalse(Updates.isNewer("1.9", "1.10"));
    }

    // ---- Parsing ----

    @Test public void parsesFinalRelease() throws Exception {
        Updates.Release r = Updates.parse(release("v1.5", false, false, "StayAwake.apk",
                DL + "v1.5/StayAwake.apk", "sha256:" + SHA.toUpperCase()));
        assertNotNull(r);
        assertEquals("1.5", r.version);
        assertEquals(DL + "v1.5/StayAwake.apk", r.apkUrl);
        assertEquals(49472, r.apkSize);
        assertEquals(SHA, r.sha256);
    }

    @Test public void digestOptional() throws Exception {
        assertNull(Updates.parse(release("v1.5", false, false, "StayAwake.apk", DL + "v1.5/StayAwake.apk", null)).sha256);
    }

    @Test public void ignoresPreReleaseAndDraft() throws Exception {
        assertNull(Updates.parse(release("v1.5", true, false, "StayAwake.apk", DL + "v1.5/StayAwake.apk", null)));
        assertNull(Updates.parse(release("v1.5", false, true, "StayAwake.apk", DL + "v1.5/StayAwake.apk", null)));
    }

    @Test public void needsTheApkAsset() throws Exception {
        assertNull(Updates.parse(release("v1.5", false, false, "Other.apk", DL + "v1.5/Other.apk", null)));
    }

    @Test public void refusesDownloadsFromAnywhereElse() throws Exception {
        assertNull(Updates.parse(release("v1.5", false, false, "StayAwake.apk",
                "https://evil.example/StayAwake.apk", null)));
        assertNull(Updates.parse(release("v1.5", false, false, "StayAwake.apk",
                "http://github.com/intensivefootcream/stay-awake/releases/download/v1.5/StayAwake.apk", null)));
    }

    @Test public void refusesOddTags() throws Exception {
        assertNull(Updates.parse(release("latest", false, false, "StayAwake.apk", DL + "x/StayAwake.apk", null)));
        assertNull(Updates.parse(release("v1.5-beta", false, false, "StayAwake.apk", DL + "x/StayAwake.apk", null)));
    }

    @Test public void badDigestIgnoredNotTrusted() throws Exception {
        assertNull(Updates.parse(release("v1.5", false, false, "StayAwake.apk",
                DL + "v1.5/StayAwake.apk", "md5:abc")).sha256);
    }

    /** The real response GitHub gave for v1.2 (trimmed to the fields the updater reads). */
    @Test public void parsesRealGitHubResponse() throws Exception {
        String json = "{\"assets\":[{\"browser_download_url\":\"https://github.com/intensivefootcream/stay-awake/releases/download/v1.2/StayAwake.apk\","
                + "\"digest\":\"sha256:55c046321897d5b331c63e2ccb2f540a8040cd30d76a5b1032fa01e7a8e91d01\",\"name\":\"StayAwake.apk\",\"size\":42564}],"
                + "\"draft\":false,\"html_url\":\"https://github.com/intensivefootcream/stay-awake/releases/tag/v1.2\",\"prerelease\":false,\"tag_name\":\"v1.2\"}";
        Updates.Release r = Updates.parse(json);
        assertEquals("1.2", r.version);
        assertEquals(42564, r.apkSize);
        assertEquals("55c046321897d5b331c63e2ccb2f540a8040cd30d76a5b1032fa01e7a8e91d01", r.sha256);
        assertFalse(Updates.isNewer(r.version, "1.4"));
    }
}
