package dev.simvol;

import android.app.Instrumentation;
import android.content.Context;
import android.graphics.*;
import android.os.Bundle;
import java.io.*;

/** Draws the boot animation frames: characters gather into the Symbol mark, shimmer while the phone starts, then scatter. */
public final class Boot extends Instrumentation {
    private static final int N = 1080, C = 120, R = 60, IN = 48, LOOP = 72, OUT = 22; private static final float CW = 9, RH = 18; private static final String SET = " .:-=+*#%@";
    private final float[] mask = new float[C * R], rnd = new float[C * R]; private final boolean[] dot = new boolean[C * R]; private int accent;
    @Override public void onCreate(Bundle b) { accent = b != null && b.containsKey("accent") ? (int) Long.parseLong(b.getString("accent"), 16) | 0xFF000000 : 0xFFFF8A3D; start(); }
    @Override public void onStart() {
        Bundle r = new Bundle();
        try {
            Context c = getTargetContext(); Typeface mono = Prefs.face(c, true), bold = new Typeface.Builder(c.getAssets(), "fonts/GeistMono.ttf").setFontVariationSettings("'wght' 800").build(); java.util.Random q = new java.util.Random(5); for (int i = 0; i < rnd.length; i++) rnd[i] = q.nextFloat();
            Bitmap m = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(m); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(58); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(Color.WHITE);
            Path a = new Path(); a.moveTo(430, 280); a.lineTo(560, 410); a.lineTo(430, 540); g.drawPath(a, p); p.setStyle(Paint.Style.FILL); p.setTypeface(bold); p.setTextSize(188); p.setTextAlign(Paint.Align.CENTER); p.setLetterSpacing(.1f); g.drawText("SYMBOL", N / 2f + 9, 800, p); p.setColor(Color.RED); g.drawCircle(675, 528, 44, p);
            for (int y = 0; y < R; y++) for (int x = 0; x < C; x++) { int v = 0, red = 0; for (int j = 0; j < 6; j++) for (int i = 0; i < 4; i++) { int k = m.getPixel((int) (x * CW + i * 2.2f + 1), (int) (y * RH + j * 3 + 1)); if (Color.alpha(k) > 127) { v++; if (Color.green(k) < 60) red++; } } mask[y * C + x] = v / 24f; dot[y * C + x] = red * 2 > v && v > 0; }
            File d = new File(c.getFilesDir(), "boot"); int[] n = {IN, LOOP, OUT}; Bitmap f = Bitmap.createBitmap(N, N, Bitmap.Config.ARGB_8888); Canvas h = new Canvas(f); Paint w = new Paint(Paint.ANTI_ALIAS_FLAG); w.setTypeface(mono); w.setTextSize(15); w.setTextAlign(Paint.Align.CENTER); long size = 0;
            for (int s = 0; s < 3; s++) { File o = new File(d, "part" + s); o.mkdirs(); for (int k = 0; k < n[s]; k++) { frame(h, w, s, k); File z = new File(o, String.format("%04d.png", k)); try (OutputStream t = new FileOutputStream(z)) { f.compress(Bitmap.CompressFormat.PNG, 100, t); } size += z.length(); } }
            r.putLong("bytes", size);
        } catch (Throwable t) { r.putString("error", android.util.Log.getStackTraceString(t)); }
        finish(0, r);
    }
    private void frame(Canvas g, Paint p, int part, int k) {
        g.drawColor(Color.BLACK); double ph = part == 1 ? 2 * Math.PI * k / LOOP : part == 0 ? 2 * Math.PI * (k - IN) / LOOP : 2 * Math.PI * k / LOOP;
        float in = part == 0 ? (k + 1f) / IN : 1, out = part == 2 ? (k + 1f) / OUT : 0, air = Math.min(1, in * 1.4f) * (1 - out);
        for (int y = 0; y < R; y++) for (int x = 0; x < C; x++) {
            int i = y * C + x; float m = mask[i], t = rnd[i]; double wave = (Math.sin(x * .083 + ph) + Math.sin(y * .17 - ph) + Math.sin((x + y * 1.7) * .052 + 2 * ph) + 3) / 6; boolean lit = m > .3f && in * 1.25f - .25f > t * .95f && out * 1.1f < t; char ch; int col;
            if (lit) { int n = 5 + (int) (4.99 * Math.min(1, .25 * m + .75 * wave)); ch = SET.charAt(Math.min(9, n)); double beat = .75 + .25 * Math.cos(2 * ph); col = dot[i] ? mix(0xFF000000, accent, (float) beat) : mix(0xFFB9B9C0, 0xFFFFFFFF, (float) wave); if (dot[i]) ch = wave > .5 ? '@' : '%'; }
            else { double e = Math.hypot((x - C / 2.0) / (C / 2.0), (y - R / 2.0) / (R / 2.0)), v = wave * (1.05 - e) * air; if (part == 0 && m > .3f) v = Math.max(v, t * (1 - in)); int n = (int) (v * 6.5); if (n < 1) continue; ch = SET.charAt(Math.min(6, n)); col = 0xFF3C3C42; }
            p.setColor(col); p.setFakeBoldText(lit); g.drawText(String.valueOf(ch), (x + .5f) * CW, (y + .5f) * RH + 5.2f, p);
        }
    }
    private static int mix(int a, int b, float f) { return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * f), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * f), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f)); }
}
