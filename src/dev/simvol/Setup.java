package dev.simvol;

import android.app.WallpaperManager;
import android.app.NotificationManager;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.os.*;
import android.provider.Settings;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.zip.*;

/** Everything Symbol changes outside itself, as one list: what it is, whether this phone has it, how to do it and how to put it back. */
final class Setup {
    static final int HOME = 0, LOCK = 1, SONGS = 2, CLOCK = 3, COLOR = 4, RECENT = 5, BOOT = 6, COUNT = 7;
    static final String[] NAMES = {"Home screen", "Lock screen", "Song titles in widgets", "One lock screen clock", "Colors of the whole phone", "Dark recent apps", "Boot animation"};
    /** What a step needs: 0 a tap from the person, 1 the pairing code, 2 root. */
    static final int[] NEEDS = {0, 0, 0, 1, 1, 2, 2};
    static final int WAIT = 0, WORK = 1, DONE = 2, NONE = 3, FAILED = 4, SKIP = 5;
    static final String[][] MANAGERS = {{"com.rifsxd.ksunext", "KernelSU"}, {"me.weishu.kernelsu", "KernelSU"}, {"com.topjohnwu.magisk", "Magisk"}, {"me.bmax.apatch", "APatch"}};
    private static final String MODULE = "symbol_boot", DARK = "0xFF0D0D0F", OVERLAY = "com.android.shell:SymbolRecents";

    /** A way to run commands with more rights than an app has. */
    interface Exec extends Closeable { String run(String cmd) throws IOException; boolean root(); @Override void close(); }

    static final class Root implements Exec {
        @Override public boolean root() { return true; } @Override public void close() {}
        @Override public String run(String cmd) throws IOException { return su(cmd, 120); }
        static String su(String cmd, int seconds) throws IOException {
            java.lang.Process q = new ProcessBuilder("su", "-c", "export PATH=/system/bin:$PATH; " + cmd).redirectErrorStream(true).start(); q.getOutputStream().close(); Handler h = new Handler(Looper.getMainLooper()); Runnable stop = q::destroyForcibly; h.postDelayed(stop, seconds * 1000L);
            try (InputStream i = q.getInputStream()) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[8192]; int n; while ((n = i.read(x)) > 0) if (b.size() < 1 << 20) b.write(x, 0, n); q.waitFor(3, TimeUnit.SECONDS); return b.toString("UTF-8").trim(); }
            catch (InterruptedException e) { throw new IOException(e); } finally { h.removeCallbacks(stop); }
        }
        /** Asks the root manager; some show a question to the person, so there is time to answer. */
        static boolean allowed(int seconds) { try { return su("id -u", seconds).equals("0"); } catch (IOException e) { return false; } }
    }
    static SharedPreferences sp(Context c) { return c.getSharedPreferences(Prefs.name.equals("theme") ? "setup" : "setup-" + Prefs.name, 0); }
    static String[] manager(Context c) { for (String[] m : MANAGERS) if (c.getPackageManager().getLaunchIntentForPackage(m[0]) != null) return m; return null; }
    static boolean rooted(Context c) { if (manager(c) != null) return true; String path = System.getenv("PATH"); for (String d : (path == null ? "/system/bin" : path).split(":")) if (new File(d, "su").exists()) return true; return false; }

    static int state(Context c, int i) {
        if (!fits(c, i)) return NONE; if ((i == LOCK || i == CLOCK) && sp(c).getBoolean("nolock", false) && !LockWallpaper.active(c)) return SKIP;
        switch (i) {
            case HOME: return on(c.getSystemService(RoleManager.class).isRoleHeld(RoleManager.ROLE_HOME));
            case LOCK: return on(LockWallpaper.active(c));
            case SONGS: return on(songs(c) && c.getPackageManager().getComponentEnabledSetting(media(c)) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED);
            case CLOCK: return on(LockWallpaper.mayHide(c) && LockWallpaper.active(c) && LockWallpaper.hidden(c));
            case COLOR: return on(Power.mayTheme(c) && !Power.off(c) && (sp(c).getBoolean("color", false) || Power.ours(Settings.Secure.getString(c.getContentResolver(), Power.THEME))));
            default: return on(sp(c).getBoolean(i == RECENT ? "recent" : "boot", false));
        }
    }
    private static int on(boolean b) { return b ? DONE : WAIT; }
    private static ComponentName media(Context c) { return new ComponentName(c, MediaAccess.class); }
    static boolean songs(Context c) { return c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(media(c)); }
    /** Steps that this phone or this Android cannot have at all. */
    static boolean fits(Context c, int i) {
        if (sp(c).getBoolean("no." + i, false)) return false;
        switch (i) { case LOCK: return Build.VERSION.SDK_INT >= 34 && c.getPackageManager().hasSystemFeature(PackageManager.FEATURE_LIVE_WALLPAPER); case CLOCK: return Build.VERSION.SDK_INT >= 34; case COLOR: return Build.VERSION.SDK_INT >= 31; default: return true; }
    }
    /** Some systems let the owner close the network for one app, and then even a connection to the phone itself fails. */
    static boolean online() { try (java.net.ServerSocket s = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) { return true; } catch (IOException e) { return false; } }
    static boolean complete(Context c, int level) { for (int i = 0; i < COUNT; i++) if (NEEDS[i] <= level && state(c, i) == WAIT) return false; return true; }

    /** One step. Returns its new state; runs away from the main thread. */
    static int apply(Context c, Exec x, int i) {
        try {
            int user = android.os.Process.myUid() / 100000; String me = c.getPackageName(); if (i != RECENT && i != BOOT && state(c, i) != WAIT) return state(c, i);
            switch (i) {
                case HOME: x.run("cmd role add-role-holder --user " + user + " android.app.role.HOME " + me); return wait(c, i, 5);
                case LOCK: x.run("CLASSPATH=" + c.getPackageCodePath() + " app_process /system/bin dev.simvol.LockSet " + user); return wait(c, i, 12);
                case SONGS: c.getPackageManager().setComponentEnabledSetting(media(c), PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP); x.run("cmd notification allow_listener " + media(c).flattenToString() + " " + user); return wait(c, i, 5);
                case CLOCK: if (x.run("getprop ro.axion.version").isEmpty()) return none(c, i); /* Only AxionOS can hide its own clock; apps cannot read this property themselves. */ if (!LockWallpaper.mayHide(c) || !LockWallpaper.active(c)) return FAILED; LockWallpaper.hide(c, true); return wait(c, i, 3);
                case COLOR: if (!Power.mayTheme(c)) return FAILED; sp(c).edit().putBoolean("color", true).commit(); Power.colors(c); return state(c, i);
                case RECENT: return recent(c, x);
                default: return boot(c, x);
            }
        } catch (IOException | RuntimeException e) { android.util.Log.w("simvol", "setup step " + i, e); return FAILED; }
    }
    private static int wait(Context c, int i, int seconds) { for (int n = 0; n < seconds * 4; n++) { if (state(c, i) == DONE) return DONE; SystemClock.sleep(250); } return FAILED; }

    /** Before anything else: the one permission the app keeps, and a note of what was there before. */
    static void begin(Context c, Exec x) throws IOException {
        if (!LockWallpaper.mayHide(c)) { x.run("pm grant --user " + android.os.Process.myUid() / 100000 + " " + c.getPackageName() + " android.permission.WRITE_SECURE_SETTINGS"); for (int n = 0; n < 20 && !LockWallpaper.mayHide(c); n++) SystemClock.sleep(150); }
        if (!LockWallpaper.mayHide(c)) throw new IOException("permission was not given"); SharedPreferences s = sp(c); SharedPreferences.Editor e = s.edit(); for (int i = 0; i < COUNT; i++) e.remove("no." + i);
        // A phone that Symbol coloured before this version has nothing original left to remember.
        if (!s.contains("theme0")) { String t = Settings.Secure.getString(c.getContentResolver(), Power.THEME); boolean ours = Power.ours(t); e.putString("theme0", t == null || ours ? "" : t); } e.commit();
        if (Power.off(c)) new Handler(Looper.getMainLooper()).post(() -> Power.set(c, true));
    }
    private static int none(Context c, int i) { sp(c).edit().putBoolean("no." + i, true).commit(); return NONE; }

    private static int recent(Context c, Exec x) throws IOException {
        if (!x.root()) return WAIT; String p = x.run("cmd overlay lookup android android:string/config_recentsComponentName"); int cut = p.indexOf('/'); if (cut > 0) p = p.substring(0, cut);
        if (!p.matches("[A-Za-z0-9_.]+") || !x.run("cmd overlay lookup " + p + " " + p + ":color/overview_scrim_dark").matches("(?s)(res/|#|@).*")) return none(c, RECENT);
        x.run("cmd overlay fabricate --target " + p + " --name SymbolRecents " + p + ":color/overview_scrim_dark 0x1c " + DARK + " && cmd overlay enable --user " + android.os.Process.myUid() / 100000 + " " + OVERLAY); SystemClock.sleep(700);
        if (!x.run("cmd overlay lookup " + p + " " + p + ":color/overview_scrim_dark").toLowerCase(Locale.ROOT).contains("0d0d0f")) return FAILED;
        // Android forgets this at every restart, so the module does it again.
        boolean boot = sp(c).getBoolean("boot", false); if (!module(c, x, p, boot)) return FAILED; sp(c).edit().putBoolean("recent", true).putString("recentPackage", p).commit(); paper(c, x); return DONE;
    }
    /** That background lets the wallpaper through, so it gets dark only together with a dark wallpaper. The picture that was there is kept for Undo all. */
    private static void paper(Context c, Exec x) throws IOException {
        if (Power.dark(c)) return; String dir = "'" + c.getFilesDir().getPath() + "'", to = "'" + Power.before(c).getPath() + "'", from = "/data/system/users/" + android.os.Process.myUid() / 100000 + "/wallpaper_orig"; c.getFilesDir().mkdirs();
        if (WallpaperManager.getInstance(c).getWallpaperInfo(WallpaperManager.FLAG_SYSTEM) != null) return; // a live wallpaper could not be put back
        String r = x.run("rm -f " + to + "; if [ -s " + from + " ]; then cp " + from + " " + to + " && chown $(stat -c %u:%g " + dir + ") " + to + " && chmod 600 " + to + " && restorecon " + to + " && echo KEPT; else echo STOCK; fi");
        if (r.contains("KEPT") || r.contains("STOCK")) Power.darken(c); else android.util.Log.w("simvol", "wallpaper: " + r);
    }
    private static final String PLACES = "/product/media /system/product/media /system/media /oem/media /apex/com.android.bootanimation/etc";
    private static int boot(Context c, Exec x) throws IOException {
        if (!x.root()) return WAIT; if (!x.run("for d in " + PLACES + "; do [ -f $d/bootanimation.zip ] && echo YES; done").contains("YES")) return none(c, BOOT);
        if (!module(c, x, sp(c).getBoolean("recent", false) ? sp(c).getString("recentPackage", "") : "", true)) return FAILED; sp(c).edit().putBoolean("boot", true).commit(); return DONE;
    }
    /** The module is always written whole, with the parts that are wanted now. */
    private static boolean module(Context c, Exec x, String recents, boolean boot) throws IOException {
        File f = new File(c.getCacheDir(), "module.zip");
        try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(f))) { module(z, recents, android.os.Process.myUid() / 100000, boot); if (boot) { z.putNextEntry(new ZipEntry("bootanimation.zip")); try (InputStream i = c.getAssets().open("boot.zip")) { animation(i, z, width(c)); } z.closeEntry(); } }
        String q = "'" + f.getPath() + "'", t = "/data/local/tmp/symbol-module.zip"; String r = x.run("cat " + q + " > " + t + " && if [ -x /data/adb/ksud ]; then /data/adb/ksud module install " + t + "; elif command -v magisk >/dev/null; then magisk --install-module " + t + "; elif [ -x /data/adb/apd ]; then /data/adb/apd module install " + t + "; else echo no manager; false; fi && echo INSTALLED; rm -f " + t);
        f.delete(); if (!r.contains("INSTALLED")) android.util.Log.w("simvol", "module: " + r); return r.contains("INSTALLED");
    }
    static void module(ZipOutputStream z, String recents, int user, boolean boot) throws IOException {
        put(z, "module.prop", "id=" + MODULE + "\nname=Symbol\nversion=2.0\nversionCode=2\nauthor=Symbol\ndescription=" + (boot ? "Boot animation" : "") + (boot && !recents.isEmpty() ? " and dark recent apps" : recents.isEmpty() ? "" : "Dark recent apps") + ". Nothing in the system partition is changed; turn the module off to get the stock look back.\n");
        if (boot) put(z, "post-fs-data.sh", "#!/system/bin/sh\n# Puts our file over the stock one for this boot only. If anything is missing, the stock animation plays.\nM=${0%/*}; F=\"$M/bootanimation.zip\"; [ -s \"$F\" ] || exit 0\nchown 0:0 \"$F\"; chmod 644 \"$F\"; chcon u:object_r:system_file:s0 \"$F\"; D=\"\"\nfor d in " + PLACES + "; do for n in bootanimation.zip bootanimation-dark.zip; do T=$(readlink -f \"$d/$n\") && [ -f \"$T\" ] || continue\n  case \" $D \" in *\" $T \"*) continue;; esac; D=\"$D $T\"; mount -o bind,ro \"$F\" \"$T\"; done; done\n");
        if (!recents.isEmpty()) put(z, "service.sh", "#!/system/bin/sh\n# Android drops this colour at every restart; it is set again once the phone is up.\nexport PATH=/system/bin:$PATH; P=" + recents + "\ni=0; until [ \"$(getprop sys.boot_completed)\" = 1 ]; do sleep 2; i=$((i + 1)); [ $i -gt 150 ] && exit 0; done\nsleep 5; cmd overlay fabricate --target $P --name SymbolRecents $P:color/overview_scrim_dark 0x1c " + DARK + " && cmd overlay enable --user " + user + " " + OVERLAY + "\n");
    }
    private static void put(ZipOutputStream z, String n, String s) throws IOException { z.putNextEntry(new ZipEntry(n)); z.write(s.getBytes(StandardCharsets.UTF_8)); z.closeEntry(); }
    private static int width(Context c) { android.view.Display.Mode m = c.getSystemService(android.hardware.display.DisplayManager.class).getDisplay(android.view.Display.DEFAULT_DISPLAY).getMode(); return Math.min(m.getPhysicalWidth(), m.getPhysicalHeight()); }
    /** The animation is drawn for a 1080 pixel screen; narrower and wider ones get their own size. Android needs the pictures stored without packing. */
    static void animation(InputStream from, OutputStream to, int width) throws IOException {
        if (width == 1080) { byte[] b = new byte[65536]; int n; while ((n = from.read(b)) > 0) to.write(b, 0, n); return; }
        ZipInputStream i = new ZipInputStream(from); ZipOutputStream z = new ZipOutputStream(to); ZipEntry e;
        while ((e = i.getNextEntry()) != null) {
            ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[16384]; int n; while ((n = i.read(b)) > 0) o.write(b, 0, n); byte[] d = o.toByteArray();
            if (e.getName().equals("desc.txt")) d = new String(d, StandardCharsets.US_ASCII).replaceFirst("^\\d+ \\d+", width + " " + width).getBytes(StandardCharsets.US_ASCII);
            else if (e.getName().endsWith(".png")) { Bitmap a = BitmapFactory.decodeByteArray(d, 0, d.length), s = Bitmap.createScaledBitmap(a, width, width, true); o.reset(); s.compress(Bitmap.CompressFormat.PNG, 100, o); d = o.toByteArray(); a.recycle(); s.recycle(); }
            ZipEntry q = new ZipEntry(e.getName()); q.setMethod(ZipEntry.STORED); q.setSize(d.length); CRC32 k = new CRC32(); k.update(d); q.setCrc(k.getValue()); z.putNextEntry(q); z.write(d); z.closeEntry();
        }
        z.finish();
    }

    /** Puts the phone back. Needs root only when the module was installed. Returns false when that part could not be undone. */
    static boolean undo(Context c) {
        SharedPreferences s = sp(c); boolean ok = true;
        if (s.getBoolean("recent", false) || s.getBoolean("boot", false)) {
            try { String r = Root.su("cmd overlay disable --user " + android.os.Process.myUid() / 100000 + " " + OVERLAY + "; if [ -x /data/adb/ksud ]; then /data/adb/ksud module uninstall " + MODULE + "; elif [ -x /data/adb/apd ]; then /data/adb/apd module uninstall " + MODULE + "; else touch /data/adb/modules/" + MODULE + "/remove; fi && rm -rf /data/adb/modules_update/" + MODULE + " && echo REMOVED", 60); ok = r.contains("REMOVED"); } catch (IOException e) { ok = false; }
            if (ok) s.edit().remove("recent").remove("boot").commit();
        }
        c.getPackageManager().setComponentEnabledSetting(media(c), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP); s.edit().putBoolean("color", false).remove("paperAsked").commit(); 
        // The main switch keeps Symbol's lock screen asleep behind the phone's own; here it really goes.
        new Handler(Looper.getMainLooper()).post(() -> { Power.set(c, false); Power.before(c).delete(); Power.sp(c).edit().remove("paper").remove("plain").apply(); if (LockWallpaper.active(c)) try { WallpaperManager.getInstance(c).clear(WallpaperManager.FLAG_LOCK); } catch (IOException | RuntimeException e) { android.util.Log.w("simvol", "lock screen", e); } }); return ok;
    }
}
