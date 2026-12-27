package my.crossbar.home;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Scanner;
import org.json.JSONArray;
import org.json.JSONObject;

/** Installs crossbar.apk from the newest GitHub release. Releases are tagged v<versionCode>. */
public class Updater {
    static final String LATEST = "https://api.github.com/repos/FranklyScotty/app-1646f29f434f/releases/latest";
    static final String ASSET = "crossbar.apk";

    static long current(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode();
        } catch (Exception e) {
            return 0;
        }
    }

    static void check(Activity a) {
        Toast.makeText(a, "Checking…", Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            String msg;
            try {
                msg = run(a);
            } catch (Exception e) {
                msg = "Update failed: " + e.getMessage();
            }
            String m = msg;
            a.runOnUiThread(() -> Toast.makeText(a, m, Toast.LENGTH_LONG).show());
        }).start();
    }

    static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "Crossbar");
        if (c.getResponseCode() != 200) throw new IOException("GitHub said " + c.getResponseCode());
        return c;
    }

    static String run(Context ctx) throws Exception {
        String body;
        try (Scanner s = new Scanner(open(LATEST).getInputStream(), "UTF-8").useDelimiter("\\A")) {
            body = s.hasNext() ? s.next() : "";
        }
        JSONObject release = new JSONObject(body);
        long latest = Long.parseLong(release.getString("tag_name").replaceAll("\\D", ""));
        long mine = current(ctx);
        if (latest <= mine) return "You're up to date (version " + mine + ")";

        String url = null;
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject o = assets.getJSONObject(i);
            if (ASSET.equals(o.getString("name"))) url = o.getString("browser_download_url");
        }
        if (url == null || !url.startsWith("https://")) throw new IOException("no APK in release");

        PackageInstaller pi = ctx.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams p =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        p.setAppPackageName(ctx.getPackageName());
        int id = pi.createSession(p);
        try (PackageInstaller.Session session = pi.openSession(id)) {
            try (OutputStream out = session.openWrite("app.apk", 0, -1);
                 InputStream in = open(url).getInputStream()) {
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
                session.fsync(out);
            }
            PendingIntent done = PendingIntent.getBroadcast(ctx, id,
                    new Intent(ctx, Done.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
            session.commit(done.getIntentSender());
        } catch (Exception e) {
            pi.abandonSession(id);
            throw e;
        }
        return "Installing version " + latest + "…";
    }

    public static class Done extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int s = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
            if (s == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
                if (confirm != null) c.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } else if (s != PackageInstaller.STATUS_SUCCESS) {
                Toast.makeText(c, "Update not installed: "
                        + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE), Toast.LENGTH_LONG).show();
            }
        }
    }
}
