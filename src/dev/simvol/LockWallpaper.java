package dev.simvol;

import android.Manifest;
import android.app.KeyguardManager;
import android.app.WallpaperColors;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.service.wallpaper.WallpaperService;
import android.view.*;

/** Draws the user's lock screen as a live wallpaper, under the system's notifications and buttons. */
public final class LockWallpaper extends WallpaperService {
    private static final String COLOR = "ax_clock_color", CLEAR = "#00FFFFFF", DATE = "ax_clock_info_display_mode";

    static boolean active(Context c) {
        if (Build.VERSION.SDK_INT < 34) return false;
        WallpaperInfo i = WallpaperManager.getInstance(c).getWallpaperInfo(WallpaperManager.FLAG_LOCK);
        return i != null && i.getComponent().equals(new ComponentName(c, LockWallpaper.class));
    }
    /** The system clock can only be hidden when the user has granted access to secure settings. */
    static boolean mayHide(Context c) { return c.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED; }
    static boolean hidden(Context c) { return CLEAR.equals(Settings.Secure.getString(c.getContentResolver(), COLOR)); }
    /** The main switch: the system clock returns while Symbol is off, and the wish to hide it is kept. */
    static void power(Context c, boolean on) { if (!mayHide(c)) return; if (!on) { if (hidden(c)) { wish(c).edit().putBoolean("hideClock", true).apply(); paint(c, false); } } else if (active(c) && wish(c).getBoolean("hideClock", false)) paint(c, true); }
    static void hide(Context c, boolean on) { wish(c).edit().putBoolean("hideClock", on).apply(); paint(c, on); }
    /** AxionOS draws its own small date apart from the clock, so both go and come back together. */
    private static void paint(Context c, boolean clear) { Settings.Secure.putString(c.getContentResolver(), COLOR, clear ? CLEAR : "auto"); Settings.Secure.putString(c.getContentResolver(), DATE, clear ? "off" : "auto"); }
    private static SharedPreferences wish(Context c) { return Early.flags(c, "lock"); }
    /** Never leave the lock screen without any clock: if Android dropped this wallpaper, the system clock comes back. */
    static void guard(Context c) { try { if (!Power.off(c) && mayHide(c) && hidden(c) && !active(c)) { wish(c).edit().putBoolean("hideClock", true).apply(); paint(c, false); } } catch (RuntimeException e) { android.util.Log.w("simvol", "clock guard", e); } }

    @Override public Engine onCreateEngine() { return new Paper(); }

    private final class Paper extends Engine {
        private final Context look = new ContextThemeWrapper(LockWallpaper.this, R.style.App);
        private Prefs p = Prefs.lock(look); private final Apps apps = Apps.get(look); private final Handler h = new Handler(Looper.getMainLooper());
        private HomeView view; private int w, t, top, bottom; private boolean on; private int failed;
        private final Runnable next = () -> { if (on) { boolean moves = view != null && !Power.off(look) && view.frame(); draw(); if (moves && !getSystemService(PowerManager.class).isPowerSaveMode()) again(); } };
        /** A theme changes dozens of settings at once; the screen is built once, after the last of them. */
        private final Runnable edited = () -> { build(); if (on) { draw(); again(); } notifyColorsChanged(); Early.mirror(look); };
        private final SharedPreferences.OnSharedPreferenceChangeListener edits = (s, k) -> { if (k != null && (k.startsWith("2.") || k.equals("accent") || k.equals("level") || k.equals("use.lock") || k.equals("off"))) { h.removeCallbacks(edited); h.postDelayed(edited, 60); } };
        /** First unlock after a restart: move from the early copy to the real settings. */
        private final BroadcastReceiver unlocked = new BroadcastReceiver() { public void onReceive(Context c, Intent i) { p.sp.unregisterOnSharedPreferenceChangeListener(edits); p = Prefs.lock(look); p.sp.registerOnSharedPreferenceChangeListener(edits); build(); if (on) draw(); } };
        private final BroadcastReceiver tick = new BroadcastReceiver() { public void onReceive(Context c, Intent i) { if (on && view != null) { view.now(); draw(); } } };

        @Override public void onCreate(SurfaceHolder s) {
            super.onCreate(s); setTouchEventsEnabled(false);
            if (!isPreview() && mayHide(look) && wish(look).getBoolean("hideClock", false)) h.postDelayed(() -> { if (!Power.off(look) && active(look)) paint(look, true); }, 1500); p.sp.registerOnSharedPreferenceChangeListener(edits);
            IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK); f.addAction(Intent.ACTION_TIME_CHANGED); f.addAction(Intent.ACTION_TIMEZONE_CHANGED); f.addAction(Intent.ACTION_BATTERY_CHANGED); f.addAction(Intent.ACTION_DATE_CHANGED); registerReceiver(tick, f); registerReceiver(unlocked, new IntentFilter(Intent.ACTION_USER_UNLOCKED));
        }
        @Override public void onDestroy() { on = false; h.removeCallbacksAndMessages(null); p.sp.unregisterOnSharedPreferenceChangeListener(edits); unregisterReceiver(tick); unregisterReceiver(unlocked); super.onDestroy(); }
        @Override public void onApplyWindowInsets(WindowInsets i) { super.onApplyWindowInsets(i); Insets b = i.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); if (b.top != top || b.bottom != bottom) { top = b.top; bottom = b.bottom; build(); if (on) draw(); } }
        @Override public void onSurfaceChanged(SurfaceHolder s, int f, int nw, int nh) { super.onSurfaceChanged(s, f, nw, nh); w = nw; t = nh; build(); draw(); }
        @Override public void onSurfaceRedrawNeeded(SurfaceHolder s) { draw(); }
        @Override public void onVisibilityChanged(boolean v) { on = v; leaving = false; h.removeCallbacks(watch); h.removeCallbacks(lone); if (v && !isPreview()) { shut = guard.isKeyguardLocked(); still = SystemClock.uptimeMillis() + 700; h.postDelayed(watch, 250); } if (v && !isPreview()) HomeActivity.battery(look, false); h.removeCallbacks(next); if (v) { if (view != null) view.now(); draw(); again(); } }
        /** The phone is being opened: clear the screen at once, or it would flash between the PIN and the home screen.
         *  Android says nothing about it in time, but at that very moment it sends the wallpaper's position again. The zoom of waking up sends it too, so only a lone one counts. */
        private boolean leaving, shut; private long still; private final KeyguardManager guard = getSystemService(KeyguardManager.class);
        private void leave() { if (leaving || isPreview() || Power.off(look)) return; leaving = true; android.util.Log.i("simvol", "opening"); h.removeCallbacks(next); draw(); h.removeCallbacks(watch); h.postDelayed(watch, 1500); }
        private void stay() { if (!leaving) return; leaving = false; draw(); again(); }
        /** A false alarm, or the phone was locked again before this wallpaper went away. */
        private final Runnable watch = new Runnable() { public void run() { if (!on || isPreview()) return; boolean now = guard.isKeyguardLocked(); if (now) stay(); else if (shut) leave(); shut = now; h.removeCallbacks(this); h.postDelayed(this, 250); } };
        @Override public Bundle onCommand(String a, int x, int y, int z, Bundle e, boolean r) { if ("android.wallpaper.goingtosleep".equals(a) || "android.wallpaper.wakingup".equals(a)) still = SystemClock.uptimeMillis() + 1000; return super.onCommand(a, x, y, z, e, r); }
        @Override public void onZoomChanged(float z) { still = SystemClock.uptimeMillis() + 400; }
        @Override public void onOffsetsChanged(float a, float b, float c, float d, int e, int f) { long n = SystemClock.uptimeMillis(); if (on && shut && n > still) { h.removeCallbacks(lone); h.postDelayed(lone, 12); } }
        private final Runnable lone = () -> { if (on && SystemClock.uptimeMillis() > still) leave(); };
        private void again() { h.removeCallbacks(next); if (!leaving) h.postDelayed(next, 125); }
        private void build() {
            if (w < 1 || t < 1) return;
            HomeView n = new HomeView(look, p, apps, apps.layout(p), null); n.setBackgroundColor(p.back() | 0xFF000000); n.bars(top, bottom);
            n.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(t, View.MeasureSpec.EXACTLY)); n.layout(0, 0, w, t); n.now(); view = n;
        }
        /** While Symbol is off the lock screen shows the phone's own wallpaper. */
        private void stock(Canvas g) { android.graphics.drawable.Drawable d = WallpaperManager.getInstance(look).getBuiltInDrawable(w, t, true, .5f, .5f, WallpaperManager.FLAG_SYSTEM); if (d == null) { g.drawColor(0xFF141416); return; } d.setBounds(0, 0, w, t); d.draw(g); }
        private void draw() {
            final boolean asleep = !isPreview() && Power.off(look); SurfaceHolder s = getSurfaceHolder(); if (view == null || !s.getSurface().isValid()) return;
            Canvas g = null;
            try { g = s.lockHardwareCanvas(); if (g != null) { if (asleep) stock(g); else if (leaving) g.drawColor(p.back() | 0xFF000000); else view.draw(g); } }
            catch (RuntimeException e) { if (failed++ < 3) android.util.Log.w("simvol", "lock screen frame", e); }
            finally { if (g != null) try { s.unlockCanvasAndPost(g); } catch (RuntimeException e) { android.util.Log.w("simvol", "lock screen post", e); } }
        }
        @Override public WallpaperColors onComputeColors() { return new WallpaperColors(Color.valueOf(p.back() | 0xFF000000), Color.valueOf(p.accent()), null); }
    }
}
