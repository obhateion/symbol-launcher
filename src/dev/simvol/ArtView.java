package dev.simvol;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.PowerManager;
import android.view.View;
import java.io.*;
import java.util.*;

/** Text art: ten generated patterns, the user's words, pasted art or a picture. Stops when hidden, in battery saver, or with animations off. */
final class ArtView extends View {
    static final int CLOCK = -1, FIELD = -2;
    static final String[] PATTERNS = {"Torus", "Wave", "Rain", "Ripple", "Noise", "Stars", "Cube", "Life", "Steps", "Scope"};
    /** A dim moving background for any element. */
    static ArtView field(Context c, Prefs s) { return new ArtView(c, s, FIELD); }
    static final String[] SETS = {" .:-=+*#%@", " ·•●", " 01", " ░▒▓█"};
    /** Seconds between pictures when art changes by itself. */
    static final int[] EVERY = {0, 10, 30, 60, 300, 900, 3600};
    private final int src, speed, base, every; private int kind, seed, dens; private float scale, con; private final boolean inv; private long slot = -1, since; private char[] prev; private final String set, words, pasted;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), q = new Paint();
    private final float cw, lh; private final Typeface face; private final int field, align; private final boolean drawn, plain;
    private int W, H; private char[] o = new char[0], dig; private float[] a, z, mask2; private byte[] life, next; private int lifeAt = -1, lifeN;
    private float t = 1; private String time = ""; private boolean[] mask; private final float[] rnd = new float[1024];
    private byte[] img; private int iw, ih;
    private final Runnable tick = new Runnable() { public void run() { frame(); invalidate(); postDelayed(this, pause()); } };

    ArtView(Context c, Prefs s, int kind) {
        super(c);
        boolean back = kind == FIELD, clock = kind == CLOCK || back; plain = back; this.kind = back ? s.i("field") - 1 : kind;
        int from = clock ? 0 : s.i("artSrc"); if (from == 3) load(c, s); src = from == 3 && img == null ? 0 : from; field = s.i("field") - 1; align = s.i("align");
        speed = s.i(clock ? "fieldSpeed" : "artSpeed"); base = seed = clock ? 3 : s.i("artSeed"); every = clock || src != 0 ? 0 : EVERY[s.i("artAuto")]; dens = clock ? 50 : s.i("artDens");
        scale = clock ? 1 : s.i("artScale") / 100f; con = .4f + (clock ? 50 : s.i("artCon")) / 50f * .6f; inv = !clock && s.on("artInv");
        String own = s.str("artOwn", "");
        set = clock ? SETS[0] : s.i("artSet") == 4 ? " " + (own.isEmpty() ? ".#" : own) : SETS[s.i("artSet")];
        words = s.str("artText", "HELLO"); pasted = s.str("artPaste", "  /\\_/\\\n ( o.o )\n  > ^ <"); face = s.font();
        if (every > 0) slide(); else grain();
        int col = s.i("artColor");
        p.setTypeface(Prefs.face(c, true));
        p.setTextSize((back ? s.i("fieldChar") : clock ? s.el != null && s.el.w < 4 ? 5 : 7 : s.i("artChar")) * getResources().getDisplayMetrics().density);
        p.setColor(clock ? s.mute() : col == 1 ? s.accent() : col == 2 ? s.fg() : s.sub());
        cw = p.measureText("#"); lh = p.getTextSize() * (clock ? 1 : 1.08f);
        q.set(p); q.setColor(s.head()); q.setFakeBoldText(true);
        drawn = clock && !back && (s.i("face") > 0 || s.sp.getInt(s.mode() + ".font", 0) == 3);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    private void grain() { Random r = new Random(seed * 7919L); for (int i = 0; i < rnd.length; i++) rnd[i] = r.nextFloat(); }
    /** Slide show: each stretch of time has its own pattern, so every copy of this art shows the same one. Pictures dissolve into each other. */
    private boolean slide() {
        long now = System.currentTimeMillis() / 1000 / every; if (now == slot) return false;
        Random r = new Random(now * 1000003L + base), w = new Random((now - 1) * 1000003L + base); int was = w.nextInt(10); kind = r.nextInt(10); if (kind == was) kind = (kind + 1 + r.nextInt(8)) % 10;
        scale = .6f + r.nextInt(100) / 100f; dens = 38 + r.nextInt(25); con = .4f + (35 + r.nextInt(40)) / 50f * .6f; seed = 1 + r.nextInt(9999); life = null; grain();
        if (slot >= 0 && o.length > 0) { prev = o.clone(); since = android.os.SystemClock.uptimeMillis(); }
        slot = now; return true;
    }
    private long pause() { return !still() ? 110 : prev != null ? 60 : Math.max(50, every * 1000L - System.currentTimeMillis() % (every * 1000L) + 20); }
    static File picture(Context c, String name) { return new File(Early.store(c).getFilesDir(), "art-" + name.replaceAll("[^0-9a-z]", "") + ".bin"); }
    private void load(Context c, Prefs s) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(picture(c, s.str("artPic", "")))))) {
            int w = in.readInt(), h = in.readInt();
            if (w < 1 || h < 1 || w > 200 || h > 200) return;
            byte[] b = new byte[w * h]; in.readFully(b); iw = w; ih = h; img = b;
        } catch (IOException e) { img = null; }
    }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        W = Math.max(1, (int) (w / cw)); H = Math.max(1, (int) (h / lh));
        o = new char[W * H]; a = new float[W * H]; z = new float[W * H]; mask = null; mask2 = null; life = null;
        step();
    }
    private boolean still() { return speed == 0 || src >= 2 || kind == CLOCK && field < 0; }
    @Override public void onVisibilityAggregated(boolean v) {
        super.onVisibilityAggregated(v);
        removeCallbacks(tick);
        if (v && (!still() || every > 0) && ValueAnimator.areAnimatorsEnabled() && !getContext().getSystemService(PowerManager.class).isPowerSaveMode()) postDelayed(tick, pause());
    }
    @Override protected void onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow(); }
    @Override protected void onDraw(Canvas g) {
        if (src == 2) { paste(g); return; }
        float x = (getWidth() - W * cw) / 2, y = -p.ascent();
        for (int j = 0; j < H && o.length > 0; j++) g.drawText(o, j * W, W, x, y + j * lh, p);
        for (int j = 0; kind == CLOCK && dig != null && j < H; j++) g.drawText(dig, j * W, W, x, y + j * lh, q);
    }
    private void paste(Canvas g) {
        String[] l = pasted.replace("\t", "    ").split("\n"); int n = 1, rows = Math.min(80, l.length);
        for (int i = 0; i < rows; i++) n = Math.max(n, Math.min(160, l[i].length()));
        float d = getResources().getDisplayMetrics().density, s = Math.min(Math.min(getWidth() / (n * .6f), getHeight() / (rows * 1.1f)), 28 * d), old = p.getTextSize();
        p.setTextSize(s);
        float w = p.measureText("#"), x = (getWidth() - n * w) / 2, y = (getHeight() - rows * s * 1.1f) / 2 - p.ascent();
        for (int i = 0; i < rows; i++) g.drawText(l[i], 0, Math.min(160, l[i].length()), x, y + i * s * 1.1f, p);
        p.setTextSize(old);
    }
    private void step() {
        draft();
        if (prev == null) return;
        float f = (android.os.SystemClock.uptimeMillis() - since) / 900f;
        if (f >= 1 || prev.length != o.length) { prev = null; return; }
        for (int i = 0; i < o.length; i++) if (rnd[(i * 367 + 11) & 1023] > f) o[i] = prev[i];
    }
    private void draft() {
        if (o.length == 0 || src == 2) return;
        if (kind == CLOCK) { clock(); return; }
        if (src == 1) {
            if (mask2 == null) mask2 = words(words, Paint.Align.CENTER);
            pattern(1, 1);
            for (int i = 0; i < a.length; i++) a[i] = mask2[i] > .3f ? .55f + .45f * a[i] : 0;
        } else if (src == 3) picture(); else pattern(kind, scale);
        if (plain) { for (int i = 0; i < a.length; i++) o[i] = "  ..::-=+*".charAt(Math.max(0, Math.min(9, (int) (a[i] * 10)))); return; }
        float b = kind == 7 && src == 0 ? 0 : (dens - 50) / 70f; int n = set.length() - 1;
        for (int i = 0; i < a.length; i++) {
            float v = a[i];
            if (v > 0 || b > 0 || inv) v = (v - .5f) * con + .5f + (v > 0 ? b : b * .6f);
            if (inv) v = 1 - v;
            o[i] = set.charAt(Math.round(Math.max(0, Math.min(1, v)) * n));
        }
    }
    /** One frame for a host that drives the animation itself. */
    boolean frame() { boolean s = still(); if (s && every == 0) return false; boolean n = every > 0 && slide(); if (!s) t += 0.014f * speed; if (!s || n || prev != null) step(); return true; }
    String dump() { return new String(o); }
    void bench() { t += .05f; step(); }
    private void picture() {
        Arrays.fill(a, 0);
        if (img == null) return;
        float k = Math.max(W * cw / iw, H * lh / ih);
        for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) {
            int x = (int) (iw / 2f + (i + .5f - W / 2f) * cw / k), y = (int) (ih / 2f + (j + .5f - H / 2f) * lh / k);
            a[j * W + i] = (img[Math.max(0, Math.min(ih - 1, y)) * iw + Math.max(0, Math.min(iw - 1, x))] & 255) / 255f;
        }
    }
    /** Draws text in the chosen font and reads it back as one brightness per character. */
    private float[] words(String words, Paint.Align al) {
        int bw = W * 6, bh = H * 10; float[] r = new float[W * H];
        Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ALPHA_8); Canvas g = new Canvas(b);
        String[] l = words.split("\n", 3); Paint f = new Paint(Paint.ANTI_ALIAS_FLAG); f.setTypeface(face); f.setFakeBoldText(true); f.setTextAlign(al);
        float s = bh * .95f / l.length, w = 1; f.setTextSize(s);
        for (String x : l) w = Math.max(w, f.measureText(x));
        s = Math.min(s, s * bw * .96f / w); f.setTextSize(s);
        for (int i = 0; i < l.length; i++) g.drawText(l[i], al == Paint.Align.LEFT ? 0 : al == Paint.Align.RIGHT ? bw : bw / 2f, bh / 2f + (i - (l.length - 1) / 2f) * s + s * .35f, f);
        for (int j = 0; j < H; j++) for (int i = 0; i < W; i++) { int c = 0; for (int y = 1; y < 10; y += 3) for (int x = 1; x < 6; x += 2) c += Color.alpha(b.getPixel(i * 6 + x, j * 10 + y)); r[j * W + i] = c / (9 * 255f); }
        b.recycle();
        return r;
    }

    private float hs(int n) { return rnd[(n * 31 + (n >> 5) * 17) & 1023]; }
    private void dot(float x, float y, float v) { int i = Math.round(x), j = Math.round(y); if (i >= 0 && i < W && j >= 0 && j < H) a[j * W + i] = Math.max(a[j * W + i], v); }
    private static float sin(double v) { return (float) Math.sin(v); }
    private static float cos(double v) { return (float) Math.cos(v); }
    /** Fills a with brightness 0..1. */
    private void pattern(int k, float sc) {
        Arrays.fill(a, 0);
        float u = 1 / sc, ph = seed * .7f; int C = W, R = H;
        if (k == 0) torus(sc, ph);
        else if (k == 2) {
            float L = R * 2.2f, len = Math.max(2, 7 * sc);
            for (int i = 0; i < C; i++) { float d = (hs(i) * L + t * (4 + hs(i + 99) * 5)) % L; for (int n = 0; n < len; n++) dot(i, d - n, 1 - n / len); }
        } else if (k == 5) for (int n = 0; n < C * R / 14 * sc; n++) dot((hs(n) * C + t * (1 + hs(n + 500) * 4)) % C, hs(n + 333) * R, .25f + .75f * hs(n + 500));
        else if (k == 6) cube(sc, ph);
        else if (k == 7) life();
        else if (k == 9) for (int i = 0; i < C * 4; i++) { float x = i / 4f * u, v = sin(x * .2 + t * 2 + ph) * .6f + sin(x * .47 - t * 1.3) * .3f * sin(t + seed); dot(i / 4f, R / 2f + v * R * .42f, .95f); dot(i / 4f, R / 2f + v * R * .42f + 1, .3f); }
        else {
            int cell = Math.max(3, Math.round(C / 16f)), now = (int) (t * 4) % 16;
            for (int j = 0; j < R; j++) for (int i = 0; i < C; i++) {
                float x = (i - C / 2f) * u, y = (j - R / 2f) * 1.7f * u, v;
                if (k == 1) v = (sin(x * .16 + t + ph) + sin(x * .07 - t * .6 + y * .2) + sin(y * .41 + x * .05 + t * .4) + 2.2f) / 4.6f;
                else if (k == 3) { float r = (float) Math.hypot(x + sin(ph) * 8, y); v = (sin(r * .45 - t * 2) + 1) / 2 * Math.max(0, 1 - r / (C * .9f)); }
                else if (k == 4) v = .65f * noise(x * .12f + t * .25f + 50, y * .12f + 50) + .35f * noise(x * .28f + 90, y * .28f - t * .3f + 90);
                else { int c = i / cell, r = j / 2; v = c > 15 || i % cell == cell - 1 || j % 2 == 1 ? 0 : hs(c + r * 16) < .32f ? c == now ? 1 : .7f : c == now ? .35f : .12f; }
                a[j * C + i] = v;
            }
        }
    }
    private float noise(float x, float y) {
        int X = (int) Math.floor(x), Y = (int) Math.floor(y); float u = x - X, v = y - Y; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        return (hs(X * 57 + Y * 131) * (1 - u) + hs((X + 1) * 57 + Y * 131) * u) * (1 - v) + (hs(X * 57 + (Y + 1) * 131) * (1 - u) + hs((X + 1) * 57 + (Y + 1) * 131) * u) * v;
    }
    private void torus(float sc, float ph) {
        Arrays.fill(z, 0);
        float A = .9f + t * .7f + ph, B = .5f + t * .35f, e = sin(A), g = cos(A), m = cos(B), n = sin(B), k = lh / cw, sy = Math.min(H, W / k) * 1.36f * sc, sx = sy * k;
        int na = Math.max(40, Math.min(90, (int) (H * 1.5f))), nb = Math.max(120, Math.min(300, W * 5));
        if (ca == null || ca.length != na) { ca = ring(na, 0); sa = ring(na, 1); } if (cb == null || cb.length != nb) { cb = ring(nb, 0); sb = ring(nb, 1); }
        for (int i = 0; i < na; i++) {
            float d = ca[i], f = sa[i], h = d + 2;
            for (int j = 0; j < nb; j++) {
                float c = sb[j], l = cb[j], D = 1 / (c * h * e + f * g + 9), w = c * h * g - f * e;
                int x = Math.round(W / 2f + sx * D * (l * h * m - w * n)), y = Math.round(H / 2f + sy * D * (l * h * n + w * m));
                if (x < 0 || x >= W || y < 0 || y >= H || D <= z[y * W + x]) continue;
                z[y * W + x] = D; a[y * W + x] = Math.max(.12f, ((f * e - c * d * g) * m - c * d * e - f * g - l * d * n) / 1.4f);
            }
        }
    }
    private float[] ca, sa, cb, sb;
    private static float[] ring(int n, int s) { float[] r = new float[n]; for (int i = 0; i < n; i++) r[i] = s == 0 ? cos(i * 2 * Math.PI / n) : sin(i * 2 * Math.PI / n); return r; }
    private void cube(float sc, float ph) {
        float k = lh / cw, s = Math.min(H, W / k) * .3f * sc, c = cos(t * .6 + ph), d = sin(t * .6 + ph), e = cos(.6 + t * .3), f = sin(.6 + t * .3); float[][] P = new float[8][];
        for (int n = 0; n < 8; n++) { float x = (n & 1) != 0 ? 1 : -1, y = (n & 2) != 0 ? 1 : -1, w = (n & 4) != 0 ? 1 : -1, x1 = x * c - w * d, w1 = x * d + w * c; P[n] = new float[]{x1, y * e - w1 * f, y * f + w1 * e}; }
        for (int n = 0; n < 8; n++) for (int b = 1; b < 8; b *= 2) if ((n & b) == 0) for (int i = 0; i <= 60; i++) {
            float u = i / 60f, x = P[n][0] + (P[n | b][0] - P[n][0]) * u, y = P[n][1] + (P[n | b][1] - P[n][1]) * u, w = P[n][2] + (P[n | b][2] - P[n][2]) * u, v = 4 / (4 + w);
            dot(W / 2f + x * s * v * k, H / 2f + y * s * v, .65f - w * .25f);
        }
    }
    private void life() {
        int now = (int) (t * 4);
        if (life == null || lifeN > 220) { life = new byte[W * H]; next = new byte[W * H]; lifeN = 0; Random r = new Random(seed + now); for (int i = 0; i < life.length; i++) life[i] = (byte) (r.nextFloat() < .18f + dens / 300f ? 1 : 0); }
        else if (now != lifeAt) {
            for (int j = 0; j < H; j++) { int u = (j + H - 1) % H * W, d = (j + 1) % H * W, m = j * W; for (int i = 0; i < W; i++) { int l = (i + W - 1) % W, r = (i + 1) % W, c = life[u + l] + life[u + i] + life[u + r] + life[m + l] + life[m + r] + life[d + l] + life[d + i] + life[d + r]; next[m + i] = (byte) (c == 3 || c == 2 && life[m + i] == 1 ? 1 : 0); } }
            byte[] x = life; life = next; next = x; lifeN++;
        }
        lifeAt = now;
        for (int i = 0; i < a.length; i++) a[i] = life[i] * .9f;
    }

    void time(String s) { if (!s.equals(time)) { time = s; setContentDescription(s); mask = null; step(); invalidate(); } }
    private static final String[] GLYPH = {"01110100011000110001100011000101110", "00100011000010000100001000010001110", "01110100010000100010001000100011111", "11110000010000101110000010000111110",
        "00010001100101010010111110001000010", "11111100001111000001000011000101110", "00110010001000011110100011000101110", "11111000010001000100001000100001000", "01110100011000101110100011000101110", "01110100011000101111000010001001100"};
    /** Digits are bright characters inside a dim moving field. */
    private void clock() {
        if (mask == null || mask.length != W * H) {
            mask = new boolean[W * H]; dig = new char[W * H];
            if (drawn) { float[] m = words(time, align == 0 ? Paint.Align.LEFT : align == 2 ? Paint.Align.RIGHT : Paint.Align.CENTER); for (int i = 0; i < m.length; i++) mask[i] = m[i] > .42f; }
            else {
            int dx = 1, dy = 1, units = -1;
            for (char c : time.toCharArray()) units += c == ':' ? 2 : 6;
            for (int[] f : new int[][]{{5, 3}, {4, 3}, {3, 2}, {2, 1}, {1, 1}}) if (units * f[0] <= W && 7 * f[1] <= H) { dx = f[0]; dy = f[1]; break; }
            int w = units * dx, x = align == 0 ? 0 : align == 2 ? W - w : Math.max(0, (W - w) / 2), y = Math.max(0, (H - 7 * dy) / 2);
            for (char c : time.toCharArray()) {
                int gw = c == ':' ? 1 : 5;
                for (int j = 0; j < 7; j++) for (int i = 0; i < gw; i++) {
                    boolean on = c == ':' ? j == 2 || j == 4 : Character.digit(c, 10) >= 0 && GLYPH[Character.digit(c, 10)].charAt(j * 5 + i) == '1';
                    for (int k = 0; on && k < dx * dy; k++) { int cx = x + i * dx + k % dx, cy = y + j * dy + k / dx; if (cx >= 0 && cx < W && cy < H) mask[cy * W + cx] = true; }
                }
                x += (gw + 1) * dx;
            }
            }
        }
        if (field < 0) Arrays.fill(a, 0); else pattern(field, 1);
        for (int i = 0; i < a.length; i++) {
            float n = Math.max(0, Math.min(1, a[i]));
            dig[i] = mask[i] ? "*%#&@".charAt(field < 0 ? (i * 7 % 5) : Math.min(4, (int) (n * 5))) : ' ';
            o[i] = mask[i] || field < 0 ? ' ' : "  ..::-=+*".charAt(Math.min(9, (int) (n * 10)));
        }
    }
}
