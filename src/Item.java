package my.crossbar.home;

import android.content.ComponentName;
import android.graphics.Bitmap;
import android.os.UserHandle;

/** One line of the menu: an app, or something the launcher does itself. */
class Item {
    final String label;
    String sub = "";
    int glyph = -1;
    Bitmap icon;
    Runnable run;
    // Apps only
    ComponentName app;
    UserHandle user;
    String key;
    int auto;

    Item(String label) { this.label = label; }

    Item(String label, String sub, int glyph, Runnable run) {
        this(label);
        this.sub = sub;
        this.glyph = glyph;
        this.run = run;
    }
}
