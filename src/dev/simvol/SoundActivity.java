package dev.simvol;

import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** Sound and vibration: which sounds the phone uses, vibration on or off, and how strong it is. */
public final class SoundActivity extends Sheet {
    private boolean want, busy; private ScrollView scroll;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); p = new Prefs(this); apps = Apps.get(this); getWindow().setDecorFitsSystemWindows(false); getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.BLACK)); getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setPadding(dp(20), 0, dp(8), 0); TextView t = text("Sound and vibration", 26, FG); Ui.fit(t, 26, 0); t.setGravity(Gravity.CENTER_VERTICAL); bar.addView(t, new LinearLayout.LayoutParams(0, -1, 1)); bar.addView(button("Done", 0, FG, this::finish), dp(80), dp(48)); root.addView(bar, -1, dp(52));
        scroll = new ScrollView(this); scroll.setVerticalScrollBarEnabled(false); body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(16), dp(12), dp(16), dp(28)); scroll.addView(body); root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        root.setOnApplyWindowInsetsListener((v, in) -> { Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout()); root.setPadding(0, i.top, 0, i.bottom); return WindowInsets.CONSUMED; });
        setContentView(root); draw();
    }
    @Override protected void onResume() { super.onResume(); if (want && Sound.may(this)) { want = false; choose(true); } else want = false; draw(); }
    @Override protected void onStop() { super.onStop(); Sound.stop(this); }
    @Override void live() {}
    private void radio(String name, String what, boolean on, Runnable r) {
        LinearLayout l = row(name); l.setBackground(Ui.press(null)); if (what != null) { TextView t = text(what, 14, SUB); t.setPadding(0, 0, dp(12), 0); l.addView(t); }
        RadioButton b = new RadioButton(this); b.setChecked(on); b.setClickable(false); b.setFocusable(false); b.setButtonTintList(new android.content.res.ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{p.accent(), 0xFF6C6C72})); b.jumpDrawablesToCurrentState(); l.addView(b); l.setSelected(on); l.setOnClickListener(v -> { if (!busy) r.run(); }); card.addView(l, -1, -2);
    }
    @Override void draw() {
        int y = scroll.getScrollY(); body.removeAllViews(); card = null; boolean on = Sound.on(this), vib = Sound.vibrates(this); TextView t;
        group("Sound theme"); radio("Keys", "Mechanical keyboard", on, () -> { if (!on) choose(true); }); radio("Phone default", null, !on, () -> { if (on) choose(false); });
        t = text(busy ? "One moment" : on ? Setup.sp(this).getBoolean("keys", false) ? "Lock, charging, tap and the vibration of notifications and calls change after a restart." : "Ringtone, notifications and alarm. The other sounds and their vibration need root." : "Keys changes the ringtone, notifications and alarm. With root, also lock, charging, tap and vibration.", 13, SUB); t.setPadding(0, 0, 0, dp(12)); card.addView(t);
        group("Vibration"); LinearLayout l = row("Vibration"); l.addView(sw(vib)); l.setOnClickListener(v -> back(() -> Sound.vibrates(this, !vib))); card.addView(l, -1, -2);
        if (vib) { t = text("Strength", 16, FG); t.setPadding(0, dp(12), 0, dp(8)); card.addView(t); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44)); lp.bottomMargin = dp(12); card.addView(pills(new String[]{"Light", "Medium", "Strong"}, Sound.force(this), i -> back(() -> { boolean ok = Sound.force(this, i); runOnUiThread(() -> Sound.play(this, "notification")); return ok; }), 44), lp); }
        group("Listen to Keys"); for (String[] s : Sound.ALL) { LinearLayout a = action(s[1], () -> Sound.play(this, s[0])); ImageView i = new ImageView(this); i.setImageResource(R.drawable.play); i.setColorFilter(SUB); a.addView(i, dp(18), dp(18)); }
        scroll.post(() -> scroll.scrollTo(0, y));
    }
    private interface Job { boolean run(); }
    /** Android may ask root for this, so it never runs on the main thread. */
    private void back(Job j) { if (busy) return; busy = true; new Thread(() -> { boolean ok = j.run(); runOnUiThread(() -> { busy = false; if (isDestroyed()) return; if (!ok) toast("This phone didn’t allow it"); draw(); }); }, "sound").start(); }
    private void choose(boolean keys) {
        if (keys && !Sound.may(this)) { want = true; toast("Allow Symbol to change system settings"); try { startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName()))); } catch (ActivityNotFoundException e) { want = false; } return; }
        Sound.stop(this); busy = true; draw(); Context c = getApplicationContext();
        new Thread(() -> {
            boolean ok = true; if (keys) ok = Sound.apply(c); else Sound.restore(c); int more = ok ? Setup.keys(c, keys) : Setup.NONE; boolean good = ok;
            runOnUiThread(() -> { busy = false; if (isDestroyed()) return; draw(); if (!good) toast("Couldn’t change the sounds"); else if (more == Setup.DONE) new AlertDialog.Builder(this).setTitle(keys ? "Keys is on" : "Phone sounds are back").setMessage("The ringtone, notifications and alarm have changed. Restart the phone for the rest: lock, charging, tap and vibration.").setPositiveButton("OK", null).show(); else if (more == Setup.FAILED) toast("Only the ringtone, notifications and alarm changed"); if (good && keys) Sound.play(this, "notification"); });
        }, "sounds").start();
    }
}
