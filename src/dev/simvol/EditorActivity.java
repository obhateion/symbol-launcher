package dev.simvol;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Free screen editor: drag elements on the grid, pull the corner to resize, tap for settings. Nothing is final until Done. */
public final class EditorActivity extends Sheet implements Stage.Desk {
    @Override public List<El> els() { return els; }
    @Override public int sel() { return sel; }
    @Override public void commit(List<El> l) { commit(l, ""); }
    private List<El> els = new ArrayList<>(), start; private final ArrayDeque<List<El>> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private int sel, rev; private boolean more, closing, lock; private String tag = ""; private long when;
    private Stage stage; private FrameLayout root, low; private View over; private ImageView bu, br; private ScrollView scroll; private Insets bars = Insets.NONE; private LinearLayout column;
    private final Runnable changed = () -> { if (start == null) begin(); else { stage.home.show(els); draw(); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        lock = getIntent().getBooleanExtra("lock", false); p = lock ? Prefs.lock(this) : new Prefs(this); apps = Apps.get(this); getWindow().setDecorFitsSystemWindows(false); getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF1A1A1C));
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        root = new FrameLayout(this); column = new LinearLayout(this); column.setOrientation(LinearLayout.VERTICAL); root.addView(column, -1, -1);
        LinearLayout bar = new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(8), 0, dp(8), 0);
        bar.addView(button("Cancel", 0, 0xFFB4B4BA, this::cancel), dp(84), dp(48)); bar.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1));
        bu = icon(R.drawable.undo, "Undo", () -> step(undo, redo)); br = icon(R.drawable.undo, "Redo", () -> step(redo, undo)); br.setScaleX(-1); bar.addView(bu, dp(52), dp(48)); bar.addView(br, dp(52), dp(48));
        bar.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1)); bar.addView(button("Done", 0, FG, this::done), dp(84), dp(48));
        column.addView(bar, -1, dp(48)); stage = new Stage(this, this); column.addView(stage, new LinearLayout.LayoutParams(-1, 0, 1)); low = new FrameLayout(this); column.addView(low, -1, -2);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            bars = in.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); column.setPadding(0, bars.top, 0, 0);
            Insets cut = lock || p.on("bar") ? bars : in.getInsets(WindowInsets.Type.displayCutout()); stage.home.bars(cut.top, bars.bottom); draw(); return WindowInsets.CONSUMED;
        });
        setContentView(root); rev = p.rev(); apps.listen(changed); if (!apps.all.isEmpty()) begin(); else draw();
    }
    private void begin() {
        els = El.copy(apps.layout(p)); start = els; int i = getIntent().getIntExtra("el", -1); if (i >= 0 && i < els.size()) sel = els.get(i).id;
        rev = p.rev(); stage.home.show(els); draw();
    }
    @Override protected void onDestroy() { apps.unlisten(changed); super.onDestroy(); }
    @Override protected void onResume() { super.onResume(); if (start != null && rev != p.rev()) { rev = p.rev(); stage.renew(); draw(); } }
    /** Leaving with the home gesture keeps the work; Cancel is the way to drop it. */
    @Override protected void onStop() { super.onStop(); if (!closing && els != start) { p.els(els); rev = p.rev(); } }
    @Override public void onBackPressed() { if (over != null) sheet(null); else if (sel != 0) select(0); else cancel(); }
    private void done() { closing = true; if (start != null) p.els(els); finish(); }
    private void cancel() {
        if (els == start || start == null) { closing = true; finish(); return; }
        new AlertDialog.Builder(this).setMessage("Discard your changes?").setNegativeButton("Keep editing", null).setPositiveButton("Discard", (d, w) -> { closing = true; p.els(start); finish(); }).show();
    }
    private ImageView icon(int res, String name, Runnable r) { ImageView i = new ImageView(this); i.setImageResource(res); i.setScaleType(ImageView.ScaleType.CENTER); i.setContentDescription(name); i.setOnClickListener(v -> r.run()); i.setBackground(Ui.press(null)); return i; }

    private ImageView chip(int res, String name, Runnable r) { ImageView i = icon(res, name, r); i.setBackground(Ui.press(Ui.round(0xFF2C2C30, dp(26)))); return i; }
    /** A new random screen from the apps that are on this one. */
    private void randomize() {
        LinkedHashSet<String> keys = new LinkedHashSet<>(); for (El e : els) keys.addAll(e.apps);
        List<String> a = new ArrayList<>(); for (Apps.App x : apps.of(new ArrayList<>(keys))) a.add(x.key);
        int max = 0; for (List<Apps.App> t : apps.tracks(p, apps.of(a))) max = Math.max(max, t.size());
        List<El> made = El.random(lock ? new ArrayList<>() : a, lock ? 0 : max, new Random()); if (lock) { made.removeIf(x -> !El.PASSIVE.contains(x.t)); El.above(made); } commit(made, ""); stage.home.show(els); stage.home.setAlpha(.3f); stage.home.animate().alpha(1).setDuration(220); draw();
    }

    // Changes and history
    private El cur() { return El.find(els, sel); }
    private void commit(List<El> l, String t) {
        long now = System.currentTimeMillis(); if (t.isEmpty() || !t.equals(tag) || now - when > 900) { undo.push(els); while (undo.size() > 60) undo.removeLast(); }
        tag = t; when = now; redo.clear(); els = l;
    }
    private void step(ArrayDeque<List<El>> a, ArrayDeque<List<El>> b) { if (a.isEmpty()) return; tag = ""; b.push(els); els = a.pop(); if (cur() == null) sel = 0; stage.home.show(els); draw(); }
    private void edit(String t, java.util.function.Consumer<El> f) { List<El> l = El.copy(els); El e = El.find(l, sel); if (e == null) return; f.accept(e); commit(l, t); stage.home.remake(els, sel); stage.invalidate(); }
    @Override int get(String k) { El e = cur(); return e == null ? p.i(k) : e.i(k); }
    @Override void put(String k, int v) {
        edit(k, e -> { e.o.put(k, v); if (k.equals("artPlace") && v == 2 && e.fy < 0) { float[] b = El.band(els, e); e.fy = b[0]; e.fh = b[1]; } if (k.equals("style") && e.w < e.minW()) { e.w = e.minW(); if (e.x + e.w > 4) e.x = 4 - e.w; } });
        if (k.equals("style")) { El e = cur(), was = El.find(undo.peek(), sel); if (was != null && e.w != was.w) { List<El> l = El.settle(els, e, was); if (l == null) { els = undo.pop(); toast("Make it wider first"); } else els = l; stage.home.show(els); } }
    }
    @Override void live() {}
    @Override void renamed() { rev = p.rev(); stage.renew(); draw(); }
    @Override public void select(int id) { if (id != sel) more = false; sel = id; tag = ""; draw(); }
    private void insert(El e) {
        for (int[] z : new int[][]{{e.w, e.h}, {e.w, 1}, {2, 1}, {1, 1}}) {
            if (z[0] < e.minW() || z[0] > e.w || z[1] > e.h) continue;
            El c = e.copy(); c.id = El.next++; c.w = z[0]; c.h = z[1]; c.x = Math.min(c.x, 4 - c.w); c = El.near(els, c, .1f);
            if (c != null) { c.fy = -1; List<El> l = El.copy(els); l.add(c); commit(l, ""); stage.home.show(els); sheet(null); select(c.id); if (c.apps.isEmpty() && (c.t.equals("app") || c.t.equals("apps"))) chooseApps(); return; }
        }
        toast("The screen is full. Shrink or remove something first");
    }
    private void chooseApps() { El e = cur(); if (e == null) return; boolean one = e.t.equals("app"); choose(one ? "Choose app" : "Choose apps", e.apps, one, a -> { edit("", x -> x.apps = a); draw(); }); }
    private void face(int n, String file) { edit("", e -> { e.o.put("face", n); if (file != null) e.s.put("fontFile", file); else e.s.remove("fontFile"); }); draw(); }
    private void chooseFont() {
        El e = cur(); if (e == null) return; Prefs q = p.scope(e);
        String sample = e.t.equals("clock") ? Widgets.time(this, q) : e.t.equals("date") ? new java.text.SimpleDateFormat("EEEE d", Locale.ENGLISH).format(new Date()) : e.t.equals("batt") ? "58%" : e.t.equals("year") ? "344" : e.t.equals("art") ? str("artText", "HELLO").split("\n")[0] : "Spotify";
        fonts("Font for this element", sample, true, e.i("face"), e.s.get("fontFile"), this::face);
    }
    private String faceName(El e) { int f = e.i("face"); String n = e.s.get("fontFile"); return f == 4 ? n == null || Prefs.fontFile(this, n) == null ? "Missing file" : fontTitle(n) : new String[]{"Same as screen", "Geist", "Geist Mono", "System"}[f]; }
    @Override protected void onActivityResult(int q, int r, Intent d) { 
        if ((q != FONT && q != IMAGE) || r != RESULT_OK || d == null || d.getData() == null || cur() == null) return; int id = sel;
        bring(d.getData(), q == FONT, n -> { if (El.find(els, id) == null) return; if (sel != id) select(id); if (q == FONT) face(4, n); else { edit("", e -> { e.s.put("artPic", n); e.o.put("artSrc", 3); }); draw(); } });
    }

    // Bottom panels
    @Override void draw() {
        bu.setColorFilter(undo.isEmpty() ? 0xFF55555B : FG); br.setColorFilter(redo.isEmpty() ? 0xFF55555B : FG);
        int y = scroll == null ? 0 : scroll.getScrollY(); boolean same = scroll != null && Integer.valueOf(sel).equals(scroll.getTag()); low.removeAllViews(); scroll = null; El e = cur();
        if (e == null) {
            LinearLayout l = new LinearLayout(this); l.setBaselineAligned(false); l.setPadding(dp(20), dp(10), dp(20), bars.bottom + dp(10));
            TextView ad = button("Add element", p.accent(), p.onAccent(), () -> sheet(add())); Ui.fit(ad, 16, 8); l.addView(ad, new LinearLayout.LayoutParams(0, dp(52), 1));
            LinearLayout.LayoutParams z = new LinearLayout.LayoutParams(dp(52), dp(52)); z.leftMargin = dp(8); l.addView(chip(R.drawable.dice, "Randomize screen", this::randomize), z);
            LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(dp(88), dp(52)); a.leftMargin = dp(8); TextView la = button("Layouts", 0xFF2C2C30, FG, () -> sheet(layouts())); Ui.fit(la, 16, 8); l.addView(la, a);
            LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(dp(52), dp(52)); b.leftMargin = dp(8); View gear = chip(R.drawable.gear, "Settings", () -> { if (els != start) p.els(els); startActivity(new Intent(this, SettingsActivity.class)); });
            if (lock) { gear = rainbow(false, "Background color"); gear.setOnClickListener(v -> { int was = p.i("bg"); Wheel.show(this, "Background color", was, c -> { p.set("bg", c); stage.renew(); }, c -> { p.set("bg", c); stage.renew(); rev = p.rev(); }, () -> { p.set("bg", was); stage.renew(); rev = p.rev(); }); }); }
            l.addView(gear, b);
            low.addView(l, -1, -2);
        } else {
            LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); android.graphics.drawable.GradientDrawable g = Ui.round(0xFF111113, 0); float r = dp(26); g.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0}); l.setBackground(g); l.setPadding(dp(16), dp(4), dp(16), 0);
            LinearLayout h = new LinearLayout(this); h.setBaselineAligned(false); h.setGravity(Gravity.CENTER_VERTICAL); TextView t = text(e.title(), 19, FG); t.setPadding(dp(6), 0, 0, 0); h.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
            h.addView(icon(R.drawable.dice, "Randomize style", () -> { edit("", x -> { Random rn = new Random(); int was = x.i("style"); Map<String, Integer> o = new HashMap<>(x.o); for (int n = 0; n < 12; n++) { x.restyle(rn); if (n < 8 ? x.i("style") != was : !x.o.equals(o)) break; } }); draw(); }), dp(48), dp(48));
            TextView du = button("Duplicate", 0, 0xFFB4B4BA, () -> insert(cur())), re = button("Remove", 0, 0xFFB4B4BA, () -> { List<El> n = El.copy(els); n.removeIf(x -> x.id == sel); commit(n, ""); stage.home.show(els); select(0); }); Ui.fit(du, 16, 4); Ui.fit(re, 16, 4); h.addView(du, dp(92), dp(48)); h.addView(re, dp(80), dp(48)); l.addView(h, -1, dp(48));
            scroll = new ScrollView(this); scroll.setTag(sel); scroll.setVerticalScrollBarEnabled(false); body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(0, 0, 0, bars.bottom + dp(20)); scroll.addView(body); l.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
            newCard(0); options(e); low.addView(l, -1, Ui.share(this, 340, .42f) + bars.bottom); final ScrollView s = scroll; if (same) s.post(() -> s.scrollTo(0, y));
        }
        stage.invalidate();
    }
    private void options(El e) {
        int st = e.i("style"); boolean m = more; String[] lcr = {"Left", "Center", "Right"};
        switch (e.t) {
            case "clock": seg("style", "Style", "ASCII", "Plain", "Mono"); seg("align", "Align", lcr); if (st != 0) slider("size", "Size", "%");
                if (m) { seg("clockFmt", "Format", "System", "12 hours", "24 hours");  } break;
            case "date": seg("style", "Style", "Number", "Two lines", "One line"); seg("align", "Align", lcr); if (m) { seg("dateFmt", "Format", "10 December", "10 Dec", "10.12"); toggle("weekday", "Day of week"); toggle("upper", "Capital letters"); slider("size", "Size", "%"); } break;
            case "batt": seg("style", "Style", "Dial", "Bar", "Number"); seg("battCap", "Caption", "None", "%", "Word"); if (m) { if (st != 2) slider("battSeg", "Segments", ""); if (st != 1) slider("size", "Size", "%"); } break;
            case "year": seg("style", "Style", "Dots", "Progress"); seg("yearPer", "Period", "Year", "Month", "Week"); seg("yearCap", "Caption", "Day", "Left", "%", "None"); if (m && st == 0) { slider("yearDot", "Dot size", "%"); toggle("yearBright", "Passed days are bright"); } break;
            case "music": seg("style", "Style", "Wave", "Title"); seg("musBtns", "Buttons", "Play", "Play, next", "All three"); if (m) { toggle("musArtist", "Artist"); toggle("musTime", "Time"); } break;
            case "art": {
                int src = e.i("artSrc"); seg("artPlace", "Placement", "Grid", "Fill space", "Free"); seg("artSrc", "Source", "Pattern", "Text", "Paste", "Picture");
                if (src == 0) {
                    card.addView(button("Shuffle", p.accent(), p.onAccent(), () -> { Random r = new Random(); edit("", x -> { int w = x.i("style"), n; do n = r.nextInt(10); while (n == w); x.o.put("style", n); x.o.put("artScale", 60 + r.nextInt(110)); x.o.put("artDens", 35 + r.nextInt(30)); x.o.put("artCon", 35 + r.nextInt(40)); x.o.put("artSeed", 1 + r.nextInt(9999)); }); draw(); }), -1, dp(50));
                    seg("artAuto", "Shuffle by itself", "Off", "Every 10 s", "Every 30 s", "Every minute", "Every 5 min", "Every 15 min", "Every hour");
                    if (e.i("artAuto") == 0) seg("style", "Pattern", "Torus", "Wave", "Rain", "Ripple", "Noise", "Stars", "Cube", "Life", "Steps", "Scope");
                }
                if (src == 1) action("Edit text", () -> ask("Your text, up to 3 lines", str("artText", "HELLO"), true, t -> { edit("", x -> x.s.put("artText", t)); draw(); }));
                if (src == 2) action("Paste or edit ASCII art", () -> ask("ASCII art", str("artPaste", ""), true, t -> { edit("", x -> x.s.put("artPaste", t)); draw(); }));
                if (src == 3) action(e.s.containsKey("artPic") ? "Choose another picture" : "Choose a picture", () -> pick(IMAGE, "image/*"));
                boolean show = src == 0 && e.i("artAuto") > 0; if (src != 2) { if (!show) slider("artDens", "Density", ""); slider("artChar", "Character size", ""); }
                if (m) {
                    if (src != 2) { if (!show) slider("artCon", "Contrast", ""); if (src == 0 && !show) { slider("artScale", "Scale", "%"); slider("artSeed", "Variation", ""); } seg("artSet", "Characters", "Classic", "Dots", "01", "Blocks", "Own"); if (e.i("artSet") == 4) action("Edit own characters", () -> ask("From dark to bright", str("artOwn", ".#"), false, t -> { edit("", x -> x.s.put("artOwn", t.substring(0, Math.min(16, t.length())))); draw(); })); toggle("artInv", "Invert"); }
                    if (src < 2) slider("artSpeed", "Speed, 0 is still", ""); seg("artColor", "Color", "Gray", "Accent", "Text color");
                } break; }
            case "apps": { LinearLayout l = action("Choose apps", this::chooseApps); l.addView(text(String.valueOf(apps.of(e.apps).size()), 15, SUB)); seg("style", "Style", "Icons", "List", "Tiles", "Columns");
                if (st == 0 || st == 2) slider("cols", "Columns", ""); if (st == 0) toggle("labels", "Labels");
                if (m) { seg("gridPos", "Position", "Top", "Center", "Bottom"); if (st == 0) { slider("gridIcon", "Icon size", ""); slider("gridText", "Label size", ""); } if (st == 1) { slider("rowH", "Row height", ""); slider("listText", "Name size", ""); slider("listIcon", "Icon size", ""); } if (st > 1) toggle("labels", "Labels");  } if (st == 3) { toggle("sessHead", "Column names"); action("Rename columns", this::columns); } break; }
            case "app": { Apps.App a = e.apps.isEmpty() ? null : apps.one(e.apps.get(0)); LinearLayout l = action("App", this::chooseApps); l.addView(text(a == null ? "Choose" : a.label, 15, SUB)); seg("style", "Style", "Icon, name", "Icon", "Name"); if (m) { if (st != 2) slider("gridIcon", "Icon size", ""); else slider("listText", "Name size", ""); } break; }
            default: seg("style", "Style", "Bar", "Prompt"); seg("prompt", "Symbol", "$", ">", "~", "Icon"); if (m) toggle("hint", "Hint text");
        }
        if (!e.t.equals("art") || e.i("artSrc") == 1) { LinearLayout l = action("Font", this::chooseFont); TextView t = text(faceName(e), 15, SUB); t.setTypeface(p.scope(e).font()); t.setMaxLines(1); t.setEllipsize(android.text.TextUtils.TruncateAt.END); t.setMaxWidth(dp(190)); l.addView(t); }
        if (e.lettered() && !(e.t.equals("clock") && st == 0) && !(e.t.equals("batt") && st == 1) && !(e.t.equals("year") && st == 1)) seg("fx", "Letters", Fx.NAMES);
        seg("bg", "Background", "None", "Dark", "Light", "Accent");
        if (!e.t.equals("art")) { String[] f = new String[11]; f[0] = "None"; System.arraycopy(ArtView.PATTERNS, 0, f, 1, 10); seg("field", "ASCII background", f); if (e.i("field") > 0) { slider("fieldSpeed", "Background speed, 0 is still", ""); if (!(e.t.equals("clock") && st == 0)) slider("fieldChar", "Background character size", ""); } }
        if (e.i("bg") != 0 || e.t.equals("apps") && st > 1) seg("corner", "Corner shape", "Round", "Soft", "Square");
        if (m) { if (!e.t.equals("art")) seg("tint", "Text color", "Auto", "Gray", "Accent"); }
        TextView b = button(m ? "Fewer settings" : "More settings", 0xFF2C2C30, FG, () -> { more = !more; draw(); }); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48)); lp.topMargin = dp(12); lp.bottomMargin = dp(12); card.addView(b, lp);
    }
    private String str(String k, String d) { El e = cur(); String v = e == null ? null : e.s.get(k); return v == null ? d : v; }

    // Full screen sheets with live previews
    private void sheet(View v) { if (over != null) root.removeView(over); over = v; if (v != null) root.addView(v, -1, -1); }
    private View pane(String title, List<View> cards, int h) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setBackgroundColor(0xFF111113); l.setClickable(true); l.setPadding(dp(16), bars.top + dp(4), dp(16), 0);
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); TextView t = text(title, 22, FG); t.setPadding(dp(4), 0, 0, 0); top.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); top.addView(button("Close", 0, FG, () -> sheet(null)), dp(76), dp(52)); l.addView(top);
        ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setPadding(0, dp(6), 0, bars.bottom + dp(20)); s.addView(c); l.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        for (int i = 0; i < cards.size(); i += 2) { LinearLayout r = new LinearLayout(this); for (int j = i; j < i + 2; j++) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1); if (j > i) lp.leftMargin = dp(10); r.addView(j < cards.size() ? cards.get(j) : new Space(this), lp); } LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, h); lp.bottomMargin = dp(10); c.addView(r, lp); }
        return l;
    }
    private View add() {
        List<View> v = new ArrayList<>(); List<String> some = apps.all.isEmpty() ? new ArrayList<>() : apps.defaults();
        for (String t : El.TYPES.keySet()) {
            if (lock && !El.PASSIVE.contains(t)) continue;
            El e = El.make(t), show = El.make(t); if (t.equals("apps")) show.apps = new ArrayList<>(some); if (t.equals("app") && !some.isEmpty()) show.apps = new ArrayList<>(some.subList(0, 1));
            v.add(new Thumb(Collections.singletonList(show), show, e.title(), () -> insert(e)));
        }
        return pane("Add element", v, dp(146));
    }
    private View layouts() {
        List<View> v = new ArrayList<>(); List<String> a = apps.all.isEmpty() ? new ArrayList<>() : apps.defaults();
        for (String n : lock ? El.LOCKS : El.PRESETS) { List<El> l = El.preset(n, a); v.add(new Thumb(l, null, n, () -> { commit(l, ""); stage.home.show(els); sheet(null); select(0); toast(n + " applied. Undo brings yours back"); })); }
        return pane("Layouts", v, dp(390));
    }
    /** A real home view scaled into a card: one element, or the whole screen. */
    private final class Thumb extends ViewGroup {
        private final HomeView h; private final TextView t; private final El one;
        Thumb(List<El> l, El one, String name, Runnable r) {
            super(EditorActivity.this); this.one = one; h = new HomeView(EditorActivity.this, p, apps, l, null); h.setPivotX(0); h.setPivotY(0); h.bars(dp(one == null ? 24 : 0), dp(one == null ? 14 : 0)); if (one != null) h.setBackgroundColor(0); addView(h);
            t = text(name, 14, FG); t.setPadding(dp(14), 0, 0, dp(8)); t.setGravity(Gravity.BOTTOM); addView(t); setBackground(Ui.round(one == null ? 0xFF1C1C1E : p.back() | 0xFF000000, dp(20))); setClipToOutline(true); setContentDescription(name); setOnClickListener(v -> r.run());
            if (one != null && !p.dark()) t.setTextColor(0xFF111113);
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
        @Override protected void onMeasure(int ws, int hs) { Rect s = screen(); h.measure(MeasureSpec.makeMeasureSpec(s.width(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(s.height(), MeasureSpec.EXACTLY)); int w = MeasureSpec.getSize(ws), g = MeasureSpec.getSize(hs); t.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(g, MeasureSpec.EXACTLY)); setMeasuredDimension(w, g); }
        @Override protected void onLayout(boolean c, int l, int tp, int r, int b) {
            int w = r - l, g = b - tp; h.layout(0, 0, h.getMeasuredWidth(), h.getMeasuredHeight()); t.layout(0, 0, w, g);
            if (one == null) { float k = Math.min((w - dp(20)) / (float) h.getMeasuredWidth(), (g - dp(46)) / (float) h.getMeasuredHeight()); h.setScaleX(k); h.setScaleY(k); h.setX((w - h.getMeasuredWidth() * k) / 2); h.setY(dp(10)); }
            else { RectF q = h.rect(one); float k = Math.min(.85f, Math.min((w - dp(24)) / q.width(), (g - dp(52)) / q.height())); h.setScaleX(k); h.setScaleY(k); h.setX((w - q.width() * k) / 2 - q.left * k); h.setY(dp(12) + (g - dp(52) - q.height() * k) / 2 - q.top * k); }
        }
    }
    Rect screen() { return Ui.screen(EditorActivity.this); }
}
