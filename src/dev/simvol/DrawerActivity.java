package dev.simvol;

import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Edit app list: the look of what a swipe up opens, apart from the home screen. */
public final class DrawerActivity extends Sheet {
    private El el; private ScrollView scroll; private Frame frame; private final Runnable changed = this::draw;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); p = new Prefs(this); apps = Apps.get(this); el = p.drawer().copy(); getWindow().setDecorFitsSystemWindows(false); getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.BLACK)); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(20), 0, dp(8), 0); bar.addView(text("App list", 26, FG), new LinearLayout.LayoutParams(0, -2, 1)); bar.addView(button("Done", 0, FG, this::finish), dp(80), dp(48)); root.addView(bar, -1, dp(52));
        frame = new Frame(); root.addView(frame, -1, Ui.share(this, 320, .38f));
        scroll = new ScrollView(this); scroll.setVerticalScrollBarEnabled(false); body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(16), dp(12), dp(16), dp(28)); scroll.addView(body); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        root.setOnApplyWindowInsetsListener((v, in) -> { Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); root.setPadding(0, i.top, 0, i.bottom); return WindowInsets.CONSUMED; });
        setContentView(root); apps.listen(changed); draw();
    }
    @Override protected void onDestroy() { apps.unlisten(changed); super.onDestroy(); }
    @Override int get(String k) { return el.i(k); }
    @Override void put(String k, int v) { el.o.put(k, v); p.drawer(el); }
    @Override void live() { frame.show(); }
    private void face(int f, String file) { el.o.put("face", f); if (file != null) el.s.put("fontFile", file); else el.s.remove("fontFile"); p.drawer(el); draw(); }
    @Override protected void onActivityResult(int q, int r, Intent d) { if (q == FONT && r == RESULT_OK && d != null && d.getData() != null) bring(d.getData(), true, n -> face(4, n)); }

    @Override void draw() {
        int y = scroll.getScrollY(), st = el.i("style"); boolean same = el.i("match") != 0; frame.show(); body.removeAllViews();
        newCard(0); seg("style", "Style", "Grid", "List", "Columns"); toggle("match", "Same size and font as home screen");
        if (!same) {
            if (st == 0) { slider("cols", "Columns", ""); slider("gridIcon", "Icon size", ""); slider("gridGap", "Row spacing", ""); slider("gridText", "Label size", ""); }
            else if (st == 1) { slider("listText", "Name size", ""); slider("listIcon", "Icon size", ""); slider("rowH", "Row height", ""); } else slider("sessH", "Tile height", "");
            LinearLayout f = action("Font", () -> fonts("Font for the app list", "Spotify", true, el.i("face"), el.s.get("fontFile"), this::face)); int n = el.i("face"); String file = el.s.get("fontFile"); TextView t = text(n == 4 && file != null ? fontTitle(file) : new String[]{"Same as screen", "Geist", "Geist Mono", "System", "Missing file"}[n], 15, SUB); t.setTypeface(p.scope(el).font()); f.addView(t);
            seg("corner", "Corner shape", "Round", "Soft", "Square");
        }
        if (st != 1) toggle("labels", "Labels"); if (st == 2) { toggle("sessHead", "Column names"); action("Rename columns", this::columns); }
        if (st == 1) {
            group("Sections"); List<Prefs.Sec> l = p.sections();
            for (int i = 0; i < l.size(); i++) { int n = i; LinearLayout r = action(l.get(i).name, () -> section(n)); r.addView(text(apps.of(l.get(i).apps).size() + " apps", 15, SUB)); }
            action("Add section", () -> ask("New section", "", false, t -> { String n = Prefs.title(t); if (n.isEmpty()) return; List<Prefs.Sec> k = p.sections(); k.add(new Prefs.Sec(n)); p.sections(k); draw(); fill(k.size() - 1); }));
        }
        group("Icons"); seg("icons", "Style", "None", "Outline", "Gray", "Color"); if (el.i("icons") == 1 && st == 0) slider("iconRound", "Icon corner radius", "%");
        group("Search"); seg("search", "Search field", "Top", "Bottom", "Hidden"); seg("prompt", "Symbol", "$", ">", "~", "Icon"); toggle("keys", "Open keyboard right away");
        group("Order"); seg("order", "Apps", "A to Z", "Home screen first");
        group("Background"); seg("own", "Color", "Same as home", "Own color");
        if (el.i("own") != 0) { LinearLayout l = row("Own color"); View w = rainbow(true, "Own color"); l.addView(w, dp(48), dp(48)); View.OnClickListener o = v -> { int was = el.i("color"); Wheel.show(this, "App list color", was, c -> { put("color", c); frame.show(); }, c -> { put("color", c); draw(); }, () -> { put("color", was); draw(); }); }; l.setOnClickListener(o); w.setOnClickListener(o); card.addView(l, -1, -2); }
        String[] f = new String[11]; f[0] = "None"; System.arraycopy(ArtView.PATTERNS, 0, f, 1, 10); seg("field", "ASCII background", f); if (el.i("field") > 0) { slider("fieldSpeed", "Background speed, 0 is still", ""); slider("fieldChar", "Background character size", ""); }
        scroll.post(() -> scroll.scrollTo(0, y));
    }

    private void fill(int n) { List<Prefs.Sec> l = p.sections(); if (n >= l.size()) return; choose(l.get(n).name, l.get(n).apps, false, a -> { List<Prefs.Sec> k = p.sections(); for (Prefs.Sec s : k) s.apps.removeAll(a); k.get(n).apps.clear(); k.get(n).apps.addAll(a); p.sections(k); draw(); }); }
    private void section(int n) {
        List<Prefs.Sec> l = p.sections(); if (n >= l.size()) return; Prefs.Sec s = l.get(n);
        new android.app.AlertDialog.Builder(this).setTitle(s.name).setItems(new String[]{"Choose apps", "Rename", "Move up", "Move down", "Delete section"}, (d, i) -> {
            if (i == 0) fill(n);
            else if (i == 1) ask("Section name", s.name, false, t -> { String x = Prefs.title(t); if (x.isEmpty()) return; s.name = x; p.sections(l); draw(); });
            else { int to = n + (i == 2 ? -1 : 1); if (i == 4) l.remove(n); else if (to >= 0 && to < l.size()) Collections.swap(l, n, to); p.sections(l); draw(); }
        }).setNegativeButton("Cancel", null).show();
    }
    /** The real list at screen size, scaled down. */
    private final class Frame extends ViewGroup {
        Frame() { super(DrawerActivity.this); setClipChildren(true); }
        void show() { removeAllViews(); Drawer d = new Drawer(DrawerActivity.this, p, apps, null, null); d.bars(Ui.dp(DrawerActivity.this, 28), Ui.dp(DrawerActivity.this, 20)); d.setPivotX(0); d.setPivotY(0); addView(d); }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
        @Override protected void onMeasure(int ws, int hs) { Rect s = Ui.screen(DrawerActivity.this); if (getChildCount() > 0) getChildAt(0).measure(MeasureSpec.makeMeasureSpec(s.width(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(s.height(), MeasureSpec.EXACTLY)); setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)); }
        @Override protected void onLayout(boolean c, int l, int t, int r, int b) {
            if (getChildCount() == 0) return; View d = getChildAt(0); int w = d.getMeasuredWidth(), h = d.getMeasuredHeight(); d.layout(0, 0, w, h); float k = (b - t) / (float) h; d.setScaleX(k); d.setScaleY(k); d.setX((r - l - w * k) / 2); final float rad = Ui.dp(DrawerActivity.this, 20) / k;
            d.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rad); } }); d.setClipToOutline(true);
        }
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        @Override protected void dispatchDraw(Canvas g) { super.dispatchDraw(g); if (getChildCount() == 0) return; View d = getChildAt(0); float r = Ui.dp(DrawerActivity.this, 20); q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(Ui.dp(DrawerActivity.this, 1)); q.setColor(0xFF48484D); g.drawRoundRect(d.getX() + 1, 1, d.getX() + d.getWidth() * d.getScaleX() - 1, getHeight() - 1, r, r, q); }
    }
}
