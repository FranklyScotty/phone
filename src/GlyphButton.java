package my.crossbar.home;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** One icon in the choice of icons. */
class GlyphButton extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int glyph;

    GlyphButton(Context c, int glyph, int colour, String name) {
        super(c);
        this.glyph = glyph;
        paint.setColor(colour);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        setContentDescription(name);
        setFocusable(true);
    }

    @Override protected void onDraw(Canvas c) {
        Glyphs.draw(c, glyph, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()) * 0.5f, paint);
    }
}
