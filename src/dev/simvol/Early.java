package dev.simvol;

import android.content.*;
import android.os.UserManager;
import java.io.*;
import java.util.*;

/** Life before the first unlock after a restart, when the user's data is still encrypted. Only what the lock screen needs is kept readable then; no app lists, no home screens. */
final class Early {
    /** For tests: behave as if the phone had not been unlocked yet. */
    static boolean pretend;
    static boolean locked(Context c) { UserManager u = c.getSystemService(UserManager.class); return pretend || u != null && !u.isUserUnlocked(); }
    static Context open(Context c) { return c.createDeviceProtectedStorageContext(); }
    static Context store(Context c) { return locked(c) ? open(c) : c; }

    /** Copies the lock screen's settings, fonts and pictures to where they can be read before the unlock. */
    static void mirror(Context x) {
        final Context c = x.getApplicationContext(); if (locked(c)) return;
        new Thread(() -> { synchronized (Early.class) {
            try {
                SharedPreferences from = c.getSharedPreferences(Prefs.name, 0), to = open(c).getSharedPreferences(Prefs.name, 0); SharedPreferences.Editor e = to.edit().clear(); Set<String> files = new HashSet<>();
                for (Map.Entry<String, ?> k : from.getAll().entrySet()) {
                    String n = k.getKey(); Object v = k.getValue();
                    if (!(n.startsWith("2.") || n.startsWith("use.") || n.equals("accent") || n.equals("level") || n.equals("off") || n.equals("v3") || n.equals("v2"))) continue;
                    if (v instanceof Integer) e.putInt(n, (Integer) v); else if (v instanceof Boolean) e.putBoolean(n, (Boolean) v); else if (v instanceof String) e.putString(n, (String) v);
                }
                e.commit(); String used = String.valueOf(from.getString("2.els", "")) + from.getString("2.fontFile", "");
                File a = c.getFilesDir(), b = open(c).getFilesDir(); String[] names = a.list((d, n) -> n.startsWith("art-"));
                if (names != null) for (String n : names) if (used.contains(n.substring(4, n.length() - 4))) copy(new File(a, n), new File(b, n));
                File fb = new File(b, "fonts"); fb.mkdirs(); names = new File(a, "fonts").list(); if (names != null) for (String n : names) if (used.contains(n)) copy(new File(a, "fonts/" + n), new File(fb, n));
            } catch (IOException | RuntimeException e) { android.util.Log.w("simvol", "copy for early lock screen", e); }
        } }, "mirror").start();
    }
    private static void copy(File a, File b) throws IOException {
        if (b.length() == a.length() && b.lastModified() >= a.lastModified()) return; File t = new File(b.getPath() + ".new");
        try (InputStream in = new FileInputStream(a); OutputStream out = new FileOutputStream(t)) { byte[] q = new byte[65536]; int n; while ((n = in.read(q)) > 0) out.write(q, 0, n); }
        if (!t.renameTo(b)) t.delete();
    }
    /** Small flags that must be readable at any moment; older versions kept them in encrypted storage. */
    static SharedPreferences flags(Context c, String name) {
        SharedPreferences s = open(c).getSharedPreferences(name, 0);
        if (!locked(c) && !s.contains("moved")) { SharedPreferences.Editor e = s.edit().putBoolean("moved", true); for (Map.Entry<String, ?> k : c.getSharedPreferences(name, 0).getAll().entrySet()) { if (k.getValue() instanceof Boolean) e.putBoolean(k.getKey(), (Boolean) k.getValue()); else if (k.getValue() instanceof String) e.putString(k.getKey(), (String) k.getValue()); } e.commit(); }
        return s;
    }
}
