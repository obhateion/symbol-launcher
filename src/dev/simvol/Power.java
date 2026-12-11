package dev.simvol;

import android.Manifest;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import org.json.*;

/** The main switch, and the accent in Android's own colours. Off puts back everything Symbol changed outside itself; On brings it all back. */
final class Power {
    static final String THEME = "theme_customization_overlay_packages"; private static final String T = "android.theme.customization.";
    private static final Handler H = new Handler(Looper.getMainLooper());
    static SharedPreferences sp(Context c) { return new Prefs(c).sp; }
    static boolean off(Context c) { return sp(c).getBoolean("off", false); }
    static boolean mayTheme(Context c) { return LockWallpaper.mayHide(c); }

    static void set(Context x, boolean on) {
        final Context c = x.getApplicationContext(); Prefs p = new Prefs(c);
        if (on) Setup.sp(c).edit().putBoolean("color", true).apply(); p.sp.edit().putBoolean("off", !on).putInt("rev", p.rev() + 1).commit();
        c.getPackageManager().setComponentEnabledSetting(new ComponentName(c, HomeActivity.class), on ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
        LockWallpaper.power(c, on); Sound.power(c, on); HomeActivity.battery(c, false);
        try { paper(c, on); } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("simvol", "wallpaper", e); }
        // Android recolours itself after a wallpaper change and would undo an earlier choice, so colours go last.
        H.removeCallbacksAndMessages(null); H.postDelayed(() -> colors(c), 3000);
    }
    /** For the setup by hand: Symbol works again after Undo all. Without this Android refuses it as a home screen and says nothing. Colours and wallpaper stay as they are. */
    static void wake(Context c) {
        if (!off(c)) return; Prefs p = new Prefs(c); p.sp.edit().putBoolean("off", false).putInt("rev", p.rev() + 1).commit();
        c.getPackageManager().setComponentEnabledSetting(new ComponentName(c, HomeActivity.class), PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
    }
    /** The picture that was there before the dark one, when root could save it. */
    static java.io.File before(Context c) { return new java.io.File(c.getFilesDir(), "wallpaper-before"); }
    /** True when the home wallpaper is Symbol's plain dark one. Android sometimes forgets the colours of a picture it already has; then Symbol's own note counts. */
    static boolean dark(Context c) {
        WallpaperManager w = WallpaperManager.getInstance(c); if (w.getWallpaperInfo(WallpaperManager.FLAG_SYSTEM) != null) return false; WallpaperColors k = w.getWallpaperColors(WallpaperManager.FLAG_SYSTEM); if (k == null) return sp(c).getBoolean("plain", false); int q = k.getPrimaryColor().toArgb();
        return Math.abs(Color.red(q) - 0x14) < 5 && Math.abs(Color.green(q) - 0x14) < 5 && Math.abs(Color.blue(q) - 0x16) < 5;
    }
    static void darken(Context c) throws java.io.IOException { Bitmap b = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888); b.eraseColor(0xFF141416); WallpaperManager.getInstance(c).setBitmap(b, null, true, WallpaperManager.FLAG_SYSTEM); sp(c).edit().putBoolean("paper", true).putBoolean("plain", true).commit(); }
    /** The plain dark wallpaper is Symbol's; any other picture is the user's and stays. */
    private static void paper(Context c, boolean on) throws java.io.IOException {
        WallpaperManager w = WallpaperManager.getInstance(c); SharedPreferences s = sp(c);
        if (!on) {
            boolean ours = dark(c); s.edit().putBoolean("paper", ours).putBoolean("plain", ours).apply(); if (!ours) return;
            java.io.File f = before(c); if (f.length() > 0) try (java.io.InputStream i = new java.io.FileInputStream(f)) { w.setStream(i, null, true, WallpaperManager.FLAG_SYSTEM); } else w.clear(WallpaperManager.FLAG_SYSTEM);
        } else if (s.getBoolean("paper", false)) darken(c);
    }
    /** Strength of the accent in the shade, the volume panel and Android's own screens: from gray to the pure colour. */
    static String palette(Context c) throws JSONException {
        Prefs p = new Prefs(c); int n = p.strength(); boolean off = p.sp.getBoolean("off", false), use = p.uses("system"); JSONObject j = new JSONObject();
        String first = Setup.sp(c).getString("theme0", ""); if (off && !first.isEmpty()) return first;
        if (off) return j.put(T + "color_source", "home_wallpaper").put(T + "theme_style", "TONAL_SPOT").toString();
        if (!use || n == 1) return j.put(T + "color_source", "home_wallpaper").put(T + "theme_style", "MONOCHROMATIC").put(T + "color_both", "0").put("_fidelity_enabled", false).put("_applied_timestamp", System.currentTimeMillis()).toString();
        String hex = String.format("%06X", p.accent0() & 0xFFFFFF);
        return j.put(T + "color_source", "preset").put(T + "system_palette", hex).put(T + "accent_color", hex).put(T + "theme_style", new String[]{"", "", "SPRITZ", "TONAL_SPOT", "VIBRANT", "TONAL_SPOT"}[n]).put(T + "color_both", "0").put("_fidelity_enabled", n == 5).put("_applied_timestamp", System.currentTimeMillis()).toString();
    }
    /** True for a palette that Symbol itself has written. */
    static boolean ours(String s) { return s != null && s.contains("\"_fidelity_enabled\"") && s.contains("color_both\":\"0\""); }
    static void colors(Context c) {
        if (!mayTheme(c) || !Prefs.name.equals("theme")) return;
        try { String s = palette(c), was = Settings.Secure.getString(c.getContentResolver(), THEME); if (!plain(s).equals(plain(was == null ? "{}" : was))) Settings.Secure.putString(c.getContentResolver(), THEME, s); }
        catch (JSONException | RuntimeException e) { android.util.Log.w("simvol", "system colors", e); }
    }
    private static String plain(String s) throws JSONException { JSONObject j = new JSONObject(s); j.remove("_applied_timestamp"); java.util.TreeMap<String, String> m = new java.util.TreeMap<>(); for (java.util.Iterator<String> i = j.keys(); i.hasNext(); ) { String k = i.next(); m.put(k, j.get(k).toString()); } return m.toString(); }
    /** Recolouring the whole phone is heavy, so wait until the user stops choosing. */
    static void later(Context x) { Context c = x.getApplicationContext(); H.removeCallbacksAndMessages(null); H.postDelayed(() -> colors(c), 1300); }
}
