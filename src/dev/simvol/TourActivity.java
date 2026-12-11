package dev.simvol;

import android.app.WallpaperManager;
import android.app.role.RoleManager;
import android.content.*;
import android.graphics.*;
import android.os.Build;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

/** The first start: a walk through Symbol where every choice is seen at once. Works on a draft; the phone changes only at the end. */
public final class TourActivity extends Sheet implements Stage.Desk {
    static final int HELLO = 0, LOOK = 1, COLOR = 2, CLOCK = 3, ART = 4, EDIT = 5, LIST = 6, LOCK = 7, SYSTEM = 8, READY = 9; private static final int PAPER = 7;
    private static final String[][] TEXT = {
        {"Your phone, in symbols", "A short tour: a few choices, and your screen is ready. Everything can be changed later."}, {"Pick a character", "Terminal is quiet text. Standard has widgets. Or let the dice decide."},
        {"One accent", "A single color for the whole phone, and how far it goes."}, {"Your clock", "Built from characters, or set in a font."}, {"Living art", "Drawn from characters, always moving."}, {"Now move things", "This is the editor. Try both:"},
        {"All your apps", "Swipe up on the home screen to open them."}, {"The lock screen too", "Same style, its own layout."}, {"Beyond Symbol", "The same color in the shade, volume and Settings."}, {"It’s yours", "Three gestures to remember."}};
    private static final String[] FONTS = {"ASCII", "Geist", "Geist Mono", "Doto", "Orbitron", "Anton"}, ARTS = {"None", "Torus", "Wave", "Rain", "Ripple", "Stars", "Cube", "Scope"}; private static final int[] ART_STYLE = {-1, 0, 1, 2, 3, 5, 6, 9};
    private static final Set<String> OWN = new HashSet<>(Arrays.asList("rev", "off", "themed", "paper", "plain", "toured"));
    private Prefs real, lock; private final List<Integer> steps = new ArrayList<>(); private int at, sel, color; private boolean moved, sized, dice, loaded, lockOn = true; private List<El> els = new ArrayList<>();
    private LinearLayout root, marks; private FrameLayout view; private TextView title, about, skip, next, extra; private View back; private ScrollView scroll; private Stage stage; private Insets bars = Insets.NONE;
    private final Runnable changed = () -> { fresh(); show(); };

    /** Only on a phone where Symbol has no screens yet. */
    static boolean due(Prefs p) { return !p.sp.getBoolean("toured", false) && !p.sp.contains("0.els") && !p.sp.contains("1.els"); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); real = new Prefs(this); real.sp.edit().putBoolean("toured", true).apply(); p = Prefs.draft(this, false); lock = Prefs.draft(this, true); if (b == null || !p.sp.contains("v3")) copy();
        else { at = b.getInt("at"); color = b.getInt("color"); moved = b.getBoolean("moved"); sized = b.getBoolean("sized"); dice = b.getBoolean("dice"); loaded = b.getBoolean("loaded"); lockOn = b.getBoolean("lockOn", true); }
        apps = Apps.get(this); for (int i = HELLO; i <= READY; i++) if ((i != LOCK || Build.VERSION.SDK_INT >= 34) && (i != SYSTEM || Power.mayTheme(this))) steps.add(i); at = Math.min(at, steps.size() - 1);
        getWindow().setDecorFitsSystemWindows(false); getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.BLACK)); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(dp(8), 0, dp(8), 0);
        ImageView i = new ImageView(this); i.setImageDrawable(new Chevron()); i.setScaleType(ImageView.ScaleType.CENTER); i.setContentDescription("Back"); i.setBackground(Ui.press(null)); i.setOnClickListener(v -> onBackPressed()); back = i; top.addView(i, dp(84), dp(48));
        marks = new LinearLayout(this); marks.setGravity(Gravity.CENTER); top.addView(marks, new LinearLayout.LayoutParams(0, -1, 1)); skip = button("Skip", 0, 0xFFB4B4BA, () -> { if (step() == HELLO) finish(); else go(1); }); top.addView(skip, dp(84), dp(48)); root.addView(top, -1, dp(52));
        view = new FrameLayout(this); root.addView(view, new LinearLayout.LayoutParams(-1, 0, 1));
        title = text("", 26, FG); title.setPadding(dp(24), dp(14), dp(24), 0); title.setAccessibilityHeading(true); root.addView(title, -1, -2); about = text("", 15, SUB); about.setPadding(dp(24), dp(4), dp(24), dp(12)); root.addView(about, -1, -2);
        scroll = new ScrollView(this); scroll.setVerticalScrollBarEnabled(false); body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(24), 0, dp(24), 0); scroll.addView(body); root.addView(scroll, -1, 0);
        LinearLayout low = new LinearLayout(this); low.setBaselineAligned(false); low.setPadding(dp(24), dp(10), dp(24), dp(16)); extra = button("Open a theme file", 0xFF2C2C30, FG, () -> pick(OPEN, "*/*")); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(54), 1); l.rightMargin = dp(8); low.addView(extra, l); next = button("", FG, Color.BLACK, () -> { if (step() == READY) done(); else go(1); }); low.addView(next, new LinearLayout.LayoutParams(0, dp(54), 1)); root.addView(low, -1, -2); Ui.fit(extra, 16, 12); Ui.fit(next, 16, 12); Ui.fit(skip, 16, 4);
        root.setOnApplyWindowInsetsListener((v, in) -> { bars = in.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); root.setPadding(0, bars.top, 0, bars.bottom); show(); return WindowInsets.CONSUMED; });
        setContentView(root); apps.listen(changed); fresh(); show();
    }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("at", at); b.putInt("color", color); b.putBoolean("moved", moved); b.putBoolean("sized", sized); b.putBoolean("dice", dice); b.putBoolean("loaded", loaded); b.putBoolean("lockOn", lockOn); }
    @Override protected void onDestroy() { apps.unlisten(changed); super.onDestroy(); }
    @Override public void onBackPressed() { if (step() == EDIT && sel != 0) select(0); else if (at > 0) go(-1); else finish(); }

    int step() { return steps.get(at); }
    void go(int n) { at = Math.max(0, Math.min(steps.size() - 1, at + n)); sel = 0; fresh(); show(); scroll.scrollTo(0, 0); view.setAlpha(.4f); view.animate().alpha(1).setDuration(180); }
    private void copy() { put(real.sp, p.sp, Collections.emptySet()); }
    @SuppressWarnings("unchecked") private static void put(SharedPreferences from, SharedPreferences to, Set<String> except) {
        Map<String, ?> a = from.getAll(); SharedPreferences.Editor e = to.edit(); for (String k : to.getAll().keySet()) if (!a.containsKey(k) && !except.contains(k)) e.remove(k);
        for (Map.Entry<String, ?> x : a.entrySet()) { String k = x.getKey(); Object v = x.getValue(); if (except.contains(k)) continue; if (v instanceof Integer) e.putInt(k, (Integer) v); else if (v instanceof Boolean) e.putBoolean(k, (Boolean) v); else if (v instanceof String) e.putString(k, (String) v); else if (v instanceof Long) e.putLong(k, (Long) v); else if (v instanceof Float) e.putFloat(k, (Float) v); }
        e.commit();
    }
    private static Map<String, Object> look(Prefs p) { Map<String, Object> m = new HashMap<>(p.sp.getAll()); m.keySet().removeAll(OWN); return m; }
    /** Copies the draft back. The theme before it can be brought back in Settings. */
    boolean commit() throws java.io.IOException, org.json.JSONException {
        if (look(p).equals(look(real))) return false; boolean had = real.sp.contains("0.els") || real.sp.contains("1.els");
        if (had && !loaded) Pack.keep(this); put(p.sp, real.sp, OWN); real.touch(); return true;
    }
    private void done() {
        try { if (commit()) Power.later(this); } catch (java.io.IOException | org.json.JSONException | RuntimeException e) { android.util.Log.w("simvol", "tour", e); toast("Couldn’t save your choices"); return; }
        Setup.sp(this).edit().putBoolean("nolock", steps.contains(LOCK) && !lockOn).apply(); if (more()) { startActivity(new Intent(this, SetupActivity.class)); p.sp.edit().clear().apply(); finish(); return; }
        RoleManager rm = getSystemService(RoleManager.class); if (rm.isRoleHeld(RoleManager.ROLE_HOME)) paper(); else startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), HOME);
    }
    /** Something outside Symbol is still to be set up. */
    private boolean more() { return !Setup.complete(this, Setup.rooted(this) ? 2 : 1); }
    private void paper() {
        if (!steps.contains(LOCK) || !lockOn || LockWallpaper.active(this)) { end(); return; }
        try { startActivityForResult(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, LockWallpaper.class)), PAPER); } catch (ActivityNotFoundException e) { toast("This phone has no live wallpaper screen"); end(); }
    }
    private void end() { p.sp.edit().clear().apply(); if (getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_HOME)) startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish(); }
    @Override protected void onActivityResult(int q, int r, Intent d) {
        if (q == HOME) paper();
        if (q == PAPER) { if (LockWallpaper.active(this) && LockWallpaper.mayHide(this)) LockWallpaper.hide(this, true); end(); }
        if (q == OPEN && r == RESULT_OK && d != null && d.getData() != null) openTheme(d.getData(), () -> { copy(); loaded = true; dice = false; at = 0; go(1); });
    }

    // The draft screen
    @Override public List<El> els() { return els; }
    @Override public int sel() { return sel; }
    @Override public void select(int id) { sel = id; draw(); }
    @Override public void commit(List<El> l) {
        for (El n : l) { El o = El.find(els, n.id); if (o != null && stage != null && n.id == stage.held()) { if (o.w != n.w || o.h != n.h || o.fh != n.fh && o.fy == n.fy) sized = true; else moved = true; sel = n.id; } }
        els = l; p.els(l);
    }
    private void fresh() { els = apps.layout(p); }
    private El first(String t) { for (El e : els) if (e.t.equals(t)) return e; return null; }
    private void save(List<El> l) { dice = false; p.els(l); fresh(); show(); }
    private void roll() {
        LinkedHashSet<String> k = new LinkedHashSet<>(); for (El e : els) k.addAll(e.apps); if (k.isEmpty() && !apps.all.isEmpty()) k.addAll(apps.defaults()); List<String> a = new ArrayList<>(); for (Apps.App x : apps.of(new ArrayList<>(k))) a.add(x.key);
        int max = 0; for (List<Apps.App> t : apps.tracks(p, apps.of(a))) max = Math.max(max, t.size()); Random r = new Random(); if (!dice) color = p.accent0(); p.els(El.random(a, max, r)); p.accent(SettingsActivity.COLORS[r.nextInt(SettingsActivity.COLORS.length)]); dice = true; fresh(); show();
    }
    private int clock() { El e = first("clock"); if (e == null) return -1; int s = e.i("style"), f = e.i("face"); if (s == 0) return 0; if (f == 2 || f == 0 && s == 2) return 2; if (f == 1) return 1; if (f == 4) for (int i = 3; i < FONTS.length; i++) if (("*" + FONTS[i]).equals(e.s.get("fontFile"))) return i; return f == 0 && p.i("font") == 1 ? 2 : f == 0 && p.i("font") == 0 ? 1 : -1; }
    private void clock(int n) {
        List<El> l = El.copy(els); boolean any = false;
        for (El e : new ArrayList<>(l)) if (e.t.equals("clock")) {
            any = true; El was = e.copy(); e.o.put("style", n == 0 ? 0 : n == 2 ? 2 : 1); e.o.put("face", n == 0 ? 0 : Math.min(n == 1 ? 1 : n == 2 ? 2 : 4, 4)); if (n > 2) e.s.put("fontFile", "*" + FONTS[n]); else e.s.remove("fontFile");
            if (e.w < e.minW()) { e.w = e.minW(); if (e.x + e.w > 4) e.x = 4 - e.w; List<El> z = El.settle(l, e, was); if (z == null) { toast("The clock needs more room. Pick another style"); return; } l = z; }
        }
        if (!any) { El e = add(l, new El("clock", 0, 0, 4, 2), new El("clock", 0, 0, 4, 1), new El("clock", 0, 0, 2, 1)); if (e == null) { toast("No room for a clock on this screen"); return; } p.els(l); fresh(); clock(n); return; }
        save(l);
    }
    private static El add(List<El> l, El... sizes) { for (El e : sizes) { El c = El.near(l, e, .1f); if (c != null) { l.add(c); return c; } } return null; }
    private int art() { El e = first("art"); if (e == null) return 0; if (e.i("artSrc") == 0 && e.i("artAuto") == 0) for (int i = 1; i < ART_STYLE.length; i++) if (ART_STYLE[i] == e.i("style")) return i; return -1; }
    private void art(int n) {
        List<El> l = El.copy(els); if (n == 0) { l.removeIf(e -> e.t.equals("art")); save(l); return; } El e = null; for (El x : l) if (e == null && x.t.equals("art")) e = x;
        if (e == null) e = add(l, new El("art", 0, 9, 4, 2), new El("art", 0, 9, 4, 1), new El("art", 0, 9, 2, 1)); if (e == null) { toast("No room on this screen. Make some in the next step"); return; }
        e.o.put("artSrc", 0); e.o.put("artAuto", 0); e.o.put("style", ART_STYLE[n]); save(l);
    }
    private int locked() { List<El> l = lock.els(); if (l == null) return 0; for (int i = 0; i < El.LOCKS.length; i++) if (El.join(El.preset(El.LOCKS[i], new ArrayList<>())).equals(El.join(l))) return i; return -1; }

    // What is on the screen
    @Override void live() {}
    /** The stage calls this after every touch, so the stage itself stays. */
    @Override void draw() { if (step() == EDIT && stage != null) { facts(); stage.invalidate(); } else show(); }
    void show() {
        int s = step(); boolean hello = s == HELLO, edit = s == EDIT; back.setVisibility(hello ? View.INVISIBLE : View.VISIBLE); skip.setText(hello ? "Not now" : "Skip"); skip.setVisibility(s == READY ? View.INVISIBLE : View.VISIBLE); extra.setVisibility(hello ? View.VISIBLE : View.GONE);
        boolean home = getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_HOME); next.setText(hello ? "Start" : s == READY ? more() ? "Next" : home ? "Done" : "Make Symbol my home screen" : "Next"); next.setTextColor(p.onAccent()); next.setBackground(Ui.press(Ui.round(p.accent0(), dp(27))));
        marks.removeAllViews(); marks.setContentDescription("Step " + at + " of " + (steps.size() - 1)); for (int i = 1; i < steps.size() && !hello; i++) { View m = new View(this); m.setBackground(Ui.round(i <= at ? p.accent0() : 0xFF48484D, dp(3))); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(dp(i == at ? 18 : 6), dp(6)); l.setMargins(dp(3), 0, dp(3), 0); marks.addView(m, l); }
        title.setText(TEXT[s][0]); about.setText(TEXT[s][1]); float big = Math.max(1, Math.min(1.3f, getResources().getConfiguration().fontScale)); scroll.getLayoutParams().height = dp(hello ? 8 : (edit ? 96 : s == COLOR ? 168 : 162) * (edit || s == READY ? big : 1)); scroll.requestLayout();
        view.removeAllViews(); stage = null; view.addView(picture(s), -1, -1); controls(s);
    }
    private View picture(int s) {
        if (s == HELLO) { HomeView h = new HomeView(this, p, apps, Collections.singletonList(new El("art", 0, 0, 4, 10, "artColor", 1, "artChar", 11, "artScale", 82)), null); h.setBackgroundColor(Color.BLACK); h.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); return h; }
        if (s == EDIT) { stage = new Stage(this, this); stage.home.bars(bars.top, bars.bottom); return stage; }
        if (s == SYSTEM) return new Small(new Shade());
        if (s == LIST) { Drawer d = new Drawer(this, p, apps, null, null); d.bars(dp(28), dp(20)); return new Small(d); }
        Prefs q = s == LOCK ? lock : p; HomeView h = new HomeView(this, q, apps, s == LOCK ? apps.layout(lock) : els, null); h.bars(bars.top, bars.bottom); if (p.on("wall") && s != LOCK) h.setBackgroundColor(0xFF141416); return new Small(h);
    }
    private void controls(int s) {
        body.removeAllViews(); card = body;
        if (s == LOOK) { grid(new String[]{"Terminal", "Standard"}, 2, dice ? -1 : p.mode(), null, i -> { boolean dice0 = dice; dice = false; p.mode(i); String was = real.sp.getString(i + ".els", null); if (dice0) { SharedPreferences.Editor e = p.sp.edit(); if (color != 0) e.putInt("accent", color); if (was != null) e.putString(i + ".els", was); else e.remove(i + ".els"); e.commit(); } fresh(); show(); }); grid(new String[]{dice ? "Roll again" : "Surprise me"}, 1, dice ? 0 : -1, null, i -> roll()); }
        if (s == COLOR) {
            boolean known = false; LinearLayout row = null; for (int i = 0; i < 12; i++) { if (i % 6 == 0) body.addView(row = new LinearLayout(this), -1, dp(48)); if (i < 11) { int c = SettingsActivity.COLORS[i]; known |= c == p.accent0(); dot(row, c, c == p.accent0(), SettingsActivity.COLOR_NAMES[i], () -> { p.accent(c); show(); }); } else { View w = rainbow(!known, "Custom color"); int was = p.accent0(); w.setOnClickListener(v -> Wheel.show(this, "Accent color", was, c -> {}, c -> { p.accent(c); show(); }, () -> {})); row.addView(w, new LinearLayout.LayoutParams(0, -1, 1)); } }
            View gap = new Space(this); body.addView(gap, 1, dp(10)); grid(new String[]{"1", "2", "3", "4", "5"}, 5, p.strength() - 1, null, i -> { p.strength(i + 1); show(); });
        }
        if (s == CLOCK) { Typeface[] f = new Typeface[6]; f[1] = Prefs.face(this, false); f[2] = Prefs.face(this, true); for (int i = 3; i < 6; i++) f[i] = Prefs.fontFile(this, "*" + FONTS[i]); grid(FONTS, 3, clock(), f, this::clock); }
        if (s == ART) grid(ARTS, 4, art(), null, this::art);
        if (s == EDIT) facts();
        if (s == LIST) { int st = p.drawer().i("style"); int[] of = {1, 0, 2}; grid(new String[]{"List", "Grid", "Columns"}, 3, st == 1 ? 0 : st == 0 ? 1 : 2, null, i -> { El d = p.drawer().copy(); d.o.put("style", of[i]); p.drawer(d); show(); }); }
        if (s == LOCK) {
            grid(El.LOCKS, 2, locked(), null, i -> { lock.els(El.preset(El.LOCKS[i], new ArrayList<>())); show(); });
            if (LockWallpaper.active(this)) { TextView t = text("Already on your lock screen", 15, SUB); t.setPadding(0, dp(10), 0, 0); body.addView(t); } else flip("Use on the lock screen", lockOn, () -> { lockOn = !lockOn; show(); });
        }
        if (s == SYSTEM) flip("Color the whole phone", p.uses("system"), () -> { p.uses("system", !p.uses("system")); show(); });
        if (s == READY) { fact("Swipe up", "All apps", true); fact("Swipe down", "Notifications", true); fact("Hold an empty place", "Edit the screen", true); }
    }
    private void facts() { body.removeAllViews(); fact("Drag an element", moved ? "Done" : "", moved); fact("Tap it, then pull the round handle", sized ? "Done" : "", sized); }
    private void fact(String a, String b, boolean on) {
        LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); View m = new View(this); android.graphics.drawable.GradientDrawable d = Ui.round(on ? p.accent0() : 0, dp(10)); if (!on) d.setStroke(dp(2), 0xFF8E8E95); m.setBackground(d); l.addView(m, dp(20), dp(20));
        TextView t = text(a, 15, FG); t.setPadding(dp(12), 0, dp(8), 0); l.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); l.addView(text(b, 15, SUB)); l.setMinimumHeight(dp(42)); body.addView(l, -1, -2);
    }
    private void flip(String t, boolean on, Runnable r) { LinearLayout l = row(t); Switch w = sw(on); w.jumpDrawablesToCurrentState(); l.addView(w); l.setOnClickListener(v -> r.run()); body.addView(l, -1, -2); }
    private void grid(String[] o, int per, int now, Typeface[] f, Pick pick) {
        for (int i = 0; i < o.length; i += per) {
            LinearLayout l = new LinearLayout(this); l.setBaselineAligned(false);
            for (int j = i; j < i + per; j++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(46), 1); if (j > i) lp.leftMargin = dp(6); if (j >= o.length) { l.addView(new Space(this), lp); continue; }
                final int n = j; boolean on = j == now; TextView b = text(o[j], 14, on ? Color.BLACK : FG); Ui.fit(b, o[j].equals("Doto") ? 19 : 14, 6); if (f != null && f[j] != null) b.setTypeface(f[j]); b.setGravity(Gravity.CENTER); b.setSelected(on); b.setBackground(Ui.press(Ui.round(on ? FG : 0xFF2C2C30, dp(23)))); b.setOnClickListener(v -> pick.on(n)); l.addView(b, lp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(6); body.addView(l, lp);
        }
    }

    static final class Chevron extends android.graphics.drawable.Drawable {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); Chevron() { q.setStyle(Paint.Style.STROKE); q.setStrokeCap(Paint.Cap.ROUND); q.setStrokeJoin(Paint.Join.ROUND); q.setColor(0xFFB4B4BA); }
        @Override public void draw(Canvas g) { float u = android.content.res.Resources.getSystem().getDisplayMetrics().density, x = getBounds().exactCenterX(), y = getBounds().exactCenterY(); q.setStrokeWidth(2 * u); Path a = new Path(); a.moveTo(x + 3 * u, y - 7 * u); a.lineTo(x - 4 * u, y); a.lineTo(x + 3 * u, y + 7 * u); g.drawPath(a, q); }
        @Override public void setAlpha(int a) {} @Override public void setColorFilter(ColorFilter f) {} @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
    /** A whole screen at its real size, scaled down into a rounded frame. */
    private final class Small extends ViewGroup {
        private final View c; private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Small(View c) { super(TourActivity.this); this.c = c; addView(c); c.setPivotX(0); c.setPivotY(0); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
        @Override protected void onMeasure(int ws, int hs) { Rect s = Ui.screen(TourActivity.this); c.measure(MeasureSpec.makeMeasureSpec(s.width(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(s.height(), MeasureSpec.EXACTLY)); setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)); }
        @Override protected void onLayout(boolean x, int l, int t, int r, int b) { int w = c.getMeasuredWidth(), h = c.getMeasuredHeight(); c.layout(0, 0, w, h); float k = (b - t - dp(4)) / (float) h; c.setScaleX(k); c.setScaleY(k); c.setX((r - l - w * k) / 2); c.setY(dp(2)); final float rad = dp(22) / k; c.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rad); } }); c.setClipToOutline(true); }
        @Override protected void dispatchDraw(Canvas g) { super.dispatchDraw(g); q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(dp(1)); q.setColor(0xFF48484D); g.drawRoundRect(c.getX(), c.getY(), c.getX() + c.getWidth() * c.getScaleX(), c.getY() + c.getHeight() * c.getScaleY(), dp(22), dp(22), q); }
    }
    /** A drawing of the notification shade in the chosen colour. */
    private final class Shade extends View {
        private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); Shade() { super(TourActivity.this); setBackgroundColor(Color.BLACK); }
        private void box(Canvas g, float x, float y, float w, float h, float r, int c) { float u = getWidth() / 393f; q.setColor(c); g.drawRoundRect(x * u, y * u, (x + w) * u, (y + h) * u, r * u, r * u, q); }
        private void say(Canvas g, String s, float x, float y, float z, int c) { float u = getWidth() / 393f; q.setColor(c); q.setTextSize(z * u); q.setTypeface(Prefs.face(getContext(), false)); g.drawText(s, x * u, y * u, q); }
        @Override protected void onDraw(Canvas g) {
            int a = p.uses("system") && p.strength() > 1 ? p.accent0() : 0xFFC9C9CE, d = CARD; say(g, Widgets.time(getContext(), p), 24, 64, 30, FG); say(g, new java.text.SimpleDateFormat("EEE, d MMM", Locale.ENGLISH).format(new Date()), 24, 88, 15, SUB);
            box(g, 20, 110, 170, 64, 32, d); box(g, 20, 186, 170, 64, 32, d); box(g, 28, 118, 48, 48, 24, a); box(g, 28, 194, 48, 48, 24, a); say(g, "Wi-Fi", 88, 147, 15, FG); say(g, "Bluetooth", 88, 223, 15, FG);
            box(g, 204, 110, 78, 140, 30, d); box(g, 204, 190, 78, 60, 30, a); box(g, 294, 110, 78, 140, 30, d); box(g, 294, 140, 78, 110, 30, a); box(g, 20, 290, 352, 78, 26, d); box(g, 38, 310, 38, 38, 19, a); box(g, 92, 318, 120, 8, 4, 0xFF8E8E95); box(g, 92, 336, 190, 8, 4, 0xFF48484D); box(g, 20, 380, 352, 78, 26, d); box(g, 38, 400, 38, 38, 19, 0xFF48484D); box(g, 92, 408, 90, 8, 4, 0xFF8E8E95); box(g, 92, 426, 160, 8, 4, 0xFF48484D);
        }
    }
}
