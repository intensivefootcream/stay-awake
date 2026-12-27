package app.stayawake;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Reads the latest published (non-draft, non-pre-release) GitHub release.
 * This is the ONLY network access Stay Awake makes, and it can be switched off.
 */
final class Updates {
    static final String LATEST_URL =
            "https://api.github.com/repos/intensivefootcream/stay-awake/releases/latest";
    static final String ASSET_NAME = "StayAwake.apk";
    private static final int MAX_JSON_BYTES = 1 << 20;

    private Updates() {}

    static final class Release {
        final String version;   // e.g. "1.5" (from tag "v1.5")
        final String apkUrl;
        final long apkSize;
        final String sha256;    // lower-case hex, or null if GitHub didn't provide one
        final String pageUrl;

        Release(String version, String apkUrl, long apkSize, String sha256, String pageUrl) {
            this.version = version;
            this.apkUrl = apkUrl;
            this.apkSize = apkSize;
            this.sha256 = sha256;
            this.pageUrl = pageUrl;
        }
    }

    /** Parses GitHub's release JSON. Returns null if it isn't a usable, final release. */
    static Release parse(String json) throws JSONException {
        JSONObject o = new JSONObject(json);
        if (o.optBoolean("draft") || o.optBoolean("prerelease")) return null;
        String tag = o.optString("tag_name", "");
        String version = tag.startsWith("v") || tag.startsWith("V") ? tag.substring(1) : tag;
        if (!version.matches("\\d+(\\.\\d+){0,3}")) return null;

        JSONArray assets = o.optJSONArray("assets");
        if (assets == null) return null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject a = assets.getJSONObject(i);
            if (!ASSET_NAME.equals(a.optString("name"))) continue;
            String url = a.optString("browser_download_url", "");
            if (!url.startsWith("https://github.com/intensivefootcream/stay-awake/releases/download/")) return null;
            String digest = a.optString("digest", "");
            String sha = digest.toLowerCase(Locale.ROOT).startsWith("sha256:")
                    && digest.length() == 7 + 64 ? digest.substring(7).toLowerCase(Locale.ROOT) : null;
            return new Release(version, url, a.optLong("size", -1), sha, o.optString("html_url", ""));
        }
        return null;
    }

    /** Numeric version comparison: "1.10" > "1.9", "1.4" == "1.4.0". */
    static int compare(String a, String b) {
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length ? num(x[i]) : 0, q = i < y.length ? num(y[i]) : 0;
            if (p != q) return Integer.compare(p, q);
        }
        return 0;
    }

    static boolean isNewer(String remote, String current) {
        return compare(remote, current) > 0;
    }

    private static int num(String s) {
        int n = 0, i = 0;
        while (i < s.length() && Character.isDigit(s.charAt(i)) && i < 9) n = n * 10 + (s.charAt(i++) - '0');
        return n;
    }

    /** Blocking network call: run it off the main thread. Null = no usable release. */
    static Release fetchLatest(String userAgent) throws IOException, JSONException {
        HttpURLConnection c = (HttpURLConnection) new URL(LATEST_URL).openConnection();
        try {
            c.setConnectTimeout(15_000);
            c.setReadTimeout(15_000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", userAgent);
            int code = c.getResponseCode();
            if (code == 404) return null;
            if (code != 200) throw new IOException("GitHub answered " + code);
            try (InputStream in = c.getInputStream()) {
                return parse(readLimited(in));
            }
        } finally {
            c.disconnect();
        }
    }

    private static String readLimited(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) {
            out.write(buf, 0, n);
            if (out.size() > MAX_JSON_BYTES) throw new IOException("Response too large");
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }
}
