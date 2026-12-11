package dev.simvol;

import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import java.text.Collator;
import java.util.*;

/** Installed apps, loaded once off the main thread and kept fresh. */
final class Apps {
    static final class App {
        String label, key; int category, flags; ComponentName cn; Drawable icon;
        final Map<String, Bitmap> cache = new HashMap<>();
    }
    private static Apps self;
    static Apps get(Context c) { if (self == null) self = new Apps(c.getApplicationContext()); return self; }

    final Context c;
    final LauncherApps la;
    List<App> all = new ArrayList<>();
    private final Set<Runnable> listeners = new LinkedHashSet<>();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Handler bg;

    private Apps(Context c) {
        this.c = c;
        la = c.getSystemService(LauncherApps.class);
        HandlerThread t = new HandlerThread("apps"); t.start();
        bg = new Handler(t.getLooper());
        la.registerCallback(new LauncherApps.Callback() {
            public void onPackageRemoved(String p, UserHandle u) { load(); }
            public void onPackageAdded(String p, UserHandle u) { load(); }
            public void onPackageChanged(String p, UserHandle u) { load(); }
            public void onPackagesAvailable(String[] p, UserHandle u, boolean r) { load(); }
            public void onPackagesUnavailable(String[] p, UserHandle u, boolean r) { load(); }
        }, ui);
        c.registerReceiver(new BroadcastReceiver() { public void onReceive(Context x, Intent i) { load(); } }, new IntentFilter(Intent.ACTION_LOCALE_CHANGED));
        c.registerReceiver(new BroadcastReceiver() { public void onReceive(Context x, Intent i) { load(); } }, new IntentFilter(Intent.ACTION_USER_UNLOCKED));
        load();
    }
    void listen(Runnable r) { listeners.add(r); }
    void unlisten(Runnable r) { listeners.remove(r); }

    private final Runnable loader = this::loadNow;
    private void load() { bg.removeCallbacks(loader); bg.post(loader); }
    private void loadNow() {
        List<App> l = new ArrayList<>();
        for (LauncherActivityInfo i : la.getActivityList(null, android.os.Process.myUserHandle())) {
            App a = new App();
            a.label = String.valueOf(i.getLabel()); a.cn = i.getComponentName(); a.key = a.cn.flattenToShortString();
            a.icon = i.getIcon(0); a.category = i.getApplicationInfo().category; a.flags = i.getApplicationInfo().flags;
            l.add(a);
        }
        Collator k = Collator.getInstance();
        l.sort((x, y) -> k.compare(x.label, y.label));
        ui.post(() -> { all = l; for (Runnable r : new ArrayList<>(listeners)) r.run(); });
    }

    /** The screen of the current mode; made from a preset the first time, once the app list is ready. */
    List<El> layout(Prefs p) {
        List<El> l = p.els();
        if (l == null) { if (p.mode() == Prefs.LOCK) return El.preset(El.LOCKS[0], new ArrayList<>()); l = El.preset(p.mode() == Prefs.TERM ? "Terminal" : "Widgets", all.isEmpty() ? new ArrayList<>() : defaults()); if (!all.isEmpty()) p.els(l); }
        return l;
    }
    List<App> of(List<String> keys) {
        Map<String, App> m = new HashMap<>(); for (App a : all) m.put(a.key, a);
        List<App> r = new ArrayList<>(); for (String k : keys) { App a = m.get(k); if (a != null) r.add(a); }
        return r;
    }
    App one(String key) { for (App a : all) if (a.key.equals(key)) return a; return null; }
    List<String> defaults() {
        Intent[] q = {
            new Intent(Intent.ACTION_DIAL), new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
            new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
            new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC),
            c.getPackageManager().getLaunchIntentForPackage("com.termux"),
            new Intent(Settings.ACTION_SETTINGS),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY),
            new Intent(AlarmClock.ACTION_SHOW_ALARMS),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR) };
        LinkedHashSet<String> r = new LinkedHashSet<>();
        for (Intent i : q) {
            if (i == null) continue;
            ResolveInfo ri = c.getPackageManager().resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY);
            if (ri == null) continue;
            for (App a : all) if (a.cn.getPackageName().equals(ri.activityInfo.packageName)) { r.add(a.key); break; }
        }
        for (App a : all) { if (r.size() >= 12) break; r.add(a.key); }
        return new ArrayList<>(r);
    }

    static final String[] TRACKS = {"Social", "Media", "Tasks", "System"};
    private static int track(Prefs p, App a) { int t = p.sp.getInt("track." + a.key, -1); return t >= 0 && t < 4 ? t : track(a); }
    private static int track(App a) {
        String k = a.cn.getPackageName().toLowerCase(Locale.ROOT);
        if (k.matches(".*(chrome|browser|firefox).*")) return 2;
        if (k.matches(".*(dialer|phone|messag|mms|contact|mail|telegram|whatsapp|viber|discord|vkontakte|signal).*")) return 0;
        if (k.matches(".*(camera|gallery|photo|music|spotify|video|youtube|player|radio|pinterest|record|twelve|soundcloud).*")) return 1;
        if (k.matches(".*(settings|termux|kernelsu|ksu|deskclock|axion|dolby|vending|simvol|bcr|gamespace).*")) return 3;
        return a.category == ApplicationInfo.CATEGORY_AUDIO || a.category == ApplicationInfo.CATEGORY_VIDEO || a.category == ApplicationInfo.CATEGORY_IMAGE || a.category == ApplicationInfo.CATEGORY_GAME ? 1
            : a.category == ApplicationInfo.CATEGORY_SOCIAL ? 0 : 2;
    }
    /** The chosen apps, sorted into tracks for the session view. Nothing is added on its own. */
    List<List<App>> tracks(Prefs p, List<App> shown) {
        List<List<App>> r = new ArrayList<>();
        for (int i = 0; i < 4; i++) r.add(new ArrayList<>());
        for (App a : shown) r.get(track(p, a)).add(a);
        return r;
    }

    List<App> find(String q) {
        q = q.trim().toLowerCase(Locale.ROOT);
        if (q.isEmpty()) return all;
        List<App> a = new ArrayList<>(), b = new ArrayList<>();
        for (App x : all) {
            String l = x.label.toLowerCase(Locale.ROOT);
            if (l.startsWith(q)) a.add(x);
            else if (l.contains(q) || x.cn.getPackageName().contains(q)) b.add(x);
        }
        a.addAll(b);
        return a;
    }

    /** Old icons have no one-colour layer. A foreground that is mostly empty still reads as a glyph when tinted. */
    private static Drawable glyph(Drawable f) {
        if (f == null) return null;
        int n = 54, full = 0;
        Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888);
        Rect was = f.copyBounds();
        f.setBounds(0, 0, n, n); f.draw(new Canvas(b)); f.setBounds(was);
        for (int y = 9; y < 45; y++) for (int x = 9; x < 45; x++) if (Color.alpha(b.getPixel(x, y)) > 128) full++;
        return full > 20 && full < 36 * 36 * 0.4f ? f : null;
    }

    /** style: 1 one-colour glyph, 2 grey, 3 original. A plate is drawn behind the glyph in grids. */
    Bitmap icon(App a, int style, int px, int fg, int plate, int round) {
        String k = style + "/" + px + "/" + fg + "/" + plate + "/" + round;
        Bitmap b = a.cache.get(k);
        if (b != null) return b;
        if (a.cache.size() > 6) a.cache.clear();
        b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas g = new Canvas(b);
        Drawable mono = null;
        if (style == 1 && Build.VERSION.SDK_INT >= 33 && a.icon instanceof AdaptiveIconDrawable) mono = ((AdaptiveIconDrawable) a.icon).getMonochrome();
        if (style == 1 && mono == null && a.icon instanceof AdaptiveIconDrawable) mono = glyph(((AdaptiveIconDrawable) a.icon).getForeground());
        if (mono != null) {
            float ex = plate != 0 ? 0.25f : 0.52f;
            if (plate != 0) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setColor(plate);
                float r = px * round / 100f;
                g.drawRoundRect(0, 0, px, px, r, r, p);
            }
            Rect was = mono.copyBounds();
            mono.setTint(fg);
            int e = Math.round(px * ex);
            // Some glyphs keep a margin of a fixed size and vanish when drawn small: draw at the size Android uses, then shrink.
            float full = 108 * android.content.res.Resources.getSystem().getDisplayMetrics().density, k1 = Math.min(1, (px + 2 * e) / full); int m = Math.round((px + 2 * e) / k1);
            mono.setBounds(0, 0, m, m); g.save(); g.translate(-e, -e); g.scale(k1, k1); mono.draw(g); g.restore();
            mono.setTintList(null); mono.setBounds(was);
        } else {
            Bitmap src = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            a.icon.setBounds(0, 0, px, px);
            a.icon.draw(new Canvas(src));
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            if (style != 3) { ColorMatrix m = new ColorMatrix(); m.setSaturation(0); p.setColorFilter(new ColorMatrixColorFilter(m)); }
            g.drawBitmap(src, 0, 0, p);
        }
        a.cache.put(k, b);
        return b;
    }
}
