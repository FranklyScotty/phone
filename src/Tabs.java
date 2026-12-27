package my.crossbar.home;

import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;

/** The tabs from left to right: those the launcher comes with, and the user's own. */
class Tabs {
    static class Tab {
        final int id;        // never changes and is never used twice, because the apps are filed under it
        String name;
        int glyph;
        Tab(int id, String name, int glyph) { this.id = id; this.name = name; this.glyph = glyph; }
    }

    private static final int FIRST_OWN = 100;
    private final SharedPreferences prefs;
    final List<Tab> all = new ArrayList<>();

    Tabs(SharedPreferences prefs) {
        this.prefs = prefs;
        for (String line : prefs.getString("tabs", "").split("\n")) {
            String[] part = line.split("\t", 3);
            if (part.length < 3) continue;
            try {
                int id = Integer.parseInt(part[0]);
                if (find(id) == null) all.add(new Tab(id, part[2], Integer.parseInt(part[1])));
            } catch (NumberFormatException e) {
                // a damaged line: leave it out
            }
        }
        if (all.isEmpty()) restore();
        // These two must be there: one leads to everything else, the other takes the apps without a tab.
        if (find(Apps.SETTINGS) == null) all.add(0, original(Apps.SETTINGS));
        if (find(Apps.APPS) == null) all.add(original(Apps.APPS));
    }

    private static Tab original(int id) { return new Tab(id, Apps.NAMES[id], Apps.GLYPHS[id]); }

    Tab find(int id) {
        for (Tab t : all) if (t.id == id) return t;
        return null;
    }

    static boolean removable(int id) { return id != Apps.SETTINGS && id != Apps.APPS; }

    /** Whether an app can be filed here. */
    static boolean holdsApps(int id) { return id != Apps.SETTINGS && id != Apps.FAVOURITES; }

    Tab add(String name, int glyph) {
        int id = Math.max(FIRST_OWN, prefs.getInt("nextTab", FIRST_OWN));
        Tab t = new Tab(id, clean(name), glyph);
        all.add(t);
        prefs.edit().putInt("nextTab", id + 1).apply();
        save();
        return t;
    }

    void rename(Tab t, String name) { t.name = clean(name); save(); }
    void icon(Tab t, int glyph) { t.glyph = glyph; save(); }

    void move(Tab t, int by) {
        int to = all.indexOf(t) + by;
        if (to < 0 || to >= all.size()) return;
        all.remove(t);
        all.add(to, t);
        save();
    }

    void remove(Tab t) {
        if (!removable(t.id)) return;
        all.remove(t);
        save();
    }

    boolean incomplete() {
        for (int id = 0; id < Apps.NAMES.length; id++) if (find(id) == null) return true;
        return false;
    }

    /** Brings back the tabs that the launcher came with. The user's own stay. */
    void restore() {
        for (int id = 0; id < Apps.NAMES.length; id++) if (find(id) == null) all.add(original(id));
        save();
    }

    /** Where the Home button goes. */
    int home() {
        if (find(Apps.FAVOURITES) != null) return Apps.FAVOURITES;
        for (Tab t : all) if (t.id != Apps.SETTINGS) return t.id;
        return Apps.SETTINGS;
    }

    private static String clean(String name) {
        String s = name.replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? "New tab" : s;
    }

    private void save() {
        StringBuilder s = new StringBuilder();
        for (Tab t : all) s.append(t.id).append('\t').append(t.glyph).append('\t').append(t.name).append('\n');
        prefs.edit().putString("tabs", s.toString()).apply();
    }
}
