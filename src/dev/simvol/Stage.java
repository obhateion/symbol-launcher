package dev.simvol;

import android.graphics.*;
import android.view.*;
import java.util.*;

/** The screen being edited, scaled to the room that is left, with the grid, selection and resize handle drawn at full size on top. */
final class Stage extends ViewGroup {
    /** What the stage needs from the screen it is on. */
    interface Desk { List<El> els(); int sel(); void select(int id); void commit(List<El> l); }
    private final Sheet act; private final Desk desk; private int dp(float v) { return Ui.dp(act, v); }
    HomeView home; private float k = 1, ox, oy, sx, sy; private int id, grip; private boolean far, bad; private El was, goal; private List<El> last; private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
    Stage(Sheet act, Desk desk) { super(act); this.act = act; this.desk = desk; home = new HomeView(act, act.p, act.apps, desk.els(), null); addView(home); }
    /** The element under the finger, or the last one. */
    int held() { return id; }
    void renew() { int t = home.getPaddingTop() - dp(10), b = home.getPaddingBottom() - dp(8); removeView(home); home = new HomeView(act, act.p, act.apps, desk.els(), null); home.bars(t, b); addView(home); }
    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
    @Override protected void onMeasure(int ws, int hs) { Rect s = Ui.screen(act); home.measure(MeasureSpec.makeMeasureSpec(s.width(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(s.height(), MeasureSpec.EXACTLY)); setMeasuredDimension(MeasureSpec.getSize(ws), MeasureSpec.getSize(hs)); }
    @Override protected void onLayout(boolean c, int l, int t, int r, int b) {
        int w = home.getMeasuredWidth(), h = home.getMeasuredHeight(); home.layout(0, 0, w, h); k = Math.min((r - l - dp(24)) / (float) w, (b - t - dp(12)) / (float) h); ox = (r - l - w * k) / 2; oy = dp(4);
        home.setPivotX(0); home.setPivotY(0); home.setScaleX(k); home.setScaleY(k); home.setX(ox); home.setY(oy); final float rad = dp(24) / k;
        home.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), rad); } }); home.setClipToOutline(true);
    }
    private RectF box(int id) { HomeView.Box b = home.box(id); return b == null ? null : new RectF(ox + b.getX() * k, oy + b.getY() * k, ox + (b.getX() + b.getWidth()) * k, oy + (b.getY() + b.getHeight()) * k); }
    private PointF handle(RectF r) { return new PointF(Math.min(getWidth() - dp(16), r.right + dp(4)), r.bottom + dp(4)); }
    @Override protected void dispatchDraw(Canvas g) {
        super.dispatchDraw(g); if (home.stepX() <= home.getPaddingLeft() / 9f) return;
        q.setStyle(Paint.Style.FILL); q.setColor(0x66A8A8AE); float gp = home.stepX() - (home.getWidth() - 2f * home.getPaddingLeft() - 3 * dp(act.p.i("gap"))) / 4;
        for (int y = 1; y < 10; y++) for (int x = 1; x < 4; x++) g.drawCircle(ox + (home.getPaddingLeft() + x * home.stepX() - gp / 2) * k, oy + (home.getPaddingTop() + y * home.stepY() - gp / 2) * k, dp(1.5f), q);
        int s = far ? id : desk.sel(); RectF r = s == 0 ? null : box(s); if (r == null) return;
        r.inset(-dp(3), -dp(3)); q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(dp(2.5f)); q.setColor(bad ? 0xFFFF5A4F : Color.WHITE); float c = Math.min(dp(20), Math.min(r.width(), r.height()) / 2); g.drawRoundRect(r, c, c, q);
        if (far && grip == 0) return;
        PointF h = handle(box(s)); q.setStyle(Paint.Style.FILL); q.setColor(0xFF1A1A1C); g.drawCircle(h.x, h.y, dp(12), q); q.setColor(Color.WHITE); g.drawCircle(h.x, h.y, dp(8), q);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: {
                sx = x; sy = y; far = bad = false; grip = 0; id = 0; last = null; RectF r = desk.sel() == 0 ? null : box(desk.sel());
                if (r != null) { PointF h = handle(r); if (Math.hypot(x - h.x, y - h.y) < dp(26)) { grip = 1; id = desk.sel(); } }
                if (id == 0) { El a = home.at((x - ox) / k, (y - oy) / k); if (a != null) id = a.id; }
                was = id == 0 ? null : El.find(desk.els(), id); goal = was; return true; }
            case MotionEvent.ACTION_POINTER_DOWN: case MotionEvent.ACTION_CANCEL: stop(); return true;
            case MotionEvent.ACTION_MOVE:
                if (was == null) return true;
                if (!far && Math.hypot(x - sx, y - sy) < dp(9)) return true;
                if (!far) { far = true; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }
                drag((x - sx) / k, (y - sy) / k); return true;
            case MotionEvent.ACTION_UP:
                if (was == null) { if (Math.hypot(x - sx, y - sy) < dp(12) && id == 0) desk.select(0); return true; }
                if (!far) { desk.select(id); was = null; return true; }
                List<El> l = bad ? null : last; boolean no = bad; far = bad = false; was = null;
                if (l != null) { desk.commit(l); home.show(desk.els()); } else { home.show(desk.els()); if (no) act.toast("No room there"); }
                act.draw(); return true;
        }
        return true;
    }
    private void stop() { if (far) home.show(desk.els()); far = bad = false; was = null; invalidate(); }
    private void drag(float dx, float dy) {
        El g = was.copy(); int a = Math.round(dx / home.stepX()), b = Math.round(dy / home.stepY());
        if (was.free()) {
            float[] z = El.band(desk.els(), was); float v = dy / home.stepY(), fy = z[0], fh = z[1];
            if (grip == 1) { fh = Math.max(.75f, Math.min(10 - fy, Math.round((fh + v) * 8) / 8f)); g.w = Math.max(1, Math.min(4 - g.x, g.w + a)); } else { fy = Math.max(0, Math.min(10 - fh, Math.round((fy + v) * 8) / 8f)); g.x = Math.max(0, Math.min(4 - g.w, g.x + a)); }
            g.fy = fy; g.fh = fh; g.y = Math.min(9, (int) (fy + .07f)); g.h = Math.max(1, Math.min(10 - g.y, (int) Math.ceil(fy + fh - .07f) - g.y));
        } else if (grip == 1) { g.w = Math.max(g.minW(), Math.min(4 - g.x, g.w + a)); g.h = Math.max(1, Math.min(10 - g.y, g.h + b)); }
        else { g.x = Math.max(0, Math.min(4 - g.w, g.x + a)); g.y = Math.max(0, Math.min(10 - g.h, g.y + b)); }
        if (g.x != goal.x || g.y != goal.y || g.w != goal.w || g.h != goal.h || g.fy != goal.fy || g.fh != goal.fh || last == null) {
            boolean cell = g.x != goal.x || g.y != goal.y || g.w != goal.w || g.h != goal.h; goal = g; List<El> l = El.settle(desk.els(), g, was); bad = l == null;
            if (cell) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if (l != null) { last = l; if (grip == 1) home.show(l); else home.arrange(l, id); }
        }
        if (grip == 0) { HomeView.Box m = home.box(id); float[] z = El.band(desk.els(), was); m.setTranslationZ(dp(8)); m.setAlpha(.88f); m.setX(home.getPaddingLeft() + was.x * home.stepX() + dx); m.setY(home.getPaddingTop() + z[0] * home.stepY() + dy); }
        invalidate();
    }
}
