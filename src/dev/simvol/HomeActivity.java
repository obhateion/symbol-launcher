package dev.simvol;

import android.app.Activity;
import android.content.*;
import android.graphics.Insets;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.util.*;

public final class HomeActivity extends Activity implements HomeView.Host, Drawer.Host {
    private Prefs p; private Apps apps;
    private FrameLayout root; private HomeView home; private Drawer panel;
    private int rev = -1;
    private Insets bars = Insets.NONE;
    private int ime;
    private GestureDetector gestures;
    private Drag drag; private boolean down, held, swallow; private float startX, startY; private float lastX, lastY;
    private final Runnable changed = this::rebuild;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // After a restart Android wants a home screen before the first unlock. Being ready then, plain and dark under the lock screen, is what keeps the stock launcher from coming first.
        if (Early.locked(this)) {
            waiting = true; View v = new View(this); v.setBackgroundColor(0xFF000000); setContentView(v); Apps.get(this);
            wake = new BroadcastReceiver() { public void onReceive(Context c, Intent i) { ready(); } }; registerReceiver(wake, new IntentFilter(Intent.ACTION_USER_UNLOCKED)); if (!Early.locked(this)) v.post(this::ready); return;
        }
        Early.mirror(this);
        p = new Prefs(this); apps = Apps.get(this); if (b == null && TourActivity.due(p)) startActivity(new Intent(this, TourActivity.class));
        getWindow().setDecorFitsSystemWindows(false);
        root = new FrameLayout(this);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets nav = in.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()), top = p.on("bar") ? in.getInsetsIgnoringVisibility(WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()) : in.getInsets(WindowInsets.Type.displayCutout());
            bars = Insets.of(0, top.top, 0, nav.bottom);
            ime = in.getInsets(WindowInsets.Type.ime()).bottom;
            pad();
            return WindowInsets.CONSUMED;
        });
        setContentView(root);
        final int min = Ui.dp(this, 70);
        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onFling(MotionEvent a, MotionEvent e, float vx, float vy) {
                if (a == null || panel != null || pop != null || home != null && home.scrolls(a.getX(), a.getY()) || Math.abs(vy) < Math.abs(vx) * 1.5f) return false;
                float d = e.getY() - a.getY();
                if (d < -min) { openPanel(false); return true; }
                if (d > min) { shade(); return true; }
                return false;
            }
        });
        apps.listen(changed);
        rebuild();
    }
    private boolean waiting; private BroadcastReceiver wake;
    private void ready() { if (waiting && !isDestroyed()) { waiting = false; recreate(); } }
    @Override protected void onDestroy() { if (wake != null) unregisterReceiver(wake); Wid.drop(this); if (apps != null) apps.unlisten(changed); super.onDestroy(); }
    @Override protected void onResume() { super.onResume(); if (p == null) return; SetupActivity.resume(this); root.postDelayed(() -> LockWallpaper.guard(this), 4000); if (!p.sp.getBoolean("themed", false)) { p.sp.edit().putBoolean("themed", true).apply(); Power.later(this); } if (rev != p.rev()) rebuild(); }
    private boolean ears; @Override protected void onStart() { super.onStart(); if (p != null && !ears) { ears = true; Wid.listen(this, true); } }
    @Override protected void onStop() { super.onStop(); if (p == null) return; if (ears) { ears = false; Wid.listen(this, false); } closeFolder(); if (drag != null) { drag.cancel(); drag = null; } closePanel(); }
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); if (p != null) { closePanel(); closeFolder(); } }
    @Override public void onBackPressed() { if (p != null) { closePanel(); closeFolder(); } }
    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (p == null) return true;
        int act = e.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) { down = true; swallow = false; if (drag != null) { drag.cancel(); drag = null; } }
        if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) down = false;
        if (swallow) return true;
        if (drag == null && home != null && (act == MotionEvent.ACTION_POINTER_DOWN || act == MotionEvent.ACTION_MOVE && Math.hypot(e.getX() - startX, e.getY() - startY) > ViewConfiguration.get(this).getScaledTouchSlop())) HomeView.calm(home);
        if (act == MotionEvent.ACTION_DOWN) { startX = e.getX(); startY = e.getY(); }
        if (drag != null) {
            if (!held) { held = true; MotionEvent x = MotionEvent.obtain(e); x.setAction(MotionEvent.ACTION_CANCEL); gestures.onTouchEvent(x); super.dispatchTouchEvent(x); x.recycle(); }
            if (drag.event(e)) { drag = null; swallow = act != MotionEvent.ACTION_UP && act != MotionEvent.ACTION_CANCEL; }
            return true;
        }
        held = false; lastX = e.getX(); lastY = e.getY();
        if (gestures.onTouchEvent(e)) {
            MotionEvent x = MotionEvent.obtain(e); x.setAction(MotionEvent.ACTION_CANCEL); super.dispatchTouchEvent(x); x.recycle();
            return true;
        }
        return super.dispatchTouchEvent(e);
    }

    private void pad() {
        if (home != null) home.bars(bars.top, bars.bottom);
        if (panel != null) panel.bars(bars.top, Math.max(bars.bottom, ime));
    }
    /** Symbol shows the time and battery itself, so here the system bar blends into the background. Hiding it would not do: Android then flashes it on every swipe from the top. Over a wallpaper there is nothing to blend into, so there it is hidden. */
    private void statusBar(WindowInsetsController w) {
        w.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        if (p.on("bar") || !p.on("wall")) w.show(WindowInsets.Type.statusBars()); else w.hide(WindowInsets.Type.statusBars());
        root.requestApplyInsets(); camouflage();
    }
    private void camouflage() {
        WindowInsetsController w = root.getWindowInsetsController(); if (w == null) return; boolean dark = panel != null ? panel.dark() : p.dark(), blend = !p.on("bar") && !p.on("wall");
        int st = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS, nav = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS; w.setSystemBarsAppearance((dark == blend ? st : 0) | (dark ? 0 : nav), st | nav); battery(blend && hasWindowFocus());
    }
    /** The charging battery is green, so it cannot blend in; it is switched off while this screen is in front and back on the moment it is not. */
    private void battery(boolean off) { battery(this, off); }
    static void battery(Context c, boolean off) {
        if (!LockWallpaper.mayHide(c)) return;
        String key = "icon_blacklist", now = Settings.Secure.getString(c.getContentResolver(), key); SharedPreferences s = Early.flags(c, "bar");
        if (off && !s.getBoolean("off", false)) { String had = now == null ? "" : now; s.edit().putBoolean("off", true).putString("had", had).commit(); Settings.Secure.putString(c.getContentResolver(), key, had.isEmpty() ? "battery" : had + ",battery"); }
        else if (!off && s.getBoolean("off", false)) { Settings.Secure.putString(c.getContentResolver(), key, s.getString("had", "").isEmpty() ? null : s.getString("had", "")); s.edit().putBoolean("off", false).commit(); }
    }
    @Override public void onWindowFocusChanged(boolean f) { super.onWindowFocusChanged(f); if (p != null) battery(f && !p.on("bar") && !p.on("wall")); }
    @Override protected void onPause() { battery(false); super.onPause(); }
    private void rebuild() {
        if (drag != null && drag.moving()) { Drag d = drag; drag = null; d.cancel(); swallow = down; }
        if (p.on("wall")) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER); else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
        root.post(() -> { WindowInsetsController w = root.getWindowInsetsController(); if (w == null) return; statusBar(w); });
        closeFolder(); if (home != null) root.removeView(home);
        root.addView(home = new HomeView(this, p, apps, apps.layout(p), this), 0, new FrameLayout.LayoutParams(-1, -1));
        if (panel != null) { home.setVisibility(View.INVISIBLE); panel.filter(panel.field.getText().toString()); }
        pad();
        rev = p.rev();
    }

    private void openPanel(boolean keyboard) {
        if (panel != null) return;
        panel = new Drawer(this, p, apps, home, this); root.addView(panel, -1, -1); pad(); home.setVisibility(View.INVISIBLE); camouflage();
        panel.setAlpha(0); panel.setTranslationY(Ui.dp(this, 40)); panel.animate().alpha(1).translationY(0).setDuration(180);
        if (keyboard || panel.look.i("keys") != 0) { panel.reveal(); final EditText f = panel.field; f.post(() -> getSystemService(InputMethodManager.class).showSoftInput(f, 0)); }
    }
    void closePanel() {
        if (panel == null) return;
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(root.getWindowToken(), 0);
        root.removeView(panel); panel = null;
        home.setVisibility(View.VISIBLE); camouflage();
    }
    /** A folder opened over the home screen. */
    private View pop;
    @Override public void folder(El e) {
        if (pop != null || panel != null) return; El look = e.copy(); look.o.put("bg", 1); Prefs s = p.scope(look); FrameLayout f = new FrameLayout(this); f.setBackgroundColor(p.dark() ? 0xCC000000 : 0x88000000); f.setOnClickListener(v -> closeFolder());
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setClickable(true); card.setBackground(Ui.round(s.fill() | 0xFF000000, Ui.dp(this, 28))); int q = Ui.dp(this, 14); card.setPadding(q, q, q, q);
        LinearLayout h = new LinearLayout(this); h.setGravity(Gravity.CENTER_VERTICAL); TextView t = Ui.text(this, s, e.folder(), 20, s.fg()); t.setShadowLayer(0, 0, 0, 0); t.setMaxLines(1); t.setEllipsize(TextUtils.TruncateAt.END); t.setPadding(q / 2, 0, 0, 0); h.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        TextView ed = Ui.text(this, s, "Edit", 15, s.sub()); ed.setShadowLayer(0, 0, 0, 0); ed.setGravity(Gravity.CENTER); ed.setBackground(Ui.press(null)); ed.setOnClickListener(v -> { closeFolder(); edit(e.id); }); h.addView(ed, Ui.dp(this, 56), Ui.dp(this, 48)); card.addView(h, -1, -2);
        Ui.Cells g = new Ui.Cells(this, 4, Ui.dp(this, s.i("gridIcon") + 27 + s.i("gridText") * 1.35f * getResources().getConfiguration().fontScale));
        for (Apps.App a : apps.of(e.apps)) { View v = Ui.cell(this, s, apps, a, true, true); v.setOnClickListener(x -> open(a, x)); v.setOnLongClickListener(x -> { hold(a, x, e.id); return true; }); g.addView(v); }
        if (g.getChildCount() == 0) { TextView n = Ui.text(this, s, "Empty. Hold an app on the home screen or in the app list and drop it on the folder, or tap Edit.", 15, s.fg() & 0xA0FFFFFF); n.setShadowLayer(0, 0, 0, 0); n.setPadding(q / 2, q, q / 2, q * 2); card.addView(n, -1, -2); }
        ScrollView w = new ScrollView(this); w.setVerticalScrollBarEnabled(false); w.addView(g, -1, -2); LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(-1, -2); wl.topMargin = Ui.dp(this, 8); card.addView(w, wl);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER); int m = Ui.dp(this, 20); lp.setMargins(m, bars.top + Ui.dp(this, 72), m, bars.bottom + Ui.dp(this, 40)); f.addView(card, lp);
        root.addView(pop = f, -1, -1); f.setAlpha(0); f.animate().alpha(1).setDuration(140); card.setScaleX(.92f); card.setScaleY(.92f); card.animate().scaleX(1).scaleY(1).setDuration(180);
    }
    void closeFolder() { if (pop == null) return; root.removeView(pop); pop = null; }
    private void shade() {
        try { Class.forName("android.app.StatusBarManager").getMethod("expandNotificationsPanel").invoke(getSystemService("statusbar")); }
        catch (ReflectiveOperationException e) { android.util.Log.w("simvol", "shade", e); }
    }
    private void go(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (ActivityNotFoundException | SecurityException e) { Toast.makeText(this, "Couldn’t open it", Toast.LENGTH_SHORT).show(); }
    }

    @Override public void open(Apps.App a, View v) {
        Sound.tap(this); p.last(a.key);
        try { apps.la.startMainActivity(a.cn, android.os.Process.myUserHandle(), null, null); }
        catch (RuntimeException e) { Toast.makeText(this, "Couldn’t open " + a.label, Toast.LENGTH_SHORT).show(); }
    }
    /** from: the element holding the app, or -1 in the app list. */
    @Override public void hold(Apps.App a, View v, int from) {
        PopupMenu m = new PopupMenu(this, v);
        El e = El.find(home.els(), from); boolean listed = from < 0 && p.drawer().i("style") == 1; List<Prefs.Sec> secs = listed ? p.sections() : Collections.emptyList();
        m.getMenu().add(0, 1, 0, from < 0 ? "Add to home screen" : e != null && e.t.equals("folder") ? "Remove from folder" : "Remove from home screen");
        if (listed) { android.view.SubMenu s = m.getMenu().addSubMenu("Move to section"); boolean in = false; for (int i = 0; i < secs.size(); i++) { boolean here = secs.get(i).apps.contains(a.key); in |= here; if (!here) s.add(0, 100 + i, 0, secs.get(i).name); } s.add(0, 99, 0, "New section"); if (in) m.getMenu().add(0, 98, 0, "Remove from section"); }
        if (from >= 0) m.getMenu().add(0, 2, 0, "Edit screen");
        m.getMenu().add(0, 4, 0, "App info");
        if ((a.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0) m.getMenu().add(0, 5, 0, "Uninstall");
        if (from < 0 ? p.drawer().i("style") == 2 : e != null && e.t.equals("apps") && e.i("style") == 3) { android.view.SubMenu s = m.getMenu().addSubMenu("Move to column"); for (int i = 0; i < 4; i++) s.add(0, 10 + i, 0, p.column(i)); }
        m.setOnMenuItemClickListener(i -> {
            if (i.hasSubMenu()) return false;
            Uri u = Uri.fromParts("package", a.cn.getPackageName(), null); int id = i.getItemId();
            if (id >= 100 || id == 98) { p.section(a.key, id == 98 ? -1 : id - 100); if (panel != null) panel.refresh(); rev = p.rev(); }
            else if (id == 99) newSection(a);
            else if (id >= 10) { p.sp.edit().putInt("track." + a.key, id - 10).apply(); p.touch(); rebuild(); }
            else if (id == 4) go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, u));
            else if (id == 5) go(new Intent(Intent.ACTION_DELETE, u));
            else if (id == 2) edit(from);
            else if (from >= 0) change(a, from, null);
            else add(a);
            return true;
        });
        m.show();
        if (down) drag = new Drag(this, root, a, v, m, from, lastX, lastY);
    }
    private void newSection(Apps.App a) {
        EditText e = new EditText(this); e.setSingleLine(); e.setHint("Section name"); e.setTypeface(Prefs.face(this, false)); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES); e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(24)}); FrameLayout b = new FrameLayout(this); int q = Ui.dp(this, 22); b.setPadding(q, Ui.dp(this, 8), q, 0); b.addView(e);
        new android.app.AlertDialog.Builder(this).setTitle("New section").setView(b).setNegativeButton("Cancel", null).setPositiveButton("Add", (d, w) -> { String n = Prefs.title(e.getText().toString()); if (n.isEmpty()) return; List<Prefs.Sec> l = p.sections(); l.add(new Prefs.Sec(n)); p.sections(l); p.section(a.key, l.size() - 1); if (panel != null) panel.refresh(); rev = p.rev(); }).show();
    }
    @Override public void sections() { startActivity(new Intent(this, DrawerActivity.class)); }
    /** Moves, adds or (hit == null) removes an app and saves the screen. */
    void change(Apps.App a, int from, HomeView.Hit hit) {
        List<El> l = El.copy(home.els()); int id = HomeView.place(l, p, a.key, from, hit);
        p.els(l); rebuild();
        if (id > 0) check(a, id);
    }
    /** If the app ended up in a row that is not shown, say so. */
    private void check(Apps.App a, int id) {
        final HomeView h = home; El in = El.find(h.els(), id); if (in == null || in.t.equals("folder")) return;
        h.postDelayed(() -> { if (h == home && h.isLaidOut() && panel == null && h.where(a.key, id) == null) Toast.makeText(this, a.label + " doesn’t fit in that group. Make the group bigger in Edit screen", Toast.LENGTH_LONG).show(); }, 250);
    }
    /** Add from the menu: a group with room first, then a free cell. */
    private void add(Apps.App a) {
        List<El> l = El.copy(home.els()); String where = null;
        for (HomeView.Box b : home.boxes) if (where == null && b.e.t.equals("apps") && b.e.i("style") != 3 && b.shown.size() < b.capacity()) { El e = El.find(l, b.e.id); e.apps.remove(a.key); e.apps.add(a.key); where = ""; }
        if (where == null) { El e = new El("app", 0, 9, 1, 1).with(Collections.singletonList(a.key)), f = El.near(l, e, .1f); if (f != null) { l.add(f); where = ""; } }
        if (where == null) { Toast.makeText(this, "The home screen is full. Remove or shrink something first", Toast.LENGTH_LONG).show(); return; }
        p.els(l); rebuild(); Toast.makeText(this, a.label + " added to home screen", Toast.LENGTH_SHORT).show();
    }
    HomeView home() { return home; }
    Prefs prefs() { return p; }
    int top() { return bars.top; }
    @Override public void search() { openPanel(true); }
    @Override public void edit(int id) { startActivity(new Intent(this, EditorActivity.class).putExtra("el", id <= 0 ? -1 : home.els().indexOf(El.find(home.els(), id)))); }
    @Override public void battery() { go(new Intent(Intent.ACTION_POWER_USAGE_SUMMARY)); }
    @Override public void access() { go(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
    @Override public void clock() { go(new Intent(AlarmClock.ACTION_SHOW_ALARMS)); }
    @Override public void date() { go(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)); }
}
