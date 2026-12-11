package dev.simvol;

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.function.IntConsumer;

/** Round colour palette: angle is the hue, distance from the centre is how vivid it is; the slider below sets brightness. */
final class Wheel extends View {
    private final Paint hue = new Paint(Paint.ANTI_ALIAS_FLAG), white = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] hsv = new float[3]; private final IntConsumer changed; private final float pad;

    Wheel(Context c, int color, IntConsumer changed) {
        super(c); this.changed = changed; pad = Ui.dp(c, 16);
        Color.colorToHSV(color, hsv);
        setContentDescription("Color wheel");
    }
    int color() { return Color.HSVToColor(hsv); }
    float value() { return hsv[2]; }
    void value(float v) { hsv[2] = v; invalidate(); changed.accept(color()); }
    static Shader sweep(float x, float y) { int[] c = new int[13]; for (int i = 0; i < 13; i++) c[i] = Color.HSVToColor(new float[]{i * 30 % 360, 1, 1}); return new SweepGradient(x, y, c, null); }
    @Override protected void onSizeChanged(int w, int h, int a, int b) {
        hue.setShader(sweep(w / 2f, h / 2f));
        white.setShader(new RadialGradient(w / 2f, h / 2f, Math.max(1, Math.min(w, h) / 2f - pad), 0xFFFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP));
    }
    @Override protected void onDraw(Canvas g) {
        float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) - pad;
        g.drawCircle(x, y, r, hue); g.drawCircle(x, y, r, white);
        ink.setStyle(Paint.Style.FILL); ink.setColor(Color.argb((int) ((1 - hsv[2]) * 255), 0, 0, 0)); g.drawCircle(x, y, r, ink);
        double a = Math.toRadians(hsv[0]); float px = x + (float) Math.cos(a) * hsv[1] * r, py = y + (float) Math.sin(a) * hsv[1] * r, d = pad * .85f;
        ink.setColor(color()); g.drawCircle(px, py, d, ink);
        ink.setStyle(Paint.Style.STROKE); ink.setStrokeWidth(pad / 5); ink.setColor(Color.WHITE); g.drawCircle(px, py, d, ink);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) getParent().requestDisallowInterceptTouchEvent(true);
        if (e.getActionMasked() > MotionEvent.ACTION_MOVE) return true;
        float x = e.getX() - getWidth() / 2f, y = e.getY() - getHeight() / 2f, r = Math.min(getWidth(), getHeight()) / 2f - pad;
        hsv[0] = (float) ((Math.toDegrees(Math.atan2(y, x)) + 360) % 360); hsv[1] = Math.min(1, (float) Math.hypot(x, y) / r);
        if (hsv[2] < .05f) hsv[2] = 1;
        invalidate(); changed.accept(color());
        return true;
    }

    static AlertDialog show(Context c, String title, int now, IntConsumer live, IntConsumer done, Runnable cancel) {
        LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(Ui.dp(c, 20), Ui.dp(c, 12), Ui.dp(c, 20), 0);
        SeekBar s = new SeekBar(c);
        Wheel w = new Wheel(c, now, v -> { s.setProgressTintList(ColorStateList.valueOf(v | 0xFF000000)); live.accept(v); });
        l.addView(w, -1, Ui.dp(c, 270));
        TextView t = new TextView(c); t.setText("Brightness"); t.setTextColor(0xFFA8A8AE); t.setTypeface(Prefs.face(c, false)); t.setPadding(Ui.dp(c, 8), Ui.dp(c, 4), 0, Ui.dp(c, 4)); l.addView(t);
        s.setMax(100); s.setProgress(Math.round(w.value() * 100)); s.setContentDescription("Brightness"); s.setThumbTintList(ColorStateList.valueOf(Color.WHITE)); s.setProgressTintList(ColorStateList.valueOf(now));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int i, boolean user) { if (user) w.value(i / 100f); }
            public void onStartTrackingTouch(SeekBar b) {} public void onStopTrackingTouch(SeekBar b) {}
        });
        l.addView(s, -1, Ui.dp(c, 44));
        AlertDialog d = new AlertDialog.Builder(c).setTitle(title).setView(l).setNegativeButton("Cancel", (x, i) -> cancel.run()).setPositiveButton("Done", (x, i) -> done.accept(w.color())).setOnCancelListener(x -> cancel.run()).create();
        d.show();
        d.getWindow().setGravity(Gravity.BOTTOM); d.getWindow().setDimAmount(.2f);
        return d;
    }
}
