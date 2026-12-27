package my.crossbar.home;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** The launcher's own line icons, drawn in a box of 24 units. */
class Glyphs {
    static final int SETTINGS = 0, STAR = 1, APPS = 2, GAMES = 3, VIDEO = 4, MUSIC = 5, PHOTOS = 6, NETWORK = 7,
            SEARCH = 8, WIFI = 9, BLUETOOTH = 10, DISPLAY = 11, SOUND = 12, BATTERY = 13, COLOUR = 14, WAVE = 15,
            UPDATE = 16, HOME = 17, HIDDEN = 18, ROTATE = 19, INFO = 20, PICTURE = PHOTOS;

    private static final Path path = new Path();

    static void draw(Canvas c, int id, float cx, float cy, float size, Paint p) {
        c.save();
        c.translate(cx - size / 2, cy - size / 2);
        c.scale(size / 24, size / 24);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.6f);
        path.reset();
        switch (id) {
            case SETTINGS:
                line(3, 6, 6, 6); line(10, 6, 21, 6); c.drawCircle(8, 6, 2, p);
                line(3, 12, 13, 12); line(17, 12, 21, 12); c.drawCircle(15, 12, 2, p);
                line(3, 18, 7, 18); line(11, 18, 21, 18); c.drawCircle(9, 18, 2, p);
                break;
            case STAR:
                for (int i = 0; i < 10; i++) {
                    double a = -Math.PI / 2 + i * Math.PI / 5, r = i % 2 == 0 ? 10 : 4.4;
                    float x = (float) (12 + r * Math.cos(a)), y = (float) (12.8 + r * Math.sin(a));
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                break;
            case APPS:
                for (int i = 0; i < 4; i++) {
                    float x = i % 2 * 10 + 3, y = i / 2 * 10 + 3;
                    c.drawRoundRect(x, y, x + 8, y + 8, 2, 2, p);
                }
                break;
            case GAMES:
                c.drawRoundRect(2, 6, 22, 18, 6, 6, p);
                line(6, 12, 10, 12); line(8, 10, 8, 14);
                dot(c, 15, 13.5f, p); dot(c, 17.5f, 10.5f, p);
                break;
            case VIDEO:
                c.drawRoundRect(2, 5, 22, 19, 2.5f, 2.5f, p);
                path.moveTo(10, 9); path.lineTo(15, 12); path.lineTo(10, 15); path.close();
                break;
            case MUSIC:
                c.drawCircle(6.5f, 18, 2.6f, p); c.drawCircle(17, 16, 2.6f, p);
                path.moveTo(9.1f, 18); path.lineTo(9.1f, 6); path.lineTo(19.6f, 4); path.lineTo(19.6f, 16);
                break;
            case PHOTOS:
                c.drawRoundRect(3, 4, 21, 20, 2.5f, 2.5f, p);
                c.drawCircle(8, 9, 1.6f, p);
                path.moveTo(3.5f, 17); path.lineTo(9, 13); path.lineTo(12, 15.5f); path.lineTo(16, 10.5f); path.lineTo(20.5f, 16);
                break;
            case NETWORK:
                c.drawCircle(12, 12, 9.2f, p);
                c.drawOval(8, 2.8f, 16, 21.2f, p);
                line(2.8f, 12, 21.2f, 12);
                break;
            case SEARCH:
                c.drawCircle(10.5f, 10.5f, 6.5f, p); line(15.3f, 15.3f, 21, 21);
                break;
            case WIFI:
                c.drawArc(1, 5, 23, 27, 225, 90, false, p);
                c.drawArc(5, 9.5f, 19, 23.5f, 225, 90, false, p);
                dot(c, 12, 18, p);
                break;
            case BLUETOOTH:
                path.moveTo(6.5f, 7.5f); path.lineTo(17, 16.5f); path.lineTo(12, 21); path.lineTo(12, 3);
                path.lineTo(17, 7.5f); path.lineTo(6.5f, 16.5f);
                break;
            case DISPLAY:
                c.drawCircle(12, 12, 4.2f, p);
                for (int i = 0; i < 8; i++) {
                    float x = (float) Math.cos(i * Math.PI / 4), y = (float) Math.sin(i * Math.PI / 4);
                    line(12 + 7 * x, 12 + 7 * y, 12 + 9.5f * x, 12 + 9.5f * y);
                }
                break;
            case SOUND:
                path.moveTo(3, 9.5f); path.lineTo(7, 9.5f); path.lineTo(12, 5); path.lineTo(12, 19);
                path.lineTo(7, 14.5f); path.lineTo(3, 14.5f); path.close();
                c.drawArc(10, 7, 18, 17, -60, 120, false, p);
                break;
            case BATTERY:
                c.drawRoundRect(2, 7, 19, 17, 2.5f, 2.5f, p); line(22, 10.5f, 22, 13.5f);
                line(5.5f, 10.5f, 5.5f, 13.5f); line(9, 10.5f, 9, 13.5f);
                break;
            case COLOUR:
                path.moveTo(12, 2.5f); path.cubicTo(17, 9, 19, 12, 19, 15); path.cubicTo(19, 24, 5, 24, 5, 15);
                path.cubicTo(5, 12, 7, 9, 12, 2.5f); path.close();
                break;
            case WAVE:
                for (int y = 8; y <= 16; y += 8) {
                    path.moveTo(2, y); path.cubicTo(8, y - 7, 15, y + 7, 22, y);
                }
                break;
            case UPDATE:
                line(12, 3, 12, 15); path.moveTo(7, 10.5f); path.lineTo(12, 15.5f); path.lineTo(17, 10.5f); line(4, 20.5f, 20, 20.5f);
                break;
            case HOME:
                path.moveTo(3, 11.5f); path.lineTo(12, 3.5f); path.lineTo(21, 11.5f);
                path.moveTo(5.5f, 10); path.lineTo(5.5f, 20); path.lineTo(18.5f, 20); path.lineTo(18.5f, 10);
                break;
            case HIDDEN:
                path.moveTo(2, 12); path.cubicTo(7, 4, 17, 4, 22, 12); path.cubicTo(17, 20, 7, 20, 2, 12); path.close();
                c.drawCircle(12, 12, 2.8f, p); line(4, 20.5f, 20, 3.5f);
                break;
            case ROTATE:
                c.drawRoundRect(3, 8, 11, 21, 2, 2, p); c.drawRoundRect(9, 3, 21, 11, 2, 2, p);
                break;
            default:
                c.drawCircle(12, 12, 9.2f, p); line(12, 11, 12, 16.5f); dot(c, 12, 7.6f, p);
        }
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();
    }

    private static void line(float x, float y, float x2, float y2) { path.moveTo(x, y); path.lineTo(x2, y2); }

    private static void dot(Canvas c, float x, float y, Paint p) {
        p.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, 1.3f, p);
        p.setStyle(Paint.Style.STROKE);
    }
}
