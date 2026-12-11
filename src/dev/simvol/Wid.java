package dev.simvol;

import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.util.SizeF;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Widgets of other apps. The home screen holds the living ones; the editor and the previews only draw a picture of them, because Android keeps one view for each widget. */
final class Wid {
    static final int HOST = 0x53594D; private static AppWidgetHost host; private static int ears;
    private static final Map<Integer, AppWidgetHostView> live = new HashMap<>(); private static final Map<Integer, Point> sizes = new HashMap<>();
    static AppWidgetHost host(Context c) { if (host == null) host = new AppWidgetHost(c.getApplicationContext(), HOST); return host; }
    /** Home screen and editor both listen; the last one to leave turns the updates off. */
    static void listen(Context c, boolean on) {
        ears = Math.max(0, ears + (on ? 1 : -1));
        try { if (on && ears == 1) host(c).startListening(); else if (!on && ears == 0) host(c).stopListening(); } catch (RuntimeException e) { android.util.Log.w("simvol", "widgets", e); }
    }
    static int id(El e) { try { return Integer.parseInt(e.s.getOrDefault("widgetId", "0")); } catch (NumberFormatException x) { return 0; } }
    /** What this widget is, or null when it was never set up on this phone or its app is gone. A number from another phone's theme may belong to something else, so the name has to match too. */
    static AppWidgetProviderInfo info(Context c, El e) {
        int id = id(e); if (id == 0) return null; AppWidgetProviderInfo i = AppWidgetManager.getInstance(c).getAppWidgetInfo(id);
        return i != null && i.provider.flattenToString().equals(e.s.get("widgetOf")) ? i : null;
    }
    private static AppWidgetHostView view(Context c, int id, AppWidgetProviderInfo i, boolean home) {
        AppWidgetHostView v = live.get(id);
        if (v == null || home && v.getContext() != c) { v = host(c).createView(c, id, i); v.setPadding(0, 0, 0, 0); live.put(id, v); sizes.remove(id); }
        return v;
    }
    /** The home screen is going away: let go of its views. */
    static void drop(Context c) { live.values().removeIf(v -> v.getContext() == c); }
    static void delete(Context c, int id) { if (id == 0) return; live.remove(id); sizes.remove(id); host(c).deleteAppWidgetId(id); }
    /** Forgets widgets that are on no screen any more. */
    static void tidy(Context c) {
        if (!Prefs.name.equals("theme")) return; Prefs p = new Prefs(c); Set<Integer> used = new HashSet<>();
        for (int m = 0; m < 2; m++) { String s = p.sp.getString(m + ".els", null); if (s != null) try { for (El e : El.parse(s)) used.add(id(e)); } catch (org.json.JSONException x) { return; } }
        for (int id : host(c).getAppWidgetIds()) if (!used.contains(id)) delete(c, id);
    }
    /** Tells the app how much room its widget has. */
    private static void size(AppWidgetHostView v, int id, int w, int h) {
        if (w <= 0 || h <= 0 || new Point(w, h).equals(sizes.get(id))) return; sizes.put(id, new Point(w, h)); float d = v.getResources().getDisplayMetrics().density;
        try { if (Build.VERSION.SDK_INT >= 31) v.updateAppWidgetSize(new Bundle(), Collections.singletonList(new SizeF(w / d, h / d))); else v.updateAppWidgetSize(null, Math.round(w / d), Math.round(h / d), Math.round(w / d), Math.round(h / d)); }
        catch (RuntimeException e) { android.util.Log.w("simvol", "widget size", e); }
    }

    /** A living widget. Holding it anywhere opens the editor, even over its own buttons. */
    static final class Holder extends FrameLayout {
        private final AppWidgetHostView v; private final int id; private final Runnable hold; private float x, y; private boolean held; private final Runnable fire;
        Holder(Context c, El e, AppWidgetProviderInfo i, Runnable hold) {
            super(c); id = Wid.id(e); this.hold = hold; v = view(c, id, i, true); if (v.getParent() != null) ((ViewGroup) v.getParent()).removeView(v); addView(v, -1, -1);
            fire = () -> { held = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); MotionEvent q = MotionEvent.obtain(0, SystemClock.uptimeMillis(), MotionEvent.ACTION_CANCEL, x, y, 0); super.dispatchTouchEvent(q); q.recycle(); this.hold.run(); };
        }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); post(() -> size(v, id, w, h)); }
        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: held = false; x = e.getX(); y = e.getY(); postDelayed(fire, ViewConfiguration.getLongPressTimeout()); break;
                case MotionEvent.ACTION_MOVE: if (Math.hypot(e.getX() - x, e.getY() - y) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) removeCallbacks(fire); break;
                default: removeCallbacks(fire);
            }
            if (held) return true; super.dispatchTouchEvent(e); return true;
        }
        @Override protected void onDetachedFromWindow() { removeCallbacks(fire); super.onDetachedFromWindow(); }
    }
    /** A picture of the widget at this size. */
    static final class Snap extends View {
        private final AppWidgetHostView v; private final int id; private final String name; private Bitmap b; private final Paint q = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); private final Runnable again = () -> { b = null; invalidate(); };
        Snap(Context c, El e, AppWidgetProviderInfo i) { super(c); id = Wid.id(e); v = view(c, id, i, false); name = i.loadLabel(c.getPackageManager()); setContentDescription(name); }
        // A new widget gets its content a little later.
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); for (int t : new int[]{300, 1200, 3500}) postDelayed(again, t); }
        @Override protected void onDetachedFromWindow() { removeCallbacks(again); super.onDetachedFromWindow(); }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { b = null; }
        @Override protected void onDraw(Canvas g) {
            int w = getWidth(), h = getHeight(); if (w == 0 || h == 0) return;
            if (b == null) {
                b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); int l = v.getLeft(), t = v.getTop(), r = v.getRight(), m = v.getBottom();
                try { if (v.getParent() == null) size(v, id, w, h); fit(v, 0, 0, w, h); v.draw(new Canvas(b)); }
                catch (RuntimeException e) { b.eraseColor(0xFF2C2C30); q.setColor(0xFFF5F5F7); q.setTextSize(Ui.dp(getContext(), 15)); q.setTextAlign(Paint.Align.CENTER); new Canvas(b).drawText(name, w / 2f, h / 2f, q); }
                if (v.getParent() != null && r > l && m > t) fit(v, l, t, r, m);
            }
            g.drawBitmap(b, 0, 0, q);
        }
        private static void fit(View v, int l, int t, int r, int b) { v.measure(MeasureSpec.makeMeasureSpec(r - l, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(b - t, MeasureSpec.EXACTLY)); v.layout(l, t, r, b); }
    }
}
