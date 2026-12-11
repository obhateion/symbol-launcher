package dev.simvol;

import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.*;
import android.widget.*;
import java.util.*;

/** The home screen: elements on a 4 x 10 grid. The editor and the settings preview show the same view, scaled down, with host == null. */
final class HomeView extends ViewGroup {
    interface Host { void open(Apps.App a, View v); void hold(Apps.App a, View v, int from); void search(); void edit(int id); void clock(); void date(); void battery(); void access(); void folder(El e); }

    /** A place an app can be dropped: before an app in a group, at a group's end, onto a single app, or on a free cell. */
    static final class Hit {
        final int el, index, x, y; final String before;
        Hit(int el, int index, String before, int x, int y) { this.el = el; this.index = index; this.before = before; this.x = x; this.y = y; }
        @Override public boolean equals(Object o) { return o instanceof Hit && ((Hit) o).el == el && ((Hit) o).index == index && ((Hit) o).x == x && ((Hit) o).y == y; }
        @Override public int hashCode() { return el * 997 + index * 31 + x * 10 + y; }
    }
    /** One element with its plate. */
    final class Box extends FrameLayout {
        El e; final Prefs s; final List<Apps.App> shown = new ArrayList<>(); Prefs used; ArtView field; View main; Ui.Cells cells; View single;
        Box(El e) { super(HomeView.this.getContext()); this.e = e; s = p.scope(e); setClipToOutline(true); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            GradientDrawable d = new GradientDrawable(); int c = s.i("corner"); d.setColor(s.fill()); d.setCornerRadius(c == 0 ? Math.min(w, h) / 2f : dp(c == 1 ? 28 : 5));
            setBackground(d); setClipToOutline(s.i("bg") != 0 || e.t.equals("widget")); if (e.t.equals("folder") && e.small()) setBackground(null);
        }
        int capacity() { return cells == null ? 1 : cells.cols * Math.max(1, cells.getHeight() / Math.max(1, cells.min)); }
    }

    final Prefs p; private final Apps apps; private final Host host;
    private List<El> els; final List<Box> boxes = new ArrayList<>(); private float cw, rh, gap; private int mx, my = -1;
    private final Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final BroadcastReceiver tick = new BroadcastReceiver() { public void onReceive(Context c, Intent i) { tick(HomeView.this); } };

    HomeView(Context c, Prefs p, Apps apps, List<El> els, Host host) {
        super(c); this.p = p; this.apps = apps; this.host = host;
        setBackgroundColor(p.back()); setWillNotDraw(false); setClipChildren(false);
        show(els);
        if (host != null) setOnLongClickListener(v -> { host.edit(0); return true; });
    }
    private int dp(float v) { return Ui.dp(getContext(), v); }
    void bars(int top, int bottom) { int s = dp(p.i("side")); setPadding(s, top + dp(10), s, bottom + dp(8)); }
    List<El> els() { return els; }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED); f.addAction(Intent.ACTION_TIMEZONE_CHANGED); f.addAction(Intent.ACTION_BATTERY_CHANGED); f.addAction(Intent.ACTION_DATE_CHANGED);
        getContext().registerReceiver(tick, f); tick(this);
    }
    @Override protected void onDetachedFromWindow() { getContext().unregisterReceiver(tick); super.onDetachedFromWindow(); }
    private void tick(View v) {
        if (v instanceof Widgets.Tick) ((Widgets.Tick) v).tick();
        if (v instanceof Box && ((Box) v).e.t.equals("clock") && ((Box) v).main instanceof ArtView) ((ArtView) ((Box) v).main).time(Widgets.time(getContext(), ((Box) v).s));
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) tick(((ViewGroup) v).getChildAt(i));
    }

    /** Rebuilds every element. */
    void show(List<El> l) {
        removeAllViews(); boxes.clear(); els = l;
        for (El e : l) { Box b = make(e); boxes.add(b); addView(b); }
        tick(this);
    }
    /** Rebuilds one element after a settings change; the rest stay as they are. */
    void remake(List<El> l, int id) {
        El e = El.find(l, id); Box b = box(id); if (e == null || b == null || l.size() != boxes.size()) { show(l); return; }
        els = l; for (Box z : boxes) { El n = El.find(l, z.e.id); if (n != null) z.e = n; }
        int i = indexOfChild(b), j = boxes.indexOf(b); removeView(b); Box n = make(e); boxes.set(j, n); addView(n, i); tick(n);
    }
    /** Moves existing elements to new places, sliding them there. */
    void arrange(List<El> l, int dragged) {
        for (El e : l) { Box b = box(e.id); if (b == null) { show(l); return; } if (b.e.w != e.w || b.e.h != e.h || El.band(l, e)[1] != El.band(els, b.e)[1]) { show(l); return; } }
        final Map<Box, float[]> was = new HashMap<>(); for (Box b : boxes) was.put(b, new float[]{b.getX(), b.getY()});
        els = l; for (El e : l) box(e.id).e = e;
        layoutAll();
        for (Box b : boxes) if (b.e.id != dragged) { b.animate().cancel(); b.setX(was.get(b)[0]); b.setY(was.get(b)[1]); b.animate().translationX(0).translationY(0).setDuration(180); }
    }
    /** Advances every animation by one frame; for the live wallpaper, whose views are never attached to a window. */
    boolean frame() { boolean r = false; for (Box b : boxes) { if (b.main instanceof ArtView) r |= ((ArtView) b.main).frame(); if (b.field != null) r |= b.field.frame(); } return r; }
    void now() { tick(this); }
    Box box(int id) { for (Box b : boxes) if (b.e.id == id) return b; return null; }

    @Override protected void onMeasure(int ws, int hs) {
        int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs); setMeasuredDimension(w, h);
        // A tiny window gets smaller gaps: a size below zero would be read by Android as a billion pixels.
        int iw = Math.max(40, w - getPaddingLeft() - getPaddingRight()), ih = Math.max(100, h - getPaddingTop() - getPaddingBottom());
        gap = Math.min(dp(p.i("gap")), Math.min(iw / 8, ih / 18)); cw = (iw - gap * 3) / 4; rh = (ih - gap * 9) / 10;
        for (Box b : boxes) { RectF r = rect(b.e); b.measure(MeasureSpec.makeMeasureSpec(Math.max(1, Math.round(r.width())), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(1, Math.round(r.height())), MeasureSpec.EXACTLY)); }
    }
    @Override protected void onLayout(boolean c, int l, int t, int r, int b) { layoutAll(); }
    private void layoutAll() { for (Box b : boxes) { RectF r = rect(b.e); int x = Math.round(r.left), y = Math.round(r.top); b.layout(x, y, x + b.getMeasuredWidth(), y + b.getMeasuredHeight()); } }
    RectF rect(El e) { float[] v = El.band(els, e); float x = getPaddingLeft() + e.x * (cw + gap), y = getPaddingTop() + v[0] * (rh + gap); return new RectF(x, y, x + e.w * (cw + gap) - gap, y + v[1] * (rh + gap) - gap); }
    float stepX() { return cw + gap; }
    float stepY() { return rh + gap; }
    @Override protected void onDraw(Canvas g) {
        if (my < 0) return;
        float x = getPaddingLeft() + mx * (cw + gap), y = getPaddingTop() + my * (rh + gap);
        mark.setStyle(Paint.Style.STROKE); mark.setStrokeWidth(dp(2)); mark.setColor(p.accent()); g.drawRoundRect(x, y, x + cw, y + rh, dp(20), dp(20), mark);
    }

    /** How app groups look right now, so the app list can match: their settings with the icon size really used, or null without a group. */
    Prefs groupLook() { for (Box b : boxes) if (b.cells != null && b.used != null) return b.used; return null; }
    int groupCell(boolean tiles) { for (Box b : boxes) if (b.cells != null && b.used != null && (b.s.i("style") > 1) == tiles) return b.cells.ch; return 0; }
    private Box make(El e) {
        Context c = getContext(); Box b = new Box(e); Prefs s = b.s; View v; Runnable tap = null; int st = s.i("style");
        switch (e.t) {
            case "clock":
                if (st == 0) { v = new ArtView(c, s, ArtView.CLOCK); v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES); } else v = new Widgets.Clock(c, s);
                if (host != null) tap = host::clock; break;
            case "date": v = new Widgets.Day(c, s); if (host != null) tap = host::date; break;
            case "batt": v = new Widgets.Battery(c, s); if (host != null) tap = host::battery; break;
            case "year": v = new Widgets.Year(c, s); if (host != null) tap = host::date; break;
            case "music": v = new Widgets.Music(c, s, host); if (host != null) hold(v, e.id); break;
            case "art": v = new ArtView(c, s, st); break;
            case "find": v = find(s); if (host != null) tap = host::search; break;
            case "app": v = single(b); break;
            case "folder": v = folder(b); if (host != null) tap = () -> host.folder(b.e); break;
            case "widget": { android.appwidget.AppWidgetProviderInfo i = Wid.info(c, e);
                if (i == null) { v = empty(s, host == null && Wid.id(e) == 0 ? "From your apps" : "Choose widget"); if (host != null) tap = () -> host.edit(e.id); }
                else v = host == null ? new Wid.Snap(c, e, i) : new Wid.Holder(c, e, i, () -> host.edit(e.id)); break; }
            default: v = group(b);
        }
        if (s.i("field") > 0 && !e.t.equals("art") && !(e.t.equals("clock") && st == 0)) { b.field = ArtView.field(c, s); b.addView(b.field, -1, -1); }
        b.addView(v, -1, -1); b.main = v;
        if (host != null) {
            if (tap != null) { final Runnable t = tap; b.setOnClickListener(z -> t.run()); }
            if (!e.t.equals("app") || b.shown.isEmpty()) b.setOnLongClickListener(z -> { host.edit(e.id); return true; });
        }
        return b;
    }
    private void hold(View v, int id) {
        if (v.hasOnClickListeners()) v.setOnLongClickListener(z -> { host.edit(id); return true; });
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) hold(((ViewGroup) v).getChildAt(i), id);
    }
    private View act(View v, Apps.App a, int from) {
        v.setTag(a.key);
        if (host != null) { v.setOnClickListener(x -> host.open(a, x)); v.setOnLongClickListener(x -> { host.hold(a, x, from); return true; }); }
        return v;
    }
    private View empty(Prefs s, String t) { TextView v = Ui.text(getContext(), s, t, 13, s.sub()); v.setGravity(Gravity.CENTER); return v; }
    private View single(Box b) {
        b.shown.addAll(apps.of(b.e.apps)); Prefs s = b.s; int st = s.i("style");
        if (b.shown.isEmpty()) return empty(s, apps.all.isEmpty() ? "" : "Choose app");
        Apps.App a = b.shown.get(0); View v;
        if (st == 2) { TextView t = Ui.text(getContext(), s, a.label, s.i("listText"), s.fg()); t.setGravity(Gravity.CENTER); t.setMaxLines(1); t.setEllipsize(android.text.TextUtils.TruncateAt.END); t.setContentDescription(a.label); v = t; }
        else { v = Ui.cell(getContext(), s, apps, a, true, st == 0); ((LinearLayout) v).setGravity(Gravity.CENTER); }
        b.single = act(v, a, b.e.id); return st == 0 ? new Ui.Tight(v) : v;
    }
    /** One cell: an icon made of four small ones. Larger: the apps themselves, and the last place opens the rest. */
    private View folder(Box b) {
        Context c = getContext(); Prefs s = b.s; b.shown.addAll(apps.of(b.e.apps)); int style = s.i("icons") == 1 || s.i("icons") == 0 ? 1 : s.i("icons"); String name = b.e.folder();
        if (b.e.small()) {
            LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); l.setGravity(Gravity.CENTER); l.setContentDescription(name); int px = dp(s.i("gridIcon")), in = px * 3 / 10, g = px * 2 / 25;
            FrameLayout f = new FrameLayout(c); GradientDrawable d = Ui.round(s.i("bg") == 0 ? s.surf() : s.fill(), px * p.i("iconRound") / 100f); d.setStroke(Math.max(1, dp(1)), s.mute() & 0x55FFFFFF); f.setBackground(d);
            for (int i = 0; i < Math.min(4, b.shown.size()); i++) { ImageView v = new ImageView(c); v.setImageBitmap(apps.icon(b.shown.get(i), style, in, s.glyph(s.fg()), 0, 0)); FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(in, in); lp.leftMargin = px / 2 + (i % 2 == 0 ? -in - g / 2 : g / 2); lp.topMargin = px / 2 + (i < 2 ? -in - g / 2 : g / 2); f.addView(v, lp); }
            l.addView(f, px, px); TextView t = Ui.text(c, p, name, s.i("gridText"), p.fg()); t.setTypeface(s.font()); t.setMaxLines(1); t.setEllipsize(android.text.TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER); t.setPadding(0, 0, 0, dp(2)); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.topMargin = dp(7); l.addView(t, lp); return new Ui.Tight(l);
        }
        if (b.shown.isEmpty()) { TextView t = (TextView) empty(s, name + "\nEmpty"); t.setLineSpacing(dp(3), 1); return t; }
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); int q = dp(8); l.setPadding(q, q, q, q); Few f = new Few(c, s, b.shown.size()); int px = dp(style == 1 ? 27 : 34);
        for (int i = 0; i < Math.min(60, b.shown.size()); i++) { Apps.App a = b.shown.get(i); ImageView v = new ImageView(c); v.setScaleType(ImageView.ScaleType.CENTER); v.setImageBitmap(apps.icon(a, style, px, s.glyph(s.fg()), 0, 0)); v.setContentDescription(a.label); v.setBackground(Ui.press(null)); f.addView(act(v, a, b.e.id)); }
        l.addView(f, new LinearLayout.LayoutParams(-1, 0, 1));
        if (b.e.h > 1) { TextView t = Ui.text(c, s, name, 13, s.sub()); t.setMaxLines(1); t.setEllipsize(android.text.TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER); t.setPadding(0, dp(3), 0, dp(3)); l.addView(t, -1, -2); }
        return l;
    }
    /** As many apps as fit; when some do not, the last place says how many more there are. */
    private final class Few extends ViewGroup {
        private final Prefs s; private final int all; private int cols = 1, rows = 1; private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Few(Context c, Prefs s, int all) { super(c); this.s = s; this.all = all; setWillNotDraw(false); }
        private int shown() { int n = cols * rows; return all > n ? n - 1 : all; }
        @Override protected void onMeasure(int ws, int hs) {
            int w = MeasureSpec.getSize(ws), h = MeasureSpec.getSize(hs); setMeasuredDimension(w, h); cols = Math.max(1, Math.min(6, w / dp(46))); rows = Math.max(1, h / dp(42)); if (all < cols) cols = Math.max(1, all); while (rows > 1 && (rows - 1) * cols >= all) rows--;
            for (int i = 0; i < getChildCount(); i++) getChildAt(i).measure(MeasureSpec.makeMeasureSpec(w / cols, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(h / rows, MeasureSpec.EXACTLY));
        }
        @Override protected void onLayout(boolean c, int l, int t, int r, int b) { int w = (r - l) / cols, h = (b - t) / rows, n = shown(); for (int i = 0; i < getChildCount(); i++) { int x = i % cols * w, y = i / cols * h; if (i < n) getChildAt(i).layout(x, y, x + w, y + h); else getChildAt(i).layout(0, 0, 0, 0); } }
        @Override protected void onDraw(Canvas g) {
            int n = shown(); if (n >= all) return; float w = getWidth() / (float) cols, h = getHeight() / (float) rows, x = (n % cols + .5f) * w, y = (n / cols + .5f) * h, k = Math.min(Math.min(w, h) / 2 - dp(2), dp(19));
            q.setColor(s.mute() & 0x55FFFFFF); g.drawCircle(x, y, k, q); q.setColor(s.fg()); q.setTypeface(s.font()); q.setTextAlign(Paint.Align.CENTER); q.setTextSize(Math.min(dp(13), k * .9f)); g.drawText("+" + (all - n), x, y - (q.ascent() + q.descent()) / 2, q);
        }
    }
    private View group(Box b) {
        Context c = getContext(); Prefs s = b.s; int st = s.i("style"), n = b.e.w; b.shown.addAll(apps.of(b.e.apps));
        if (b.shown.isEmpty()) return empty(s, apps.all.isEmpty() ? "" : "Choose apps");
        FrameLayout f = new FrameLayout(c); int pad = s.i("bg") == 0 ? 0 : dp(st == 1 ? 14 : 8); f.setPadding(pad, pad / 2, pad, pad / 2);
        if (st == 3) {
            b.cells = new Ui.Cells(c, 4, dp(78)); b.cells.min = dp(58); List<List<Apps.App>> t = apps.tracks(p, b.shown); LinearLayout col = new LinearLayout(c); col.setOrientation(LinearLayout.VERTICAL);
            if (s.on("sessHead")) { LinearLayout h = new LinearLayout(c); Ui.heads(h, s); col.addView(h, -1, -2); }
            int rows = 0; for (List<Apps.App> x : t) rows = Math.max(rows, x.size());
            b.used = s; for (int r = 0; r < rows; r++) for (int k = 0; k < 4; k++) b.cells.addView(r < t.get(k).size() ? act(Ui.clip(c, s, apps, t.get(k).get(r)), t.get(k).get(r), b.e.id) : new Space(c));
            col.addView(b.cells, -1, -2); f.addView(col, new FrameLayout.LayoutParams(-1, -2, grav(s)));
            return f;
        }
        if (st == 1) { b.cells = new Ui.Cells(c, 1, dp(s.i("rowH"))); b.cells.min = dp(44); for (Apps.App a : b.shown) b.cells.addView(act(Ui.cell(c, s, apps, a, false, true), a, b.e.id)); }
        else {
            int cols = n == 4 ? s.i("cols") : n == 3 ? Math.min(4, s.i("cols")) : n == 2 ? Math.min(3, Math.max(2, s.i("cols") / 2)) : 1; boolean lab = s.on("labels");
            if (st == 2) { b.cells = new Ui.Cells(c, cols, dp(78)); b.cells.min = dp(58); for (Apps.App a : b.shown) b.cells.addView(act(Ui.clip(c, s, apps, a), a, b.e.id)); }
            else {
                // Shrink the icons a little when that lets another row of apps show.
                DisplayMetrics m = getResources().getDisplayMetrics(); int text = lab || s.i("icons") == 0 ? 9 + Math.round(s.i("gridText") * 1.35f * getResources().getConfiguration().fontScale) : 0, icon = s.i("gridIcon"), rows = (b.shown.size() + cols - 1) / cols;
                float room = b.e.h * ((m.heightPixels / m.density - 72 - 9 * p.i("gap")) / 10) + (b.e.h - 1) * p.i("gap") - (s.i("bg") == 0 ? 0 : 8);
                for (int want = Math.min(rows, (int) (room / (38 + text + 4))); want > (int) (room / (icon + text + 4)) && icon > 38; ) icon--;
                if (icon != s.i("gridIcon")) { El small = b.e.copy(); small.o.put("gridIcon", icon); s = p.scope(small); }
                int need = icon + (lab || s.i("icons") == 0 ? 9 + Math.round(s.i("gridText") * 1.35f * getResources().getConfiguration().fontScale) : 0);
                b.cells = new Ui.Cells(c, cols, dp(need + 20)); b.cells.min = dp(need + 4);
                for (Apps.App a : b.shown) b.cells.addView(act(Ui.cell(c, s, apps, a, true, lab), a, b.e.id));
            }
        }
        b.used = s; f.addView(b.cells, new FrameLayout.LayoutParams(-1, -2, grav(s)));
        return f;
    }
    private static int grav(Prefs s) { return new int[]{Gravity.TOP, Gravity.CENTER_VERTICAL, Gravity.BOTTOM}[s.i("gridPos")]; }
    private View find(Prefs s) {
        Context c = getContext(); LinearLayout l = new LinearLayout(c); boolean small = s.el.w == 1, term = s.i("style") == 1; int k = s.i("prompt");
        l.setGravity(small ? Gravity.CENTER : Gravity.CENTER_VERTICAL); if (!small) l.setPadding(dp(22), 0, dp(20), 0); l.setContentDescription("Search apps");
        View m = prompt(c, s); if (m instanceof ImageView) ((ImageView) m).setColorFilter(s.glyph(s.fg())); l.addView(m);
        if (!small && s.on("hint")) { TextView h = Ui.text(c, s, term ? "run" : "Search apps", 16, s.sub()); h.setShadowLayer(0, 0, 0, 0); if (term || k != 3) h.setTypeface(Prefs.face(c, true)); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.leftMargin = dp(12); l.addView(h, p); }
        return l;
    }
    static View prompt(Context c, Prefs p) {
        int k = p.i("prompt");
        if (k == 3) { ImageView i = new ImageView(c); i.setImageResource(R.drawable.search); i.setColorFilter(p.glyph(p.fg())); i.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(c, 20), Ui.dp(c, 20))); return i; }
        TextView t = Ui.text(c, p, new String[]{"$", ">", "~"}[k], 18, p.accent()); t.setTypeface(Prefs.face(c, true)); t.setShadowLayer(0, 0, 0, 0);
        return t;
    }

    // Dragging apps
    private static void at(View v, View root, int[] o) { o[0] = o[1] = 0; for (View w = v; w != root; w = (View) w.getParent()) { o[0] += w.getLeft(); o[1] += w.getTop(); } }
    El at(float x, float y) { for (int i = boxes.size() - 1; i >= 0; i--) { Box b = boxes.get(i); if (x >= b.getLeft() && x <= b.getRight() && y >= b.getTop() && y <= b.getBottom()) return b.e; } return null; }
    /** True where a widget has something to scroll: a swipe there belongs to it. */
    boolean scrolls(float x, float y) { El e = at(x, y); return e != null && e.t.equals("widget") && scrolls(box(e.id).main); }
    private static boolean scrolls(View v) { if (v.canScrollVertically(1) || v.canScrollVertically(-1)) return true; if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) if (scrolls(((ViewGroup) v).getChildAt(i))) return true; return false; }
    Hit hit(float x, float y, String key, int from) {
        int cx = (int) Math.floor((x - getPaddingLeft() + gap / 2) / (cw + gap)), cy = (int) Math.floor((y - getPaddingTop() + gap / 2) / (rh + gap)); int[] o = new int[2];
        if (cx < 0 || cx > 3 || cy < 0 || cy > 9) return null;
        Box b = null; for (Box z : boxes) if (cx >= z.e.x && cx < z.e.x + z.e.w && cy >= z.e.y && cy < z.e.y + z.e.h) b = z;
        if (b == null) return new Hit(0, 0, null, cx, cy);
        if (b.e.t.equals("app")) return b.e.id == from ? null : new Hit(b.e.id, 0, null, -1, -1);
        if (b.e.t.equals("folder")) return b.e.id == from ? null : new Hit(b.e.id, 0, null, -1, -1);
        if (!b.e.t.equals("apps")) return null;
        if (b.cells == null) return new Hit(b.e.id, 0, null, -1, -1);
        at(b.cells, this, o);
        int col = Math.max(0, Math.min(b.cells.cols - 1, (int) ((x - o[0]) * b.cells.cols / b.cells.getWidth()))), row = Math.max(0, (int) ((y - o[1]) / b.cells.ch)), i = row * b.cells.cols + col, n = b.cells.getChildCount();
        if (b.s.i("style") == 3) return new Hit(b.e.id, i, i < n ? (String) b.cells.getChildAt(i).getTag() : null, col, -1);
        int own = b.e.id == from ? index(b, key) : -1; i = Math.min(i, own < 0 ? n : n - 1);
        int k = own >= 0 && i >= own ? i + 1 : i;
        return new Hit(b.e.id, i, k < n ? (String) b.cells.getChildAt(k).getTag() : null, -1, -1);
    }
    private static int index(Box b, String key) { for (int i = 0; i < b.cells.getChildCount(); i++) if (key.equals(b.cells.getChildAt(i).getTag())) return i; return -1; }
    /** Opens a gap under the finger and closes the one left behind. */
    void preview(Hit h, String key, int from) {
        int nx = h != null && h.el == 0 ? h.x : 0, ny = h != null && h.el == 0 ? h.y : -1; if (nx != mx || ny != my) { mx = nx; my = ny; invalidate(); }
        for (Box b : boxes) {
            boolean here = h != null && h.el == b.e.id;
            if (b.single != null) { slide(b.single, 0, 0, here ? .8f : 1); continue; }
            if (b.e.t.equals("folder")) { slide(b.main, 0, 0, here ? .86f : 1); continue; }
            if (b.cells == null) continue;
            if (b.s.i("style") == 3) { for (int i = 0; i < b.cells.getChildCount(); i++) slide(b.cells.getChildAt(i), 0, 0, here && h.index == i ? .86f : 1); continue; }
            int own = b.e.id == from ? index(b, key) : -1, at = here ? h.index : h == null ? own : -1, w = b.cells.getWidth() / b.cells.cols;
            for (int i = 0; i < b.cells.getChildCount(); i++) {
                View v = b.cells.getChildAt(i); if (v.getWidth() == 0 || i == own) continue;
                int k = own >= 0 && i > own ? i - 1 : i; if (at >= 0 && k >= at) k++;
                slide(v, k % b.cells.cols * w - v.getLeft(), k / b.cells.cols * b.cells.ch - v.getTop(), 1);
            }
        }
    }
    private static void slide(View v, float x, float y, float s) { v.animate().translationX(x).translationY(y).scaleX(s).scaleY(s).setDuration(170); }
    private View app(String key, int el) { Box b = box(el); if (b == null) return null; if (b.single != null) return key.equals(b.single.getTag()) ? b.single : null; if (b.cells == null) return null; int i = index(b, key); return i < 0 ? null : b.cells.getChildAt(i); }
    void lift(String key, int el) { View v = app(key, el); if (v != null) v.setAlpha(0); }
    void settle() { my = -1; invalidate(); for (Box b : boxes) { if (b.single != null) rest(b.single); if (b.e.t.equals("folder")) rest(b.main); if (b.cells != null) for (int i = 0; i < b.cells.getChildCount(); i++) rest(b.cells.getChildAt(i)); } }
    private static void rest(View v) { v.animate().cancel(); v.setTranslationX(0); v.setTranslationY(0); v.setScaleX(1); v.setScaleY(1); v.setAlpha(1); }
    float[] where(String key, int el) { View v = app(key, el); if (v == null || v.getWidth() == 0) return null; int[] o = new int[2]; at(v, this, o); return new float[]{o[0], o[1]}; }
    static void calm(View v) { v.cancelLongPress(); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) calm(((ViewGroup) v).getChildAt(i)); }

    /** Applies a drop to the layout. Returns the id of the element that now holds the app. */
    static int place(List<El> l, Prefs p, String key, int from, Hit h) {
        El src = El.find(l, from), dst = h == null ? null : El.find(l, h.el);
        if (h == null) { if (src != null) take(l, src, key); return 0; }
        if (h.el == 0) {
            if (src != null && src.t.equals("app")) { src.x = h.x; src.y = h.y; if (El.fits(l, src)) return src.id; src.w = src.h = 1; return src.id; }
            if (src != null) take(l, src, key);
            El e = new El("app", h.x, h.y, 1, 1).with(Collections.singletonList(key)); if (src != null) { e.o.put("gridIcon", src.i("gridIcon")); e.o.put("gridText", src.i("gridText")); }
            l.add(e); return e.id;
        }
        if (dst == null) return 0;
        if (dst.t.equals("app")) {
            List<String> was = dst.apps;
            if (src != null && !was.isEmpty()) { int i = src.apps.indexOf(key); if (i >= 0) src.apps.set(i, was.get(0)); } else if (src != null) take(l, src, key);
            dst.apps = new ArrayList<>(Collections.singletonList(key)); return dst.id;
        }
        if (key.equals(h.before)) return dst.id;
        if (src != null && src != dst) take(l, src, key);
        dst.apps.remove(key);
        if (dst.i("style") == 3 && h.x >= 0) p.sp.edit().putInt("track." + key, h.x).apply();
        int i = h.before == null ? -1 : dst.apps.indexOf(h.before);
        dst.apps.add(i < 0 ? dst.apps.size() : i, key); return dst.id;
    }
    private static void take(List<El> l, El e, String key) { e.apps.remove(key); if (e.t.equals("app")) l.remove(e); }
}
