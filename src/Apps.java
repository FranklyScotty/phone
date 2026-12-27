package my.crossbar.home;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.UserHandle;
import android.os.UserManager;
import android.provider.MediaStore;
import android.text.TextUtils;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** The installed apps, the category of each, and what the user changed about that. */
class Apps {
    static final int SETTINGS = 0, FAVOURITES = 1, APPS = 2, GAMES = 3, VIDEO = 4, MUSIC = 5, PHOTOS = 6, NETWORK = 7;
    static final String[] NAMES = {"Settings", "Favorites", "Apps", "Games", "Video", "Music", "Photos", "Network"};
    static final int[] GLYPHS = {Glyphs.SETTINGS, Glyphs.STAR, Glyphs.APPS, Glyphs.GAMES, Glyphs.VIDEO, Glyphs.MUSIC, Glyphs.PHOTOS, Glyphs.NETWORK};

    // Apps that often do not say themselves what they are.
    private static final String[][] KNOWN = {
        {}, {}, {},
        {"org.dolphinemu.", "org.ppsspp.", "com.retroarch", "com.github.stenzek.duckstation", "xyz.aethersx2.", "me.magnum.melonds",
            "org.citra", "org.azahar_emu.", "com.flycast.", "org.scummvm.", "io.mgba.", "com.winlator", "com.valvesoftware.", "com.limelight"},
        {"org.videolan.vlc", "org.schabi.newpipe", "com.google.android.youtube", "org.jellyfin.", "is.xyz.mpv", "com.netflix.", "org.xbmc.kodi"},
        {"com.spotify.", "org.oxycblt.auxio", "com.google.android.apps.youtube.music", "com.maxmpz.", "de.danoeh.antennapod"},
        {"app.alextran.immich", "app.grapheneos.camera", "com.android.gallery", "com.google.android.apps.photos", "com.google.android.googlecamera"},
        {},
    };

    private final Context context;
    private final LauncherApps launcher;
    private final UserManager users;
    final SharedPreferences prefs;

    Apps(Context c, SharedPreferences prefs) {
        context = c;
        this.prefs = prefs;
        launcher = c.getSystemService(LauncherApps.class);
        users = c.getSystemService(UserManager.class);
    }

    /** Slow, because of the icons: not for the main thread. */
    List<Item> load() {
        List<Item> all = new ArrayList<>();
        Set<String> browsers = new HashSet<>();
        Intent web = new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE);
        for (ResolveInfo r : context.getPackageManager().queryIntentActivities(web, PackageManager.MATCH_ALL))
            browsers.add(r.activityInfo.packageName);
        int size = Math.round(52 * context.getResources().getDisplayMetrics().density);
        for (UserHandle user : launcher.getProfiles()) {
            for (LauncherActivityInfo a : launcher.getActivityList(null, user)) {
                String pkg = a.getComponentName().getPackageName();
                if (pkg.equals(context.getPackageName())) continue;
                Item i = new Item(String.valueOf(a.getLabel()));
                i.app = a.getComponentName();
                i.user = user;
                i.key = i.app.flattenToShortString() + "#" + users.getSerialNumberForUser(user);
                i.auto = guess(pkg, a.getApplicationInfo(), browsers);
                try {
                    Drawable d = a.getBadgedIcon(0);
                    i.icon = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
                    d.setBounds(0, 0, size, size);
                    d.draw(new Canvas(i.icon));
                } catch (RuntimeException e) {     // an app with a broken icon
                    i.icon = null;
                    i.glyph = Glyphs.APPS;
                }
                all.add(i);
            }
        }
        all.sort((a, b) -> a.label.compareToIgnoreCase(b.label));
        if (!prefs.contains("favourites") && !all.isEmpty()) firstFavourites(all);
        return all;
    }

    private static int guess(String pkg, ApplicationInfo info, Set<String> browsers) {
        for (int c = 0; c < KNOWN.length; c++)
            for (String start : KNOWN[c]) if (pkg.startsWith(start)) return c;
        if (browsers.contains(pkg)) return NETWORK;
        switch (info.category) {
            case ApplicationInfo.CATEGORY_GAME: return GAMES;
            case ApplicationInfo.CATEGORY_VIDEO: return VIDEO;
            case ApplicationInfo.CATEGORY_AUDIO: return MUSIC;
            case ApplicationInfo.CATEGORY_IMAGE: return PHOTOS;
            case ApplicationInfo.CATEGORY_SOCIAL:
            case ApplicationInfo.CATEGORY_NEWS: return NETWORK;
            default: return APPS;
        }
    }

    /** Phone, messages, browser and camera, so that the first screen is not empty. */
    private void firstFavourites(List<Item> all) {
        List<String> keys = new ArrayList<>();
        Intent[] wanted = {
            new Intent(Intent.ACTION_DIAL), new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
            new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)};
        for (Intent w : wanted) {
            ResolveInfo r = context.getPackageManager().resolveActivity(w, PackageManager.MATCH_DEFAULT_ONLY);
            if (r == null) continue;
            for (Item i : all)
                if (i.app.getPackageName().equals(r.activityInfo.packageName) && !keys.contains(i.key)) { keys.add(i.key); break; }
        }
        saveFavourites(keys);
    }

    List<String> favourites() {
        String s = prefs.getString("favourites", "");
        return new ArrayList<>(s.isEmpty() ? new ArrayList<>() : Arrays.asList(s.split("\n")));
    }

    void saveFavourites(List<String> keys) { prefs.edit().putString("favourites", TextUtils.join("\n", keys)).apply(); }

    /** The tab of an app: the one the user chose, else the one that suits it, as long as they exist. */
    int category(Item i, Tabs tabs) {
        int c = prefs.getInt("category:" + i.key, i.auto);
        if (Tabs.holdsApps(c) && tabs.find(c) != null) return c;
        return tabs.find(i.auto) != null ? i.auto : APPS;
    }

    void setCategory(Item i, int c) { prefs.edit().putInt("category:" + i.key, c).apply(); }

    /** Out of a tab: back to where it was at first, or to Apps if that is the same tab. */
    void leave(Item i, int tab) {
        if (i.auto == tab) setCategory(i, APPS); else prefs.edit().remove("category:" + i.key).apply();
    }

    boolean hidden(Item i) { return prefs.getBoolean("hidden:" + i.key, false); }
    void hide(Item i, boolean on) {
        SharedPreferences.Editor e = prefs.edit();
        if (on) e.putBoolean("hidden:" + i.key, true); else e.remove("hidden:" + i.key);
        e.apply();
    }

    /** Those whose name, or a word of it, starts with the text come first. */
    static List<Item> find(List<Item> all, String text) {
        String t = text.trim().toLowerCase();
        List<Item> first = new ArrayList<>(), second = new ArrayList<>(), third = new ArrayList<>();
        for (Item i : all) {
            String l = i.label.toLowerCase();
            if (l.startsWith(t)) first.add(i);
            else if (l.contains(" " + t)) second.add(i);
            else if (l.contains(t)) third.add(i);
        }
        first.addAll(second);
        first.addAll(third);
        return first;
    }
}
