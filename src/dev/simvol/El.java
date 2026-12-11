package dev.simvol;

import java.util.*;
import org.json.*;

/** One element of the home screen: its type, place on the 4 x 10 grid, own settings and, for app groups, own apps. */
final class El {
    static final int COLS = 4, ROWS = 10;
    /** type -> title, default width, default height */
    static final LinkedHashMap<String, Object[]> TYPES = new LinkedHashMap<>();
    private static final Map<String, Map<String, Integer>> DEF = new HashMap<>();
    private static void d(String t, String title, int w, int h, Object... kv) {
        TYPES.put(t, new Object[]{title, w, h});
        Map<String, Integer> m = new HashMap<>(); m.put("style", 0); m.put("bg", 1); m.put("corner", 1); m.put("tint", 0); m.put("size", 100); m.put("face", 0); m.put("fx", 0); m.put("field", 0); m.put("fieldSpeed", 4); m.put("fieldChar", 8);
        for (int i = 0; i < kv.length; i += 2) m.put((String) kv[i], (Integer) kv[i + 1]);
        DEF.put(t, m);
    }
    static {
        d("clock", "Clock", 4, 2, "bg", 0, "align", 1, "clockFmt", 0);
        d("date", "Date", 2, 1, "style", 1, "align", 1, "weekday", 1, "upper", 0, "dateFmt", 0);
        d("batt", "Battery", 2, 2, "battCap", 2, "battSeg", 50);
        d("year", "Year", 2, 2, "yearPer", 0, "yearCap", 0, "yearDot", 58, "yearBright", 1);
        d("music", "Music", 4, 1, "musBtns", 0, "musArtist", 1, "musTime", 1);
        d("art", "ASCII art", 4, 2, "bg", 0, "artPlace", 0, "artSrc", 0, "artSet", 0, "artDens", 50, "artCon", 50, "artScale", 100, "artInv", 0, "artSeed", 7, "artChar", 9, "artSpeed", 4, "artColor", 0, "artAuto", 0);
        d("apps", "Apps", 4, 2, "bg", 0, "cols", 4, "labels", 1, "gridIcon", 52, "gridText", 12, "rowH", 48, "listText", 20, "listIcon", 24, "gridPos", 1, "sessHead", 1);
        d("app", "Single app", 1, 1, "bg", 0, "gridIcon", 52, "gridText", 12, "listText", 20);
        d("folder", "Folder", 2, 2, "gridIcon", 52, "gridText", 12);
        d("widget", "Android widget", 4, 2, "bg", 0);
        d("find", "Search", 4, 1, "corner", 0, "prompt", 3, "hint", 1);
        d("drawer", "App list", 4, 10, "bg", 0, "match", 1, "cols", 4, "labels", 1, "gridIcon", 56, "gridText", 12, "gridGap", 18, "rowH", 54, "listText", 20, "listIcon", 28, "sessH", 78, "sessHead", 1, "icons", 1, "iconRound", 36, "prompt", 3, "corner", 0, "search", 0, "order", 0, "keys", 0, "own", 0, "color", 0xFF000000);
        DRAWER = TYPES.remove("drawer");
    }
    static final Object[] DRAWER;
    static int next = 1;

    int id = next++; String t; int x, y, w, h;
    /** Free placement of art, in rows; -1 while it follows the grid. */
    float fy = -1, fh;
    final Map<String, Integer> o = new HashMap<>(); final Map<String, String> s = new HashMap<>(); List<String> apps = new ArrayList<>();

    El(String t, int x, int y, int w, int h, Object... kv) { this.t = t; this.x = x; this.y = y; this.w = w; this.h = h; for (int i = 0; i < kv.length; i += 2) o.put((String) kv[i], (Integer) kv[i + 1]); }
    static El make(String t) { Object[] d = TYPES.get(t); return new El(t, 0, 0, (int) d[1], (int) d[2]); }
    El with(List<String> a) { apps = new ArrayList<>(a); return this; }
    El copy() { El e = new El(t, x, y, w, h); e.id = id; next--; e.fy = fy; e.fh = fh; e.o.putAll(o); e.s.putAll(s); e.apps = new ArrayList<>(apps); return e; }
    El at(int nx, int ny) { El e = copy(); e.x = nx; e.y = ny; return e; }
    Integer get(String k) { Integer v = o.get(k); return v != null ? v : DEF.get(t).get(k); }
    int i(String k) {
        // ASCII digits have always lived in a moving field; every other look starts without one.
        if (k.equals("field") && t.equals("clock") && !o.containsKey(k)) return i("style") == 0 ? 2 : 0;
        Integer v = get(k); return v == null ? 0 : v;
    }
    String title() { return (String) (t.equals("drawer") ? DRAWER : TYPES.get(t))[0]; }
    int minW() { return t.equals("clock") && i("style") == 0 || t.equals("date") && i("style") > 0 || t.equals("apps") && i("style") == 1 ? 2 : t.equals("apps") && i("style") == 3 ? 4 : 1; }
    boolean free() { return t.equals("art") && i("artPlace") == 2; }

    static List<El> copy(List<El> l) { List<El> r = new ArrayList<>(); for (El e : l) r.add(e.copy()); return r; }
    static El find(List<El> l, int id) { for (El e : l) if (e.id == id) return e; return null; }
    static String join(List<El> l) {
        JSONArray a = new JSONArray();
        try {
            for (El e : l) {
                JSONObject j = new JSONObject().put("t", e.t).put("x", e.x).put("y", e.y).put("w", e.w).put("h", e.h);
                if (e.fy >= 0) j.put("fy", e.fy).put("fh", e.fh);
                for (String k : new TreeSet<>(e.o.keySet())) j.put(k, e.o.get(k));
                if (!e.s.isEmpty()) j.put("s", new JSONObject(new TreeMap<>(e.s)));
                if (!e.apps.isEmpty()) j.put("apps", new JSONArray(e.apps));
                a.put(j);
            }
        } catch (JSONException e) { throw new IllegalStateException(e); }
        return a.toString();
    }
    /** Reads a layout; anything unknown, out of range or overlapping is dropped, so a bad theme code cannot break the screen. */
    static List<El> parse(String json) throws JSONException {
        JSONArray a = new JSONArray(json); List<El> r = new ArrayList<>();
        for (int n = 0; n < Math.min(a.length(), 60); n++) {
            JSONObject j = a.getJSONObject(n); String t = j.optString("t");
            if (!TYPES.containsKey(t)) continue;
            El e = new El(t, j.optInt("x"), j.optInt("y"), j.optInt("w", 1), j.optInt("h", 1));
            if (e.w < 1 || e.h < 1) continue;
            e.take(j);
            JSONArray p = j.optJSONArray("apps");
            if (p != null) for (int i = 0; i < Math.min(200, p.length()); i++) e.apps.add(p.optString(i));
            if (j.has("fy")) { e.fy = (float) Math.max(0, Math.min(ROWS - .6, j.optDouble("fy", 0))); e.fh = (float) Math.max(.6, Math.min(ROWS - e.fy, j.optDouble("fh", 1))); }
            if (fits(r, e)) r.add(e);
        }
        return r;
    }

    private void take(JSONObject j) {
        for (String k : DEF.get(t).keySet()) if (j.has(k)) o.put(k, k.equals("color") ? j.optInt(k) | 0xFF000000 : Prefs.clamp(k, j.optInt(k)));
        // 3.5 and older: the clock had its own field setting
        if (t.equals("clock") && j.has("clockField") && !j.has("field")) o.put("field", new int[]{2, 3, 0}[Math.max(0, Math.min(2, j.optInt("clockField")))]);
        if (t.equals("clock") && j.has("clockSpeed") && !j.has("fieldSpeed")) o.put("fieldSpeed", Prefs.clamp("fieldSpeed", j.optInt("clockSpeed")));
        JSONObject x = j.optJSONObject("s");
        if (x != null) for (String k : Prefs.TEXTS) if (x.has(k)) { String v = x.optString(k); s.put(k, v.substring(0, Math.min(10000, v.length()))); }
    }
    static El drawer(String json) { El e = new El("drawer", 0, 0, 4, 10); if (json != null) try { e.take(new JSONArray(json).getJSONObject(0)); } catch (JSONException x) { android.util.Log.w("simvol", "app list look", x); } return e; }

    static boolean hits(El a, El b) { return a.x < b.x + b.w && b.x < a.x + a.w && a.y < b.y + b.h && b.y < a.y + a.h; }
    static boolean fits(List<El> l, El e) {
        if (e.x < 0 || e.y < 0 || e.x + e.w > COLS || e.y + e.h > ROWS) return false;
        for (El o : l) if (o.id != e.id && hits(o, e)) return false;
        return true;
    }
    /** The closest free place for e, or null. */
    static El near(List<El> l, El e, float side) {
        El best = null; float min = Float.MAX_VALUE;
        for (int y = 0; y + e.h <= ROWS; y++) for (int x = 0; x + e.w <= COLS; x++) {
            float d = (y - e.y) * (y - e.y) + (x - e.x) * (x - e.x) * side;
            if (d >= min) continue;
            El c = e.at(x, y);
            if (fits(l, c)) { min = d; best = c; }
        }
        return best;
    }
    /** Puts e where it is asked to be. What it covers slides or trades places, whichever moves things least. null = no room. */
    static List<El> settle(List<El> l, El e, El was) {
        if (e.x < 0 || e.y < 0 || e.x + e.w > COLS || e.y + e.h > ROWS) return null;
        List<El> hit = new ArrayList<>(), big; for (El o : l) if (o.id != e.id && hits(o, e)) hit.add(o);
        if (hit.isEmpty()) return order(l, e, Collections.emptyList(), null);
        List<El> back = new ArrayList<>(hit); Collections.reverse(back); big = new ArrayList<>(hit); big.sort((a, b) -> b.w * b.h - a.w * a.h);
        List<El> best = null; int min = Integer.MAX_VALUE;
        for (List<El> r : Arrays.asList(push(l, e, false), push(l, e, true), trade(l, e, was, hit), trade(l, e, was, back), trade(l, e, was, big))) {
            if (r == null) continue;
            int c = 0; for (El o : r) { El p = find(l, o.id); if (p != null && o.id != e.id) c += Math.abs(p.x - o.x) + Math.abs(p.y - o.y); }
            if (c < min) { min = c; best = r; }
        }
        return best;
    }
    /** Keeps the original order; moved replaces items that changed place. */
    private static List<El> order(List<El> l, El e, Collection<El> moved, List<El> all) {
        List<El> r = new ArrayList<>(); boolean in = false;
        for (El o : l) { El n = o; if (o.id == e.id) { n = e; in = true; } else for (El m : all != null ? all : moved) if (m.id == o.id) n = m; r.add(n); }
        if (!in) r.add(e);
        return r;
    }
    private static List<El> push(List<El> l, El e, boolean up) {
        List<El> done = new ArrayList<>(), rest = new ArrayList<>(); done.add(e); for (El o : l) if (o.id != e.id) rest.add(o);
        rest.sort((a, b) -> up ? b.y + b.h - a.y - a.h : a.y - b.y);
        for (El o : rest) {
            El c = o;
            for (int n = 0; n < 40; n++) { El q = null; for (El z : done) if (hits(z, c)) { q = z; break; } if (q == null) break; c = c.at(c.x, up ? q.y - c.h : q.y + q.h); }
            if (c.y < 0 || c.y + c.h > ROWS) return null;
            done.add(c);
        }
        return order(l, e, null, done);
    }
    private static List<El> trade(List<El> l, El e, El was, List<El> hit) {
        List<El> out = new ArrayList<>(); out.add(e); for (El o : l) if (o.id != e.id && !hits(o, e)) out.add(o);
        for (El o : hit) {
            El s = null;
            if (was != null) for (El c : new El[]{o.at(o.x, was.y), o.at(was.x, was.y), o.at(o.x, e.y + e.h), o.at(o.x, e.y - o.h), o.at(o.x, was.y + was.h - o.h)}) if (fits(out, c)) { s = c; break; }
            if (s == null) s = near(out, o, 1);
            if (s == null) return null;
            out.add(s);
        }
        return order(l, e, null, out);
    }
    /** Where an element is drawn, in rows: {top, height}. Art can fill the free space around it or sit at any height. */
    static float[] band(List<El> l, El e) {
        int place = e.t.equals("art") ? e.i("artPlace") : 0;
        if (place == 0) return new float[]{e.y, e.h};
        float m = e.fy >= 0 && place == 2 ? e.fy + e.fh / 2 : e.y + e.h / 2f, top = 0, bot = ROWS;
        for (El o : l) if (o.id != e.id && o.x < e.x + e.w && e.x < o.x + o.w) { if (o.y + o.h / 2f < m) top = Math.max(top, o.y + o.h); else bot = Math.min(bot, o.y); }
        if (place == 1) return new float[]{top, Math.max(.7f, bot - top)};
        float h = Math.max(.7f, Math.min(e.fy < 0 ? e.h : e.fh, bot - top)), y = Math.max(top, Math.min(e.fy < 0 ? e.y : e.fy, bot - h));
        return new float[]{y, h};
    }

    private static int any(Random r, int... v) { return v[r.nextInt(v.length)]; }
    private static final String[] LOUD = {"*Anton", "*Archivo Black", "*Rubik Mono One", "*Orbitron", "*Michroma", "*Audiowide", "*Zen Dots", "*Unbounded", "*Doto", "*Press Start 2P", "*Silkscreen", "*Pixelify Sans", "*Jersey 10", "*VT323"};
    boolean lettered() { return t.equals("clock") || t.equals("date") || t.equals("batt") || t.equals("year"); }
    /** Sometimes a display font, sometimes drawn letters. */
    private void letters(Random r) { if (!lettered()) return; o.put("fx", any(r, 0, 0, 0, 1, 2, 3, 4, 5)); if (r.nextInt(3) > 0) { o.put("face", 4); s.put("fontFile", LOUD[r.nextInt(LOUD.length)]); } else o.put("face", 0); }
    /** New look for one element; what it is, where it stands and its apps stay. */
    void restyle(Random r) {
        switch (t) {
            case "clock": o.put("style", r.nextInt(3)); o.put("field", i("style") == 0 ? any(r, 2, 2, 3, 5, 6, 0) : 0); o.put("size", any(r, 80, 100, 100)); if (w < minW()) o.put("style", 1); break;
            case "date": o.put("style", w > 2 ? 2 : w > 1 ? any(r, 0, 1, 1) : 0); o.put("upper", any(r, 0, 0, 1)); o.put("dateFmt", any(r, 0, 0, 1)); break;
            case "batt": o.put("style", h > 1 ? any(r, 0, 0, 2) : w > 1 ? 1 : 2); o.put("battSeg", any(r, 24, 36, 50, 60)); o.put("battCap", r.nextInt(3)); break;
            case "year": o.put("style", h > 1 ? 0 : any(r, 0, 1)); o.put("yearPer", any(r, 0, 0, 1)); o.put("yearCap", r.nextInt(3)); o.put("yearDot", any(r, 40, 58, 75)); break;
            case "music": o.put("style", any(r, 0, 0, 1)); o.put("musBtns", r.nextInt(3)); break;
            case "art": o.put("artSrc", 0); o.put("style", r.nextInt(10)); o.put("artScale", 60 + r.nextInt(110)); o.put("artDens", 38 + r.nextInt(25)); o.put("artCon", 35 + r.nextInt(40)); o.put("artSeed", 1 + r.nextInt(9999)); o.put("artChar", any(r, 7, 8, 9, 11)); o.put("artColor", any(r, 0, 0, 0, 1, 2)); break;
            case "apps": if (i("style") == 0 || i("style") == 2) o.put("style", any(r, 0, 2)); break;
            case "app": o.put("style", r.nextInt(3)); break;
            case "folder": o.put("bg", any(r, 0, 1, 1, 2, 3)); o.put("corner", any(r, 0, 1, 1, 2)); break;
            case "widget": o.put("corner", any(r, 1, 1, 2)); break;
            default: int s = r.nextInt(2); o.put("style", s); o.put("prompt", s == 0 ? 3 : r.nextInt(3));
        }
        letters(r);
    }
    /** A whole new screen from full-width rows, so it always stays symmetric. longest: apps in the fullest theme column. */
    static List<El> random(List<String> a, int longest, Random r) {
        int corner = any(r, 1, 1, 1, 0, 2), plate = any(r, 1, 1, 1, 0), left = ROWS, n = a.size();
        List<El[]> rows = new ArrayList<>(); El[] apps = null;
        if (n > 0) {
            List<int[]> ways = new ArrayList<>(); int four = (n + 3) / 4, tall = (26 + 60 * longest + 78) / 79;
            for (int c = n > 24 ? 6 : 4; c <= (n > 8 ? 5 : 4) || c == 6 && n > 24; c++) if (c != 5 || n % 5 == 0) ways.add(new int[]{0, Math.min(6, (n + c - 1) / c), c});
            if (four < 6) ways.add(new int[]{2, four, 4});
            if (n <= 8) ways.add(new int[]{1, (n * 48 + 78) / 79, 4});
            if (tall <= 5 && longest <= four + 1) ways.add(new int[]{3, tall, 4});
            int[] w = ways.get(r.nextInt(ways.size())); int h = w[1] + (w[0] == 0 && w[1] > 1 && w[1] < 5 ? r.nextInt(2) : 0);
            apps = new El[]{new El("apps", 0, 0, 4, h, "style", w[0], "cols", w[2]).with(a)}; left -= h;
        }
        boolean pair = r.nextInt(5) < 2; El[] clock, date = null;
        if (pair) { boolean swap = r.nextInt(4) == 0; clock = new El[]{new El("clock", swap ? 2 : 0, 0, 2, 1, "align", swap ? 2 : 0), new El("date", swap ? 0 : 2, 0, 2, 1, "align", swap ? 0 : 2, "bg", 0)}; left--; }
        else { clock = new El[]{new El("clock", 0, 0, 4, 2)}; left -= 2; if (left > 0) { date = new El[]{new El("date", 0, 0, 4, 1, "align", any(r, 0, 1), "bg", 0)}; left--; } }
        List<String> more = new ArrayList<>(Arrays.asList("duo", "music", "art", "art", "find", "batt", "year")); Collections.shuffle(more, r);
        El[] find = null; List<El[]> mid = new ArrayList<>(); Set<String> had = new HashSet<>(); int keep = r.nextInt(3) == 0 ? 1 : 0;
        for (String m : more) {
            if (left <= keep || had.contains(m) || had.contains("duo") && (m.equals("batt") || m.equals("year")) || m.equals("duo") && (had.contains("batt") || had.contains("year"))) continue;
            if (m.equals("duo")) { if (left < 2) continue; boolean s = r.nextBoolean(); mid.add(new El[]{new El("batt", s ? 2 : 0, 0, 2, 2), new El("year", s ? 0 : 2, 0, 2, 2)}); left -= 2; }
            else if (m.equals("art")) { int h = Math.min(left - keep, 1 + r.nextInt(3)); mid.add(new El[]{new El("art", 0, 0, 4, h)}); left -= h; }
            else { El[] e = {new El(m, 0, 0, 4, 1)}; if (m.equals("find")) find = e; else mid.add(e); left--; }
            had.add(m);
        }
        // order: time on top, sometimes under the first block; search last; apps after the blocks or straight under the time
        boolean low = !mid.isEmpty() && r.nextInt(4) == 0, high = r.nextInt(4) == 0;
        if (low) rows.add(mid.remove(0));
        if (date != null && r.nextBoolean()) { rows.add(date); rows.add(clock); } else { rows.add(clock); if (date != null) rows.add(date); }
        if (high && apps != null) rows.add(apps); rows.addAll(mid); if (!high && apps != null) rows.add(apps); if (find != null) rows.add(find);
        List<El> out = new ArrayList<>(); int y = 0, gap = left > 0 ? 1 + r.nextInt(Math.max(1, rows.size() - 1)) : -1;
        for (int k = 0; k < rows.size(); k++) { if (k == gap) y += left; for (El e : rows.get(k)) { e.y = y; e.restyle(r); if (pair && e.t.equals("clock")) e.o.put("style", any(r, 1, 2)); if (pair && e.t.equals("date")) e.o.put("style", 1); e.o.put("corner", e.t.equals("find") && corner == 1 ? 0 : corner); if (e.get("bg") == 1) e.o.put("bg", plate); out.add(e); } y += rows.get(k)[0].h; }
        for (El e : out) if (e.t.equals("apps") && n > 0) { El was = apps[0]; if (was == e && e.i("cols") > 4) e.o.put("style", 0); }
        // one voice for the whole screen: the clock sets the font, the rest follow or stay plain; only the clock may be drawn from characters
        El lead = null; for (El e : out) if (e.t.equals("clock")) lead = e;
        if (lead != null) for (El e : out) if (e != lead && e.lettered()) { e.o.put("fx", 0); if (lead.i("face") == 4 && e.t.equals("date")) { e.o.put("face", 4); e.s.put("fontFile", lead.s.get("fontFile")); } else { e.o.put("face", 0); e.s.remove("fontFile"); } }
        // at most one bright block
        List<El> can = new ArrayList<>(); for (El e : out) if (e.t.equals("music") || e.t.equals("batt") || e.t.equals("year") || e.t.equals("find")) can.add(e);
        if (!can.isEmpty() && r.nextInt(3) > 0) can.get(r.nextInt(can.size())).o.put("bg", any(r, 2, 3, 3));
        return out;
    }

    /** Adds folders and widgets the user made to a random screen. Decorations give way to them; null = no room at all. */
    static List<El> with(List<El> made, List<El> keep) {
        for (String out : new String[]{"", "art", "year", "batt", "music", "date", "find"}) {
            if (!out.isEmpty()) made.removeIf(e -> e.t.equals(out)); List<El> r = new ArrayList<>(made); boolean ok = true;
            for (El k : keep) { El c = near(r, k.copy(), .1f); if (c == null) { ok = false; break; } r.add(c); } if (ok) return r;
        }
        return null;
    }
    String folder() { String n = s.getOrDefault("folderName", "").trim(); return n.isEmpty() ? "Folder" : n.substring(0, Math.min(24, n.length())); }
    boolean small() { return w == 1 && h == 1; }
    /** The lock screen only shows things; it has no apps, search or player. */
    static final Set<String> PASSIVE = new HashSet<>(Arrays.asList("clock", "date", "batt", "year", "art"));
    static final String[] LOCKS = {"Clock over art", "Big clock", "Dials", "Art only"};
    static final String[] PRESETS = {"Widgets", "Terminal", "Simple", "Columns", "Clock and art", "Mix"};
    /** The phone's own padlock sits below this row of the lock screen. */
    static final int PADLOCK = 8;
    /** Moves a lock screen up, and makes its tallest parts shorter when needed, until nothing lies under the padlock. */
    static void above(List<El> l) {
        for (int n = 0; n < 40; n++) {
            int low = 0, top = ROWS; for (El e : l) { low = Math.max(low, e.y + e.h); top = Math.min(top, e.y); } if (low <= PADLOCK) return;
            if (top > 0) { for (El e : l) e.y--; continue; }
            boolean free = false; for (int r = 0; r < low && !free; r++) { boolean used = false; for (El e : l) used |= e.y <= r && r < e.y + e.h; if (!used) { free = true; for (El e : l) if (e.y > r) e.y--; } } if (free) continue;
            El tall = null; for (El e : l) if (tall == null || e.h > tall.h) tall = e; if (tall.h < 2) return; int end = tall.y + tall.h; boolean side = false; for (El e : l) side |= e != tall && e.y < end && e.y + e.h >= end;
            if (side) { for (El e : l) if (e.y < end && e.y + e.h >= end) { if (e.h < 2) return; } for (El e : l) if (e.y < end && e.y + e.h >= end) e.h--; } else tall.h--;
            for (El e : l) if (e.y >= end) e.y--;
        }
    }
    static List<El> preset(String n, List<String> a) {
        List<El> r = new ArrayList<>(); List<String> eight = a.subList(0, Math.min(8, a.size())), rest = a.subList(eight.size(), a.size());
        switch (n) {
            case "Clock over art":
                r.add(new El("date", 0, 1, 4, 1, "style", 2, "bg", 0)); r.add(new El("clock", 0, 2, 4, 2)); r.add(new El("art", 0, 4, 4, 4)); break;
            case "Big clock":
                r.add(new El("clock", 0, 1, 4, 2, "style", 1)); r.add(new El("date", 0, 3, 4, 1, "style", 2, "bg", 0)); break;
            case "Dials":
                r.add(new El("clock", 0, 1, 2, 1, "style", 2, "align", 0)); r.add(new El("date", 2, 1, 2, 1, "align", 2, "bg", 0)); r.add(new El("batt", 0, 2, 2, 2)); r.add(new El("year", 2, 2, 2, 2)); r.add(new El("art", 0, 4, 4, 4, "style", 4)); break;
            case "Art only":
                r.add(new El("art", 0, 1, 4, 6, "style", 6)); r.add(new El("clock", 0, 7, 4, 1, "style", 2)); break;
            case "Terminal":
                r.add(new El("clock", 0, 0, 2, 1, "style", 2, "align", 0)); r.add(new El("date", 2, 0, 2, 1, "align", 2, "bg", 0)); r.add(new El("art", 0, 1, 4, 1, "style", 1));
                r.add(new El("apps", 0, 3, 4, 5, "style", 1, "gridPos", 0).with(eight)); r.add(new El("find", 0, 9, 4, 1, "style", 1, "prompt", 0, "corner", 1)); break;
            case "Simple":
                r.add(new El("clock", 0, 0, 4, 2, "style", 1)); r.add(new El("date", 0, 2, 4, 1, "style", 2, "bg", 0)); r.add(new El("apps", 0, 6, 4, 2).with(eight)); r.add(new El("find", 0, 9, 4, 1)); break;
            case "Columns":
                r.add(new El("clock", 0, 0, 2, 1, "style", 1, "align", 0)); r.add(new El("date", 2, 0, 2, 1, "align", 2, "bg", 0)); r.add(new El("art", 0, 1, 4, 3)); r.add(new El("apps", 0, 4, 4, 5, "style", 3).with(a)); r.add(new El("find", 0, 9, 4, 1)); break;
            case "Clock and art":
                r.add(new El("clock", 0, 0, 4, 2)); r.add(new El("art", 0, 3, 4, 5, "artPlace", 1)); break;
            case "Mix":
                r.add(new El("art", 0, 0, 2, 2)); r.add(new El("clock", 2, 0, 2, 1, "style", 1)); r.add(new El("date", 2, 1, 2, 1, "bg", 3, "corner", 0)); r.add(new El("music", 0, 2, 1, 1, "bg", 3, "corner", 0)); r.add(new El("batt", 1, 2, 3, 1, "style", 1));
                r.add(new El("apps", 0, 3, 4, 2, "style", 2).with(eight)); r.add(new El("apps", 0, 5, 2, 3, "style", 1, "bg", 2, "listText", 16).with(rest)); r.add(new El("year", 2, 5, 2, 2)); r.add(new El("find", 2, 7, 2, 1)); break;
            default:
                r.add(new El("date", 0, 0, 4, 1, "style", 2, "align", 0, "bg", 0)); r.add(new El("clock", 0, 1, 4, 2)); r.add(new El("batt", 0, 3, 2, 2)); r.add(new El("year", 2, 3, 2, 2)); r.add(new El("music", 0, 5, 4, 1)); r.add(new El("apps", 0, 6, 4, 4).with(a));
        }
        return r;
    }
}
