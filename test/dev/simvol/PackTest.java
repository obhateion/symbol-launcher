package dev.simvol;

import android.app.Instrumentation;
import android.content.*;
import android.os.Bundle;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Theme file: round trip, missing files, name clashes, and bad input. Works on separate test settings only. */
public final class PackTest extends Instrumentation {
    private final StringBuilder log = new StringBuilder("\n"); private Context c; private Apps a;
    @Override public void onCreate(Bundle b) { start(); }
    private void ok(String n, boolean b) { log.append(b ? "ok   " : "FAIL ").append(n).append('\n'); }
    private static Map<String, Object> state(Prefs p) { Map<String, Object> m = new TreeMap<>(p.sp.getAll()); m.remove("rev"); m.remove("v3"); m.values().removeIf(v -> "".equals(v)); return m; }
    private Pack read(byte[] b) throws IOException { return Pack.read(c, new ByteArrayInputStream(b)); }
    private boolean bad(byte[] b) { try { read(b); return false; } catch (IOException e) { return true; } }
    private static byte[] zip(Object... x) throws IOException { ByteArrayOutputStream o = new ByteArrayOutputStream(); try (ZipOutputStream z = new ZipOutputStream(o)) { for (int i = 0; i < x.length; i += 2) { z.putNextEntry(new ZipEntry((String) x[i])); z.write(x[i + 1] instanceof byte[] ? (byte[]) x[i + 1] : x[i + 1].toString().getBytes()); z.closeEntry(); } } return o.toByteArray(); }
    @Override public void onStart() {
        Bundle r = new Bundle(); c = getTargetContext(); List<File> mine = new ArrayList<>(); File keep = Pack.before(c); boolean had = keep.isFile();
        try {
            if (had) throw new IllegalStateException("a real backup theme exists, not touching it");
            Prefs.name = "test"; c.deleteSharedPreferences("test"); Prefs p = new Prefs(c); p.sp.edit().putBoolean("themed", true).commit(); runOnMainSync(() -> a = Apps.get(c)); for (int i = 0; i < 60 && a.all.isEmpty(); i++) Thread.sleep(250);
            File fd = Prefs.fontDir(c); fd.mkdirs(); File f = new File(fd, "zz test.ttf"), f2 = new File(fd, "zz test 2.ttf"), pic = ArtView.picture(c, "zztest"); mine.addAll(Arrays.asList(f, f2, pic, ArtView.picture(c, "zztestx1")));
            for (File x : mine) if (x.exists()) throw new IllegalStateException("exists " + x);
            byte[] font; try (InputStream i = c.getAssets().open("fonts/more/Anton.ttf")) { font = i.readAllBytes(); } try (OutputStream o = new FileOutputStream(f)) { o.write(font); } try (DataOutputStream o = new DataOutputStream(new FileOutputStream(pic))) { o.writeInt(10); o.writeInt(10); o.write(new byte[100]); }
            List<String> d = a.defaults(); p.mode(0); List<El> l = El.preset("Terminal", d); l.get(0).o.put("face", 4); l.get(0).s.put("fontFile", "zz test.ttf"); for (El e : l) if (e.t.equals("art")) { e.o.put("artSrc", 3); e.s.put("artPic", "zztest"); } p.els(l); p.set("bg", 0xFF0E1A2B); p.set("gap", 14); El dr = p.drawer(); dr.o.put("cols", 5); p.drawer(dr);
            p.mode(1); p.els(El.preset("Mix", d)); p.str2("fontFile", "zz test.ttf"); p.set("font", 3); p.accent(0xFF8DB8FF); p.strength(5); p.uses("list", false); p.column(1, "Ночь"); Prefs.lock(c).els(El.preset("Dials", new ArrayList<>()));
            Map<String, Object> was = state(p); ByteArrayOutputStream full = new ByteArrayOutputStream(), bare = new ByteArrayOutputStream(); Pack.write(c, full, true); Pack.write(c, bare, false); log.append("size ").append(full.size()).append(", without apps ").append(bare.size()).append('\n');
            for (String k : new String[]{"0.els", "1.els"}) { ByteArrayInputStream in = new ByteArrayInputStream(bare.toByteArray()); ZipInputStream z = new ZipInputStream(in); z.getNextEntry(); String t = new String(z.readAllBytes()); boolean none = true; for (String key : d) none &= !t.contains(key.split("/")[0]); ok("no app names in the file without apps", none); break; }
            f.delete(); pic.delete(); c.getSharedPreferences("test", 0).edit().clear().putBoolean("v3", true).putInt("mode", 1).commit(); Map<String, Object> blank = state(new Prefs(c));
            Pack q = read(full.toByteArray()); ok("counts", q.screens == 3 && q.fonts() == 1 && q.pictures() == 1 && q.apps); ok("reading changes nothing", state(new Prefs(c)).equals(blank) && !f.exists());
            q.apply(c); Map<String, Object> now = state(new Prefs(c)); now.remove("themed"); was.remove("themed"); boolean eq = true; for (String k : was.keySet()) if (!was.get(k).equals(now.get(k))) { eq = false; log.append("  differs ").append(k).append(": ").append(was.get(k)).append(" -> ").append(now.get(k)).append('\n'); } ok("everything came back", eq); ok("font and picture files came back", f.isFile() && pic.isFile() && Prefs.fontFile(c, "zz test.ttf") != null);
            Pack.back(c); Map<String, Object> undone = state(new Prefs(c)); ok("going back", !undone.containsKey("0.els") && !undone.containsKey("2.els") && !Pack.before(c).exists());
            try (InputStream i = c.getAssets().open("fonts/more/Bungee.ttf"); OutputStream o = new FileOutputStream(f)) { o.write(i.readAllBytes()); } long other = f.length(); q = read(full.toByteArray()); q.apply(c); ok("user's font with the same name is kept", f.length() == other && f2.isFile() && new Prefs(c).sp.getString("1.fontFile", "").equals("zz test 2.ttf") && new Prefs(c).sp.getString("0.els", "").contains("zz test 2.ttf")); Pack.back(c);
            q = read(bare.toByteArray()); q.apply(c); Prefs z = new Prefs(c); int n = 0, w = 0; for (El e : z.els()) n += e.apps.size(); for (El e : El.preset("Mix", d)) w += e.apps.size(); ok("own apps fill the places: " + n + " of " + w, n > 0 && n <= w); Pack.back(c);
            String good = "{\"symbol\":4,\"modes\":{}}"; ok("not a zip", bad("hello".getBytes())); ok("zip without theme", bad(zip("a.txt", "x"))); ok("broken json", bad(zip("theme.json", "{"))); ok("other version", bad(zip("theme.json", "{\"symbol\":9,\"modes\":{}}")));
            q = read(zip("theme.json", good, "fonts/a/b.ttf", font, "fonts/no.ttf", "not a font", "pictures/abc", "short")); ok("bad names and files are skipped", q.fonts() == 0 && q.pictures() == 0 && !new File(c.getFilesDir(), "evil.ttf").exists()); ok("path outside the folder is refused", bad(zip("theme.json", good, "fonts/../../evil.ttf", font))); ok("too big", bad(zip("theme.json", "\"" + new String(new char[2_100_000]).replace('\0', 'a') + "\"")));
            read(zip("theme.json", "{\"symbol\":4,\"mode\":1,\"level\":99,\"modes\":{\"1\":{\"gap\":9999,\"els\":[{\"t\":\"clock\",\"x\":-5,\"y\":99,\"w\":4,\"h\":2},{\"t\":\"nope\"}]}}}")).apply(c); z = new Prefs(c); ok("wild values are limited", z.strength() == 5 && z.sp.getInt("1.gap", 0) == 24 && z.els().isEmpty()); Pack.back(c);
        } catch (Throwable t) { r.putString("error", android.util.Log.getStackTraceString(t)); }
        for (File x : mine) x.delete(); if (!had) keep.delete(); c.deleteSharedPreferences("test"); r.putString("log", log.toString()); finish(0, r);
    }
}
