package dev.simvol;

import android.content.*;
import android.database.Cursor;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import java.io.*;
import org.json.*;

/** The Keys sounds. Ringtone, notification and alarm are ordinary sound files that any phone lets an app choose; lock, charging and the tap need root, see Setup.keys. */
final class Sound {
    static final String[][] ALL = {{"notification", "Notification"}, {"ringtone", "Ringtone"}, {"alarm", "Alarm"}, {"charging", "Charging"}, {"low", "Low battery"}, {"unlock", "Unlock"}, {"lock", "Lock"}, {"tap", "Tap"}};
    /** sound, folder for it, Android's setting, what it is for */
    private static final String[][] KINDS = {{"notification", "Notifications", "notification_sound", "is_notification"}, {"ringtone", "Ringtones", "ringtone", "is_ringtone"}, {"alarm", "Alarms", "alarm_alert", "is_alarm"}};
    private static final String[] FORCE = {"haptic_feedback_intensity", "notification_vibration_intensity", "ring_vibration_intensity"}; private static final String OLD = "was.", OURS = "now.", NONE = "\u0000";
    static boolean on(Context c) { return Setup.sp(c).getBoolean("sounds", false); }
    static boolean may(Context c) { return LockWallpaper.mayHide(c) || Settings.System.canWrite(c); }
    private static String get(Context c, String k) { return Settings.System.getString(c.getContentResolver(), k); }

    /** Writes one of Android's own settings and remembers what stood there before Symbol. */
    private static boolean put(Context c, String k, String v) {
        SharedPreferences s = Setup.sp(c); if (!s.contains(OLD + k)) { String was = get(c, k); s.edit().putString(OLD + k, was == null ? NONE : was).commit(); }
        if (!write(c, k, v)) return false; s.edit().putString(OURS + k, v).commit(); return true;
    }
    private static boolean write(Context c, String k, String v) {
        try { if (Settings.System.putString(c.getContentResolver(), k, v) && java.util.Objects.equals(get(c, k), v)) return true; } catch (RuntimeException e) { android.util.Log.w("simvol", k + ": " + e); }
        if (!Setup.rooted(c) || v != null && !v.matches("[0-9]+")) return false;
        try { Setup.Root.su("settings " + (v == null ? "delete system " + k : "put system " + k + " " + v), 30); } catch (IOException e) { return false; } return java.util.Objects.equals(get(c, k), v);
    }
    /** Puts an old value back, unless someone has chosen another one since. */
    private static void back(Context c, String k) { SharedPreferences s = Setup.sp(c); String was = s.getString(OLD + k, null), ours = s.getString(OURS + k, null); if (was == null) return; if (ours != null && ours.equals(get(c, k))) write(c, k, was.equals(NONE) ? null : was); s.edit().remove(OLD + k).remove(OURS + k).commit(); }

    private static String name(String[] k) { return "Symbol Keys " + k[0] + ".ogg"; }
    private static Uri shelf() { return MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY); }
    private static Uri find(Context c, String[] k) {
        try (Cursor q = c.getContentResolver().query(shelf(), new String[]{"_id"}, "_display_name=? AND owner_package_name=?", new String[]{name(k), c.getPackageName()}, null)) { return q != null && q.moveToFirst() ? ContentUris.withAppendedId(shelf(), q.getLong(0)) : null; }
    }
    /** The sound as a file in the phone's own sound folder, where every app can play it. */
    private static Uri file(Context c, String[] k) throws IOException {
        Uri u = find(c, k); ContentResolver r = c.getContentResolver(); if (u != null) try (InputStream i = r.openInputStream(u)) { if (i != null && i.read() >= 0) return u; } catch (IOException | RuntimeException e) { r.delete(u, null, null); }
        ContentValues v = new ContentValues(); v.put("_display_name", name(k)); v.put("title", "Symbol Keys"); v.put("mime_type", "audio/ogg"); v.put("relative_path", k[1] + "/"); v.put(k[3], 1); v.put("is_pending", 1); u = r.insert(shelf(), v); if (u == null) throw new IOException("no place for " + k[0]);
        try (InputStream i = c.getAssets().open("keys/" + k[0] + ".ogg"); OutputStream o = r.openOutputStream(u)) { byte[] b = new byte[65536]; int n; while ((n = i.read(b)) > 0) o.write(b, 0, n); } v.clear(); v.put("is_pending", 0); r.update(u, v, null, null); return u;
    }
    /** Runs away from the main thread. */
    static boolean apply(Context c) {
        try { for (String[] k : KINDS) if (!put(c, k[2], file(c, k).toString())) { restore(c); return false; } Setup.sp(c).edit().putBoolean("sounds", true).commit(); return true; }
        catch (IOException | RuntimeException e) { android.util.Log.w("simvol", "sounds", e); restore(c); return false; }
    }
    /** The phone's own sounds again; our files go too. */
    static void restore(Context c) { for (String[] k : KINDS) { Uri u = find(c, k); back(c, k[2]); if (u != null) c.getContentResolver().delete(u, null, null); } Setup.sp(c).edit().putBoolean("sounds", false).commit(); }
    /** The main switch. Off keeps the choice for later. */
    static void power(Context c, boolean on) { if (!on(c)) return; new Thread(() -> { if (on) apply(c); else { restore(c); Setup.sp(c).edit().putBoolean("sounds", true).commit(); } }, "sounds").start(); }

    // Vibration
    static boolean vibrates(Context c) { return !"0".equals(get(c, "vibrate_on")); }
    static boolean vibrates(Context c, boolean on) { return put(c, "vibrate_on", on ? "1" : "0"); }
    /** 0 light, 1 medium, 2 strong, -1 when the phone's own mix has not been touched. */
    static int force(Context c) { String v = get(c, FORCE[0]); for (String k : FORCE) if (v == null || !v.equals(get(c, k))) return -1; return v.matches("[123]") ? v.charAt(0) - '1' : -1; }
    static boolean force(Context c, int n) { boolean ok = true; for (String k : FORCE) ok &= put(c, k, String.valueOf(n + 1)); return ok; }
    static void calm(Context c) { back(c, "vibrate_on"); for (String k : FORCE) back(c, k); }

    private static JSONObject kicks; private static MediaPlayer now;
    private static VibrationEffect kick(Context c, String n) throws IOException, JSONException {
        if (kicks == null) try (InputStream i = c.getAssets().open("keys/vibration.json")) { ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] x = new byte[8192]; int k; while ((k = i.read(x)) > 0) b.write(x, 0, k); kicks = new JSONObject(b.toString("UTF-8")); }
        JSONArray a = kicks.getJSONArray(n); long[] t = new long[a.length()]; int[] f = new int[a.length()]; for (int i = 0; i < t.length; i++) { t[i] = a.getJSONArray(i).getInt(0); f[i] = a.getJSONArray(i).getInt(1); } return VibrationEffect.createWaveform(t, f, -1);
    }
    private static Vibrator motor(Context c) { return c.getSystemService(Vibrator.class); }
    /** Short kick under the finger, only with Keys chosen. */
    static void tap(Context c) { if (on(c) && !Power.off(c)) buzz(c, "tap"); }
    private static void buzz(Context c, String n) { try { if (vibrates(c)) motor(c).vibrate(kick(c, n)); } catch (IOException | JSONException | RuntimeException e) { android.util.Log.w("simvol", "vibration", e); } }
    static void play(Context c, String n) {
        stop(c); try (android.content.res.AssetFileDescriptor f = c.getAssets().openFd("keys/" + n + ".ogg")) { MediaPlayer m = now = new MediaPlayer(); m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()); m.setDataSource(f.getFileDescriptor(), f.getStartOffset(), f.getLength()); m.setOnCompletionListener(x -> { x.release(); if (now == x) now = null; }); m.prepare(); m.setLooping(false); m.start(); } catch (IOException | RuntimeException e) { android.util.Log.w("simvol", "sound", e); }
        buzz(c, n);
    }
    static void stop(Context c) { if (now != null) { now.release(); now = null; motor(c).cancel(); } }
}
