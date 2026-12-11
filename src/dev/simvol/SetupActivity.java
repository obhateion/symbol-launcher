package dev.simvol;

import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** After the tour: puts Symbol into the rest of the phone. With root or the pairing code it does everything itself, otherwise it leads through Android's own questions. */
public final class SetupActivity extends Sheet {
    static final int ALLOW = 0, CODE = 1, HAND = 2, LIST = 3, RUN = 4, END = 5; private static final int PAPER = 7, BAR = 32;
    private int phase, level; private volatile int now = -1; private boolean busy, asked, undone, restart, again, online = true; private int[] got = new int[Setup.COUNT]; private Setup.Exec exec;
    /** New colours make Android build this screen again in the middle of the work; the work then goes on in the new one. */
    private SetupActivity heir;
    private SetupActivity me() { SetupActivity a = this; while (a.heir != null) a = a.heir; return a; }
    private void show(java.util.function.Consumer<SetupActivity> f) { runOnUiThread(() -> { SetupActivity a = me(); f.accept(a); if (!a.isDestroyed()) a.draw(); }); }
    @Override public Object onRetainNonConfigurationInstance() { return this; }
    private LinearLayout root; private TextView bar, title, about, side, extra, next;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); p = new Prefs(this); getWindow().setDecorFitsSystemWindows(false); getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.BLACK)); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); LinearLayout top = new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL); top.setPadding(dp(8), 0, dp(8), 0);
        ImageView i = new ImageView(this); i.setImageDrawable(new TourActivity.Chevron()); i.setScaleType(ImageView.ScaleType.CENTER); i.setContentDescription("Back"); i.setBackground(Ui.press(null)); i.setOnClickListener(v -> onBackPressed()); top.addView(i, dp(84), dp(48)); top.addView(new Space(this), new LinearLayout.LayoutParams(0, 1, 1));
        side = button("Not now", 0, 0xFFB4B4BA, this::side); side.setTextSize(15); side.setPadding(dp(16), 0, dp(16), 0); top.addView(side, -2, dp(48)); root.addView(top, -1, dp(52));
        bar = text("", 15, SUB); bar.setTypeface(Prefs.face(this, true)); bar.setMaxLines(1); bar.setHorizontallyScrolling(true); bar.setPadding(dp(24), dp(16), dp(24), 0); root.addView(bar, -1, dp(40));
        title = text("", 26, FG); title.setPadding(dp(24), dp(16), dp(24), 0); title.setAccessibilityHeading(true); root.addView(title, -1, -2); about = text("", 15, SUB); about.setPadding(dp(24), dp(4), dp(24), dp(16)); about.setLineSpacing(dp(2), 1); root.addView(about, -1, -2);
        ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(24), 0, dp(24), 0); s.addView(body); root.addView(s, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout low = new LinearLayout(this); low.setBaselineAligned(false); low.setPadding(dp(24), dp(10), dp(24), dp(16)); extra = button("", 0xFF2C2C30, FG, this::extra); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(54), 1); low.addView(extra, l); next = button("", p.accent0(), p.onAccent(), this::next); next.setBackground(Ui.press(Ui.round(p.accent0(), dp(27)))); extra.setBackground(Ui.press(Ui.round(0xFF2C2C30, dp(27)))); LinearLayout.LayoutParams m = new LinearLayout.LayoutParams(0, dp(54), 1); m.leftMargin = dp(4); l.rightMargin = dp(4); low.addView(next, m); Ui.fit(extra, 16, 12); Ui.fit(next, 16, 12); root.addView(low, -1, -2);
        root.setOnApplyWindowInsetsListener((v, in) -> { Insets z = in.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); root.setPadding(0, z.top, 0, z.bottom); return WindowInsets.CONSUMED; });
        setContentView(root); SetupActivity was = (SetupActivity) getLastNonConfigurationInstance();
        if (was != null) { was.heir = this; phase = was.phase; level = was.level; now = was.now; got = was.got; exec = was.exec; asked = was.asked; undone = was.undone; restart = was.restart; again = was.again; online = was.online; if (phase != RUN) read(); draw(); return; }
        int top0 = Setup.rooted(this) ? 2 : 1; boolean all = b == null && !getIntent().getBooleanExtra("code", false) && Setup.complete(this, top0); phase = b != null ? b.getInt("phase") : all ? END : first(); level = b != null ? b.getInt("level") : all ? top0 : 0; again = b != null ? b.getBoolean("again") : all; if (phase == RUN || phase == LIST && level == 1 && SetupService.adb == null) phase = first(); if (phase == LIST && level == 2) exec = new Setup.Root(); if (phase == LIST && level == 1) exec = SetupService.adb; read(); draw();
    }
    /** The extra lets the way with a code be tried on a phone that has root. */
    private int first() { return Setup.rooted(this) && !getIntent().getBooleanExtra("code", false) ? ALLOW : Build.VERSION.SDK_INT >= 30 ? CODE : HAND; }
    private void read() { for (int i = 0; i < Setup.COUNT; i++) if (got[i] != Setup.FAILED) got[i] = Setup.state(this, i); }
    @Override protected void onSaveInstanceState(Bundle b) { super.onSaveInstanceState(b); b.putInt("phase", phase); b.putInt("level", level); b.putBoolean("again", again); }
    @Override protected void onResume() {
        super.onResume(); SetupService.changed = this::paired; if (phase == RUN) return; read();
        if (phase == ALLOW && Setup.manager(this) != null && !busy) ask(Setup.manager(this)[1].equals("Magisk") ? 40 : 6); handDone(); network(); if (phase == CODE) paired(); draw();
    }
    @Override protected void onDestroy() { super.onDestroy(); if (isFinishing()) { SetupService.changed = null; SetupService.stop(this); if (phase != RUN) hangUp(); } }
    @Override void live() {}
    @Override public void onBackPressed() { if (phase == RUN) return; if (phase == HAND && first() != HAND) { phase = first(); draw(); } else if (phase == CODE && first() == ALLOW) { phase = ALLOW; draw(); } else finish(); }
    private void hangUp() { Setup.Exec x = exec; exec = null; SetupService.adb = null; if (x != null) new Thread(x::close).start(); }

    /** Root is asked for away from the main thread: the manager may be waiting for an answer. */
    private void ask(int seconds) {
        if (busy) return; busy = true; new Thread(() -> { boolean ok = Setup.Root.allowed(seconds); runOnUiThread(() -> { busy = false; if (isDestroyed() || phase != ALLOW) return; if (ok) { exec = new Setup.Root(); level = 2; phase = LIST; read(); } draw(); }); }, "root").start();
    }
    /** Looks away from the main thread whether the network is open for Symbol. */
    private void network() { new Thread(() -> { boolean o = Setup.online(); runOnUiThread(() -> { if (o != online && !isDestroyed()) { online = o; draw(); } }); }, "network").start(); }
    private void paired() { if (isDestroyed() || phase != CODE) return; if (SetupService.state == SetupService.PAIRED && SetupService.adb != null) { exec = SetupService.adb; level = 1; phase = LIST; read(); } draw(); }
    private int global(String k) { return Settings.Global.getInt(getContentResolver(), k, 0); }
    private int step() { return global(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) == 0 ? 0 : global("adb_wifi_enabled") == 0 ? 1 : 2; }

    private void side() {
        if (phase != END) { finish(); return; }
        new AlertDialog.Builder(this).setMessage("Undo all? The phone goes back to its own home screen, lock screen and colors. Your Symbol screens are kept.").setNegativeButton("Cancel", null).setPositiveButton("Undo all", (d, w) -> {
            phase = RUN; undone = true; again = false; now = -1; draw();
            new Thread(() -> { boolean ok = Setup.undo(this); SystemClock.sleep(3500); show(a -> { if (!ok) a.toast("Turn off the Symbol module in your root app"); a.phase = END; java.util.Arrays.fill(a.got, Setup.WAIT); a.read(); }); }, "undo").start();
        }).show();
    }
    private void extra() { if (phase == ALLOW) { phase = CODE; draw(); } else if (phase == CODE) { phase = HAND; SetupService.stop(this); read(); handDone(); draw(); } else if (phase == HAND) { phase = CODE; draw(); } else if (phase == END && again) { again = false; phase = first(); level = 0; java.util.Arrays.fill(got, Setup.WAIT); read(); draw(); if (phase == ALLOW && Setup.manager(this) != null) ask(6); else if (phase == CODE) network(); } else if (phase == END) finishHome(); }
    private void next() {
        if (phase == ALLOW) { String[] m = Setup.manager(this); if (m != null && !m[1].equals("Magisk")) go(getPackageManager().getLaunchIntentForPackage(m[0])); else ask(40); draw(); }
        else if (phase == CODE) settings(); else if (phase == LIST) { if (level == 1) paper(this::run); else run(); } else if (phase == END) { if (undone) finish(); else if (restart) reboot(); else finishHome(); }
    }
    private void go(Intent i) { try { startActivity(i); } catch (ActivityNotFoundException | SecurityException e) { try { startActivity(new Intent(Settings.ACTION_SETTINGS)); } catch (ActivityNotFoundException ignored) {} } }
    private void settings() {
        if (!online) { go(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); return; }
        if (Build.VERSION.SDK_INT >= 33 && !asked && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) { asked = true; requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1); return; }
        int s = step(); if (s == 0) { go(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)); return; }
        SetupService.start(this); Bundle b = new Bundle(); b.putString(":settings:fragment_args_key", "toggle_adb_wireless"); go(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).putExtra(":settings:fragment_args_key", "toggle_adb_wireless").putExtra(":settings:show_fragment_args", b));
    }
    @Override public void onRequestPermissionsResult(int q, String[] n, int[] r) { if (r.length > 0 && r[0] != PackageManager.PERMISSION_GRANTED) toast("The code goes into a notification. Please allow it"); settings(); }

    private void handDone() { if (phase == HAND && Setup.complete(this, 0)) { phase = END; paper(this::draw); } }
    /** Without root the picture that is there cannot be kept, so the person decides. Asked once. */
    private void paper(Runnable then) {
        if (Setup.sp(this).getBoolean("paperAsked", false) || Power.dark(this)) { then.run(); return; }
        new AlertDialog.Builder(this).setTitle("Use a dark wallpaper?").setMessage("Recent apps show your wallpaper behind them. A plain dark one makes them match Symbol.\n\nUndo all then brings back the phone’s own wallpaper, not your picture.").setCancelable(false)
            .setNegativeButton("Keep mine", (d, w) -> { Setup.sp(this).edit().putBoolean("paperAsked", true).apply(); then.run(); })
            .setPositiveButton("Use dark", (d, w) -> { Setup.sp(this).edit().putBoolean("paperAsked", true).apply(); try { Power.darken(this); } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("simvol", "wallpaper", e); toast("Couldn’t change the wallpaper"); } then.run(); }).show();
    }
    private void run() {
        phase = RUN; undone = again = false; java.util.Arrays.fill(got, Setup.WAIT); read(); Setup.Exec x = exec; draw();
        new Thread(() -> {
            boolean ok = true; try { Setup.begin(this, x); } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("simvol", "setup", e); ok = false; } boolean boot = got[Setup.BOOT] == Setup.DONE || got[Setup.RECENT] == Setup.DONE;
            for (int i = 0; i < Setup.COUNT; i++) { int n = i; if (Setup.NEEDS[i] > level) continue; show(a -> a.now = n); int r = !ok && Setup.NEEDS[i] == 1 ? Setup.FAILED : got[i] == Setup.SKIP ? Setup.SKIP : Setup.apply(this, x, i); runOnUiThread(() -> got[n] = r); if (i >= Setup.RECENT && r == Setup.DONE) show(a -> a.restart = true); SystemClock.sleep(250); }
            if (level == 1 && ok) try { Settings.Global.putInt(getContentResolver(), "adb_wifi_enabled", 0); } catch (RuntimeException e) { android.util.Log.w("simvol", "wireless debugging", e); }
            show(a -> { a.now = -1; a.phase = END; SetupService.stop(a); if (a.level == 1) a.hangUp(); });
        }, "setup").start();
    }
    private void reboot() { new AlertDialog.Builder(this).setMessage("Restart the phone now?").setNegativeButton("Cancel", null).setPositiveButton("Restart", (d, w) -> new Thread(() -> { try { Setup.Root.su("sync; svc power reboot", 20); } catch (java.io.IOException e) { runOnUiThread(() -> toast("Please restart the phone yourself")); } }).start()).show(); }
    private void finishHome() { if (getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_HOME)) startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); finish(); }

    /** Once Symbol is the home screen, Android goes there at once; the other steps would be out of sight. The home screen brings the setup back. */
    private static int back = -1; private static long since;
    static void resume(Context c) {
        int t = back; back = -1; if (t < 0 || SystemClock.elapsedRealtime() - since > 120000) return;
        try { for (android.app.ActivityManager.AppTask a : c.getSystemService(android.app.ActivityManager.class).getAppTasks()) if (a.getTaskInfo().taskId == t) a.moveToFront(); } catch (RuntimeException e) { android.util.Log.w("simvol", "back to setup", e); }
    }
    private void hand(int i) {
        Power.wake(this);
        if (i == Setup.HOME) { back = getTaskId(); since = SystemClock.elapsedRealtime(); startActivityForResult(getSystemService(RoleManager.class).createRequestRoleIntent(RoleManager.ROLE_HOME), HOME); }
        else if (i == Setup.LOCK) { try { startActivityForResult(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, LockWallpaper.class)), PAPER); } catch (ActivityNotFoundException e) { toast("This phone has no live wallpaper screen"); } }
        else { getPackageManager().setComponentEnabledSetting(new ComponentName(this, MediaAccess.class), PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP); asked = true; go(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, new ComponentName(this, MediaAccess.class).flattenToString())); }
    }

    @Override void draw() {
        body.removeAllViews(); String[] m = Setup.manager(this); String t, a, e = "", n = ""; boolean list = phase >= HAND;
        if (phase == ALLOW) { boolean magisk = m == null || m[1].equals("Magisk"); String app = m == null ? "your root app" : m[1]; t = "Let Symbol finish"; a = "This phone has root. Allow it once, and Symbol sets up the rest by itself."; e = "Without root"; n = busy ? "Checking" : magisk ? "Allow root" : "Open " + app; if (magisk) line("Allow root for Symbol", "Your root app will ask", ring(false, true), "", null); else { line("Open " + app, "Superuser, then Symbol", ring(false, true), "", null); line("Turn on root for Symbol", "Come back here, Symbol notices by itself", ring(false, false), "", null); } }
        else if (phase == CODE) {
            int s = step(); t = "One code, and it’s done"; a = "Android gives a 6-digit code. With it Symbol can finish by itself. No computer needed."; e = "By hand"; n = "Open Settings"; String[][] w = {{"Developer options", "About phone, tap Build number 7 times"}, {"Wireless debugging", "Turn it on. Needs Wi-Fi"}, {"Pair with a code", "In Wireless debugging, tap Pair device with pairing code"}};
            if (!online) line("Network for Symbol", "App info, data usage, then Allow network access", ring(false, true), "", null); for (int i = 0; i < 3; i++) line(w[i][0], w[i][1], ring(i < s, online && i == s), i < s ? "Done" : "", null); int q = SetupService.state;
            if (s == 2 && online) { LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setBackground(Ui.round(CARD, dp(26))); c.setPadding(dp(18), dp(16), dp(18), dp(16)); TextView h = text("Notification from Symbol", 13, SUB); h.setPadding(0, 0, 0, dp(6)); c.addView(h); c.addView(text(q == SetupService.WRONG ? "That code didn’t work. Open a new one in Settings" : q == SetupService.BROKEN ? "Couldn’t connect. Turn wireless debugging off and on" : q == SetupService.PAIRING ? "Checking the code" : "When the code is on the screen, swipe down and type it there", 16, FG)); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(20); body.addView(c, l); }
        }
        else if (phase == HAND) { t = "Finish by hand"; a = "Android asks about each one. The rest needs a code or root."; e = "Use a code"; }
        else if (phase == LIST) { t = "Ready when you are"; a = "Symbol will change only this. One button puts everything back."; n = "Set up everything"; }
        else if (phase == RUN) { t = undone ? "Undoing" : "Setting up"; a = undone ? "Just a moment." : "Please don’t close Symbol."; }
        else { boolean bad = false; for (int g : got) bad |= g == Setup.FAILED; t = undone ? "Back as it was" : bad ? "Almost everything" : "All set"; a = undone ? "Run the setup again at any time: Settings, Phone setup." : bad ? "Some steps didn’t work on this phone. You can try again from Settings, Phone setup." : restart ? "A restart finishes the boot animation." : again ? "Everything is already in place. Undo all puts the phone back." : level == 1 ? "Wireless debugging is off again. Symbol does not need it anymore." : "You can change any of it later in Settings."; e = again ? "Set up again" : restart && !undone ? "Later" : ""; n = undone ? "Close" : restart ? "Restart now" : again ? "Done" : "Go to my home screen"; }
        if (list) for (int i = 0; i < Setup.COUNT; i++) item(i);
        int all = 0, ok = 0, lv = phase == HAND ? 0 : phase == END && level == 0 ? 0 : level; for (int i = 0; i < Setup.COUNT; i++) if (Setup.NEEDS[i] <= lv && got[i] != Setup.NONE && got[i] != Setup.SKIP) { all++; if (got[i] == Setup.DONE) ok++; }
        bar.setVisibility(list && all > 0 ? View.VISIBLE : View.INVISIBLE); if (all > 0) { int f = Math.round(BAR * ok / (float) all); android.text.SpannableString s = new android.text.SpannableString("#".repeat(f) + ".".repeat(BAR - f) + "  " + ok + "/" + all); s.setSpan(new android.text.style.ForegroundColorSpan(p.accent0()), 0, f, 0); s.setSpan(new android.text.style.ForegroundColorSpan(0xFF55555B), f, BAR, 0); bar.setText(s); bar.setContentDescription(ok + " of " + all + " done"); int wide = Ui.screen(this).width() - dp(50); bar.setTextSize(15); float q = bar.getPaint().measureText(s.toString()); if (q > wide) bar.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, bar.getTextSize() * wide / q * .98f); }
        title.setText(t); about.setText(a); side.setVisibility(phase == RUN || phase == END && undone ? View.INVISIBLE : View.VISIBLE); side.setText(phase == END ? "Undo all" : "Not now"); extra.setText(e); extra.setVisibility(e.isEmpty() ? View.GONE : View.VISIBLE); next.setText(n); next.setVisibility(n.isEmpty() ? View.GONE : View.VISIBLE); int gap = e.isEmpty() || n.isEmpty() ? 0 : dp(4); ((LinearLayout.LayoutParams) extra.getLayoutParams()).rightMargin = gap; ((LinearLayout.LayoutParams) next.getLayoutParams()).leftMargin = gap; next.requestLayout();
    }
    private int[] ring(boolean on, boolean now) { return new int[]{on || now ? p.accent0() : 0xFF6C6C72, on ? p.accent0() : 0}; }
    private void item(int i) {
        int g = got[i], lv = phase == HAND || phase == END && level == 0 ? 0 : level; String name = Setup.NAMES[i], d = "";
        if (i == Setup.RECENT && g == Setup.WAIT && lv < 2 && Power.sp(this).getBoolean("paper", false)) { line(name, "With a dark wallpaper", ring(true, false), "Done", null); return; }
        if (g == Setup.NONE || g == Setup.SKIP || Setup.NEEDS[i] > lv && g != Setup.DONE) { line(name, "", new int[]{0xFF3A3A3E, 0, 0xFF8E8E94}, g == Setup.NONE ? "Not on this phone" : g == Setup.SKIP ? "Turned off" : Setup.NEEDS[i] == 2 ? "Needs root" : "Needs code", null); return; }
        boolean tap = phase == HAND && g != Setup.DONE; if (tap && i == Setup.SONGS && asked && Build.VERSION.SDK_INT >= 33) d = "If Android says Restricted: App info, the ⋮ menu, Allow restricted settings";
        line(name, d, ring(g == Setup.DONE, now == i), g == Setup.DONE ? "Done" : g == Setup.FAILED ? "Didn’t work" : now == i ? "Working" : "", tap ? () -> hand(i) : null);
    }
    private void line(String t, String d, int[] c, String v, Runnable tap) {
        LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); l.setMinimumHeight(dp(50)); View o = new View(this); android.graphics.drawable.GradientDrawable g = Ui.round(c[1], dp(10)); g.setStroke(dp(2), c[0]); o.setBackground(g); l.addView(o, dp(20), dp(20));
        LinearLayout w = new LinearLayout(this); w.setOrientation(LinearLayout.VERTICAL); w.setPadding(dp(14), dp(4), dp(8), dp(4)); w.addView(text(t, 16, c.length > 2 ? c[2] : FG)); if (!d.isEmpty()) w.addView(text(d, 13, SUB)); l.addView(w, new LinearLayout.LayoutParams(0, -2, 1));
        if (!v.isEmpty()) l.addView(text(v, 14, SUB)); if (tap != null) { TextView b = button(t.equals(Setup.NAMES[Setup.SONGS]) ? "Allow" : "Confirm", 0xFF2C2C30, FG, tap); b.setTextSize(14); b.setPadding(dp(18), 0, dp(18), 0); b.setBackground(Ui.press(Ui.round(0xFF2C2C30, dp(22)))); b.setContentDescription(b.getText() + ": " + t); l.addView(b, -2, dp(44)); } body.addView(l, -1, -2);
    }
    @Override protected void onActivityResult(int q, int r, Intent d) { back = -1; if (q == PAPER && LockWallpaper.active(this) && LockWallpaper.mayHide(this)) LockWallpaper.hide(this, true); read(); draw(); }
}
