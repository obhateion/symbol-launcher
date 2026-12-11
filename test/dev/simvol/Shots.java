package dev.simvol;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.Method;
import java.util.*;

/** Test build only: isolated settings, real views, simulated fingers. */
public final class Shots extends Instrumentation {
    private Context c; private Prefs p; private Apps a; private long t0; private final StringBuilder log = new StringBuilder("\n");
    private static final int W = 1080, H = 2340;
    private boolean power;
    @Override public void onCreate(Bundle b) { power = b != null && b.containsKey("power"); start(); }
    @Override public void onStart() {
        c = new ContextThemeWrapper(getTargetContext(), R.style.App); Bundle r = new Bundle();
        if (power) { try { for (boolean on : new boolean[]{false, true}) { runOnMainSync(() -> Power.set(getTargetContext(), on)); Thread.sleep(6500); Bundle q = new Bundle(); q.putString("state", on ? "ON" : "OFF"); q.putBoolean("homeEnabled", c.getPackageManager().getComponentEnabledSetting(new ComponentName(c, HomeActivity.class)) != android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED); sendStatus(on ? 2 : 1, q); Thread.sleep(6000); } } catch (Throwable t) { r.putString("error", android.util.Log.getStackTraceString(t)); } finish(0, r); return; }
        try {
            Prefs.name = "test"; c.deleteSharedPreferences("test"); p = new Prefs(c); p.sp.edit().putBoolean("themed", true).commit(); runOnMainSync(() -> a = Apps.get(c));
            for (int i = 0; i < 60 && a.all.isEmpty(); i++) Thread.sleep(250);
            List<String> d = a.defaults();
            for (String n : El.PRESETS) { List<El> l = El.preset(n, d); String j = El.join(l); if (!El.join(El.parse(j)).equals(j)) log.append("PRESET BROKEN ").append(n).append('\n'); runOnMainSync(() -> home(n.replace(' ', '_'), l)); }
            Prefs lk = Prefs.lock(c); List<El> ll = El.preset("Dials", new ArrayList<>()); ll.get(0).o.put("face", 4); ll.get(0).s.put("fontFile", "*Orbitron"); lk.els(ll); p.els(El.preset("Widgets", d)); p.accent(0xFF5FE08A); Early.mirror(c); Thread.sleep(900);
            Early.pretend = true;
            try {
                Prefs e1 = Prefs.lock(c); log.append("before unlock: lock screen readable ").append(El.join(e1.els()).equals(El.join(ll))).append(", accent kept ").append(e1.accent0() == 0xFF5FE08A).append(", home apps exposed ").append(e1.sp.contains("1.els") || e1.sp.contains("0.els") || e1.sp.contains("last")).append('\n');
                runOnMainSync(() -> home("early", e1, e1.els())); HomeActivity h = (HomeActivity) open(HomeActivity.class); Thread.sleep(700); log.append("home before unlock: started, no crash, empty ").append(h.home() == null).append('\n'); runOnMainSync(() -> { h.onBackPressed(); h.onWindowFocusChanged(true); h.onWindowFocusChanged(false); });
                Early.pretend = false; Method rd = HomeActivity.class.getDeclaredMethod("ready"); rd.setAccessible(true); long q = SystemClock.uptimeMillis(); Instrumentation.ActivityMonitor mo = addMonitor(HomeActivity.class.getName(), null, false); runOnMainSync(() -> { try { rd.invoke(h); } catch (ReflectiveOperationException x) { throw new RuntimeException(x); } }); HomeActivity h2 = (HomeActivity) waitForMonitorWithTimeout(mo, 5000); waitForIdleSync(); log.append("after unlock: full home ").append(h2 != null && h2.home() != null && h2.home().boxes.size() == 6).append(" in ").append(SystemClock.uptimeMillis() - q).append(" ms\n"); if (h2 != null) h2.finish();
            } finally { Early.pretend = false; open2().edit().clear().commit(); }
            log.append("screen on ").append(c.getSystemService(PowerManager.class).isInteractive());
        } catch (Throwable t) { r.putString("error", android.util.Log.getStackTraceString(t)); }
        r.putString("log", log.toString()); c.deleteSharedPreferences("test"); finish(0, r);
    }
    /** Text size, icon width and row height of one app, as really drawn. */
    private String size(View root, String name) { TextView t = (TextView) text(root, name); if (t == null) return "none"; View cell = (View) t.getParent(); ImageView i = (ImageView) find(cell, ImageView.class); View row = cell; while (!(row.getParent() instanceof Ui.Cells) && !(row.getParent() instanceof GridView)) row = (View) row.getParent(); int[] o = new int[2]; cell.getLocationInWindow(o); return Math.round(t.getTextSize()) + "px text, " + (i == null ? 0 : i.getWidth()) + "px icon, " + row.getHeight() + "px row, left " + o[0]; }
    private View text(View v, String t) { if (v instanceof TextView && t.contentEquals(((TextView) v).getText())) return v; if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View r = text(((ViewGroup) v).getChildAt(i), t); if (r != null) return r; } return null; }
    private void dlg(String n, AlertDialog g) { View v = g.getWindow().getDecorView(); v.measure(View.MeasureSpec.makeMeasureSpec(W - 100, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.AT_MOST)); v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight()); save(n, v); }
    /** With the screen off Android skips layout, so do it by hand. */
    private void fix(Activity h) { runOnMainSync(() -> { View v = h.getWindow().getDecorView(); if (v.isLayoutRequested() || v.getWidth() == 0) lay(v); }); }
    private Activity open(Class<?> k) { return startActivitySync(new Intent(getTargetContext(), k).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); }
    private String show() { return line(p.els()); }
    private String line(List<El> l) { StringBuilder b = new StringBuilder(); for (El e : l) { b.append(e.t).append('@').append(e.x).append(',').append(e.y).append(' ').append(e.w).append('x').append(e.h); if (e.fy >= 0) b.append(" free ").append(e.fy).append('+').append(e.fh); if (!e.apps.isEmpty()) { b.append('['); int i = 0; for (Apps.App x : a.of(e.apps)) if (i++ < 4) b.append(x.label).append(' '); b.append(e.apps.size()).append(']'); } b.append(" | "); } return b.toString(); }
    private void lay(View v) { v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); v.layout(0, 0, W, H); }
    private SharedPreferences open2() { return Early.open(c).getSharedPreferences("test", 0); }
    private void home(String n, Prefs k, List<El> l) { HomeView h = new HomeView(c, k, a, l, null); h.bars(80, 50); lay(h); save(n, h); }
    private void home(String n, List<El> l) { HomeView h = new HomeView(c, p, a, l, null); h.bars(80, 50); lay(h); save(n, h); }
    private void save(String n, View v) {
        if (v.getWidth() == 0) lay(v);
        Bitmap b = Bitmap.createBitmap(W / 2, H / 2, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.scale(.5f, .5f); v.draw(g);
        try (OutputStream o = new FileOutputStream(new File(c.getFilesDir(), "shot-" + n + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } catch (IOException e) { throw new RuntimeException(e); }
    }
    private void calm(View v) { v.animate().cancel(); v.setAlpha(1); v.setTranslationY(0); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) calm(((ViewGroup) v).getChildAt(i)); }
    private View find(View v, Class<?> k) { if (k.isInstance(v)) return v; if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View r = find(((ViewGroup) v).getChildAt(i), k); if (r != null) return r; } return null; }
    private View named(View v, String t) { if (v instanceof ViewGroup) for (int i = ((ViewGroup) v).getChildCount() - 1; i >= 0; i--) { View r = named(((ViewGroup) v).getChildAt(i), t); if (r != null) return r; } return v.hasOnClickListeners() && (v instanceof TextView && t.contentEquals(((TextView) v).getText()) || t.contentEquals(String.valueOf(v.getContentDescription()))) ? v : null; }
    private void click(Activity h, String t) throws Exception { runOnMainSync(() -> { View v = named(h.getWindow().getDecorView(), t); if (v == null) log.append("NO BUTTON ").append(t).append('\n'); else v.performClick(); }); Thread.sleep(250); }
    private float[] ask(java.util.function.Supplier<float[]> f) { float[][] o = new float[1][]; waitForIdleSync(); runOnMainSync(() -> o[0] = f.get()); return o[0]; }
    private float[] app(HomeActivity h, int i) { return ask(() -> { for (HomeView.Box b : h.home().boxes) if (b.cells != null) { float[] q = h.home().where(b.shown.get(i).key, b.e.id); return new float[]{q[0] + 100, q[1] + 80}; } return null; }); }
    private float[] mid(HomeActivity h, String t) { return ask(() -> { for (HomeView.Box b : h.home().boxes) if (b.e.t.equals(t)) return new float[]{b.getX() + b.getWidth() / 2f, b.getY() + b.getHeight() / 2f}; return null; }); }
    private float[] cell(HomeActivity h, int x, int y) { return ask(() -> { HomeView v = h.home(); return new float[]{v.getPaddingLeft() + (x + .5f) * v.stepX(), v.getPaddingTop() + (y + .5f) * v.stepY()}; }); }
    private View stage(EditorActivity e) { return ((View) find(e.getWindow().getDecorView(), HomeView.class).getParent()); }
    private String els(EditorActivity e) { waitForIdleSync(); return line(((HomeView) find(e.getWindow().getDecorView(), HomeView.class)).els()); }
    private float[] in(EditorActivity e, String t) { return ask(() -> { HomeView v = (HomeView) find(e.getWindow().getDecorView(), HomeView.class); int[] o = new int[2]; stage(e).getLocationInWindow(o); for (HomeView.Box b : v.boxes) if (b.e.t.equals(t)) return new float[]{o[0] + v.getX() + (b.getX() + b.getWidth() / 2f) * v.getScaleX(), o[1] + v.getY() + (b.getY() + b.getHeight() / 2f) * v.getScaleY()}; return null; }); }
    private void ev(Activity h, int k, float x, float y) { runOnMainSync(() -> { MotionEvent e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), k, x, y, 0); h.dispatchTouchEvent(e); e.recycle(); }); }
    private void path(Activity h, float[] a, float[] b, String shot) throws Exception { for (int i = 1; i <= 12; i++) { ev(h, MotionEvent.ACTION_MOVE, a[0] + (b[0] - a[0]) * i / 12, a[1] + (b[1] - a[1]) * i / 12); Thread.sleep(25); } Thread.sleep(300); if (shot != null) runOnMainSync(() -> save(shot, h.getWindow().getDecorView())); ev(h, MotionEvent.ACTION_UP, b[0], b[1]); Thread.sleep(450); }
    private void drag(Activity h, float[] a, float[] b, String shot) throws Exception { t0 = SystemClock.uptimeMillis(); ev(h, MotionEvent.ACTION_DOWN, a[0], a[1]); Thread.sleep(700); path(h, a, b, shot); }
    private void touch(Activity h, float[] a, float[] b, String shot) throws Exception { t0 = SystemClock.uptimeMillis(); ev(h, MotionEvent.ACTION_DOWN, a[0], a[1]); path(h, a, b, shot); }
    private void tap(Activity h, float[] a) throws Exception { t0 = SystemClock.uptimeMillis(); ev(h, MotionEvent.ACTION_DOWN, a[0], a[1]); ev(h, MotionEvent.ACTION_UP, a[0], a[1]); Thread.sleep(400); }
    private void grip(EditorActivity e, String t, int dx, int dy) throws Exception {
        float[] q = ask(() -> { HomeView v = (HomeView) find(e.getWindow().getDecorView(), HomeView.class); int[] o = new int[2]; stage(e).getLocationInWindow(o); for (HomeView.Box b : v.boxes) if (b.e.t.equals(t)) return new float[]{o[0] + v.getX() + (b.getX() + b.getWidth()) * v.getScaleX() + 8, o[1] + v.getY() + (b.getY() + b.getHeight()) * v.getScaleY() + 8, v.stepX() * v.getScaleX(), v.stepY() * v.getScaleY()}; return null; });
        touch(e, q, new float[]{q[0] + dx * q[2], q[1] + dy * q[3]}, null);
    }
}
