package dev.simvol;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import java.util.*;
import org.json.*;

/** Settings. Each mode (0 Terminal, 1 Standard) keeps its own screen and look; the accent is shared. scope(el) reads an element's own settings first. */
final class Prefs {
    static final int TERM = 0, NORM = 1, LOCK = 2, ACCENT = 0xFFFF5A4F;
    static final String[] TEXTS = {"artText", "artPaste", "artOwn", "artPic", "fontFile", "folderName", "widgetId", "widgetOf"};
    static final LinkedHashMap<String, int[]> DEF = new LinkedHashMap<>();
    static {
        d("icons", 1, 1); d("iconRound", 50, 36); d("font", 1, 0); d("bar", 0, 0); d("side", 20, 20); d("gap", 10, 10);
        d("wall", 0, 0); d("dim", 50, 35); d("bg", 0xFF000000, 0xFF000000);
        d("match", 1, 1); d("drawer", 1, 2); d("cols", 4, 4); d("labels", 1, 1); d("gridGap", 18, 18); d("gridIcon", 56, 56); d("gridText", 12, 12); d("rowH", 54, 54); d("listText", 24, 20); d("listIcon", 24, 34); d("sessH", 78, 78);
        d("prompt", 0, 3); d("radius", 28, 28);
    }
    private static void d(String k, int a, int b) { DEF.put(k, new int[]{a, b}); }

    static String name = "theme";
    final SharedPreferences sp; final El el;
    private final Context c; private final int fixed; private final String file;
    private static final Map<String, Typeface> FONTS = new HashMap<>();

    Prefs(Context c) { this(c, null, -1, name); if (!sp.contains("v3")) sp.edit().clear().putBoolean("v3", true).putInt("mode", NORM).putInt("rev", 1).commit(); }
    /** The lock screen: its own elements and look, whatever mode the home screen is in. */
    static Prefs lock(Context c) { new Prefs(c); return new Prefs(c, null, LOCK, name); }
    /** A copy to try things on. The real screens change only when it is copied back. */
    static Prefs draft(Context c, boolean lock) { return new Prefs(c, null, lock ? LOCK : -1, name + "-tour"); }
    private Prefs(Context c, El el, int fixed, String file) { this.fixed = fixed; this.file = file; this.c = c.getApplicationContext(); this.el = el; sp = Early.store(this.c).getSharedPreferences(file, 0); }
    Prefs scope(El e) { return new Prefs(c, e, fixed, file); }

    int mode() { return fixed >= 0 ? fixed : sp.getInt("mode", NORM); }
    void mode(int m) { sp.edit().putInt("mode", m).putInt("rev", rev() + 1).apply(); }
    int rev() { return sp.getInt("rev", 0); }
    void touch() { sp.edit().putInt("rev", rev() + 1).apply(); }
    int i(String k) { Integer v = el == null ? null : el.get(k); if (v != null) return v; int[] d = DEF.get(k); return d == null ? 0 : sp.getInt(mode() + "." + k, d[Math.min(1, mode())]); }
    boolean on(String k) { return i(k) != 0; }
    void set(String k, int v) { sp.edit().putInt(mode() + "." + k, v).putInt("rev", rev() + 1).apply(); }
    String str(String k, String def) { String v = el == null ? null : el.s.get(k); return v != null ? v : sp.getString(mode() + "." + k, def); }
    void str2(String k, String v) { sp.edit().putString(mode() + "." + k, v).putInt("rev", rev() + 1).apply(); }
    void reset() {
        SharedPreferences.Editor e = sp.edit();
        for (String k : DEF.keySet()) e.remove(mode() + "." + k);
        e.remove(mode() + ".drawer2"); e.remove(mode() + ".els").putInt("rev", rev() + 1).apply();
    }
    /** null until the first screen of this mode is made. */
    List<El> els() {
        String s = sp.getString(mode() + ".els", null);
        if (s == null) return null;
        try { return El.parse(s); } catch (JSONException e) { return null; }
    }
    void els(List<El> l) { sp.edit().putString(mode() + ".els", El.join(l)).putInt("rev", rev() + 1).apply(); }
    /** The app list's own look. Until it is first edited it follows the old settings of this mode. */
    El drawer() {
        String s = sp.getString(mode() + ".drawer2", null); if (s != null) return El.drawer(s);
        El e = El.drawer(null); e.o.put("style", i("drawer")); e.o.put("match", i("match")); for (String k : new String[]{"cols", "gridIcon", "gridText", "gridGap", "rowH", "listText", "listIcon", "sessH", "icons", "iconRound", "prompt"}) e.o.put(k, i(k)); return e;
    }
    void drawer(El e) { sp.edit().putString(mode() + ".drawer2", El.join(Collections.singletonList(e))).putInt("rev", rev() + 1).apply(); }
    /** Names of the theme columns, shared by the home screen and the app list. */
    String column(int i) { String s = sp.getString("column." + i, ""); return s.isEmpty() ? Apps.TRACKS[i] : s; }
    void column(int i, String s) { sp.edit().putString("column." + i, s.trim().substring(0, Math.min(24, s.trim().length()))).putInt("rev", rev() + 1).apply(); }
    /** A named part of the app list, shared by both modes. */
    static final class Sec { String name; final List<String> apps = new ArrayList<>(); boolean shut; Sec(String n) { name = n; } }
    List<Sec> sections() {
        List<Sec> r = new ArrayList<>(); String s = sp.getString("sections", null); if (s == null) return r;
        try { JSONArray a = new JSONArray(s); for (int i = 0; i < a.length(); i++) { JSONObject o = a.getJSONObject(i); Sec x = new Sec(o.optString("n")); x.shut = o.optBoolean("shut"); JSONArray l = o.optJSONArray("apps"); for (int k = 0; l != null && k < l.length(); k++) x.apps.add(l.optString(k)); r.add(x); } } catch (JSONException e) { android.util.Log.w("simvol", "sections", e); }
        return r;
    }
    void sections(List<Sec> l) {
        JSONArray a = new JSONArray(); try { for (Sec x : l) a.put(new JSONObject().put("n", x.name).put("shut", x.shut).put("apps", new JSONArray(x.apps))); } catch (JSONException e) { throw new IllegalStateException(e); }
        sp.edit().putString("sections", a.toString()).putInt("rev", rev() + 1).apply();
    }
    /** An app stands in one section at most; at < 0 takes it out of all. */
    void section(String key, int at) { List<Sec> l = sections(); for (Sec x : l) x.apps.remove(key); if (at >= 0 && at < l.size()) l.get(at).apps.add(key); sections(l); }
    static String title(String s) { s = s.trim().replaceAll("\\s+", " "); return s.substring(0, Math.min(24, s.length())); }
    String last() { return sp.getString("last", ""); }
    void last(String k) { if (!k.equals(last())) sp.edit().putString("last", k).putInt("rev", rev() + 1).apply(); }

    String export() {
        JSONObject o = new JSONObject();
        try {
            o.put("symbol", 3); o.put("mode", mode()); o.put("accent", sp.getInt("accent", ACCENT)); o.put("level", strength());
            for (String k : DEF.keySet()) o.put(k, i(k));
            o.put("list", new JSONArray(El.join(Collections.singletonList(drawer()))));
            List<El> l = els(); if (l != null) o.put("els", new JSONArray(El.join(l)));
        } catch (JSONException e) { throw new IllegalStateException(e); }
        return o.toString();
    }
    boolean load(String s) {
        try {
            JSONObject o = new JSONObject(s);
            if (o.optInt("symbol") != 3) return false;
            int m = o.optInt("mode") == TERM ? TERM : NORM;
            SharedPreferences.Editor e = sp.edit().putInt("mode", m).putInt("rev", rev() + 1);
            if (o.has("accent")) e.putInt("accent", o.getInt("accent") | 0xFF000000);
            if (o.has("level")) e.putInt("level", Math.max(1, Math.min(5, o.getInt("level"))));
            for (String k : DEF.keySet()) if (o.has(k)) e.putInt(m + "." + k, k.equals("bg") ? o.getInt(k) | 0xFF000000 : clamp(k, o.getInt(k)));
            if (o.has("list")) e.putString(m + ".drawer2", El.join(Collections.singletonList(El.drawer(o.getJSONArray("list").toString()))));
            if (o.has("els")) e.putString(m + ".els", El.join(El.parse(o.getJSONArray("els").toString())));
            e.apply();
            return true;
        } catch (JSONException e) { return false; }
    }
    /** Limits for every setting; also the slider ranges. */
    static int[] range(String k) {
        switch (k) {
            case "size": return new int[]{50, 100};
            case "battSeg": return new int[]{12, 60};
            case "yearDot": return new int[]{25, 90};
            case "artDens": case "artCon": case "dim": return new int[]{0, 100};
            case "artScale": return new int[]{50, 200};
            case "artSeed": return new int[]{1, 9999};
            case "field": return new int[]{0, 10};
            case "fieldChar": case "artChar": return new int[]{6, 18};
            case "artSpeed": case "fieldSpeed": return new int[]{0, 10};
            case "cols": return new int[]{3, 6};
            case "gridIcon": return new int[]{32, 80};
            case "gridText": return new int[]{10, 18};
            case "rowH": return new int[]{44, 84};
            case "listText": return new int[]{13, 36};
            case "listIcon": return new int[]{16, 48};
            case "gridGap": return new int[]{4, 48};
            case "sessH": return new int[]{60, 100};
            case "iconRound": return new int[]{0, 50};
            case "side": return new int[]{8, 40};
            case "gap": return new int[]{0, 24};
            case "radius": return new int[]{0, 28};
            case "style": return new int[]{0, 9};
            case "face": return new int[]{0, 4};
            case "fx": return new int[]{0, 5};
            case "artSet": return new int[]{0, 4};
            case "artAuto": return new int[]{0, 6};
            case "bg": case "icons": case "font": case "prompt": case "artSrc": case "yearCap": return new int[]{0, 3};
            case "corner": case "tint": case "align": case "clockFmt": case "dateFmt": case "battCap": case "yearPer": case "musBtns": case "artPlace": case "artColor": case "gridPos": case "drawer": case "search": return new int[]{0, 2};
            default: return new int[]{0, 1};
        }
    }
    static int clamp(String k, int v) { int[] r = range(k); return Math.max(r[0], Math.min(r[1], v)); }

    // Colours. Inside an element they follow its background: 0 none, 1 normal, 2 light, 3 accent.
    private int plate() { return el == null ? 0 : el.i("bg"); }
    private boolean base() { return wall() || Color.luminance(back0()) < 0.18f; }
    private boolean own() { return el != null && el.t.equals("drawer") && el.i("own") != 0; }
    private int back0() { return own() ? el.i("color") | 0xFF000000 : sp.getInt(mode() + ".bg", 0xFF000000); }
    private boolean wall() { return !own() && sp.getInt(mode() + ".wall", 0) != 0; }
    private int acc() { return sp.getInt("accent", ACCENT); }
    private static int over(int c) { return Color.luminance(c) > 0.25f ? 0xFF000000 : 0xFFFFFFFF; }
    boolean dark() { return plate() == 2 ? !base() : plate() == 3 ? over(acc()) != 0xFF000000 : base(); }
    /** How far the accent spreads, 1 to 5, and where it may go: home, list, lock, system. */
    int strength() { return Math.max(1, Math.min(5, sp.getInt("level", 3))); }
    void strength(int n) { sp.edit().putInt("level", n).putInt("rev", rev() + 1).apply(); }
    boolean uses(String where) { return sp.getBoolean("use." + where, true); }
    void uses(String where, boolean on) { sp.edit().putBoolean("use." + where, on).putInt("rev", rev() + 1).apply(); }
    private int level() { return uses(mode() == LOCK ? "lock" : el != null && el.t.equals("drawer") ? "list" : "home") ? strength() : 1; }
    private static int mix(int a, int b, float f) { return Color.argb(Math.round(Color.alpha(a) + (Color.alpha(b) - Color.alpha(a)) * f), Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * f), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * f), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f)); }
    /** The accent, moved towards the text colour until it can be read on this background. */
    private int ink() { int c = acc(); float back = Color.luminance(plate() == 2 ? base() ? 0xFFF5F5F7 : 0xFF1C1C1E : back0()); for (int n = 0; n < 8; n++) { float l = Color.luminance(c), r = (Math.max(l, back) + .05f) / (Math.min(l, back) + .05f); if (r >= 3.6f) break; c = mix(c, text(), .22f); } return c; }
    private boolean free() { return plate() != 3 && (el == null || el.i("tint") == 0); }

    int accent() { return plate() == 3 ? over(acc()) : acc(); }
    int accent0() { return acc(); }
    void accent(int v) { sp.edit().putInt("accent", v | 0xFF000000).putInt("rev", rev() + 1).apply(); }
    int onAccent() { return plate() == 3 ? acc() : over(acc()); }
    /** The play button: the one large accent shape, neutral at the lowest strength. */
    int button() { return level() == 1 && plate() != 3 ? text() : accent(); }
    int onButton() { return level() == 1 && plate() != 3 ? dark() ? 0xFF000000 : 0xFFFFFFFF : onAccent(); }
    private int text() { return plate() == 3 ? over(acc()) : dark() ? 0xFFF5F5F7 : 0xFF0B0B0D; }
    int fg() { int t = el == null ? 0 : el.i("tint"); return t == 1 ? sub() : t == 2 ? accent() : text(); }
    /** Clock digits, and drawn icons. */
    int head() { return free() && level() >= 4 ? ink() : fg(); }
    int glyph(int plain) { return free() && level() >= 4 ? ink() : plain; }
    /** Filled marks: battery ticks and passed days. */
    int marks() { return free() && level() == 5 ? mix(fg(), ink(), .55f) : fg(); }
    private int gray() {
        if (plate() == 3) return text();
        if (plate() == 2) return dark() ? 0xFFA8A8AE : 0xFF55555B;
        float l = Color.luminance(back0());
        return wall() ? 0xFFE0E0E4 : base() ? l > 0.05f ? 0xFFDCDCE0 : 0xFFA8A8AE : l < 0.6f ? 0xFF2C2C30 : 0xFF55555B;
    }
    int sub() { return plate() != 3 && level() >= 3 ? mix(gray(), ink(), level() == 3 ? .6f : .85f) : gray(); }
    int mute() { int m = plate() == 3 ? text() & 0x55FFFFFF : dark() ? 0xFF5A5A61 : 0xFFA4A4AC; return plate() != 3 && level() >= 3 ? mix(m, acc(), level() == 3 ? .35f : .5f) : m; }
    private int warm(int c) { return Color.alpha(c) == 0 || level() < 4 || plate() >= 2 ? c : mix(c, (acc() & 0xFFFFFF) | (c & 0xFF000000), level() == 4 ? .1f : .24f); }
    /** Behind app icons and tiles. */
    int surf() { return warm(surf0()); }
    private int surf0() { switch (plate()) { case 1: return base() ? 0xFF2C2C30 : 0xFFD2D2D8; case 2: return dark() ? 0xFF2C2C30 : 0xFFFFFFFF; case 3: return text() & 0x22FFFFFF; default: return wall() ? 0xB81C1C1E : base() ? 0xFF1C1C1E : Color.luminance(back0()) < 0.95f ? 0xFFD3D3D9 : 0xFFE4E4E8; } }
    /** The element's own background. */
    int fill() { return warm(fill0()); }
    private int fill0() { switch (plate()) { case 1: return wall() ? 0xB81C1C1E : base() ? 0xFF1C1C1E : 0xFFE4E4E8; case 2: return base() ? 0xFFF5F5F7 : 0xFF1C1C1E; case 3: return acc(); default: return 0; } }
    int back() { return wall() ? (i("dim") * 255 / 100) << 24 : back0(); }

    /** An element can have its own font: 0 same as the screen, 1 Geist, 2 Geist Mono, 3 system, 4 a file the user added. */
    Typeface font() {
        int own = el == null ? 0 : el.i("face"), f = own > 0 && own < 4 ? own - 1 : i("font");
        if (own == 4) { String n = el.s.get("fontFile"); Typeface t = n == null ? null : fontFile(c, n); if (t != null) return t; }
        if (f == 3) { Typeface t = fontFile(c, sp.getString(mode() + ".fontFile", "")); if (t != null) return t; f = 0; }
        return f == 2 ? Typeface.create("sans-serif", Typeface.NORMAL) : face(c, f == 1);
    }
    static java.io.File fontDir(Context c) { return new java.io.File(Early.store(c).getFilesDir(), "fonts"); }
    /** Built-in display fonts, by mood. Their names are stored with a star so they never mix with the user's files. */
    static final String[][] DISPLAY = {
        {"Brutalist", "Anton", "Archivo Black", "Rubik Mono One", "Bungee"},
        {"Y2K", "Orbitron", "Michroma", "Audiowide", "Zen Dots", "Unbounded", "Monoton"},
        {"Pixel and terminal", "Doto", "Press Start 2P", "Silkscreen", "Pixelify Sans", "Jersey 10", "VT323", "Sixtyfour", "Syne Mono"},
        {"Strange", "Rubik Glitch", "Jacquard 12", "UnifrakturCook"}};
    private static int weight(String n) { return n.equals("Doto") ? 900 : n.equals("Orbitron") ? 800 : n.equals("Unbounded") || n.equals("Pixelify Sans") ? 600 : 400; }
    static Typeface fontFile(Context c, String name) {
        if (name.isEmpty() || name.contains("/")) return null;
        Typeface t = FONTS.get("file/" + name);
        if (t == null && name.startsWith("*")) {
            try { t = new Typeface.Builder(c.getAssets(), "fonts/more/" + name.substring(1) + ".ttf").setFontVariationSettings("'wght' " + weight(name.substring(1))).build(); if (t == null) t = Typeface.createFromAsset(c.getAssets(), "fonts/more/" + name.substring(1) + ".ttf"); } catch (RuntimeException e) { t = null; }
            if (t != null) FONTS.put("file/" + name, t);
            return t;
        }
        java.io.File f = new java.io.File(fontDir(c), name);
        if (t == null && f.isFile()) { try { t = new Typeface.Builder(f).build(); } catch (RuntimeException e) { t = null; } if (t != null) FONTS.put("file/" + name, t); }
        return t;
    }
    static void forgetFont(String name) { FONTS.remove("file/" + name); }
    static Typeface face(Context c, boolean mono) {
        String p = mono ? "fonts/GeistMono.ttf" : "fonts/Geist.ttf";
        Typeface t = FONTS.get(p);
        if (t == null) {
            t = new Typeface.Builder(c.getAssets(), p).setFontVariationSettings("'wght' " + (mono ? 400 : 450)).build();
            if (t == null) t = mono ? Typeface.MONOSPACE : Typeface.DEFAULT;
            FONTS.put(p, t);
        }
        return t;
    }
}
