package my.crossbar.home;

import android.content.Context;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.os.SystemClock;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.Random;
import java.util.Scanner;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/** The background. It draws 30 times a second at most, and not at all while the launcher is out of sight. */
class WaveView extends GLSurfaceView implements GLSurfaceView.Renderer {
    static final int LOOP = 600;           // seconds until the movement repeats
    static final int LONG = 160, WIDE = 14, DUST = 90;

    private final Runnable tick = this::next;
    private boolean visible, moving;
    private volatile float[] top = {0, 0, 0}, low = {0, 0, 0};
    private final float density;
    private float span = 1;
    private int sky, ribbon, dust;
    private int[] buffers = new int[3];

    WaveView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        setEGLContextClientVersion(2);
        setPreserveEGLContextOnPause(true);
        setRenderer(this);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
    }

    void colours(int top, int low) {
        this.top = rgb(top);
        this.low = rgb(low);
        requestRender();
    }

    void move(boolean on) { moving = on; restart(); }
    void show(boolean on) { visible = on; restart(); }

    private void restart() {
        removeCallbacks(tick);
        if (visible) next();
    }

    private void next() {
        requestRender();
        if (visible && moving) postDelayed(tick, 33);
    }

    private static float[] rgb(int c) {
        return new float[] {(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
    }

    @Override public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        sky = program("sky");
        ribbon = program("ribbon");
        dust = program("dust");
        GLES20.glGenBuffers(3, buffers, 0);
        fill(0, new float[] {-1, -1, 1, -1, -1, 1, 1, 1});
        float[] v = new float[WIDE * (LONG + 1) * 4];
        int n = 0;
        for (int row = 0; row < WIDE; row++)
            for (int i = 0; i <= LONG; i++)
                for (int k = 0; k < 2; k++) {
                    v[n++] = i / (float) LONG;
                    v[n++] = (row + k) * 2f / WIDE - 1;
                }
        fill(1, v);
        Random random = new Random(7);
        float[] d = new float[DUST * 3];
        for (int i = 0; i < d.length; i++) d[i] = random.nextFloat();
        fill(2, d);
        GLES20.glDisable(GLES20.GL_DEPTH_TEST);
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE);
    }

    @Override public void onSurfaceChanged(GL10 gl, int w, int h) { 
        GLES20.glViewport(0, 0, w, h);
        span = Math.max(0.45f, Math.min(1, (float) w / h));
    }

    @Override public void onDrawFrame(GL10 gl) {
        float t = (float) (SystemClock.uptimeMillis() % (LOOP * 1000L) * (2 * Math.PI) / (LOOP * 1000.0));
        GLES20.glDisable(GLES20.GL_BLEND);
        use(sky, 0, 2);
        float[] a = top, b = low;
        GLES20.glUniform3f(at(sky, "top"), a[0], a[1], a[2]);
        GLES20.glUniform3f(at(sky, "low"), b[0], b[1], b[2]);
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);

        GLES20.glEnable(GLES20.GL_BLEND);
        use(ribbon, 1, 2);
        GLES20.glUniform1f(at(ribbon, "t"), t);
        GLES20.glUniform1f(at(ribbon, "span"), span);
        for (int layer = 0; layer < 3; layer++) {
            GLES20.glUniform1f(at(ribbon, "layer"), layer);
            GLES20.glUniform1f(at(ribbon, "power"), 0.6f - 0.15f * layer);
            for (int row = 0; row < WIDE; row++)
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, row * (LONG + 1) * 2, (LONG + 1) * 2);
        }

        use(dust, 2, 3);
        GLES20.glUniform1f(at(dust, "t"), t);
        GLES20.glUniform1f(at(dust, "size"), 4 * density);
        GLES20.glDrawArrays(GLES20.GL_POINTS, 0, DUST);
    }

    private static int at(int program, String name) { return GLES20.glGetUniformLocation(program, name); }

    private void use(int program, int buffer, int size) {
        GLES20.glUseProgram(program);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[buffer]);
        GLES20.glEnableVertexAttribArray(0);
        GLES20.glVertexAttribPointer(0, size, GLES20.GL_FLOAT, false, 0, 0);
    }

    private void fill(int buffer, float[] data) {
        FloatBuffer b = ByteBuffer.allocateDirect(data.length * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        b.put(data).position(0);
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffers[buffer]);
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.length * 4, b, GLES20.GL_STATIC_DRAW);
    }

    private int program(String name) {
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, shader(GLES20.GL_VERTEX_SHADER, name + ".vert"));
        GLES20.glAttachShader(p, shader(GLES20.GL_FRAGMENT_SHADER, name + ".frag"));
        GLES20.glBindAttribLocation(p, 0, "p");
        GLES20.glLinkProgram(p);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) Log.e("Crossbar", name + ": " + GLES20.glGetProgramInfoLog(p));
        return p;
    }

    private int shader(int type, String file) {
        int s = GLES20.glCreateShader(type);
        try (InputStream in = getContext().getAssets().open(file); Scanner all = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
            GLES20.glShaderSource(s, all.next());
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        GLES20.glCompileShader(s);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) Log.e("Crossbar", file + ": " + GLES20.glGetShaderInfoLog(s));
        return s;
    }
}
