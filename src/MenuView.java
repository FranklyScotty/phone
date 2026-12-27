package my.crossbar.home;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.SystemClock;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import java.util.ArrayList;
import java.util.List;

/** The cross: categories from left to right, the items of the chosen one from top to bottom. */
class MenuView extends View {
    interface Host {
        void activate(Item item);
        void options(Item item);
        void search();
        void tab(int id);
    }

    static class Column {
        final int id;
        final String name;
        final int glyph;
        List<Item> items = new ArrayList<>();
        int at;          // the chosen item
        float pos;       // where the list is now, on its way to "at"
        Column(int id, String name, int glyph) { this.id = id; this.name = name; this.glyph = glyph; }
    }

    private final Host host;
    private final float dp, sp;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private List<Column> columns = new ArrayList<>();
    private Column results;      // shown in place of the cross while searching
    private int column;
    private float columnPos;
    private String clock = "";
    private int padLeft, padTop, padRight, padBottom;
    private long lastFrame;

    // Touch
    private final int slop, minFling, maxFling;
    private VelocityTracker speed;
    private float downX, downY, startPos;
    private int drag;            // 0 undecided, 1 sideways, 2 up and down, 3 finished with this touch
    private final Runnable longPress = this::held;

    MenuView(Context c, Host host) {
        super(c);
        this.host = host;
        dp = c.getResources().getDisplayMetrics().density;
        sp = dp * c.getResources().getConfiguration().fontScale;
        ViewConfiguration v = ViewConfiguration.get(c);
        slop = v.getScaledTouchSlop();
        minFling = v.getScaledMinimumFlingVelocity();
        maxFling = v.getScaledMaximumFlingVelocity();
        setFocusable(true);
        setFocusableInTouchMode(true);
        setDefaultFocusHighlightEnabled(false);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    // ---- Contents

    /** Keeps the place in each category as far as it still exists. */
    void setColumns(List<Column> next, int first) {
        int stay = columns.isEmpty() ? first : columns.get(column).id;
        for (Column n : next) {
            int old = place(columns, n.id);
            n.at = old < 0 ? 0 : clamp(columns.get(old).at, n.items.size());
            n.pos = n.at;
        }
        boolean fresh = columns.isEmpty();
        columns = next;
        // The chosen tab stays chosen, also when it moved. If it went, its neighbour takes over.
        int now = place(next, stay);
        int before = column;
        column = now >= 0 ? now : clamp(column, next.size());
        if (fresh || now >= 0 && now != before) columnPos = column;
        invalidate();
    }

    void setResults(List<Item> items) {
        results = items == null ? null : new Column(-1, "Search", Glyphs.SEARCH);
        if (items != null) results.items = items;
        invalidate();
    }

    void setClock(String s) { clock = s; invalidate(); }

    void setInsets(int l, int t, int r, int b) {
        padLeft = l; padTop = t; padRight = r; padBottom = b;
        invalidate();
    }

    private static int place(List<Column> in, int id) {
        for (int i = 0; i < in.size(); i++) if (in.get(i).id == id) return i;
        return -1;
    }

    void goToTab(int id) { goTo(place(columns, id)); }

    private void goTo(int c) {
        if (c < 0 || c >= columns.size()) return;
        column = c;
        shown().at = 0;
        moved();
    }

    private Column shown() { return results != null ? results : columns.get(column); }

    Item chosen() {
        if (results == null && columns.isEmpty()) return null;
        Column c = shown();
        return c.items.isEmpty() ? null : c.items.get(clamp(c.at, c.items.size()));
    }

    // ---- Keys and controllers

    void step(int dx, int dy) {
        if (results == null && columns.isEmpty()) return;
        int oldColumn = column, oldItem = shown().at;
        if (dx != 0 && results == null) column = clamp(column + dx, columns.size());
        Column c = shown();
        if (dy != 0) c.at = clamp(c.at + dy, c.items.size());
        if (column != oldColumn || (dy != 0 && c.at != oldItem)) moved();
    }

    private void moved() {
        performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        Item i = chosen();
        setContentDescription(shown().name + (i == null ? "" : ", " + i.label));
        invalidate();
    }

    private static int clamp(int i, int size) { return Math.max(0, Math.min(i, size - 1)); }

    // ---- Where things are

    private boolean wide() { return getWidth() > getHeight(); }
    private float crossX() { return padLeft + (wide() ? (getWidth() - padLeft - padRight) * 0.24f : 92 * dp); }
    private float crossY() {
        float h = getHeight() - padTop - padBottom;
        return padTop + Math.max(h * (wide() ? 0.33f : 0.29f), 104 * dp);
    }
    private float gapX() { return (wide() ? 108 : 86) * dp; }
    private float gapY() { return 62 * dp; }

    /** The middle of an item that is r places below the chosen one. The ones before it are above the categories. */
    private float itemY(float r) {
        if (results != null) return padTop + 104 * dp + r * gapY();
        float below = crossY() + 92 * dp, above = crossY() - 74 * dp;
        if (r >= 0) return below + r * gapY() + Math.min(r, 1) * 8 * dp;
        if (r <= -1) return above + (r + 1) * gapY();
        return below + (above - below) * -r;
    }

    // ---- Drawing

    @Override protected void onDraw(Canvas c) {
        long now = SystemClock.uptimeMillis();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1000f);
        boolean busy = false;
        if (results == null && columns.isEmpty()) return;
        Column shown = shown();
        if (drag != 1) {
            columnPos = towards(columnPos, column, dt);
            busy |= columnPos != column;
        }
        if (drag != 2) {
            shown.pos = towards(shown.pos, clamp(shown.at, shown.items.size()), dt);
            busy |= shown.pos != clamp(shown.at, shown.items.size());
        }

        header(c);
        if (results != null) {
            items(c, results, padLeft + 46 * dp, 1);
        } else {
            int near = clamp(Math.round(columnPos), columns.size());
            float off = near - columnPos;
            items(c, columns.get(near), crossX() + off * gapX(), 1 - Math.min(1, Math.abs(off) * 2));
            for (int i = 0; i < columns.size(); i++) category(c, i);
        }
        lastFrame = busy ? now : 0;
        if (busy) postInvalidateOnAnimation();
    }

    private static float towards(float a, float b, float dt) {
        float next = a + (b - a) * (1 - (float) Math.exp(-14 * dt));
        return Math.abs(b - next) < 0.003f ? b : next;
    }

    private void header(Canvas c) {
        if (results != null) return;       // the search field is there
        ink(220);
        Glyphs.draw(c, Glyphs.SEARCH, getWidth() - padRight - 32 * dp, padTop + 30 * dp, 22 * dp, paint);
        text.setTextSize(15 * sp);
        text.setTextAlign(Paint.Align.RIGHT);
        write(c, clock, getWidth() - padRight - 60 * dp, padTop + 30 * dp, 220);
        text.setTextAlign(Paint.Align.LEFT);
    }

    private void category(Canvas c, int i) {
        float x = crossX() + (i - columnPos) * gapX(), y = crossY();
        if (x < -gapX() || x > getWidth() + gapX()) return;
        float near = Math.max(0, 1 - Math.abs(i - columnPos));
        ink((int) (120 + 135 * near));
        Glyphs.draw(c, columns.get(i).glyph, x, y, (30 + 14 * near) * dp, paint);
        if (near > 0.02f) {
            text.setTextSize(13 * sp);
            text.setTextAlign(Paint.Align.CENTER);
            String s = TextUtils.ellipsize(columns.get(i).name, text, 170 * dp, TextUtils.TruncateAt.END).toString();
            write(c, s, x, y + 37 * dp, (int) (255 * near));
            text.setTextAlign(Paint.Align.LEFT);
        }
    }

    private void items(Canvas c, Column col, float x, float shade) {
        if (shade <= 0) return;
        float bottom = getHeight() - padBottom;
        for (int i = 0; i < col.items.size(); i++) {
            float r = i - col.pos, y = itemY(r);
            if (y < padTop + (results != null ? 80 : 58) * dp || y > bottom + gapY() / 2) continue;
            float near = Math.max(0, 1 - Math.abs(r));
            float alpha = shade * (0.78f + 0.22f * near);
            if (results == null && r < 0 && r > -1) alpha *= Math.abs(r + 0.5f) * 2;  // it passes behind the category
            alpha *= Math.min(1, Math.max(0, (bottom + gapY() / 2 - y) / (gapY() * 0.8f)));
            item(c, col.items.get(i), x, y, near, alpha);
        }
    }

    private void item(Canvas c, Item it, float x, float y, float near, float alpha) {
        int a = (int) (255 * alpha);
        float size = (38 + 12 * near) * dp;
        ink(a);
        Bitmap b = it.icon;
        if (b != null) {
            box.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2);
            c.drawBitmap(b, null, box, paint);
        } else {
            Glyphs.draw(c, it.glyph < 0 ? Glyphs.INFO : it.glyph, x, y, size * 0.66f, paint);
        }
        float left = x + 40 * dp, room = getWidth() - padRight - 18 * dp - left;
        boolean sub = near > 0.02f && !it.sub.isEmpty();
        text.setTextSize((16 + 3 * near) * sp);
        String s = TextUtils.ellipsize(it.label, text, room, TextUtils.TruncateAt.END).toString();
        write(c, s, left, y - (sub ? 9 * near * sp : 0), a);
        if (sub) {
            text.setTextSize(12.5f * sp);
            s = TextUtils.ellipsize(it.sub, text, room, TextUtils.TruncateAt.END).toString();
            write(c, s, left, y + 13 * sp, (int) (a * 0.8f * near));
        }
    }

    private void ink(int a) { paint.setColor(0xffffff | clamp(a, 256) << 24); }

    /** Text with its middle at y, and a soft shadow so that it reads on the bright part of the wave. */
    private void write(Canvas c, String s, float x, float y, int a) {
        a = clamp(a, 256);
        text.setColor(0xffffff | a << 24);
        text.setShadowLayer(4 * dp, 0, dp, a * 3 / 4 << 24);
        c.drawText(s, x, y - (text.ascent() + text.descent()) / 2, text);
    }

    // ---- Touch

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (results == null && columns.isEmpty()) return false;
        if (speed == null) speed = VelocityTracker.obtain();
        speed.addMovement(e);
        float dx = e.getX() - downX, dy = e.getY() - downY;
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                drag = 0;
                postDelayed(longPress, ViewConfiguration.getLongPressTimeout());
                return true;
            case MotionEvent.ACTION_MOVE:
                if (drag == 0 && Math.hypot(dx, dy) > slop) {
                    removeCallbacks(longPress);
                    drag = Math.abs(dx) > Math.abs(dy) ? (results == null ? 1 : 3) : 2;
                    startPos = drag == 1 ? columnPos : shown().pos;
                    downX = e.getX();
                    downY = e.getY();
                    dx = dy = 0;
                }
                if (drag == 1) {
                    columnPos = limit(startPos - dx / gapX(), columns.size());
                    int n = clamp(Math.round(columnPos), columns.size());
                    if (n != column) { column = n; moved(); }
                    invalidate();
                } else if (drag == 2) {
                    Column c = shown();
                    c.pos = limit(startPos - dy / gapY(), c.items.size());
                    int n = clamp(Math.round(c.pos), c.items.size());
                    if (n != c.at) { c.at = n; moved(); }
                    invalidate();
                }
                return true;
            case MotionEvent.ACTION_UP:
                removeCallbacks(longPress);
                speed.computeCurrentVelocity(1000, maxFling);
                if (drag == 0) tap(e.getX(), e.getY());
                else if (drag == 1) {
                    float v = -speed.getXVelocity();
                    // A short flick moves one category, even if the finger did not get half way.
                    if (Math.abs(v) > minFling && column == clamp(Math.round(startPos), columns.size())) column = clamp(column + (v > 0 ? 1 : -1), columns.size());
                } else if (drag == 2) {
                    Column c = shown();
                    float v = -speed.getYVelocity();
                    if (Math.abs(v) > minFling) c.at = clamp(Math.round(c.pos + v * 0.28f / gapY()), c.items.size());
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                removeCallbacks(longPress);
                break;
            default:
                return true;
        }
        speed.recycle();
        speed = null;
        drag = 0;
        invalidate();
        return true;
    }

    /** Past the ends it follows the finger only a little. */
    private static float limit(float p, int size) {
        float end = Math.max(0, size - 1);
        return p < 0 ? p * 0.3f : p > end ? end + (p - end) * 0.3f : p;
    }

    private int itemAt(float x, float y) {
        Column c = shown();
        float axis = results != null ? padLeft + 46 * dp : crossX();
        if (x < axis - 40 * dp) return -1;
        for (int i = 0; i < c.items.size(); i++)
            if (Math.abs(itemY(i - c.pos) - y) < gapY() / 2) return i;
        return -1;
    }

    private void tap(float x, float y) {
        if (results == null) {
            if (y < padTop + 56 * dp && x > getWidth() - padRight - 64 * dp) { host.search(); return; }
            if (Math.abs(y - crossY()) < 42 * dp) {
                int n = Math.round(columnPos + (x - crossX()) / gapX());
                if (n == column) goTo(n);
                else if (n >= 0 && n < columns.size()) { column = n; moved(); }
                return;
            }
        }
        int i = itemAt(x, y);
        if (i < 0) return;
        shown().at = i;
        moved();
        host.activate(shown().items.get(i));
    }

    private void held() {
        if (drag != 0) return;
        if (results == null && Math.abs(downY - crossY()) < 42 * dp) {
            int n = Math.round(columnPos + (downX - crossX()) / gapX());
            if (n < 0 || n >= columns.size()) return;
            drag = 3;
            column = n;
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            invalidate();
            host.tab(columns.get(n).id);
            return;
        }
        int i = itemAt(downX, downY);
        if (i < 0) return;
        drag = 3;
        shown().at = i;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        invalidate();
        host.options(shown().items.get(i));
    }
}
