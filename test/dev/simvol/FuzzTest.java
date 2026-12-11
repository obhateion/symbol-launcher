package dev.simvol;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.lang.reflect.Field;
import java.util.*;

/** Random screens, moves and settings. Nothing may crash, overlap or get lost. */
public final class FuzzTest extends Instrumentation {
    private final StringBuilder log = new StringBuilder("\n"); private Context c; private int bad; private final Map<String, Integer> seen = new TreeMap<>();
    @Override public void onCreate(Bundle b) { start(); }
    private void fail(String s) { bad++; Integer n = seen.get(s); seen.put(s, n == null ? 1 : n + 1); }
    private static String at(Throwable t) { StackTraceElement f = null; for (StackTraceElement e : t.getStackTrace()) if (f == null && e.getClassName().startsWith("dev.simvol") && !e.getClassName().contains("Fuzz")) f = e; return t + " at " + f; }
    @SuppressWarnings("unchecked") private static Map<String, Map<String, Integer>> defs() throws Exception { Field f = El.class.getDeclaredField("DEF"); f.setAccessible(true); return (Map<String, Map<String, Integer>>) f.get(null); }
    private static void wild(El e, Random r, Map<String, Integer> keys) { for (String k : keys.keySet()) if (r.nextInt(3) == 0) { int[] g = Prefs.range(k); e.o.put(k, k.equals("color") ? r.nextInt() | 0xFF000000 : r.nextInt(4) == 0 ? r.nextBoolean() ? g[0] : g[1] : g[0] + r.nextInt(g[1] - g[0] + 1)); } String[] t = {"", "\n\n\n", "A", "x\ty\n", "Привет, мир", "0123456789012345678901234567890123456789", "😀😀"}; for (String k : new String[]{"artText", "artPaste", "artOwn"}) if (r.nextInt(4) == 0) e.s.put(k, t[r.nextInt(t.length)]); if (r.nextInt(5) == 0) e.s.put("fontFile", r.nextBoolean() ? "*Doto" : "gone.ttf"); if (r.nextInt(5) == 0) e.s.put("artPic", "gone"); }
    private String sound(List<El> l) { for (int i = 0; i < l.size(); i++) { El a = l.get(i); if (a.x < 0 || a.y < 0 || a.w < 1 || a.h < 1 || a.x + a.w > 4 || a.y + a.h > 10) return "outside the grid: " + a.t; for (int j = 0; j < i; j++) if (El.hits(a, l.get(j))) return "overlap"; } return null; }
    @Override public void onStart() {
        Bundle res = new Bundle(); c = new ContextThemeWrapper(getTargetContext(), R.style.App);
        try {
            Prefs.name = "test"; c.deleteSharedPreferences("test"); Prefs p = new Prefs(c); Apps[] a = new Apps[1]; runOnMainSync(() -> a[0] = Apps.get(c)); for (int i = 0; i < 60 && a[0].all.isEmpty(); i++) Thread.sleep(250); List<String> d = a[0].defaults(), all = new ArrayList<>(); for (Apps.App x : a[0].all) all.add(x.key); all.add("gone.app/.Main"); Map<String, Map<String, Integer>> defs = defs();
            long t0 = SystemClock.uptimeMillis(); int moves = 0, refused = 0, screens = 0; Random r = new Random(20261211);
            // Moving and resizing
            for (int n = 0; n < 3000; n++) {
                List<String> some = new ArrayList<>(all); Collections.shuffle(some, r); some = some.subList(0, r.nextInt(some.size())); List<El> l = r.nextInt(3) == 0 ? El.preset(El.PRESETS[r.nextInt(El.PRESETS.length)], some) : El.random(some, some.size() / 4 + 1, r); String s = sound(l); if (s != null) fail("new screen: " + s);
                for (int m = 0; m < 12 && !l.isEmpty(); m++) { El was = l.get(r.nextInt(l.size())), e = was.copy(); if (r.nextBoolean()) { e.x = r.nextInt(5 - e.w); e.y = r.nextInt(11 - e.h); } else { e.w = 1 + r.nextInt(4 - e.x); e.h = 1 + r.nextInt(10 - e.y); } List<El> q = El.settle(l, e, was); moves++; if (q == null) { refused++; continue; } s = sound(q); if (s != null) fail("move: " + s); if (q.size() != l.size()) fail("move: lost an element"); l = q; }
                List<El> back = El.parse(El.join(l)); if (!El.join(back).equals(El.join(l))) fail("save and read differ");
                if (!some.isEmpty()) { String key = some.get(0); int from = -1; for (El e : l) if (e.apps.contains(key)) from = e.id; El to = r.nextBoolean() || l.isEmpty() ? null : l.get(r.nextInt(l.size())); HomeView.Hit h = to == null ? null : to.t.equals("app") || to.t.equals("apps") ? new HomeView.Hit(to.id, 0, to.apps.isEmpty() ? null : to.apps.get(0), -1, -1) : null; HomeView.place(l, p, key, from, h); s = sound(l); if (s != null) fail("drop: " + s); Set<String> u = new HashSet<>(); for (El e : l) if (new HashSet<>(e.apps).size() != e.apps.size()) fail("drop: the same app twice in a group"); }
            }
            log.append("moves ").append(moves).append(", no room ").append(refused).append(", ").append(SystemClock.uptimeMillis() - t0).append(" ms\n"); t0 = SystemClock.uptimeMillis();
            // Nothing on a lock screen may lie under the phone's own padlock
            for (String n : El.LOCKS) for (El e : El.preset(n, new ArrayList<>())) if (e.y + e.h > El.PADLOCK) fail("lock style under the padlock: " + n);
            int low = 0; for (int n = 0; n < 5000; n++) { List<El> l = El.random(new ArrayList<>(), 0, r); l.removeIf(x -> !El.PASSIVE.contains(x.t)); int was = l.size(); El.above(l); String s = sound(l); if (s != null) fail("lock dice: " + s); if (l.size() != was) fail("lock dice: lost an element"); for (El e : l) { if (e.w < e.minW()) fail("lock dice: too narrow"); if (e.y + e.h > El.PADLOCK) { low++; break; } } } if (low > 0) fail("lock dice under the padlock, times " + low);
            // Drawing with any settings
            int[][] sizes = {{1080, 2340}, {720, 1280}, {1440, 3120}, {2340, 1080}, {300, 300}}; Bitmap b = Bitmap.createBitmap(400, 400, Bitmap.Config.ARGB_8888);
            for (int n = 0; n < 900; n++) {
                SharedPreferences.Editor e = p.sp.edit(); for (String k : Prefs.DEF.keySet()) if (!k.equals("bg")) { int[] g = Prefs.range(k); e.putInt("1." + k, g[0] + r.nextInt(g[1] - g[0] + 1)); } e.putInt("1.bg", r.nextInt() | 0xFF000000).putInt("accent", r.nextInt() | 0xFF000000).putInt("level", 1 + r.nextInt(5)).commit();
                List<String> some = new ArrayList<>(all); Collections.shuffle(some, r); some = some.subList(0, r.nextInt(Math.min(40, some.size()))); List<El> l = El.random(some, some.size() / 4 + 1, r); for (String k : new String[]{"folder", "widget", "folder"}) if (r.nextInt(3) > 0) { El x = El.make(k); x.w = 1 + r.nextInt(4); x.h = 1 + r.nextInt(4); x.apps = new ArrayList<>(some); x.s.put("folderName", r.nextBoolean() ? "" : "Очень длинное имя папки для проверки"); x.s.put("widgetId", r.nextBoolean() ? "7" : "x"); List<El> w = El.with(new ArrayList<>(l), Collections.singletonList(x)); if (w != null) l = w; if (sound(l) != null) fail("with: " + sound(l)); } for (El x : l) wild(x, r, defs.get(x.t)); int[] z = sizes[n % sizes.length]; String[] json = {El.join(l)}; screens++;
                runOnMainSync(() -> { try { List<El> read = El.parse(json[0]); HomeView h = new HomeView(c, p, a[0], read, null); h.bars(r.nextInt(120), r.nextInt(120)); h.measure(View.MeasureSpec.makeMeasureSpec(z[0], View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(z[1], View.MeasureSpec.EXACTLY)); h.layout(0, 0, z[0], z[1]); for (HomeView.Box k : h.boxes) if (k.getWidth() > z[0] || k.getHeight() > z[1]) fail("element larger than the screen " + z[0] + "x" + z[1]); h.now(); Canvas g = new Canvas(b); g.scale(400f / z[0], 400f / z[1]); for (int i = 0; i < 3; i++) { h.frame(); h.draw(g); } for (int i = 0; i < 20; i++) h.hit(r.nextInt(z[0]), r.nextInt(z[1]), "x", -1); for (HomeView.Box k : h.boxes) h.remake(read, k.e.id); } catch (Throwable t) { fail(at(t)); } });
                if (n % 3 == 0) runOnMainSync(() -> { try { List<Prefs.Sec> q = new ArrayList<>(); for (int i = r.nextInt(5); i > 0; i--) { Prefs.Sec x = new Prefs.Sec("S" + i); x.shut = r.nextBoolean(); x.apps.addAll(all.subList(0, r.nextInt(all.size()))); q.add(x); } p.sections(q); El k = El.drawer(null); wild(k, r, defs.get("drawer")); p.drawer(k); Drawer w = new Drawer(c, p, a[0], null, null); w.bars(60, 60); w.measure(View.MeasureSpec.makeMeasureSpec(z[0], View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(z[1], View.MeasureSpec.EXACTLY)); w.layout(0, 0, z[0], z[1]); Canvas g = new Canvas(b); g.scale(400f / z[0], 400f / z[1]); w.draw(g); w.filter("а"); w.filter("se"); } catch (Throwable t) { fail("list: " + at(t)); } });
            }
            log.append("screens drawn ").append(screens).append(", ").append(SystemClock.uptimeMillis() - t0).append(" ms\n"); t0 = SystemClock.uptimeMillis(); int read = 0;
            // Broken theme codes
            p.els(El.preset("Mix", d)); String good = p.export();
            for (int n = 0; n < 4000; n++) { StringBuilder s = new StringBuilder(good); for (int k = 0; k < 1 + r.nextInt(6); k++) { int i = r.nextInt(s.length()); switch (r.nextInt(3)) { case 0: s.deleteCharAt(i); break; case 1: s.setCharAt(i, "{}[],:\"09-".charAt(r.nextInt(10))); break; default: s.insert(i, r.nextInt(99999)); } } try { if (p.load(s.toString())) { read++; List<El> l = p.els(); if (l != null && sound(l) != null) fail("theme code: " + sound(l)); } } catch (Throwable t) { fail("theme code: " + at(t)); } }
            log.append("theme codes 4000, accepted ").append(read).append(", ").append(SystemClock.uptimeMillis() - t0).append(" ms\n");
        } catch (Throwable t) { res.putString("error", android.util.Log.getStackTraceString(t)); }
        for (Map.Entry<String, Integer> e : seen.entrySet()) log.append("FAIL ").append(e.getValue()).append(" x ").append(e.getKey()).append('\n'); if (bad == 0) log.append("ok   nothing broke\n"); c.deleteSharedPreferences("test"); res.putString("log", log.toString()); finish(0, res);
    }
}
