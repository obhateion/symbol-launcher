package dev.simvol;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Hold an app to see its menu; keep holding and move to drag it to a group, a single spot or any free cell. */
final class Drag {
    private final HomeActivity act; private final FrameLayout root; private final Apps.App app; private final PopupMenu menu; private final int from;
    private final float downX, downY, slop; private final Bitmap shot; private final int[] at = new int[2];
    private ImageView ghost; private LinearLayout bar; private TextView remove, uninstall, over; private HomeView home; private HomeView.Hit hit; private int finger = -1;

    /** from: the element the app sits in, or -1 when it comes from the app list. */
    Drag(HomeActivity act, FrameLayout root, Apps.App app, View v, PopupMenu menu, int from, float x, float y) {
        this.act = act; this.root = root; this.app = app; this.menu = menu; this.from = from; downX = x; downY = y;
        slop = ViewConfiguration.get(act).getScaledTouchSlop() * 1.5f;
        shot = Bitmap.createBitmap(Math.max(1, v.getWidth()), Math.max(1, v.getHeight()), Bitmap.Config.ARGB_8888);
        v.setPressed(false); v.jumpDrawablesToCurrentState(); v.draw(new Canvas(shot)); v.getLocationInWindow(at);
    }
    boolean moving() { return ghost != null; }

    /** Returns true when the gesture is over. */
    boolean event(MotionEvent e) {
        if (finger < 0) finger = e.getPointerId(0);
        int i = e.findPointerIndex(finger);
        if (i < 0 || e.getActionMasked() == MotionEvent.ACTION_POINTER_UP && e.getActionIndex() == i) { cancel(); return true; }
        float x = e.getX(i), y = e.getY(i);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (!moving() && Math.hypot(x - downX, y - downY) > slop) begin();
                if (moving()) move(x, y);
                return false;
            case MotionEvent.ACTION_UP: if (moving()) drop(); return true;
            case MotionEvent.ACTION_CANCEL: cancel(); return true;
            default: return false;
        }
    }
    private void begin() {
        menu.dismiss();
        if (from < 0) act.closePanel(); act.closeFolder();
        home = act.home(); home.lift(app.key, from);
        Prefs p = act.prefs();
        bar = new LinearLayout(act); bar.setPadding(Ui.dp(act, 20), act.top() + Ui.dp(act, 8), Ui.dp(act, 20), Ui.dp(act, 12)); bar.setBackgroundColor(p.dark() ? 0xF0000000 : 0xF0FFFFFF);
        if (from >= 0) remove = target("Remove");
        if ((app.flags & ApplicationInfo.FLAG_SYSTEM) == 0) uninstall = target("Uninstall");
        if (bar.getChildCount() > 0) { root.addView(bar, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP)); bar.setAlpha(0); bar.animate().alpha(1).setDuration(150); }
        ghost = new ImageView(act); ghost.setImageBitmap(shot); root.addView(ghost, shot.getWidth(), shot.getHeight());
        ghost.setX(at[0]); ghost.setY(at[1]); ghost.animate().scaleX(1.12f).scaleY(1.12f).setDuration(120);
    }
    private TextView target(String s) {
        Prefs p = act.prefs(); TextView t = Ui.text(act, p, s, 15, p.fg()); t.setGravity(Gravity.CENTER); t.setShadowLayer(0, 0, 0, 0); t.setBackground(Ui.round(p.dark() ? 0xFF2C2C30 : 0xFFE4E4E8, Ui.dp(act, 24)));
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, Ui.dp(act, 48), 1); if (bar.getChildCount() > 0) l.leftMargin = Ui.dp(act, 10);
        bar.addView(t, l); return t;
    }
    private void move(float x, float y) {
        ghost.setX(at[0] + x - downX); ghost.setY(at[1] + y - downY);
        TextView now = null; for (TextView t : new TextView[]{remove, uninstall}) if (t != null && y < bar.getHeight() && x >= t.getLeft() && x <= t.getRight()) now = t;
        if (now != over) {
            Prefs p = act.prefs();
            if (over != null) { over.setBackground(Ui.round(p.dark() ? 0xFF2C2C30 : 0xFFE4E4E8, Ui.dp(act, 24))); over.setTextColor(p.fg()); }
            if (now != null) { now.setBackground(Ui.round(p.accent(), Ui.dp(act, 24))); now.setTextColor(p.onAccent()); root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }
            ghost.animate().alpha(now == null ? 1 : .5f).setDuration(100); over = now;
        }
        HomeView.Hit h = now != null ? null : home.hit(x, y, app.key, from);
        if (!Objects.equals(h, hit)) { hit = h; home.preview(h, app.key, from); if (h != null) root.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }
    }
    private void drop() {
        if (over != null && over == remove) { done(); act.change(app, from, null); }
        else if (over != null) { done(); home.settle(); act.startActivity(new Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.cn.getPackageName(), null))); }
        else if (hit != null) { done(); act.change(app, from, hit); }
        else if (from < 0) { done(); home.settle(); Toast.makeText(act, "Drop it on a free spot or an app group", Toast.LENGTH_SHORT).show(); }
        else {
            final View g = ghost; final HomeView h = home; h.preview(null, app.key, from); float[] to = h.where(app.key, from);
            g.animate().x(to == null ? at[0] : to[0]).y(to == null ? at[1] : to[1]).scaleX(1).scaleY(1).setDuration(180).withEndAction(() -> { root.removeView(g); h.settle(); });
            root.removeView(bar); ghost = null;
        }
    }
    private void done() { final View g = ghost; root.removeView(bar); ghost = null; g.animate().alpha(0).scaleX(.9f).scaleY(.9f).setDuration(120).withEndAction(() -> root.removeView(g)); }
    void cancel() { if (moving()) { root.removeView(ghost); root.removeView(bar); ghost = null; home.settle(); } }
}
