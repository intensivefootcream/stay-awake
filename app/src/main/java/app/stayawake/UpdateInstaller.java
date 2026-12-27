package app.stayawake;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.HashSet;
import java.util.Set;

/**
 * Downloads a release APK and hands it to Android's installer. Before installing it
 * checks size, GitHub's SHA-256 checksum, package name, a higher version code and
 * the signing certificate. Android then asks the user to confirm, and itself refuses
 * any update not signed with the same key.
 */
final class UpdateInstaller {
    interface Listener {
        /** Called on the main thread. */
        void onStatus(String text, boolean finished);
    }

    private static final long MAX_APK_BYTES = 20L << 20;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private UpdateInstaller() {}

    static void downloadAndInstall(Activity a, Updates.Release r, Listener l) {
        Context app = a.getApplicationContext();
        UpdateManager.EXECUTOR.execute(() -> {
            File apk = new File(app.getCacheDir(), "update.apk");
            try {
                post(l, app.getString(R.string.update_downloading, r.version), false);
                String sha = download(r.apkUrl, apk);
                if (r.apkSize > 0 && apk.length() != r.apkSize) throw new IOException("size mismatch");
                if (r.sha256 != null && !r.sha256.equals(sha)) throw new IOException("checksum mismatch");
                verify(app, apk);
                post(l, app.getString(R.string.update_confirm), true);
                install(app, apk);
            } catch (Exception e) {
                apk.delete();
                post(l, app.getString(R.string.update_failed), true);
            }
        });
    }

    private static void post(Listener l, String text, boolean finished) {
        MAIN.post(() -> l.onStatus(text, finished));
    }

    /** Download over HTTPS, returning the SHA-256 of what was written. */
    private static String download(String url, File to) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20_000);
        c.setReadTimeout(30_000);
        c.setRequestProperty("User-Agent", "StayAwake-updater");
        try {
            if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
            if (!"https".equals(c.getURL().getProtocol())) throw new IOException("not https");
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            long total = 0;
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(to)) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > MAX_APK_BYTES) throw new IOException("too large");
                    md.update(buf, 0, n);
                    out.write(buf, 0, n);
                }
            }
            return hex(md.digest());
        } finally {
            c.disconnect();
        }
    }

    /** Same package, newer version code, same signing certificate as the installed app. */
    private static void verify(Context c, File apk) throws Exception {
        PackageManager pm = c.getPackageManager();
        PackageInfo update = pm.getPackageArchiveInfo(apk.getPath(), PackageManager.GET_SIGNING_CERTIFICATES);
        if (update == null) throw new IOException("not an APK");
        if (!c.getPackageName().equals(update.packageName)) throw new IOException("wrong package");
        if (update.getLongVersionCode() <= UpdateManager.currentVersionCode(c)) throw new IOException("not newer");
        PackageInfo self = pm.getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNING_CERTIFICATES);
        if (update.signingInfo != null && self.signingInfo != null) {
            Set<String> ours = certs(self.signingInfo.getApkContentsSigners());
            Set<String> theirs = certs(update.signingInfo.getApkContentsSigners());
            if (!ours.equals(theirs)) throw new IOException("different signing key");
        }
        // If Android can't read the archive's certificate, its installer still refuses
        // an update signed with a different key.
    }

    private static Set<String> certs(Signature[] sigs) throws Exception {
        Set<String> out = new HashSet<>();
        if (sigs == null) return out;
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (Signature s : sigs) out.add(hex(md.digest(s.toByteArray())));
        return out;
    }

    private static void install(Context c, File apk) throws IOException {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(c.getPackageName());
        p.setSize(apk.length());
        int id = pi.createSession(p);
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(apk);
                 OutputStream out = s.openWrite("StayAwake.apk", 0, apk.length())) {
                byte[] buf = new byte[16384];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                s.fsync(out);
            }
            int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
            PendingIntent done = PendingIntent.getBroadcast(c, id,
                    new Intent(c, UpdateResultReceiver.class), flags);
            s.commit(done.getIntentSender());
        } catch (IOException | RuntimeException e) {
            pi.abandonSession(id);
            throw e;
        } finally {
            apk.delete();
        }
    }

    private static String hex(byte[] b) {
        StringBuilder sb = new StringBuilder();
        for (byte x : b) sb.append(String.format("%02x", x));
        return sb.toString();
    }
}
