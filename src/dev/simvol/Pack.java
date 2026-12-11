package dev.simvol;

import android.content.*;
import android.graphics.Typeface;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** One file with a whole theme: both home screens, the app list, the lock screen, colours, column names, and the fonts and pictures they use. */
final class Pack {
    private static final int FONT = 30_000_000, ART = 40_008, TEXT = 2_000_000, MAX = 400; private static final long ALL = 600_000_000;
    private static final String[] USE = {"home", "list", "lock", "system"};
    private JSONObject o; private final Map<String, File> fonts = new LinkedHashMap<>(), arts = new LinkedHashMap<>();
    boolean apps; int screens;
    int fonts() { return fonts.size(); } int pictures() { return arts.size(); }

    /** Without apps only their number is written, and the other phone fills the same places with its own. */
    static void write(Context c, OutputStream to, boolean apps) throws IOException, JSONException {
        Prefs p = new Prefs(c); SharedPreferences s = p.sp; Set<String> fonts = new TreeSet<>(), arts = new TreeSet<>(); JSONObject o = new JSONObject(), use = new JSONObject(), modes = new JSONObject(); JSONArray names = new JSONArray();
        for (String u : USE) use.put(u, p.uses(u)); for (int i = 0; i < 4; i++) names.put(s.getString("column." + i, ""));
        for (int m = 0; m < 3; m++) {
            JSONObject q = new JSONObject(); for (String k : Prefs.DEF.keySet()) if (s.contains(m + "." + k)) q.put(k, s.getInt(m + "." + k, 0));
            String f = s.getString(m + ".fontFile", ""); if (!f.isEmpty()) { q.put("fontFile", f); fonts.add(f); }
            for (String k : new String[]{"els", "drawer2"}) {
                String v = s.getString(m + "." + k, null); if (v == null) continue; JSONArray a = new JSONArray(v);
                for (int i = 0; i < a.length(); i++) {
                    JSONObject e = a.getJSONObject(i), t = e.optJSONObject("s"); if (t != null) { if (t.has("fontFile")) fonts.add(t.getString("fontFile")); if (t.has("artPic")) arts.add(t.getString("artPic")); }
                    JSONArray l = e.optJSONArray("apps"); if (!apps && l != null) { e.remove("apps"); e.put("n", l.length()); }
                }
                q.put(k, a);
            }
            modes.put("" + m, q);
        }
        o.put("symbol", 4).put("mode", p.mode()).put("accent", p.accent0()).put("level", p.strength()).put("use", use).put("columns", names).put("apps", apps).put("modes", modes);
        try (ZipOutputStream z = new ZipOutputStream(new BufferedOutputStream(to))) {
            z.putNextEntry(new ZipEntry("theme.json")); z.write(o.toString().getBytes("UTF-8")); z.closeEntry();
            for (String f : fonts) if (!f.startsWith("*") && !f.contains("/")) put(z, "fonts/" + f, new File(Prefs.fontDir(c), f));
            for (String a : arts) put(z, "pictures/" + a, ArtView.picture(c, a));
        }
    }
    private static void put(ZipOutputStream z, String n, File f) throws IOException { if (!f.isFile()) return; z.putNextEntry(new ZipEntry(n)); z.write(java.nio.file.Files.readAllBytes(f.toPath())); z.closeEntry(); }

    /** Reads and checks a file from anywhere. Nothing is changed until apply(). */
    static Pack read(Context c, InputStream from) throws IOException {
        Pack p = new Pack(); File dir = new File(c.getCacheDir(), "pack"); dir.mkdirs(); File[] old = dir.listFiles(); if (old != null) for (File f : old) f.delete(); int n = 0; long all = 0;
        try (ZipInputStream z = new ZipInputStream(new BufferedInputStream(from))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                if (++n > MAX) throw new IOException("too many files"); String k = e.getName(); int cut = k.indexOf('/'); String name = k.substring(cut + 1);
                if (k.equals("theme.json")) { ByteArrayOutputStream b = new ByteArrayOutputStream(); copy(z, b, TEXT); p.o = new JSONObject(b.toString("UTF-8")); }
                else if (k.startsWith("fonts/") && name.equals(clean(name)) && !name.isEmpty()) { File f = new File(dir, "f" + n); try (OutputStream t = new FileOutputStream(f)) { copy(z, t, FONT); } all += f.length(); if (all > ALL) throw new IOException("too big"); if (font(f)) p.fonts.put(name, f); else f.delete(); }
                else if (k.startsWith("pictures/") && name.matches("[0-9a-z]{1,20}")) { File f = new File(dir, "p" + n); try (OutputStream t = new FileOutputStream(f)) { copy(z, t, ART); } if (picture(f)) p.arts.put(name, f); }
            }
        } catch (JSONException | IllegalArgumentException e) { throw new IOException(e); }
        if (p.o == null || p.o.optInt("symbol") != 4 || p.o.optJSONObject("modes") == null) throw new IOException("not a theme");
        p.apps = p.o.optBoolean("apps"); for (int m = 0; m < 3; m++) { JSONObject q = p.o.optJSONObject("modes").optJSONObject("" + m); if (q != null && q.has("els")) p.screens++; }
        return p;
    }
    static String clean(String n) { n = n.replaceAll("[^\\p{L}\\p{N} ._-]", "_"); if (n.startsWith(".")) n = "_" + n; return n.length() > 80 ? n.substring(n.length() - 80) : n; }
    private static void copy(InputStream in, OutputStream out, int max) throws IOException { byte[] b = new byte[65536]; int k; long n = 0; while ((k = in.read(b)) > 0) { if ((n += k) > max) throw new IOException("too big"); out.write(b, 0, k); } }
    private static boolean font(File f) { try { return new android.graphics.fonts.Font.Builder(f).build() != null && new Typeface.Builder(f).build() != null; } catch (IOException | RuntimeException e) { return false; } }
    private static boolean picture(File f) throws IOException { try (DataInputStream d = new DataInputStream(new FileInputStream(f))) { int w = d.readInt(), h = d.readInt(); return w > 0 && h > 0 && w <= 200 && h <= 200 && f.length() == 8L + w * h; } catch (EOFException e) { return false; } }

    /** Puts the theme in place of both home screens and the lock screen. The theme before it is kept, see back(). */
    void apply(Context c) throws IOException, JSONException {
        keep(c); put(c);
    }
    /** Remembers the theme of this moment for "Go back to the previous theme". */
    static void keep(Context c) throws IOException, JSONException { File f = new File(c.getFilesDir(), "before.new"); try (OutputStream t = new FileOutputStream(f)) { write(c, t, true); } if (!f.renameTo(before(c))) throw new IOException("can't write the previous theme"); }
    static File before(Context c) { return new File(c.getFilesDir(), "before.symbol"); }
    static void back(Context c) throws IOException, JSONException { Pack p; try (InputStream i = new FileInputStream(before(c))) { p = read(c, i); } p.put(c); before(c).delete(); }

    private void put(Context c) throws IOException, JSONException {
        Map<String, String> fn = new HashMap<>(), an = new HashMap<>(); File fd = Prefs.fontDir(c); fd.mkdirs();
        // Same name, other content: keep the user's file and give the new one another name.
        for (Map.Entry<String, File> f : fonts.entrySet()) { String n = f.getKey(); File t = new File(fd, n); for (int i = 2; t.isFile() && !same(t, f.getValue()); i++) { int d = f.getKey().lastIndexOf('.'); n = d < 0 ? f.getKey() + " " + i : f.getKey().substring(0, d) + " " + i + f.getKey().substring(d); t = new File(fd, n); } if (!t.isFile()) move(f.getValue(), t); Prefs.forgetFont(n); fn.put(f.getKey(), n); }
        for (Map.Entry<String, File> f : arts.entrySet()) { String n = f.getKey(); for (int i = 1; ArtView.picture(c, n).isFile() && !same(ArtView.picture(c, n), f.getValue()); i++) n = f.getKey() + "x" + i; File t = ArtView.picture(c, n); if (!t.isFile()) move(f.getValue(), t); an.put(f.getKey(), n); }
        Prefs p = new Prefs(c); SharedPreferences.Editor e = p.sp.edit(); List<String> own = apps ? new ArrayList<>() : Apps.get(c).defaults();
        e.putInt("mode", o.optInt("mode") == Prefs.TERM ? Prefs.TERM : Prefs.NORM).putInt("accent", o.optInt("accent", Prefs.ACCENT) | 0xFF000000).putInt("level", Math.max(1, Math.min(5, o.optInt("level", 3))));
        JSONObject use = o.optJSONObject("use"); for (String u : USE) e.putBoolean("use." + u, use == null || use.optBoolean(u, true));
        JSONArray names = o.optJSONArray("columns"); for (int i = 0; i < 4; i++) { String v = names == null ? "" : names.optString(i).trim(); e.putString("column." + i, v.substring(0, Math.min(24, v.length()))); }
        for (int m = 0; m < 3; m++) {
            JSONObject q = o.getJSONObject("modes").optJSONObject("" + m); if (q == null) q = new JSONObject();
            for (String k : Prefs.DEF.keySet()) if (!q.has(k)) e.remove(m + "." + k); else e.putInt(m + "." + k, k.equals("bg") ? q.getInt(k) | 0xFF000000 : Prefs.clamp(k, q.getInt(k)));
            String f = q.optString("fontFile"); if (f.isEmpty()) e.remove(m + ".fontFile"); else e.putString(m + ".fontFile", fn.getOrDefault(f, f));
            e.remove(m + ".els").remove(m + ".drawer2"); int at = 0;
            for (String k : new String[]{"els", "drawer2"}) {
                JSONArray a = q.optJSONArray(k); if (a == null) continue;
                for (int i = 0; i < a.length(); i++) {
                    JSONObject x = a.getJSONObject(i), t = x.optJSONObject("s"); if (t != null) { if (t.has("fontFile")) t.put("fontFile", fn.getOrDefault(t.getString("fontFile"), t.getString("fontFile"))); if (t.has("artPic")) t.put("artPic", an.getOrDefault(t.getString("artPic"), t.getString("artPic"))); }
                    if (x.has("n") && !x.has("apps")) { JSONArray l = new JSONArray(); int n = x.optInt("n"); for (int j = 0; j < n && at < own.size(); j++) l.put(own.get(at++)); x.put("apps", l); }
                }
                if (k.equals("drawer2")) { if (a.length() > 0) e.putString(m + "." + k, El.join(Collections.singletonList(El.drawer(a.toString())))); } else e.putString(m + "." + k, El.join(El.parse(a.toString())));
            }
        }
        e.putInt("rev", p.rev() + 1).commit();
    }
    private static boolean same(File a, File b) throws IOException { return a.length() == b.length() && Arrays.equals(java.nio.file.Files.readAllBytes(a.toPath()), java.nio.file.Files.readAllBytes(b.toPath())); }
    private static void move(File a, File b) throws IOException { File t = new File(b.getParentFile(), ".new"); java.nio.file.Files.copy(a.toPath(), t.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); if (!t.renameTo(b)) throw new IOException("can't write " + b.getName()); }
}
