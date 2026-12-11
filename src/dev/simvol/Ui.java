package dev.simvol;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.drawable.*;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

/** Small view helpers and the app cell shared by the home screen and the app list. */
final class Ui {
    /** For tests: another phone's screen and text size. */
    static android.content.res.Configuration pretend; static android.graphics.Rect size;
    static android.graphics.Rect screen(Context c) { return size != null ? size : c.getSystemService(WindowManager.class).getMaximumWindowMetrics().getBounds(); }
    /** A button whose words must stay on one line at any text size. */
    static void fit(TextView t, int most, int side) { int p = dp(t.getContext(), side); t.setPadding(p, 0, p, 0); t.setMaxLines(1); t.setAutoSizeTextTypeUniformWithConfiguration(Math.min(8, most - 1), most, 1, android.util.TypedValue.COMPLEX_UNIT_SP); }
    /** A height in dp that never takes more than its share of a short screen. */
    static int share(Context c, float dp, float part) { return Math.min(dp(c, dp), Math.round(screen(c).height() * part)); }
    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    static GradientDrawable round(int color, float r) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(r); return d; }
    static Drawable press(Drawable d) { return new RippleDrawable(ColorStateList.valueOf(0x33888888), d, d == null ? round(-1, 24) : null); }
    static TextView text(Context c, Prefs p, String s, float sp, int color) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setTypeface(p.font()); t.setIncludeFontPadding(false);
        if (p.on("wall")) t.setShadowLayer(dp(c, 3), 0, 1, 0x99000000);
        return t;
    }

    static View cell(Context c, Prefs p, Apps apps, Apps.App a, boolean grid, boolean labels) {
        LinearLayout l = new LinearLayout(c);
        int style = p.i("icons"), px = dp(c, p.i(grid ? "gridIcon" : "listIcon"));
        l.setOrientation(grid ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        l.setGravity(grid ? labels ? Gravity.CENTER_HORIZONTAL : Gravity.CENTER : Gravity.CENTER_VERTICAL);
        l.setContentDescription(a.label);
        l.setBackground(press(null));
        if (style > 0) {
            ImageView i = new ImageView(c);
            i.setImageBitmap(apps.icon(a, style, px, p.glyph(grid ? p.fg() : p.sub()), grid ? p.surf() : 0, p.i("iconRound")));
            l.addView(i, px, px);
        }
        if (labels || style == 0) {
            TextView t = text(c, p, a.label, p.i(grid ? "gridText" : "listText"), p.fg());
            t.setMaxLines(1); t.setEllipsize(TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            if (grid) { t.setGravity(Gravity.CENTER); t.setPadding(dp(c, 3), 0, dp(c, 3), dp(c, 2)); lp.topMargin = dp(c, 7); }
            else if (style > 0) lp.leftMargin = dp(c, 18);
            l.addView(t, lp);
        }
        return l;
    }
    /** An icon with a label in one low cell: drawn a little smaller when the two do not fit. */
    static final class Tight extends FrameLayout {
        private float k = 1; Tight(View v) { super(v.getContext()); addView(v); }
        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs); View v = getChildAt(0); int x = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY); v.measure(x, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)); int need = v.getMeasuredHeight(); k = h > 0 && need > h ? h / (float) need : 1;
            v.measure(x, MeasureSpec.makeMeasureSpec(Math.max(need, h), MeasureSpec.EXACTLY)); setMeasuredDimension(w, h);
        }
        @Override protected void onLayout(boolean c, int l, int t, int r, int b) { View v = getChildAt(0); int y = (b - t - v.getMeasuredHeight()) / 2; v.layout(0, y, r - l, y + v.getMeasuredHeight()); }
        @Override protected void dispatchDraw(Canvas g) { g.save(); g.scale(k, k, getWidth() / 2f, getHeight() / 2f); super.dispatchDraw(g); g.restore(); }
    }
    static void heads(LinearLayout l, Prefs p) { for (int i = 0; i < 4; i++) { TextView h = Ui.text(l.getContext(), p, p.column(i), 12, p.sub()); h.setGravity(Gravity.CENTER); h.setMaxLines(1); h.setEllipsize(TextUtils.TruncateAt.END); h.setPadding(dp(l.getContext(), 2), 0, dp(l.getContext(), 2), 0); l.addView(h, new LinearLayout.LayoutParams(0, Ui.dp(l.getContext(), 26), 1)); } }
    /** A session tile; the last opened app is lit. */
    static View clip(Context c, Prefs p, Apps apps, Apps.App a) {
        boolean lit = a.key.equals(p.last());
        int fg = lit ? p.onAccent() : p.fg();
        FrameLayout f = new FrameLayout(c); f.setPadding(Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3), Ui.dp(c, 3)); f.setContentDescription(a.label);
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER);
        l.setBackground(Ui.round(lit ? p.accent() : p.surf(), Ui.dp(c, p.el == null ? 16 : new int[]{24, 16, 4}[p.i("corner")])));
        int style = Math.max(1, p.i("icons")), px = Ui.dp(c, style == 1 ? 26 : 34);
        ImageView i = new ImageView(c); i.setImageBitmap(apps.icon(a, style, px, lit ? fg : p.glyph(fg), 0, 0)); l.addView(i, px, px);
        if (p.on("labels")) {
            TextView t = Ui.text(c, p, a.label, 12, fg); t.setMaxLines(1); t.setEllipsize(TextUtils.TruncateAt.END); t.setShadowLayer(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.setMargins(Ui.dp(c, 4), Ui.dp(c, 6), Ui.dp(c, 4), 0); l.addView(t, lp);
        }
        f.addView(l, -1, -1);
        return f;
    }
    static int cellH(Context c, Prefs p, boolean grid, boolean labels) {
        if (!grid) return dp(c, p.i("rowH"));
        int h = p.i("gridGap");
        if (p.i("icons") > 0) h += p.i("gridIcon");
        if (labels || p.i("icons") == 0) h += 9 + Math.round(p.i("gridText") * 1.35f * c.getResources().getConfiguration().fontScale);
        return dp(c, h);
    }

    /** Fixed-size cells in columns; rows that do not fit are left out instead of being cut. */
    static final class Cells extends ViewGroup {
        final int cols, full; int ch, hidden, min;
        Cells(Context c, int cols, int ch) { super(c); this.cols = cols; this.ch = full = min = ch; }
        @Override protected void onMeasure(int ws, int hs) {
            int rows = (getChildCount() + cols - 1) / cols;
            ch = full;
            if (min < full && rows > 0 && MeasureSpec.getMode(hs) != MeasureSpec.UNSPECIFIED) ch = Math.max(min, Math.min(full, MeasureSpec.getSize(hs) / rows));
            int w = MeasureSpec.getSize(ws), want = (getChildCount() + cols - 1) / cols * ch;
            int h = MeasureSpec.getMode(hs) == MeasureSpec.UNSPECIFIED ? want : MeasureSpec.getMode(hs) == MeasureSpec.EXACTLY ? MeasureSpec.getSize(hs) : Math.min(want, MeasureSpec.getSize(hs));
            for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(w / cols, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
            setMeasuredDimension(w, h);
        }
        @Override protected void onLayout(boolean b, int l, int t, int r, int bt) {
            int w = (r - l) / cols, fit = (bt - t + (min < full ? 0 : ch / 10)) / ch;
            hidden = Math.max(0, getChildCount() - fit * cols);
            for (int i = 0; i < getChildCount(); i++) {
                int x = i % cols * w, y = i / cols * ch; boolean ok = i / cols < fit;
                if (ok) getChildAt(i).layout(x, y, x + w, y + ch); else getChildAt(i).layout(0, 0, 0, 0);
            }
        }
    }
}
