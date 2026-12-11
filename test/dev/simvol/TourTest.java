package dev.simvol;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

/** Walks through the tour on separate test settings: every button, the editor, back, and saving. */
public final class TourTest extends Instrumentation {
    private final StringBuilder log = new StringBuilder("\n"); private Context c; private Apps a; private long t0;
    @Override public void onCreate(Bundle b) { start(); }
    private void ok(String n, boolean b) { log.append(b ? "ok   " : "FAIL ").append(n).append('\n'); }
    private View named(View v, String t) { if (v.getVisibility() != View.VISIBLE) return null; if (v instanceof ViewGroup) for (int i = ((ViewGroup) v).getChildCount() - 1; i >= 0; i--) { View r = named(((ViewGroup) v).getChildAt(i), t); if (r != null) return r; } if (v instanceof LinearLayout && v.hasOnClickListeners() && ((LinearLayout) v).getChildAt(0) instanceof TextView && t.contentEquals(((TextView) ((LinearLayout) v).getChildAt(0)).getText())) return v; return v.hasOnClickListeners() && (v instanceof TextView && t.contentEquals(((TextView) v).getText()) || t.contentEquals(String.valueOf(v.getContentDescription()))) ? v : null; }
    private void fix(Activity h) { runOnMainSync(() -> { View v = h.getWindow().getDecorView(); v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1080, 2340); }); }
    private void click(Activity h, String t) throws Exception { runOnMainSync(() -> { View v = named(h.findViewById(android.R.id.content), t); if (v == null) ok("button " + t, false); else v.performClick(); }); Thread.sleep(260); fix(h); }
    private void shot(Activity h, String n) throws Exception { Thread.sleep(350); fix(h); runOnMainSync(() -> { View v = h.getWindow().getDecorView(); Bitmap b = Bitmap.createBitmap(540, 1170, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.drawColor(Color.BLACK); g.scale(.5f, .5f); v.draw(g); try (OutputStream o = new FileOutputStream(new File(c.getFilesDir(), "shot-" + n + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } catch (IOException e) { throw new RuntimeException(e); } }); }
    private <T extends View> T find(View v, Class<T> k) { if (k.isInstance(v)) return k.cast(v); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { T r = find(((ViewGroup) v).getChildAt(i), k); if (r != null) return r; } return null; }
    private void ev(Stage s, int k, float x, float y) { runOnMainSync(() -> { MotionEvent e = MotionEvent.obtain(t0, SystemClock.uptimeMillis(), k, x, y, 0); s.onTouchEvent(e); e.recycle(); }); }
    private void pull(Stage s, float x, float y, float dx, float dy) throws Exception { t0 = SystemClock.uptimeMillis(); ev(s, 0, x, y); for (int i = 1; i <= 8; i++) { ev(s, 2, x + dx * i / 8, y + dy * i / 8); Thread.sleep(16); } ev(s, 1, x + dx, y + dy); Thread.sleep(250); }
    private float[] box(Stage s, String t, boolean corner) { HomeView h = s.home; for (HomeView.Box b : h.boxes) if (b.e.t.equals(t)) return new float[]{h.getX() + (b.getX() + (corner ? b.getWidth() : b.getWidth() / 2f)) * h.getScaleX() + (corner ? 8 : 0), h.getY() + (b.getY() + (corner ? b.getHeight() : b.getHeight() / 2f)) * h.getScaleY() + (corner ? 8 : 0), h.stepX() * h.getScaleX(), h.stepY() * h.getScaleY()}; return null; }
    private static Map<String, Object> state(Prefs p) { Map<String, Object> m = new HashMap<>(p.sp.getAll()); m.remove("rev"); m.remove("toured"); return m; }
    private TourActivity open() { return (TourActivity) startActivitySync(new Intent(getTargetContext(), TourActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); }
    @Override public void onStart() {
        Bundle r = new Bundle(); c = getTargetContext(); boolean had = Pack.before(c).isFile(); TourActivity t = null;
        try {
            if (had) throw new IllegalStateException("a real backup theme exists");
            ok("the user's own phone does not get the tour by itself", !TourActivity.due(new Prefs(c)));
            Prefs.name = "test"; c.deleteSharedPreferences("test"); c.deleteSharedPreferences("test-tour"); Prefs p = new Prefs(c); p.sp.edit().putBoolean("themed", true).commit(); runOnMainSync(() -> a = Apps.get(c)); for (int i = 0; i < 60 && a.all.isEmpty(); i++) Thread.sleep(250);
            ok("a new phone gets the tour", TourActivity.due(p)); p.accent(0xFFFF8A3D); Map<String, Object> was = state(p);
            t = open(); fix(t); shot(t, "0"); ok("tour is offered once", !TourActivity.due(new Prefs(c))); click(t, "Start");
            for (String m : new String[]{"Standard", "Surprise me", "Roll again", "Roll again", "Terminal"}) click(t, m); ok("the color comes back after the dice", t.p.accent0() == 0xFFFF8A3D); shot(t, "1"); click(t, "Next"); click(t, "Blue"); for (int i = 1; i <= 5; i++) click(t, "" + i); click(t, "Orange"); click(t, "3"); shot(t, "2"); click(t, "Next");
            for (String m : new String[]{"Geist", "Geist Mono", "Doto", "Anton", "ASCII", "Orbitron"}) click(t, m); shot(t, "3"); El k = null; for (El e : t.els()) if (e.t.equals("clock")) k = e; ok("clock font", k != null && k.i("face") == 4 && "*Orbitron".equals(k.s.get("fontFile"))); click(t, "Next");
            for (String m : new String[]{"None", "Torus", "Scope", "Wave"}) click(t, m); shot(t, "4"); int n = 0; for (El e : t.els()) if (e.t.equals("art")) n++; ok("one art", n == 1); click(t, "Next");
            Stage s = find(t.getWindow().getDecorView(), Stage.class); String before = El.join(t.els()); float[] q = box(s, "art", false); pull(s, q[0], q[1], 0, q[3] * 1.05f); ok("drag moves the art", !El.join(t.els()).equals(before)); before = El.join(t.els()); Stage s2 = find(t.getWindow().getDecorView(), Stage.class); ok("the editor stays in place", s == s2); q = box(s, "art", true); pull(s, q[0], q[1], -q[2] * 2, 0); ok("the handle resizes it", !El.join(t.els()).equals(before)); shot(t, "5"); int done = 0; String all = words(t.getWindow().getDecorView()); for (int i = all.indexOf("|Done"); i >= 0; i = all.indexOf("|Done", i + 1)) done++; ok("both tasks ticked", done == 2); click(t, "Next");
            for (String m : new String[]{"Grid", "Columns", "List"}) { click(t, m); } shot(t, "6"); click(t, "Next"); if (Build.VERSION.SDK_INT >= 34) { for (String m : new String[]{"Big clock", "Dials", "Art only", "Clock over art"}) click(t, m); shot(t, "7"); click(t, "Next"); } if (Power.mayTheme(c)) { click(t, "Color the whole phone"); click(t, "Color the whole phone"); shot(t, "8"); click(t, "Next"); } shot(t, "9");
            ok("the real screens did not change during the tour", state(new Prefs(c)).equals(was)); TourActivity f = t; runOnMainSync(f::onBackPressed); Thread.sleep(200); ok("back works", t.step() == TourActivity.SYSTEM || t.step() == TourActivity.LOCK); runOnMainSync(() -> f.go(1));
            boolean saved = t.commit(); Prefs z = new Prefs(c); ok("finish saves", saved && z.mode() == 0 && El.join(z.els()).equals(El.join(t.els())) && z.drawer().i("style") == 1); ok("no backup on a new phone", !Pack.before(c).exists()); ok("finishing again changes nothing", !t.commit()); t.finish(); Thread.sleep(400);
            z.sp.edit().putString("column.1", "Keep").commit(); was = state(z); t = open(); fix(t); click(t, "Start"); for (int i = 0; i < 8; i++) if (t.step() != TourActivity.READY) click(t, "Next"); for (String x : state(new Prefs(c)).keySet()) if (!was.containsKey(x)) log.append("  new key ").append(x).append('\n'); t.commit(); Map<String, Object> now = state(new Prefs(c)); boolean same = true; for (String x : was.keySet()) if (!was.get(x).equals(now.get(x))) { same = false; log.append("  differs ").append(x).append('\n'); } ok("just pressing Next keeps an existing phone as it is", same); t.finish(); Thread.sleep(300);
            t = open(); fix(t); click(t, "Start"); click(t, "Surprise me"); t.commit(); ok("an existing phone gets a way back", Pack.before(c).exists()); Pack.back(c); ok("and it works", El.join(new Prefs(c).els()).equals(was.get("0.els"))); t.finish(); Thread.sleep(300);
            EditorActivity e = (EditorActivity) startActivitySync(new Intent(getTargetContext(), EditorActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); Thread.sleep(400); fix(e); Stage es = find(e.getWindow().getDecorView(), Stage.class); String eb = El.join(e.els()); q = box(es, "find", false); pull(es, q[0], q[1], 0, -q[3]); fix(e); ok("the normal editor still drags", !El.join(e.els()).equals(eb)); eb = El.join(e.els()); float[] q2 = box(es, "find", false); t0 = SystemClock.uptimeMillis(); ev(es, 0, q2[0], q2[1]); ev(es, 1, q2[0], q2[1]); Thread.sleep(200); fix(e); ok("and selects", e.sel() != 0); q = box(es, "find", true); pull(es, q[0], q[1], -q[2], 0); fix(e); ok("and resizes", !El.join(e.els()).equals(eb)); shot(e, "editor"); e.finish();
        } catch (Throwable x) { r.putString("error", android.util.Log.getStackTraceString(x)); if (t != null) t.finish(); }
        if (!had) Pack.before(c).delete(); c.deleteSharedPreferences("test"); c.deleteSharedPreferences("test-tour"); Early.open(c).deleteSharedPreferences("test"); r.putString("log", log.toString()); finish(0, r);
    }
    private String words(View v) { if (v instanceof TextView) return "|" + ((TextView) v).getText(); StringBuilder b = new StringBuilder(); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) b.append(words(((ViewGroup) v).getChildAt(i))); return b.toString(); }
}
