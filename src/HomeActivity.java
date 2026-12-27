package my.crossbar.home;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.LauncherApps;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ImageDecoder;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.os.UserHandle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;
import android.window.OnBackInvokedDispatcher;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HomeActivity extends Activity implements MenuView.Host {
    // Top and bottom of the background. The first twelve belong to the months.
    static final String[] COLOUR_NAMES = {"Frost", "Plum", "Moss", "Blossom", "Leaf", "Lagoon", "Ocean", "Dusk", "Amber", "Rust", "Slate", "Ember", "Black"};
    static final int[][] COLOURS = {
        {0x3C5A78, 0x8FA9BD}, {0x3A1E4F, 0x8B5A94}, {0x1D4030, 0x6E9A5C}, {0x6B2C50, 0xC98AA4}, {0x1F5427, 0x7FB04A}, {0x0D4A55, 0x3FA79B},
        {0x0B2F63, 0x2F86B8}, {0x231B56, 0x7A63AE}, {0x5A3A0C, 0xB98A35}, {0x56250F, 0xB0652F}, {0x26303A, 0x68747F}, {0x4A0F18, 0xA83C3C}, {0x000000, 0x0A0A0C}};
    static final String[] BRIGHTNESS = {"As it is", "A little darker", "Dark"};
    private static final float[] BRIGHT = {1, 0.7f, 0.45f};
    private static final int PICK_PHOTO = 1;
    static final String[] ROTATION = {"Follow the phone", "Portrait", "Landscape"};

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private SharedPreferences prefs;
    private Apps apps;
    private Tabs tabs;
    private List<Item> all = new ArrayList<>();
    private WaveView wave;
    private MenuView menu;
    private EditText search;
    private boolean pressed;

    private final LauncherApps.Callback changes = new LauncherApps.Callback() {
        @Override public void onPackageRemoved(String p, UserHandle u) { reload(); }
        @Override public void onPackageAdded(String p, UserHandle u) { reload(); }
        @Override public void onPackageChanged(String p, UserHandle u) { reload(); }
        @Override public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { reload(); }
        @Override public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { reload(); }
    };
    private final Runnable load = () -> worker.execute(() -> {
        List<Item> found = apps.load();
        runOnUiThread(() -> { all = found; rebuild(); });
    });
    private final BroadcastReceiver ticks = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { refresh(); }
    };

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setNavigationBarContrastEnforced(false);
        prefs = getSharedPreferences("crossbar", MODE_PRIVATE);
        apps = new Apps(this, prefs);
        tabs = new Tabs(prefs);

        FrameLayout root = new FrameLayout(this);
        wave = new WaveView(this);
        menu = new MenuView(this, this);
        search = field();
        root.addView(wave, new FrameLayout.LayoutParams(-1, -1));
        root.addView(menu, new FrameLayout.LayoutParams(-1, -1));
        root.addView(search, new FrameLayout.LayoutParams(-1, -2));
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            menu.setInsets(i.left, i.top, i.right, i.bottom);
            int m = dp(16);
            FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) search.getLayoutParams();
            p.setMargins(i.left + m, i.top + dp(8), i.right + m, 0);
            search.setLayoutParams(p);
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        menu.requestFocus();

        // A home screen has nowhere to go back to: Back only closes the search.
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::closeSearch);
        getSystemService(LauncherApps.class).registerCallback(changes);
        if (photo().exists()) wave.photo(photo(), bright());
        rotation();
        rebuild();
        reload();
    }

    @Override protected void onStart() {
        super.onStart();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        f.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        registerReceiver(ticks, f);
        refresh();
        wave.onResume();
        wave.show(true);
    }

    @Override protected void onStop() {
        super.onStop();
        unregisterReceiver(ticks);
        wave.show(false);
        wave.onPause();
        closeSearch();
    }

    @Override protected void onDestroy() {
        getSystemService(LauncherApps.class).unregisterCallback(changes);
        worker.shutdownNow();
        super.onDestroy();
    }

    /** The Home button while the launcher is there already. */
    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        closeSearch();
        menu.goToTab(tabs.home());
    }

    /** The clock, and what depends on the date or on the battery saver. */
    private void refresh() {
        Date now = new Date();
        String day = DateFormat.format(DateFormat.getBestDateTimePattern(getResources().getConfiguration().getLocales().get(0), "EEEdMMM"), now).toString();
        menu.setClock(day + "   " + DateFormat.getTimeFormat(this).format(now));
        int c = prefs.getInt("colour", -1);
        int[] pair = COLOURS[c >= 0 && c < COLOURS.length ? c : Calendar.getInstance().get(Calendar.MONTH)];
        wave.colours(pair[0], pair[1]);
        wave.move(prefs.getBoolean("moving", true) && !getSystemService(PowerManager.class).isPowerSaveMode());
    }

    // ---- What the menu holds

    private void reload() {
        menu.removeCallbacks(load);
        menu.postDelayed(load, all.isEmpty() ? 0 : 400);   // updates come in bursts
    }

    private void rebuild() {
        List<MenuView.Column> columns = new ArrayList<>();
        for (Tabs.Tab t : tabs.all) {
            MenuView.Column c = new MenuView.Column(t.id, t.name, t.glyph);
            c.items = t.id == Apps.SETTINGS ? settings() : appsIn(t);
            if (c.items.isEmpty())
                c.items.add(all.isEmpty() ? new Item("Loading…", "", Glyphs.INFO, null)
                    : new Item("Nothing here yet", "Tap to choose apps", Glyphs.INFO, () -> pickApps(t)));
            columns.add(c);
        }
        menu.setColumns(columns, tabs.home());
        if (search.getVisibility() == View.VISIBLE) results();
    }

    private List<Item> settings() {
        int c = prefs.getInt("colour", -1);
        boolean moving = prefs.getBoolean("moving", true);
        List<Item> s = new ArrayList<>();
        s.add(system("Wi-Fi and internet", Glyphs.WIFI, Settings.ACTION_WIRELESS_SETTINGS));
        s.add(system("Bluetooth", Glyphs.BLUETOOTH, Settings.ACTION_BLUETOOTH_SETTINGS));
        s.add(system("Display", Glyphs.DISPLAY, Settings.ACTION_DISPLAY_SETTINGS));
        s.add(system("Sound", Glyphs.SOUND, Settings.ACTION_SOUND_SETTINGS));
        s.add(system("Battery", Glyphs.BATTERY, Intent.ACTION_POWER_USAGE_SUMMARY));
        s.add(system("All system settings", Glyphs.SETTINGS, Settings.ACTION_SETTINGS));
        s.add(new Item("Background color", photo().exists() ? "Behind your wallpaper" : c < 0 ? "Changes with the month" : COLOUR_NAMES[c], Glyphs.COLOUR, this::pickColour));
        s.add(new Item("Wallpaper", photo().exists() ? "Your photo" : "None", Glyphs.PICTURE, this::wallpaper));
        s.add(new Item("Tabs", "Add, rename, move or remove", Glyphs.TABS, this::pickTab));
        s.add(new Item("Moving wave", moving ? "On; stops in Battery Saver" : "Off", Glyphs.WAVE, () -> {
            prefs.edit().putBoolean("moving", !moving).apply();
            refresh();
            rebuild();
        }));
        s.add(new Item("Screen rotation", ROTATION[prefs.getInt("rotation", 0)], Glyphs.ROTATE, () -> choose("Screen rotation", ROTATION, n -> {
            prefs.edit().putInt("rotation", n).apply();
            rotation();
            rebuild();
        })));
        s.add(new Item("Hidden apps", "Show them again", Glyphs.HIDDEN, this::pickHidden));
        s.add(system("Default home app", Glyphs.HOME, Settings.ACTION_HOME_SETTINGS));
        s.add(new Item("Update Crossbar", "Version " + Updater.current(this), Glyphs.UPDATE, () -> Updater.check(this)));
        return s;
    }

    private Item system(String label, int glyph, String action) {
        return new Item(label, "", glyph, () -> open(new Intent(action)));
    }

    private void open(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            say("This phone has no screen for that");
        }
    }

    private void rotation() {
        int[] to = {ActivityInfo.SCREEN_ORIENTATION_USER, ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT, ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE};
        setRequestedOrientation(to[prefs.getInt("rotation", 0)]);
    }

    // ---- Choices

    private interface Choice { void take(int n); }

    private void choose(String title, String[] names, Choice then) {
        new AlertDialog.Builder(this).setTitle(title).setItems(names, (d, n) -> then.take(n)).show();
    }

    private void pickColour() {
        String[] names = new String[COLOUR_NAMES.length + 1];
        names[0] = "Changes with the month";
        System.arraycopy(COLOUR_NAMES, 0, names, 1, COLOUR_NAMES.length);
        choose("Background color", names, n -> {
            prefs.edit().putInt("colour", n - 1).apply();
            refresh();
            rebuild();
        });
    }

    // ---- Wallpaper: a copy of the photo, so that it stays if the original goes

    private File photo() { return new File(getFilesDir(), "wallpaper.jpg"); }
    private float bright() { return BRIGHT[prefs.getInt("brightness", 1)]; }

    private void wallpaper() {
        if (!photo().exists()) { pickPhoto(); return; }
        choose("Wallpaper", new String[] {"Choose another photo", "Brightness", "Remove"}, n -> {
            if (n == 0) pickPhoto();
            else if (n == 1) choose("Brightness", BRIGHTNESS, b -> {
                prefs.edit().putInt("brightness", b).apply();
                wave.bright(bright());
            });
            else {
                photo().delete();
                wave.photo(null, 1);
                rebuild();
            }
        });
    }

    /** Android's own picker: the app sees only the photo that is chosen, and needs no permission. */
    private void pickPhoto() {
        try {
            startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), PICK_PHOTO);
        } catch (RuntimeException e) {
            say("The photo picker could not be opened");
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != PICK_PHOTO || result != RESULT_OK || data == null || data.getData() == null) return;
        Uri from = data.getData();
        worker.execute(() -> {
            String problem = null;
            File part = new File(getFilesDir(), "wallpaper.part");
            try {
                // Turned the right way up, and no larger than a screen can show.
                Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), from), (d, info, s) -> {
                    int w = info.getSize().getWidth(), h = info.getSize().getHeight();
                    float k = Math.min(1, 3200f / Math.max(w, h));
                    d.setTargetSize(Math.max(1, Math.round(w * k)), Math.max(1, Math.round(h * k)));
                    d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
                try (OutputStream out = new FileOutputStream(part)) {
                    if (!b.compress(Bitmap.CompressFormat.JPEG, 92, out)) throw new IOException("not saved");
                }
                b.recycle();
                if (!part.renameTo(photo())) throw new IOException("not saved");
            } catch (IOException | RuntimeException e) {
                part.delete();
                problem = "That photo could not be used";
            }
            String p = problem;
            runOnUiThread(() -> {
                if (p != null) { say(p); return; }
                wave.photo(photo(), bright());
                rebuild();
            });
        });
    }

    private void pickHidden() {
        List<Item> hidden = new ArrayList<>();
        for (Item i : all) if (apps.hidden(i)) hidden.add(i);
        if (hidden.isEmpty()) { say("No apps are hidden"); return; }
        choose("Tap an app to show it again", labels(hidden), n -> { apps.hide(hidden.get(n), false); rebuild(); });
    }

    private static String[] labels(List<Item> items) {
        String[] s = new String[items.size()];
        for (int i = 0; i < s.length; i++) s[i] = items.get(i).label;
        return s;
    }

    @Override public void activate(Item i) {
        if (i.app == null) {
            if (i.run != null) i.run.run();
            return;
        }
        try {
            getSystemService(LauncherApps.class).startMainActivity(i.app, i.user, null, null);
        } catch (RuntimeException e) {
            say(i.label + " could not be opened");
        }
    }

    @Override public void options(Item i) {
        if (i == null || i.app == null) return;
        List<String> favourites = apps.favourites();
        int place = favourites.indexOf(i.key);
        List<String> names = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        names.add(place < 0 ? "Add to Favorites" : "Remove from Favorites");
        actions.add(() -> {
            if (place < 0) favourites.add(i.key); else favourites.remove(place);
            apps.saveFavourites(favourites);
        });
        if (place > 0) {
            names.add("Move up in Favorites");
            actions.add(() -> {
                favourites.remove(place);
                favourites.add(place - 1, i.key);
                apps.saveFavourites(favourites);
            });
        }
        names.add("Move to another tab");
        actions.add(() -> {
            List<Tabs.Tab> to = new ArrayList<>();
            List<String> labels = new ArrayList<>();
            for (Tabs.Tab t : tabs.all) if (Tabs.holdsApps(t.id)) { to.add(t); labels.add(t.name); }
            labels.add("New tab…");
            choose("Move " + i.label + " to", labels.toArray(new String[0]), n -> {
                if (n == to.size()) { newTab(t -> { apps.setCategory(i, t.id); rebuild(); menu.goToTab(t.id); }); return; }
                apps.setCategory(i, to.get(n).id);
                rebuild();
            });
        });
        names.add("Hide");
        actions.add(() -> apps.hide(i, true));
        names.add("App info");
        actions.add(() -> {
            try {
                getSystemService(LauncherApps.class).startAppDetailsActivity(i.app, i.user, null, null);
            } catch (RuntimeException e) {
                say("App info could not be opened");
            }
        });
        names.add("Uninstall");
        actions.add(() -> open(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", i.app.getPackageName(), null))
            .putExtra(Intent.EXTRA_USER, i.user)));
        choose(i.label, names.toArray(new String[0]), n -> { actions.get(n).run(); rebuild(); });
    }

    // ---- Tabs

    private interface TabChoice { void take(Tabs.Tab t); }
    private interface TextChoice { void take(String s); }

    private List<Item> appsIn(Tabs.Tab t) {
        List<Item> in = new ArrayList<>();
        if (t.id == Apps.FAVOURITES) {
            for (String key : apps.favourites())
                for (Item i : all) if (i.key.equals(key) && !apps.hidden(i)) in.add(i);
        } else {
            for (Item i : all) if (!apps.hidden(i) && apps.category(i, tabs) == t.id) in.add(i);
        }
        return in;
    }

    private void pickTab() {
        List<String> names = new ArrayList<>();
        names.add("Add a tab");
        for (Tabs.Tab t : tabs.all) names.add(t.name);
        if (tabs.incomplete()) names.add("Bring back the original tabs");
        choose("Tabs", names.toArray(new String[0]), n -> {
            if (n == 0) addTab();
            else if (n <= tabs.all.size()) tab(tabs.all.get(n - 1).id);
            else { tabs.restore(); rebuild(); }
        });
    }

    private void addTab() { newTab(t -> { rebuild(); menu.goToTab(t.id); pickApps(t); }); }

    private void newTab(TabChoice then) {
        askName("New tab", "", "Next", name -> pickIcon(glyph -> then.take(tabs.add(name, glyph))));
    }

    /** What can be done with a tab: from holding it, or from Settings > Tabs. */
    @Override public void tab(int id) {
        Tabs.Tab t = tabs.find(id);
        if (t == null) return;
        int place = tabs.all.indexOf(t);
        List<String> names = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        if (id != Apps.SETTINGS) { names.add("Choose apps"); actions.add(() -> pickApps(t)); }
        names.add("Rename");
        actions.add(() -> askName("Rename " + t.name, t.name, "Save", s -> { tabs.rename(t, s); rebuild(); }));
        names.add("Change icon");
        actions.add(() -> pickIcon(g -> { tabs.icon(t, g); rebuild(); }));
        if (place > 0) { names.add("Move left"); actions.add(() -> { tabs.move(t, -1); rebuild(); }); }
        if (place < tabs.all.size() - 1) { names.add("Move right"); actions.add(() -> { tabs.move(t, 1); rebuild(); }); }
        if (Tabs.removable(id)) {
            names.add("Remove this tab");
            actions.add(() -> new AlertDialog.Builder(this).setTitle("Remove " + t.name + "?")
                .setMessage(id == Apps.FAVOURITES ? "Its apps stay in their own tabs." : "Its apps are not uninstalled. They go back to the other tabs.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (d, n) -> { tabs.remove(t); rebuild(); }).show());
        }
        names.add("Add a tab");
        actions.add(this::addTab);
        choose(t.name, names.toArray(new String[0]), n -> actions.get(n).run());
    }

    private void pickApps(Tabs.Tab t) {
        List<Item> shown = new ArrayList<>(), before = appsIn(t);
        for (Item i : all) if (!apps.hidden(i)) shown.add(i);
        boolean[] on = new boolean[shown.size()];
        for (int n = 0; n < on.length; n++) on[n] = before.contains(shown.get(n));
        new AlertDialog.Builder(this).setTitle("Apps in " + t.name)
            .setMultiChoiceItems(labels(shown), on, (d, n, checked) -> on[n] = checked)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Done", (d, w) -> {
                List<String> favourites = apps.favourites();
                for (int n = 0; n < on.length; n++) {
                    Item i = shown.get(n);
                    if (on[n] == before.contains(i)) continue;
                    if (t.id == Apps.FAVOURITES) { if (on[n]) favourites.add(i.key); else favourites.remove(i.key); }
                    else if (on[n]) apps.setCategory(i, t.id);
                    else apps.leave(i, t.id);
                }
                if (t.id == Apps.FAVOURITES) apps.saveFavourites(favourites);
                rebuild();
                menu.goToTab(t.id);
            }).show();
    }

    private void askName(String title, String now, String button, TextChoice then) {
        EditText e = new EditText(this);
        e.setSingleLine();
        e.setHint("Name");
        e.setFilters(new InputFilter[] {new InputFilter.LengthFilter(24)});
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setText(now);
        e.setSelection(e.getText().length());
        FrameLayout box = new FrameLayout(this);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(-1, -2);
        p.setMargins(dp(20), dp(8), dp(20), 0);
        box.addView(e, p);
        AlertDialog d = new AlertDialog.Builder(this).setTitle(title).setView(box)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(button, (x, n) -> then.take(e.getText().toString())).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        d.show();
        e.requestFocus();
    }

    private void pickIcon(Choice then) {
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(dp(12), dp(8), dp(12), dp(8));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(rows, new FrameLayout.LayoutParams(-1, -2));
        AlertDialog d = new AlertDialog.Builder(this).setTitle("Choose an icon").setView(scroll).setNegativeButton("Cancel", null).create();
        TypedArray look = d.getContext().obtainStyledAttributes(new int[] {android.R.attr.textColorPrimary});
        int colour = look.getColor(0, Color.GRAY);
        look.recycle();
        TypedValue press = new TypedValue();
        d.getContext().getTheme().resolveAttribute(android.R.attr.selectableItemBackground, press, true);
        LinearLayout row = null;
        for (int n = 0; n < Glyphs.CHOICE.length; n++) {
            if (n % 5 == 0) rows.addView(row = new LinearLayout(this), new LinearLayout.LayoutParams(-1, dp(58)));
            int glyph = Glyphs.CHOICE[n];
            GlyphButton b = new GlyphButton(d.getContext(), glyph, colour, Glyphs.CHOICE_NAMES[n]);
            b.setBackgroundResource(press.resourceId);
            b.setOnClickListener(v -> { d.dismiss(); then.take(glyph); });
            row.addView(b, new LinearLayout.LayoutParams(0, -1, 1));
        }
        d.show();
    }

    // ---- Search

    private EditText field() {
        EditText e = new EditText(this);
        e.setHint("Search apps");
        e.setTextColor(Color.WHITE);
        e.setHintTextColor(0xB0FFFFFF);
        e.setSingleLine();
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        e.setVisibility(View.GONE);
        e.setOnEditorActionListener((v, action, key) -> {
            if (action != EditorInfo.IME_ACTION_GO) return false;
            launchChosen();
            return true;
        });
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) { if (search.getVisibility() == View.VISIBLE) results(); }
        });
        return e;
    }

    private void results() {
        List<Item> shown = new ArrayList<>();
        for (Item i : all) if (!apps.hidden(i)) shown.add(i);
        menu.setResults(Apps.find(shown, search.getText().toString()));
    }

    @Override public void search() { openSearch(""); }

    private void openSearch(String start) {
        search.setText(start);
        search.setSelection(start.length());
        search.setVisibility(View.VISIBLE);
        search.requestFocus();
        results();
        getSystemService(InputMethodManager.class).showSoftInput(search, 0);
    }

    private void closeSearch() {
        if (search.getVisibility() != View.VISIBLE) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.setVisibility(View.GONE);
        menu.setResults(null);
        menu.requestFocus();
    }

    private void launchChosen() {
        Item i = menu.chosen();
        if (i != null) activate(i);
    }

    // ---- Keyboard and controller. Android turns the stick into arrow keys by itself.

    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        boolean searching = search.getVisibility() == View.VISIBLE, down = e.getAction() == KeyEvent.ACTION_DOWN;
        int dx = 0, dy = 0;
        switch (e.getKeyCode()) {
            case KeyEvent.KEYCODE_DPAD_LEFT: dx = -1; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: dx = 1; break;
            case KeyEvent.KEYCODE_DPAD_UP: dy = -1; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: dy = 1; break;
            case KeyEvent.KEYCODE_BUTTON_L1: case KeyEvent.KEYCODE_PAGE_UP: dy = -6; break;
            case KeyEvent.KEYCODE_BUTTON_R1: case KeyEvent.KEYCODE_PAGE_DOWN: dy = 6; break;
            case KeyEvent.KEYCODE_DPAD_CENTER: case KeyEvent.KEYCODE_ENTER: case KeyEvent.KEYCODE_NUMPAD_ENTER: case KeyEvent.KEYCODE_BUTTON_A:
                if (down && e.getRepeatCount() == 0) pressed = true;
                else if (down && pressed) { pressed = false; options(menu.chosen()); }
                else if (!down && pressed) { pressed = false; launchChosen(); }
                return true;
            case KeyEvent.KEYCODE_BUTTON_Y: case KeyEvent.KEYCODE_MENU:
                if (down && e.getRepeatCount() == 0) options(menu.chosen());
                return true;
            case KeyEvent.KEYCODE_BUTTON_X: case KeyEvent.KEYCODE_SEARCH:
                if (down && e.getRepeatCount() == 0 && !searching) openSearch("");
                return true;
            case KeyEvent.KEYCODE_BUTTON_B: case KeyEvent.KEYCODE_ESCAPE:
                if (down) closeSearch();
                return true;
            default:
                int c = e.getUnicodeChar();
                if (!searching && down && c > ' ' && (c & 0x80000000) == 0 && !e.isCtrlPressed()) {
                    openSearch(new String(Character.toChars(c)));
                    return true;
                }
                return super.dispatchKeyEvent(e);
        }
        if (searching && dx != 0) return super.dispatchKeyEvent(e);    // moves the cursor
        if (down) menu.step(dx, dy);
        return true;
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
}
