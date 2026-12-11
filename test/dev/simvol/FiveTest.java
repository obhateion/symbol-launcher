package dev.simvol;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import java.io.*;
import java.util.*;

/** What 5.0 brought: folders, widgets of other apps, sections and the Keys sounds. Own settings throughout; the phone's sounds are put back. */
public final class FiveTest extends Instrumentation {
    private final StringBuilder log = new StringBuilder("\n"); private Context c; private Apps a; private static final int W = 1080, H = 2340;
    @Override public void onCreate(Bundle b) { start(); }
    private void ok(String s, boolean b) { log.append(b ? "ok   " : "FAIL ").append(s).append('\n'); }
    private void lay(View v) { v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); v.layout(0, 0, W, H); }
    private void save(String n, View v) { Bitmap b = Bitmap.createBitmap(W / 2, H / 2, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.drawColor(Color.BLACK); g.scale(.5f, .5f); v.draw(g); try (OutputStream o = new FileOutputStream(new File(c.getFilesDir(), "shot-" + n + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } catch (IOException e) { throw new RuntimeException(e); } }
    private Activity open(Class<?> k) throws Exception { Activity x = startActivitySync(new Intent(getTargetContext(), k).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); Thread.sleep(900); return x; }
    private void shot(Activity x, String n) { runOnMainSync(() -> { View v = ((ViewGroup) x.findViewById(android.R.id.content)).getChildAt(0); v.dispatchApplyWindowInsets(new WindowInsets.Builder().setInsets(WindowInsets.Type.systemBars(), Insets.of(0, 80, 0, 50)).setInsetsIgnoringVisibility(WindowInsets.Type.systemBars(), Insets.of(0, 80, 0, 50)).build()); calm(v); for (int i = 0; i < 2; i++) { v.forceLayout(); lay(v); } save(n, v); }); }
    private static void calm(View v) { v.animate().cancel(); v.setAlpha(1); v.setScaleX(v instanceof HomeView ? v.getScaleX() : 1); if (v instanceof ViewGroup && !(v instanceof HomeView)) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) calm(((ViewGroup) v).getChildAt(i)); }
    private static Object field(Object o, String n) throws Exception { java.lang.reflect.Field f = o.getClass().getDeclaredField(n); f.setAccessible(true); return f.get(o); }
    private static void call(Object o, String n, Class<?>[] t, Object... v) { try { java.lang.reflect.Method m = o.getClass().getDeclaredMethod(n, t); m.setAccessible(true); m.invoke(o, v); } catch (ReflectiveOperationException e) { throw new RuntimeException(e.getCause() == null ? e : e.getCause()); } }
    private String sys(String k) { return String.valueOf(Settings.System.getString(c.getContentResolver(), k)); }
    @Override public void onStart() {
        Bundle res = new Bundle(); c = new ContextThemeWrapper(getTargetContext(), R.style.App); int made = 0; String[] keys = {"ringtone", "notification_sound", "alarm_alert", "vibrate_on", "haptic_feedback_intensity", "notification_vibration_intensity", "ring_vibration_intensity"}; Map<String, String> was = new LinkedHashMap<>(); for (String k : keys) was.put(k, sys(k));
        try {
            Prefs.name = "test"; c.deleteSharedPreferences("test"); c.deleteSharedPreferences("setup-test"); Prefs p = new Prefs(c); p.sp.edit().putBoolean("themed", true).putBoolean("toured", true).putInt("accent", 0xFFFF8A3D).commit(); runOnMainSync(() -> a = Apps.get(c)); for (int i = 0; i < 60 && a.all.isEmpty(); i++) Thread.sleep(250);
            List<String> d = a.defaults(), goo = new ArrayList<>(); for (Apps.App x : a.all) if (x.key.startsWith("com.google.") || x.key.startsWith("com.android.chrome")) goo.add(x.key); log.append("Google apps found ").append(goo.size()).append('\n');
            // Folders
            List<El> l = new ArrayList<>(); l.add(new El("clock", 0, 0, 4, 2, "style", 1)); int y = 2; int[][] z = {{1, 1}, {2, 2}, {4, 1}, {4, 2}}; int x0 = 0; for (int[] q : z) { El f = new El("folder", x0, y, q[0], q[1]).with(goo); f.s.put("folderName", "Google"); l.add(f); if (q[0] == 1) { x0 = 2; } else { y += q[1]; x0 = 0; } } l.add(new El("apps", 0, 8, 4, 2).with(d.subList(0, 8))); l.add(new El("app", 1, 2, 1, 1).with(d.subList(0, 1)));
            ok("folders survive saving", El.join(El.parse(El.join(l))).equals(El.join(l)) && El.parse(El.join(l)).size() == l.size());
            List<El> t = El.copy(l); El f0 = t.get(1), ap = t.get(5); String key = ap.apps.get(0); int n0 = f0.apps.size(); int id = HomeView.place(t, p, key, ap.id, new HomeView.Hit(f0.id, 0, null, -1, -1)); ok("dropping an app into a folder", id == f0.id && f0.apps.contains(key) && f0.apps.size() == n0 + (goo.contains(key) ? 0 : 1) && !ap.apps.contains(key));
            id = HomeView.place(t, p, key, f0.id, new HomeView.Hit(0, 0, null, 1, 3)); El one = El.find(t, id); ok("taking it out to a free cell", one != null && one.t.equals("app") && one.i("gridIcon") == 52 && !f0.apps.contains(key)); HomeView.place(t, p, f0.apps.get(0), f0.id, null); ok("removing from a folder", f0.apps.size() == n0 - 1);
            for (int m = 0; m < 2; m++) { p.mode(m); p.els(l); } runOnMainSync(() -> { HomeView h = new HomeView(c, p, a, l, null); h.bars(80, 50); lay(h); save("folders", h); List<El> e0 = new ArrayList<>(l); e0.add(new El("folder", 0, 9, 1, 1)); HomeView h0 = new HomeView(c, p, a, e0, null); h0.bars(80, 50); lay(h0); save("folders-empty", h0); });
            HomeActivity h = (HomeActivity) open(HomeActivity.class); runOnMainSync(() -> h.folder(l.get(1))); Thread.sleep(400); ok("folder opens", field(h, "pop") != null); shot(h, "folder-open"); runOnMainSync(h::onBackPressed); ok("Back closes it", field(h, "pop") == null);
            float[] at = new float[2]; runOnMainSync(() -> { HomeView.Box b = h.home().box(h.home().els().get(1).id); at[0] = b.getX() + b.getWidth() / 2f; at[1] = b.getY() + b.getHeight() / 2f; }); HomeView.Hit[] hit = new HomeView.Hit[1]; runOnMainSync(() -> { View v = h.home(); if (v.getWidth() == 0) lay(v); HomeView.Box b = h.home().box(h.home().els().get(1).id); hit[0] = h.home().hit(b.getX() + b.getWidth() / 2f, b.getY() + b.getHeight() / 2f, "x", -1); h.home().preview(hit[0], "x", -1); h.home().settle(); b.performClick(); }); ok("a folder takes drops and a tap opens it", hit[0] != null && hit[0].el == h.home().els().get(1).id && field(h, "pop") != null); runOnMainSync(h::closeFolder); runOnMainSync(() -> h.folder(new El("folder", 0, 0, 1, 1))); ok("an empty folder opens too", field(h, "pop") != null); shot(h, "folder-empty"); runOnMainSync(h::closeFolder);
            // Widgets
            AppWidgetManager wm = AppWidgetManager.getInstance(c); List<AppWidgetProviderInfo> all = wm.getInstalledProvidersForProfile(android.os.Process.myUserHandle()); AppWidgetProviderInfo use = null; for (AppWidgetProviderInfo i : all) if (use == null && i.configure == null && i.provider.getPackageName().contains("deskclock")) use = i; for (AppWidgetProviderInfo i : all) if (use == null && i.configure == null) use = i; log.append("widgets on this phone ").append(all.size()).append(", trying ").append(use == null ? "none" : use.provider.flattenToShortString()).append('\n');
            EditorActivity e = (EditorActivity) open(EditorActivity.class); runOnMainSync(() -> call(e, "sheet", new Class<?>[]{View.class}, pane(e, "add"))); shot(e, "add"); runOnMainSync(() -> call(e, "sheet", new Class<?>[]{View.class}, pane(e, "widgets"))); shot(e, "widgets"); Thread.sleep(1500); shot(e, "widgets"); runOnMainSync(() -> call(e, "sheet", new Class<?>[]{View.class}, (Object) null));
            runOnMainSync(() -> e.select(e.els().get(2).id)); shot(e, "edit-folder"); runOnMainSync(() -> call(e, "resize", new Class<?>[]{int.class}, 0)); ok("size buttons", e.els().get(2).small()); runOnMainSync(() -> call(e, "resize", new Class<?>[]{int.class}, 2)); ok("and back", e.els().get(2).w == 2 && e.els().get(2).h == 2);
            for (int i = 0; i < 12; i++) runOnMainSync(() -> call(e, "randomize", new Class<?>[0])); int fs = 0; for (El x : e.els()) if (x.t.equals("folder")) fs++; ok("dice keeps all 4 folders, has " + fs, fs == 4);
            if (use != null) {
                AppWidgetProviderInfo u = use; int[] w = new int[1]; runOnMainSync(() -> w[0] = Wid.host(c).allocateAppWidgetId()); made = w[0]; boolean bound = wm.bindAppWidgetIdIfAllowed(made, u.provider); ok("Android lets Symbol show widgets", bound);
                if (bound) {
                    List<El> k = new ArrayList<>(); k.add(new El("date", 0, 0, 4, 1, "style", 2)); El we = new El("widget", 0, 1, 4, 3); we.s.put("widgetId", "" + made); we.s.put("widgetOf", u.provider.flattenToString()); k.add(we); k.add(new El("apps", 0, 6, 4, 2).with(d.subList(0, 8))); p.els(k); ok("widget is recognised", Wid.info(c, we) != null); El other = we.copy(); other.s.put("widgetOf", "some.app/.Widget"); ok("a number from another phone is not trusted", Wid.info(c, other) == null);
                    runOnMainSync(() -> { e.finish(); }); Thread.sleep(700); runOnMainSync(() -> call(h, "rebuild", new Class<?>[0])); HomeView.Box[] b = new HomeView.Box[1]; for (int i = 0; i < 20 && b[0] == null; i++) { Thread.sleep(500); runOnMainSync(() -> { if (h.home() != null) for (HomeView.Box q : h.home().boxes) if (q.e.t.equals("widget")) b[0] = q; }); } log.append("home screen closed by Android: ").append(h.isDestroyed()).append('\n'); ok("a living widget on the home screen", b[0] != null && b[0].main instanceof Wid.Holder); shot(h, "widget");
                    EditorActivity e2 = (EditorActivity) open(EditorActivity.class); runOnMainSync(() -> { for (El q : e2.els()) if (q.t.equals("widget")) e2.select(q.id); }); Thread.sleep(800); shot(e2, "edit-widget"); ok("the editor draws a picture and leaves the widget at home", b[0] != null && ((ViewGroup) b[0].main).getChildCount() == 1); runOnMainSync(e2::finish); Thread.sleep(500);
                }
            }
            // Sections
            p.mode(0); El look = p.drawer(); look.o.put("style", 1); p.drawer(look); List<Prefs.Sec> s = new ArrayList<>(); Prefs.Sec s1 = new Prefs.Sec("Every day"), s2 = new Prefs.Sec("Google"), s3 = new Prefs.Sec("Empty"); s1.apps.addAll(d.subList(0, 3)); s2.apps.addAll(goo); s3.shut = false; Collections.addAll(s, s1, s2, s3); p.sections(s); ok("sections survive saving", p.sections().size() == 3 && p.sections().get(1).apps.equals(goo));
            p.section(goo.get(0), 0); ok("an app stands in one section", p.sections().get(0).apps.contains(goo.get(0)) && !p.sections().get(1).apps.contains(goo.get(0))); p.section(goo.get(0), -1); ok("and can leave it", !p.sections().get(0).apps.contains(goo.get(0)));
            runOnMainSync(() -> { Drawer w = new Drawer(c, p, a, null, null); w.bars(80, 50); lay(w); save("sections", w); ok("list has headings", w.list.getAdapter().getCount() > a.all.size()); w.filter("se"); ok("search shows apps only", w.list.getAdapter().getCount() == a.find("se").size()); });
            Activity da = open(DrawerActivity.class); shot(da, "edit-list"); runOnMainSync(da::finish);
            // Sounds
            boolean ap1 = Sound.apply(c); ok("Keys is set", ap1 && Sound.on(c) && sys("ringtone").contains("external")); for (String k : new String[]{"ringtone", "notification_sound", "alarm_alert"}) try (InputStream i = c.getContentResolver().openInputStream(android.net.Uri.parse(sys(k)))) { ok(k + " can be read, " + i.available() + " bytes", i.available() > 5000); }
            android.media.Ringtone[] rt = new android.media.Ringtone[1]; runOnMainSync(() -> rt[0] = android.media.RingtoneManager.getRingtone(c, android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_RINGTONE))); ok("Android knows it as " + rt[0].getTitle(c), rt[0].getTitle(c).contains("Keys"));
            ok("vibration off", Sound.vibrates(c, false) && !Sound.vibrates(c)); ok("vibration on", Sound.vibrates(c, true) && Sound.vibrates(c)); for (int i = 0; i < 3; i++) ok("strength " + (i + 1), Sound.force(c, i) && Sound.force(c) == i);
            Activity so = open(SoundActivity.class); shot(so, "sound"); runOnMainSync(so::finish);
            Sound.restore(c); Sound.calm(c); boolean same = true; for (String k : keys) if (!was.get(k).equals(sys(k))) { same = false; log.append("  ").append(k).append(": ").append(was.get(k)).append(" -> ").append(sys(k)).append('\n'); } ok("the phone's own sounds and vibration are back exactly", same);
            // Root part: only written out here, looked at from outside
            try (java.util.zip.ZipOutputStream o = new java.util.zip.ZipOutputStream(new FileOutputStream(new File(c.getFilesDir(), "shot-module.zip")))) { Setup.module(o, "com.android.launcher3", 0, true, true); java.lang.reflect.Method m = Setup.class.getDeclaredMethod("sounds", Context.class, java.util.zip.ZipOutputStream.class); m.setAccessible(true); m.invoke(null, c, o); }
            runOnMainSync(h::finish);
        } catch (Throwable t) { res.putString("error", android.util.Log.getStackTraceString(t)); }
        Sound.restore(c); Sound.calm(c); int gone = made; if (gone != 0) runOnMainSync(() -> Wid.delete(c, gone)); for (String k : new String[]{"test", "setup-test"}) c.deleteSharedPreferences(k); res.putString("log", log.toString()); finish(0, res);
    }
    private View pane(EditorActivity e, String n) { try { java.lang.reflect.Method m = EditorActivity.class.getDeclaredMethod(n); m.setAccessible(true); return (View) m.invoke(e); } catch (ReflectiveOperationException x) { throw new RuntimeException(x); } }
}
