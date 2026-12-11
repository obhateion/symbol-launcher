package dev.simvol;

import android.content.ComponentName;
import java.lang.reflect.Method;

/** Runs outside the app, as the shell user, during setup: puts Symbol on the lock screen, which Android does not let an app do by itself. */
public final class LockSet {
    public static void main(String[] a) {
        try {
            if (android.os.Process.myUid() == 0) { android.system.Os.setgid(2000); android.system.Os.setuid(2000); }
            Object b = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "wallpaper"), s = Class.forName("android.app.IWallpaperManager$Stub").getMethod("asInterface", Class.forName("android.os.IBinder")).invoke(null, b); Method set = null;
            for (Method m : Class.forName("android.app.IWallpaperManager").getMethods()) if (m.getName().equals("setWallpaperComponentChecked")) set = m; if (set == null) throw new IllegalStateException("not on this Android");
            ComponentName me = new ComponentName("dev.simvol", "dev.simvol.LockWallpaper"); Object[] v = new Object[set.getParameterCount()]; int ints = 0;
            for (int i = 0; i < v.length; i++) { Class<?> t = set.getParameterTypes()[i]; if (t == ComponentName.class) v[i] = me; else if (t.getSimpleName().equals("WallpaperDescription")) { Class<?> w = Class.forName(t.getName() + "$Builder"); Object q = w.getConstructor().newInstance(); w.getMethod("setComponent", ComponentName.class).invoke(q, me); v[i] = w.getMethod("build").invoke(q); } else if (t == String.class) v[i] = "com.android.shell"; else if (t == int.class) v[i] = ints++ == 0 ? 2 : Integer.parseInt(a[0]); else throw new IllegalStateException("unknown parameter " + t); }
            set.invoke(s, v); System.out.println("SET");
        } catch (Throwable e) { System.out.println("ERROR " + (e.getCause() == null ? e : e.getCause())); }
        System.exit(0);
    }
}
