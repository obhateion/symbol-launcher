package dev.simvol;

import android.app.NotificationManager;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.media.session.*;
import android.media.session.MediaController;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.*;

/** What the elements draw. Each gets settings scoped to its element; the plate behind it is drawn by HomeView. */
final class Widgets {
    interface Tick { void tick(); }

    /** One or two lines that grow to fit their box. */
    abstract static class Label extends View implements Tick {
        final Prefs p; private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); String[] lines = {}; float[] rel = {1, .85f}; float cap = 400; Typeface face;
        final int fx; private final Typeface mono;
        Label(Context c, Prefs p) { super(c); this.p = p; face = p.font(); fx = p.i("fx"); mono = Prefs.face(c, true); tick(); }
        abstract String[] read();
        @Override public void tick() { String[] n = read(); if (!Arrays.equals(n, lines)) { lines = n; setContentDescription(String.join(", ", n)); invalidate(); } }
        @Override protected void onDraw(Canvas g) {
            float u = getResources().getDisplayMetrics().density, pad = p.i("bg") == 0 ? 2 * u : 18 * u, w = getWidth() - 2 * pad, tall = 0, max = 1; int al = p.i("align");
            q.setTypeface(face); q.setFontFeatureSettings("tnum"); q.setLetterSpacing(cap > 100 ? -.04f : 0); q.setTextSize(100);
            for (int i = 0; i < lines.length; i++) { max = Math.max(max, q.measureText(lines[i]) * rel[i]); tall += rel[i] * 118; }
            float s = Math.min(Math.min(w / max, getHeight() * (lines.length > 1 ? .9f : 1) / tall), (fx > 0 || p.i("face") == 4 ? Math.max(cap, fx == 1 ? 60 : 34) : cap) * u / 100) * p.i("size") / 100f, y = getHeight() / 2f - tall * s / 2;
            q.setTextAlign(al == 0 ? Paint.Align.LEFT : al == 2 ? Paint.Align.RIGHT : Paint.Align.CENTER);
            if (p.on("wall")) q.setShadowLayer(3 * u, 0, 1, 0x99000000);
            for (int i = 0; i < lines.length; i++) { q.setTextSize(100 * rel[i] * s); q.setColor(i == 0 ? this instanceof Clock ? p.head() : p.fg() : p.sub()); y += rel[i] * 118 * s; Fx.text(g, lines[i], al == 0 ? pad : al == 2 ? getWidth() - pad : getWidth() / 2f, y - rel[i] * 26 * s, q, fx, u, mono); }
        }
    }
    static String time(Context c, Prefs p) { int f = p.i("clockFmt"); return android.text.format.DateFormat.format(f == 2 || f == 0 && android.text.format.DateFormat.is24HourFormat(c) ? "HH:mm" : "h:mm", new Date()).toString(); }
    static final class Clock extends Label { Clock(Context c, Prefs p) { super(c, p); if (p.i("style") == 2 && p.i("face") == 0) face = Prefs.face(c, true); } String[] read() { return new String[]{time(getContext(), p)}; } }
    static final class Day extends Label {
        Day(Context c, Prefs p) { super(c, p); cap = p.i("style") == 0 ? 400 : p.i("style") == 1 ? 18 : 22; }
        private String f(String s) { return new java.text.SimpleDateFormat(s, Locale.ENGLISH).format(new Date()); }
        String[] read() {
            String d = f(new String[]{"d MMMM", "d MMM", "dd.MM"}[p.i("dateFmt")]); boolean w = p.on("weekday"); int s = p.i("style");
            String[] r = s == 0 ? new String[]{f("d")} : !w ? new String[]{d} : s == 1 ? new String[]{f("EEEE"), d} : new String[]{f("EEEE") + ", " + d};
            if (p.on("upper")) for (int i = 0; i < r.length; i++) r[i] = r[i].toUpperCase(Locale.ENGLISH);
            return r;
        }
    }

    static final class Battery extends View implements Tick {
        /** Wide display fonts must still fit inside the dial. */
        private void fit(String s, float max) { float w = q.measureText(s); if (w > max) q.setTextSize(q.getTextSize() * max / w); }
        private final Prefs p; private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); private int level = -1; private boolean plug;
        Battery(Context c, Prefs p) { super(c); this.p = p; tick(); }
        @Override public void tick() {
            BatteryManager b = getContext().getSystemService(BatteryManager.class); int l = b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY); boolean c = b.isCharging();
            if (l != level || c != plug) { level = l; plug = c; setContentDescription("Battery " + l + "%" + (c ? ", charging" : "")); invalidate(); }
        }
        @Override protected void onDraw(Canvas g) {
            int style = p.i("style"), n = p.i("battSeg"), cap = p.i("battCap"); float W = getWidth(), H = getHeight(), d = getResources().getDisplayMetrics().density;
            q.setTypeface(p.font()); q.setStyle(Paint.Style.FILL); q.setStrokeCap(Paint.Cap.ROUND);
            if (style == 0) {
                float r = (Math.min(W, H) / 2 - 9 * d) * p.i("size") / 100f, u = r / 70, cx = W / 2, cy = H / 2; int at = Math.round(level * (n - 1) / 100f);
                q.setStrokeWidth(Math.min(4, 125f / n) * u);
                for (int i = 0; i < n; i++) { double w = Math.toRadians(135 + i * 270.0 / (n - 1)); float x = (float) Math.cos(w), y = (float) Math.sin(w), in = (i == at ? 56 : 61) * u; q.setColor(i == at ? p.accent() : i < at ? p.marks() : p.mute()); g.drawLine(cx + x * in, cy + y * in, cx + x * r, cy + y * r, q); }
                q.setTextAlign(Paint.Align.CENTER); q.setTextSize(44 * u); q.setLetterSpacing(-0.04f); q.setColor(p.fg()); fit(String.valueOf(level), 82 * u); Fx.text(g, String.valueOf(level), cx, cy + 12 * u, q, p.i("fx"), d, Prefs.face(getContext(), true));
                String s = cap == 0 ? "" : plug ? "charging" : cap == 1 ? "%" : "battery";
                if (r > 40 * d) { q.setTextSize(Math.max(11 * d, 13 * u)); q.setLetterSpacing(0); q.setColor(p.sub()); g.drawText(s, cx, cy + 34 * u, q); }
            } else if (style == 1) {
                float pad = p.i("bg") == 0 ? 2 * d : 18 * d; String s = level + (cap == 1 ? "%" : "");
                q.setTextAlign(Paint.Align.LEFT); q.setTextSize(26 * d); q.setColor(p.fg()); g.drawText(s, pad, H / 2 + 9 * d, q);
                float x = pad + q.measureText(s) + 14 * d, w = W - pad - x; int k = Math.min(n, Math.max(3, (int) (w / (5 * d)))), on = Math.round(level * k / 100f); float e = w / k;
                q.setStrokeWidth(e * .42f);
                for (int i = 0; i < k; i++) { q.setColor(plug && i == on - 1 ? p.accent() : i < on ? p.marks() : p.mute()); g.drawLine(x + (i + .5f) * e, H / 2 - 11 * d, x + (i + .5f) * e, H / 2 + 11 * d, q); }
            } else {
                String s = level + (cap == 1 ? "%" : ""); q.setTextAlign(Paint.Align.CENTER); q.setLetterSpacing(-.03f); q.setTextSize(100); float z = Math.min(H * .72f, W * .74f / q.measureText(s) * 100) * p.i("size") / 100f;
                q.setTextSize(z); q.setColor(plug ? p.accent() : p.fg()); Fx.text(g, s, W / 2, H / 2 + z * .35f, q, p.i("fx"), d, Prefs.face(getContext(), true)); q.setLetterSpacing(0);
            }
        }
    }

    static final class Year extends View implements Tick {
        private final Prefs p; private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); private int day, days;
        Year(Context c, Prefs p) { super(c); this.p = p; tick(); }
        @Override public void tick() {
            Calendar n = Calendar.getInstance(); int per = p.i("yearPer");
            int d = per == 0 ? n.get(Calendar.DAY_OF_YEAR) : per == 1 ? n.get(Calendar.DAY_OF_MONTH) : (n.get(Calendar.DAY_OF_WEEK) + 5) % 7 + 1;
            int max = per == 0 ? n.getActualMaximum(Calendar.DAY_OF_YEAR) : per == 1 ? n.getActualMaximum(Calendar.DAY_OF_MONTH) : 7;
            if (d != day || max != days) { day = d; days = max; setContentDescription("Day " + day + " of " + days); invalidate(); }
        }
        @Override protected void onDraw(Canvas g) {
            float u = getResources().getDisplayMetrics().density, w = getWidth(), h = getHeight(), pad = (p.i("bg") == 0 ? 4 : 17) * u; int cap = p.i("yearCap"), per = p.i("yearPer");
            String a = cap == 0 ? String.valueOf(day) : cap == 1 ? String.valueOf(days - day) : Math.round(day * 100f / days) + "%", b = cap == 0 ? new String[]{"day of year", "day of month", "day of week"}[per] : cap == 1 ? "days left" : "passed";
            q.setTypeface(p.font()); q.setStyle(Paint.Style.FILL); boolean tall = h > 100 * u;
            if (p.i("style") == 1) {
                String s = cap == 3 ? Math.round(day * 100f / days) + "%" : a; float y = tall ? h / 2 + 24 * u : h / 2, x = pad;
                q.setTextAlign(Paint.Align.LEFT); q.setTextSize(Math.min(26 * u, w / 3.2f)); q.setColor(p.fg()); g.drawText(s, pad, h / 2 + (tall ? 0 : 9 * u), q);
                if (!tall) x += q.measureText(s) + 16 * u;
                if (w - pad - x < 24 * u) return;
                q.setStrokeCap(Paint.Cap.ROUND); q.setStrokeWidth(5 * u); q.setColor(p.mute()); g.drawLine(x, y, w - pad, y, q); q.setColor(p.accent()); g.drawLine(x, y, x + (w - pad - x) * day / days, y, q);
                return;
            }
            boolean show = cap != 3 && tall; float top = tall ? pad : 8 * u, aw = w - 2 * pad, ah = h - 2 * top - (show ? 36 * u : 0);
            int cols = per == 2 ? 4 : per == 1 ? 7 : 12; while (cols < 130 && aw / cols * Math.ceil(days / (double) cols) > ah) cols++;
            float s = aw / cols, dot = p.i("yearDot") / 200f, y0 = top + (show ? 0 : Math.max(0, (ah - s * (float) Math.ceil(days / (double) cols)) / 2)); boolean bright = p.on("yearBright");
            for (int i = 0; i < days; i++) { boolean now = i == day - 1; q.setColor(now ? p.accent() : i < day == bright ? p.marks() : p.mute()); g.drawCircle(pad + (i % cols + .5f) * s, y0 + (i / cols + .5f) * s, s * (now ? Math.min(.49f, dot + .17f) : dot), q); }
            if (!show) return;
            q.setTextAlign(Paint.Align.LEFT); q.setTextSize(24 * u); q.setColor(p.fg()); Fx.text(g, a, pad, h - pad, q, p.i("fx"), u, Prefs.face(getContext(), true)); float used = q.measureText(a);
            q.setTextSize(13 * u); if (w - 2 * pad - used > q.measureText(b) + 8 * u) { q.setTextAlign(Paint.Align.RIGHT); q.setTextSize(13 * u); q.setColor(p.sub()); g.drawText(b, w - pad, h - pad, q); }
        }
    }

    /** Title and position come from the current media session; the wave itself is a drawing seeded by the title. */
    static final class Music extends LinearLayout {
        private final Prefs p; private final boolean live, wave; private final TextView title, time; private final Wave clip; private final ImageView btn;
        private final AudioManager am; private MediaController mc; private final ComponentName cn; private final MediaSessionManager sm; private boolean granted;
        private final Runnable tick = new Runnable() { public void run() { show(); postDelayed(this, 1000); } };
        private final MediaSessionManager.OnActiveSessionsChangedListener sessions = this::pick;

        Music(Context c, Prefs p, HomeView.Host host) {
            super(c); this.p = p; this.wave = p.i("style") == 0; live = host != null;
            am = c.getSystemService(AudioManager.class); sm = c.getSystemService(MediaSessionManager.class); cn = new ComponentName(c, MediaAccess.class);
            boolean tiny = p.el.w == 1, tall = p.el.h > 1 && !tiny, plate = p.i("bg") != 0; int b = Ui.dp(c, tall ? 52 : 46);
            setGravity(Gravity.CENTER_VERTICAL); if (!tiny) setPadding(Ui.dp(c, plate ? 14 : 2), tall ? Ui.dp(c, 14) : 0, Ui.dp(c, plate ? 18 : 2), tall ? Ui.dp(c, 14) : 0); else setGravity(Gravity.CENTER);
            btn = new ImageView(c);
            btn.setBackground(Ui.press(Ui.round(tiny && p.i("bg") == 3 ? 0 : p.button(), b / 2f))); btn.setColorFilter(tiny && p.i("bg") == 3 ? p.fg() : p.onButton()); btn.setScaleType(ImageView.ScaleType.CENTER);
            title = Ui.text(c, p, "", 14, p.fg()); title.setMaxLines(1); title.setEllipsize(TextUtils.TruncateAt.END);
            time = Ui.text(c, p, "", 13, p.sub()); time.setTypeface(Prefs.face(c, true));
            clip = new Wave(c);
            if (tiny) addView(btn, b, b);
            else {
                LinearLayout top = new LinearLayout(c); top.addView(title, new LayoutParams(0, -2, 1)); top.addView(time);
                LinearLayout col = new LinearLayout(c); col.setOrientation(VERTICAL); col.setGravity(Gravity.CENTER_VERTICAL); col.addView(top, -1, -2);
                if (wave) { LayoutParams lp = tall ? new LayoutParams(-1, 0, 1) : new LayoutParams(-1, Ui.dp(c, 26)); lp.topMargin = Ui.dp(c, 4); if (tall) lp.bottomMargin = Ui.dp(c, 8); col.addView(clip, lp); }
                LinearLayout keys = tall ? new LinearLayout(c) : this; int more = p.i("musBtns");
                if (tall) {
                    setOrientation(VERTICAL); addView(col, new LayoutParams(-1, 0, 1)); keys.setGravity(Gravity.CENTER); addView(keys, -1, -2);
                    if (more == 2) keys.addView(skip(c, false), b, b);
                    keys.addView(btn, b, b);
                } else {
                    addView(btn, b, b);
                    LayoutParams lp = new LayoutParams(0, -2, 1); lp.leftMargin = Ui.dp(c, 14); addView(col, lp);
                    if (more == 2 && p.el.w > 2) addView(skip(c, false), Ui.dp(c, 42), b);
                }
                if (more > 0) keys.addView(skip(c, true), tall ? b : Ui.dp(c, 42), b);
            }
            if (live) {
                btn.setOnClickListener(v -> toggle());
                setOnClickListener(v -> {
                    if (!granted) host.access();
                    else if (mc != null && mc.getSessionActivity() != null) try { mc.getSessionActivity().send(getContext(), 0, null, null, null, null, Build.VERSION.SDK_INT < 34 ? null : android.app.ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()); } catch (android.app.PendingIntent.CanceledException e) { android.util.Log.w("simvol", "player", e); }
                });
            }
            show();
        }
        private View skip(Context c, boolean next) {
            ImageView i = new ImageView(c); i.setImageResource(R.drawable.next); i.setColorFilter(p.fg()); i.setScaleType(ImageView.ScaleType.CENTER); i.setScaleX(next ? 1 : -1);
            i.setContentDescription(next ? "Next track" : "Previous track");
            if (live) i.setOnClickListener(v -> {
                if (mc != null) { if (next) mc.getTransportControls().skipToNext(); else mc.getTransportControls().skipToPrevious(); }
                else for (int a = 0; a < 2; a++) am.dispatchMediaKeyEvent(new KeyEvent(a, next ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PREVIOUS));
            });
            return i;
        }
        private void toggle() {
            boolean play = !playing();
            if (mc != null) { if (play) mc.getTransportControls().play(); else mc.getTransportControls().pause(); }
            else for (int a = 0; a < 2; a++) am.dispatchMediaKeyEvent(new KeyEvent(a, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
            postDelayed(this::show, 300);
        }
        private boolean playing() { PlaybackState s = mc == null ? null : mc.getPlaybackState(); return s != null ? s.getState() == PlaybackState.STATE_PLAYING : am.isMusicActive(); }
        private void pick(List<MediaController> l) {
            mc = null;
            if (l != null) for (MediaController m : l) {
                PlaybackState s = m.getPlaybackState();
                if (mc == null || s != null && s.getState() == PlaybackState.STATE_PLAYING) { mc = m; if (s != null && s.getState() == PlaybackState.STATE_PLAYING) break; }
            }
            show();
        }
        @Override public void onVisibilityAggregated(boolean v) {
            super.onVisibilityAggregated(v);
            removeCallbacks(tick); sm.removeOnActiveSessionsChangedListener(sessions);
            if (!v) return;
            granted = getContext().getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(cn);
            if (granted) try { sm.addOnActiveSessionsChangedListener(sessions, cn); pick(sm.getActiveSessions(cn)); } catch (SecurityException e) { granted = false; }
            if (!granted) mc = null;
            post(tick);
        }
        @Override protected void onDetachedFromWindow() { removeCallbacks(tick); sm.removeOnActiveSessionsChangedListener(sessions); super.onDetachedFromWindow(); }
        private void show() {
            MediaMetadata m = mc == null ? null : mc.getMetadata(); PlaybackState s = mc == null ? null : mc.getPlaybackState();
            String t = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_TITLE), a = m == null ? null : m.getString(MediaMetadata.METADATA_KEY_ARTIST);
            String text = t != null ? a == null || a.isEmpty() || !p.on("musArtist") ? t : t + ", " + a : !granted && live ? "Show track title" : playing() ? "Music is playing" : "Nothing playing";
            if (!text.contentEquals(title.getText())) title.setText(text);
            long d = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION), at = s == null ? 0 : s.getPosition();
            if (s != null && s.getState() == PlaybackState.STATE_PLAYING) at += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
            if (d > 0) at = Math.min(at, d); String clock = t == null || at < 0 || !p.on("musTime") ? "" : at < 3600000 ? String.format(Locale.ROOT, "%d:%02d", at / 60000, at / 1000 % 60) : String.format(Locale.ROOT, "%d:%02d:%02d", at / 3600000, at / 60000 % 60, at / 1000 % 60);
            if (!clock.contentEquals(time.getText())) time.setText(clock);
            boolean on = playing();
            if (!Boolean.valueOf(on).equals(btn.getTag())) { btn.setTag(on); btn.setImageResource(on ? R.drawable.pause : R.drawable.play); } btn.setContentDescription(on ? "Pause" : "Play");
            clip.set(t == null ? 1 : t.hashCode(), d > 0 ? Math.max(0, Math.min(1, at / (float) d)) : 0);
        }
        private final class Wave extends View {
            private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); private int seed = 1; private float at;
            Wave(Context c) { super(c); }
            void set(int s, float a) { if (s != seed || a != at) { seed = s; at = a; invalidate(); } }
            @Override protected void onDraw(Canvas g) {
                float u = getResources().getDisplayMetrics().density, h = getHeight(); int n = (int) (getWidth() / (4 * u)); double f = (seed & 255) / 40.0;
                for (int i = 0; i < n; i++) {
                    double v = Math.abs(Math.sin(i * 1.7 + f) * .35 + Math.sin(i * .39 + f * 2) * .65) * (i % 16 < 2 ? 1 : .8);
                    float b = (float) (3 * u + v * (h - 4 * u));
                    q.setColor(i < at * n ? p.accent() : p.mute());
                    g.drawRoundRect(i * 4 * u, (h - b) / 2, (i * 4 + 2) * u, (h + b) / 2, u, u, q);
                }
            }
        }
    }
}
