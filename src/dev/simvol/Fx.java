package dev.simvol;

import android.graphics.*;

/** Ways to draw letters: 0 solid, 1 ASCII characters, 2 dots, 3 outline, 4 lines, 5 blocks. Works with any font, the user's own too. */
final class Fx {
    static final String[] NAMES = {"Solid", "ASCII", "Dots", "Outline", "Lines", "Blocks"};
    private static final android.util.LruCache<String, Path> LINES = new android.util.LruCache<>(24);
    /** Finished words, so nothing is redrawn while only the art next to them moves. */
    private static final android.util.LruCache<String, Bitmap> DONE = new android.util.LruCache<String, Bitmap>(12 << 20) { @Override protected int sizeOf(String k, Bitmap b) { return b.getByteCount(); } };
    private static final String EDGE = ":-=+*", BODY = "#%@&8";

    /** Draws text at the baseline like Canvas.drawText, keeping the paint's size, font, colour and alignment. Small text stays solid so it can be read. */
    static void text(Canvas g, String s, float x, float y, Paint p, int fx, float density, Typeface mono) {
        float size = p.getTextSize();
        if (fx == 0 || s.trim().isEmpty() || size < (fx == 3 ? 17 : 22) * density) { g.drawText(s, x, y, p); return; }
        if (fx == 3) { Paint.Style o = p.getStyle(); float w = p.getStrokeWidth(); Paint.Join j = p.getStrokeJoin(); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(Math.max(1.1f * density, size / 42)); p.setStrokeJoin(Paint.Join.ROUND); String id = s + '|' + size + '|' + p.getTextAlign() + '|' + System.identityHashCode(p.getTypeface()) + '|' + p.getLetterSpacing(); Path o2 = LINES.get(id); if (o2 == null) { o2 = new Path(); Path one = new Path(); p.getTextPath(s, 0, s.length(), 0, 0, one); if (!o2.op(one, one, Path.Op.UNION)) o2 = one; LINES.put(id, o2); } int at = g.save(); g.translate(x, y); g.drawPath(o2, p); g.restoreToCount(at); p.setStyle(o); p.setStrokeWidth(w); p.setStrokeJoin(j); return; }
        float w = p.measureText(s), left = p.getTextAlign() == Paint.Align.CENTER ? x - w / 2 : p.getTextAlign() == Paint.Align.RIGHT ? x - w : x;
        if (fx == 4) {
            float step = Math.max(2.4f * density, size / 15); int c = g.save(); Path stripes = new Path();
            for (float t = y - size * 1.1f; t < y + size * .35f; t += step) stripes.addRect(left - size, t, left + w + size, t + step * .58f, Path.Direction.CW);
            g.clipPath(stripes); g.drawText(s, x, y, p); g.restoreToCount(c); return;
        }
        // Read the letters back as coverage per cell, then draw a character, dot or block in each.
        float ch = fx == 1 ? Math.max(4.2f * density, size / 13) : Math.max(2.6f * density, size / (fx == 2 ? 17 : 13)), cw = fx == 1 ? ch * .6f : ch, top = y - size * 1.12f; int C = (int) Math.ceil(w / cw) + 2, R = (int) Math.ceil(size * 1.5f / ch), k = 4;
        if (C < 1 || R < 1 || C > 400 || R > 80) { g.drawText(s, x, y, p); return; }
        String key = s + '|' + fx + '|' + Math.round(size * 4) + '|' + p.getColor() + '|' + System.identityHashCode(p.getTypeface()) + '|' + Math.round(p.getLetterSpacing() * 100); int pad = (int) Math.ceil(ch) + 1;
        Bitmap made = DONE.get(key); if (made != null) { g.drawBitmap(made, left - cw - pad, top - pad, null); return; }
        made = Bitmap.createBitmap((int) Math.ceil(C * cw) + 2 * pad, (int) Math.ceil(R * ch) + 2 * pad, Bitmap.Config.ARGB_8888); Canvas to = new Canvas(made);
        Bitmap b = Bitmap.createBitmap(C * k, R * k, Bitmap.Config.ALPHA_8); Canvas m = new Canvas(b); Paint q = new Paint(p); q.clearShadowLayer(); q.setColor(Color.BLACK); q.setTextAlign(Paint.Align.LEFT);
        m.scale(k / cw, k / ch); m.drawText(s, cw, y - top, q);
        Paint d = new Paint(Paint.ANTI_ALIAS_FLAG); d.setColor(p.getColor()); if (fx == 1) { d.setTypeface(mono); d.setTextSize(ch * 1.04f); d.setTextAlign(Paint.Align.CENTER); d.setFakeBoldText(true); }
        for (int r = 0; r < R; r++) for (int i = 0; i < C; i++) {
            int v = 0; for (int a = 0; a < k; a++) for (int e = 0; e < k; e++) v += Color.alpha(b.getPixel(i * k + e, r * k + a));
            float f = v / (255f * k * k), cx = pad + (i + .5f) * cw, cy = pad + (r + .5f) * ch; if (f < (fx == 1 ? .3f : .16f)) continue;
            if (fx == 1) { String z = f < .62f ? EDGE : BODY; int n = (i * 7 + r * 13) % 5; to.drawText(z, n, n + 1, cx, cy + ch * .36f, d); }
            else if (fx == 2) to.drawCircle(cx, cy, ch * (.2f + .27f * Math.min(1, f * 1.15f)), d);
            else if (f > .45f) { float h = ch * .44f; to.drawRect(cx - h, cy - h, cx + h, cy + h, d); }
        }
        b.recycle(); DONE.put(key, made); g.drawBitmap(made, left - cw - pad, top - pad, null);
    }
}
