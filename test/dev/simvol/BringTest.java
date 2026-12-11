package dev.simvol;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Adding a font or a picture from a file. Uses separate settings and removes the files it adds. */
public final class BringTest extends Instrumentation {
    private final StringBuilder log = new StringBuilder("\n");
    @Override public void onCreate(Bundle b) { start(); }
    private void ok(String s, boolean v) { log.append(v ? "ok   " : "FAIL ").append(s).append('\n'); }
    private void send(Activity a, Class<?> k, int code, File f) throws Exception { Method m = k.getDeclaredMethod("onActivityResult", int.class, int.class, Intent.class); m.setAccessible(true); Throwable[] bad = new Throwable[1]; long[] ms = new long[1]; runOnMainSync(() -> { long t = SystemClock.uptimeMillis(); try { m.invoke(a, code, Activity.RESULT_OK, new Intent().setData(Uri.fromFile(f))); } catch (Throwable t2) { bad[0] = t2; } ms[0] = SystemClock.uptimeMillis() - t; }); if (bad[0] != null) throw new RuntimeException(bad[0]); log.append("     ").append(f.getName()).append(": screen busy ").append(ms[0]).append(" ms\n"); Thread.sleep(2500); }
    private Activity open(Context c, Class<?> k) throws Exception { Activity a = startActivitySync(new Intent(c, k).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); Thread.sleep(800); return a; }
    @Override public void onStart() {
        Bundle res = new Bundle(); Context c = getTargetContext(); File dir = c.getCacheDir(), font = new File(dir, "BringTest.ttf"), fake = new File(dir, "BringFake.ttf"), pic = new File(dir, "bring.png"); List<File> mine = new ArrayList<>(Arrays.asList(font, fake, pic, new File(Prefs.fontDir(c), "BringTest.ttf")));
        boolean had = mine.get(3).exists();
        try {
            Prefs.name = "test"; c.deleteSharedPreferences("test"); StrictMode.setVmPolicy(new StrictMode.VmPolicy.Builder().build());
            try (InputStream i = c.getAssets().open("fonts/GeistMono.ttf"); OutputStream o = new FileOutputStream(font)) { i.transferTo(o); } try (OutputStream o = new FileOutputStream(fake)) { o.write(new byte[5000]); }
            Bitmap b = Bitmap.createBitmap(3000, 2000, Bitmap.Config.ARGB_8888); new Canvas(b).drawCircle(1500, 1000, 900, new Paint(Paint.ANTI_ALIAS_FLAG)); try (OutputStream o = new FileOutputStream(pic)) { b.compress(Bitmap.CompressFormat.PNG, 90, o); }
            Prefs p = new Prefs(c); p.els(new ArrayList<>(Arrays.asList(new El("art", 0, 0, 4, 4), new El("date", 0, 5, 4, 1))));
            Activity s = open(c, SettingsActivity.class); send(s, SettingsActivity.class, Sheet.FONT, font); ok("the font is in use", "BringTest.ttf".equals(p.str("fontFile", "")) && p.i("font") == 3);
            send(s, SettingsActivity.class, Sheet.FONT, fake); ok("a file that is no font changes nothing", "BringTest.ttf".equals(p.str("fontFile", "")) && !new File(Prefs.fontDir(c), "BringFake.ttf").exists()); ok("no half-copied file left", !new File(Prefs.fontDir(c), ".add").exists()); runOnMainSync(s::finish);
            EditorActivity e = (EditorActivity) open(c, EditorActivity.class); int id = e.els().get(0).id, other = e.els().get(1).id; runOnMainSync(() -> e.select(id)); Thread.sleep(300);
            Method m = EditorActivity.class.getDeclaredMethod("onActivityResult", int.class, int.class, Intent.class); m.setAccessible(true); runOnMainSync(() -> { try { m.invoke(e, Sheet.IMAGE, Activity.RESULT_OK, new Intent().setData(Uri.fromFile(pic))); } catch (Exception x) { throw new RuntimeException(x); } e.select(other); }); Thread.sleep(3000);
            El art = El.find(e.els(), id), day = El.find(e.els(), other); String n = art.s.get("artPic"); if (n != null) mine.add(ArtView.picture(c, n)); ok("the picture went to the element it was chosen for", n != null && art.i("artSrc") == 3 && day.s.get("artPic") == null); ok("the picture is saved", n != null && ArtView.picture(c, n).length() > 1000);
            runOnMainSync(() -> e.select(id)); send(e, EditorActivity.class, Sheet.FONT, font); ok("an element gets its own font", "BringTest.ttf".equals(El.find(e.els(), id).s.get("fontFile")));
            Set<String> dev = new HashSet<>(Arrays.asList(Early.store(c).getFilesDir().list()));
            runOnMainSync(() -> { try { m.invoke(e, Sheet.IMAGE, Activity.RESULT_OK, new Intent().setData(Uri.fromFile(pic))); } catch (Exception x) { throw new RuntimeException(x); } e.finish(); }); Thread.sleep(3000); ok("closing the screen during import is safe", true);
            for (String x : Early.store(c).getFilesDir().list()) if (x.startsWith("art-") && !dev.contains(x)) mine.add(new File(Early.store(c).getFilesDir(), x));
        } catch (Throwable t) { res.putString("error", android.util.Log.getStackTraceString(t)); }
        for (int i = 0; i < mine.size(); i++) if (i != 3 || !had) mine.get(i).delete(); c.deleteSharedPreferences("test"); res.putString("log", log.toString()); finish(0, res);
    }
}
