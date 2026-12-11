package dev.simvol;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.*;
import android.os.*;
import android.text.Layout;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Draws the main screens as other phones would: small, narrow, large, and with large text. Reports words that are cut off. */
public final class SizesTest extends Instrumentation {
    private final StringBuilder log = new StringBuilder("\n"); private Context c; private int W, H; private String at = "";
    private static final Object[][] PHONES = {{"small", 720, 1280, 320, 1f}, {"hd", 720, 1600, 320, 1.3f}, {"tall", 1080, 2400, 420, 1.5f}, {"big", 1440, 3120, 560, 1f}};
    @Override public void onCreate(Bundle b) { start(); }
    private static void set(Object o, String f, Object v) throws Exception { Field x = o.getClass().getDeclaredField(f); x.setAccessible(true); x.set(o, v); }
    private void cut(View v) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v instanceof TextView && !(v instanceof EditText) && v.getWidth() > 0 && ((TextView) v).getText().length() > 0) { TextView t = (TextView) v; Layout l = t.getLayout(); if (l != null) { int room = t.getHeight() - t.getCompoundPaddingTop() - t.getCompoundPaddingBottom(); boolean dots = false; for (int i = 0; i < l.getLineCount(); i++) dots |= l.getEllipsisCount(i) > 0; float wide = 0; for (int i = 0; i < l.getLineCount(); i++) wide = Math.max(wide, l.getLineMax(i)); if (l.getHeight() > room + 4 || wide > t.getWidth() - t.getCompoundPaddingLeft() - t.getCompoundPaddingRight() + 3 || dots || t.getMaxLines() == 1 && l.getLineEnd(0) < t.getText().length()) log.append("  cut  ").append(at).append(": ").append(t.getText().toString().replace('\n', ' ')).append("  [").append(t.getWidth()).append('x').append(t.getHeight()).append("]\n"); } }
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View k = ((ViewGroup) v).getChildAt(i); if (!(k instanceof HomeView) && !(k instanceof Drawer)) cut(k); }
    }
    private void shot(Activity a, String n) {
        runOnMainSync(() -> {
            View v = ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0); at = n; v.setPadding(0, 0, 0, 0); Insets in = Insets.of(0, Ui.dp(a, 28), 0, Ui.dp(a, 20)); v.dispatchApplyWindowInsets(new WindowInsets.Builder().setInsets(WindowInsets.Type.systemBars(), in).setInsetsIgnoringVisibility(WindowInsets.Type.systemBars(), in).build());
            for (int i = 0; i < 2; i++) { v.forceLayout(); v.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); v.layout(0, 0, W, H); } cut(v);
            int w = 360, h = Math.round(360f * H / W); Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.drawColor(Color.BLACK); g.scale(w / (float) W, w / (float) W); v.draw(g);
            try (OutputStream o = new FileOutputStream(new File(c.getFilesDir(), "size-" + n + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } catch (IOException e) { throw new RuntimeException(e); }
        });
    }
    private Activity open(Class<?> k) throws Exception { Activity a = startActivitySync(new Intent(c, k).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); Thread.sleep(600); return a; }
    private void shut(Activity a) throws Exception { runOnMainSync(a::finish); Thread.sleep(400); }
    @Override public void onStart() {
        Bundle r = new Bundle(); c = getTargetContext();
        try {
            Prefs.name = "test"; c.deleteSharedPreferences("test"); c.deleteSharedPreferences("test-tour"); Prefs p = new Prefs(c); p.sp.edit().putBoolean("themed", true).putBoolean("toured", true).putInt("accent", 0xFFFF8A3D).commit(); Apps[] apps = new Apps[1]; runOnMainSync(() -> apps[0] = Apps.get(c)); for (int i = 0; i < 60 && apps[0].all.isEmpty(); i++) Thread.sleep(250);
            for (Object[] q : PHONES) {
                String n = (String) q[0]; W = (int) q[1]; H = (int) q[2]; int dpi = (int) q[3]; Configuration f = new Configuration(c.getResources().getConfiguration()); f.densityDpi = dpi; f.fontScale = (float) q[4]; f.screenWidthDp = W * 160 / dpi; f.screenHeightDp = H * 160 / dpi; f.smallestScreenWidthDp = f.screenWidthDp; Ui.pretend = f; Ui.size = new Rect(0, 0, W, H);
                TourActivity t = (TourActivity) open(TourActivity.class); for (int i = 0; i < 10; i++) { shot(t, n + "-tour" + i); runOnMainSync(() -> t.go(1)); Thread.sleep(250); } shut(t);
                SetupActivity s = (SetupActivity) open(SetupActivity.class); int w = Setup.WAIT, d = Setup.DONE; int[][] got = {null, null, {d, w, w, w, w, w, w}, new int[7], {d, d, d, w, w, w, w}, {d, d, d, d, d, d, d}}; Thread.sleep(700);
                for (int i = 1; i < 6; i++) { int k = i; set(s, "online", true); set(s, "phase", i); set(s, "level", i == 2 ? 0 : 2); set(s, "asked", true); set(s, "restart", i == 5); if (got[i] != null) set(s, "got", got[i]); runOnMainSync(s::draw); shot(s, n + "-setup" + k); } shut(s);
                Activity e = open(EditorActivity.class); shot(e, n + "-editor"); runOnMainSync(() -> { Stage.Desk k = (Stage.Desk) e; k.select(k.els().get(0).id); }); shot(e, n + "-editor2"); shut(e);
                Activity g = open(SettingsActivity.class); shot(g, n + "-settings"); shut(g); Activity l = open(DrawerActivity.class); shot(l, n + "-list"); shut(l);
                for (int m = 0; m < 2; m++) { int k = m; HomeView[] v = new HomeView[1]; runOnMainSync(() -> { Prefs z = new Prefs(c); z.mode(k); Context x = new ContextThemeWrapper(c.createConfigurationContext(f), R.style.App); v[0] = new HomeView(x, z, apps[0], apps[0].layout(z), null); v[0].bars(Ui.dp(x, 28), Ui.dp(x, 20)); v[0].measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); v[0].layout(0, 0, W, H); v[0].now(); Bitmap b = Bitmap.createBitmap(360, Math.round(360f * H / W), Bitmap.Config.ARGB_8888); Canvas o = new Canvas(b); o.scale(360f / W, 360f / W); v[0].draw(o); try (OutputStream u = new FileOutputStream(new File(c.getFilesDir(), "size-" + n + "-home" + k + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, u); } catch (IOException y) { throw new RuntimeException(y); } }); }
            }
        } catch (Throwable x) { r.putString("error", android.util.Log.getStackTraceString(x)); }
        Ui.pretend = null; Ui.size = null; for (String k : new String[]{"test", "test-tour", "setup-test"}) c.deleteSharedPreferences(k); Early.open(c).deleteSharedPreferences("test"); r.putString("log", log.toString()); finish(0, r);
    }
}
