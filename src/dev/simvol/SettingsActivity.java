package dev.simvol;

import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class SettingsActivity extends Sheet {
    private FrameLayout main; private View strip; private Preview preview; private ScrollView scroll; private int rev;
    private final Runnable changed = this::draw;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        p = new Prefs(this); apps = Apps.get(this); getWindow().setDecorFitsSystemWindows(false);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        View top = black(), bottom = black(); root.addView(top, -1, 0);
        LinearLayout top2 = new LinearLayout(this); top2.setBackgroundColor(Color.BLACK); top2.setGravity(Gravity.CENTER_VERTICAL); top2.setPadding(dp(20), 0, dp(20), dp(6)); top2.addView(text("Symbol", 30, FG), new LinearLayout.LayoutParams(0, -2, 1)); main = new FrameLayout(this); top2.addView(main, dp(64), dp(44)); root.addView(top2, -1, dp(50));
        LinearLayout strip = new LinearLayout(this); this.strip = strip; preview = new Preview(this);
        strip.addView(black(), new LinearLayout.LayoutParams(0, -1, 1)); strip.addView(preview, -2, -1); strip.addView(black(), new LinearLayout.LayoutParams(0, -1, 1)); root.addView(strip, -1, Ui.share(this, 310, .38f));
        scroll = new ScrollView(this); scroll.setBackgroundColor(Color.BLACK); scroll.setVerticalScrollBarEnabled(false);
        body = new LinearLayout(this); body.setOrientation(LinearLayout.VERTICAL); body.setPadding(dp(16), dp(16), dp(16), dp(24)); scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1)); root.addView(bottom, -1, 0);
        root.setOnApplyWindowInsetsListener((v, in) -> {
            Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            top.getLayoutParams().height = i.top + dp(8); bottom.getLayoutParams().height = i.bottom; top.requestLayout(); bottom.requestLayout(); return WindowInsets.CONSUMED;
        });
        setContentView(root); apps.listen(changed); draw(); if (b == null && TourActivity.due(p)) startActivity(new Intent(this, TourActivity.class));
    }
    @Override protected void onDestroy() { apps.unlisten(changed); super.onDestroy(); }
    @Override protected void onResume() { super.onResume(); if (rev != p.rev()) draw(); }
    @Override void live() { preview.show(); rev = p.rev(); }
    @Override protected void onActivityResult(int q, int r, Intent d) { android.net.Uri u = r == RESULT_OK && d != null ? d.getData() : null; if (u != null && (q == SAVE || q == SAVE_APPS)) store(u, q == SAVE_APPS); if (u != null && q == OPEN) openTheme(u, this::draw); if (r == RESULT_OK && q == FONT && d != null && d.getData() != null) bring(d.getData(), true, n -> { p.str2("fontFile", n); p.set("font", 3); toast("Font added"); draw(); }); draw(); }

    private static final int SAVE = 4, SAVE_APPS = 5;
    private void save(int code) { try { startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE, "My theme.symbol"), code); } catch (ActivityNotFoundException e) { toast("No file picker found"); } }
    private void store(android.net.Uri u, boolean with) {
        new Thread(() -> { String say; try (java.io.OutputStream o = getContentResolver().openOutputStream(u, "wt")) { Pack.write(this, o, with); say = "Theme saved"; } catch (java.io.IOException | org.json.JSONException | RuntimeException e) { android.util.Log.w("simvol", "theme save", e); say = "Couldn’t save the theme"; } String t = say; runOnUiThread(() -> toast(t)); }, "save").start();
    }
    @Override protected void onPause() { super.onPause(); if (!Power.off(this)) Power.later(this); }
    private void power(boolean on) {
        Power.set(this, on); draw();
        if (on) { RoleManager rm = getSystemService(RoleManager.class); body.postDelayed(() -> { if (!isFinishing() && !rm.isRoleHeld(RoleManager.ROLE_HOME)) startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), HOME); }, 900); }
    }
    @Override void draw() {
        boolean off = Power.off(this); Switch ms = sw(!off); ms.setScaleX(1.25f); ms.setScaleY(1.25f); ms.jumpDrawablesToCurrentState(); main.removeAllViews(); main.addView(ms, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); main.setContentDescription(off ? "Symbol is off" : "Symbol is on"); main.setOnClickListener(v -> power(off)); strip.setVisibility(off ? View.GONE : View.VISIBLE);
        if (off) {
            body.removeAllViews(); rev = p.rev(); newCard(0); TextView t = text("Symbol is off", 20, FG); t.setPadding(0, dp(14), 0, dp(8)); card.addView(t);
            TextView d = text("The phone is back to its own home screen, wallpaper, colors and lock screen clock. Your screens and settings are kept.", 15, SUB); d.setPadding(0, 0, 0, dp(16)); d.setLineSpacing(dp(3), 1); card.addView(d);
            TextView b = button("Turn on", p.accent(), p.onAccent(), () -> power(true)); card.addView(b, -1, dp(52)); body.addView(new Space(this), 1, dp(8)); TextView n = text("Android asks once to make Symbol the home screen again.", 13, SUB); n.setGravity(Gravity.CENTER); n.setPadding(dp(16), dp(14), dp(16), 0); body.addView(n); return;
        }
        int y = scroll.getScrollY(); preview.show(); rev = p.rev(); body.removeAllViews(); card = null;
        RoleManager rm = getSystemService(RoleManager.class); boolean home = rm.isRoleHeld(RoleManager.ROLE_HOME);
        if (!home) { newCard(0); action("Set as home screen", () -> startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), HOME)); body.addView(new Space(this), 1, dp(14)); card = null; }
        body.addView(pills(new String[]{"Terminal", "Standard"}, p.mode(), i -> { p.mode(i); draw(); }, 48), new LinearLayout.LayoutParams(-1, dp(48)));
        TextView hint = text("Each has its own screen and look", 13, SUB); hint.setGravity(Gravity.CENTER); hint.setPadding(0, dp(10), 0, 0); body.addView(hint);
        newCard(14);
        LinearLayout go = action("Edit screen", () -> startActivity(new Intent(this, EditorActivity.class))); go.addView(text("Move, add, style", 14, SUB));
        accent();

        group("Accent strength");
        int lv = p.strength(); card.addView(pills(new String[]{"1", "2", "3", "4", "5"}, lv - 1, i -> { p.strength(i + 1); Power.later(this); draw(); }, 48), -1, dp(48)); card.setPadding(dp(18), dp(16), dp(18), dp(4));
        TextView lt = text(new String[]{"Only small marks", "The play button and small marks", "Also secondary text, art and the shade", "Also the clock, icons and stronger system colors", "Everywhere, with tinted panels"}[lv - 1], 14, SUB); lt.setPadding(0, dp(12), 0, dp(4)); card.addView(lt);
        for (String[] w : new String[][]{{"home", "Home screen"}, {"list", "App list"}, {"lock", "Lock screen"}, {"system", "Shade, volume and system"}}) {
            if (w[0].equals("system") && !Power.mayTheme(this)) continue; LinearLayout l = row(w[1]); boolean on = p.uses(w[0]); l.addView(sw(on)); l.setOnClickListener(v -> { p.uses(w[0], !on); if (w[0].equals("system")) Power.later(this); draw(); }); card.addView(l, -1, -2);
        }

        group("Lock screen");
        LinearLayout lk = action("Edit lock screen", () -> startActivity(new Intent(this, EditorActivity.class).putExtra("lock", true))); boolean on = LockWallpaper.active(this); lk.addView(text(on ? "In use" : "Not in use", 14, on ? p.accent() : SUB));
        if (!on) action("Use it on the lock screen", () -> {
            try { startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, LockWallpaper.class))); } catch (ActivityNotFoundException e) { toast("This phone has no live wallpaper screen"); }
        });
        if (LockWallpaper.mayHide(this)) { LinearLayout hl = row("Hide the system clock and date"); Switch hs = sw(LockWallpaper.hidden(this)); hl.addView(hs); hl.setOnClickListener(v -> { LockWallpaper.hide(this, !LockWallpaper.hidden(this)); draw(); }); card.addView(hl, -1, -2); }

        group("Home screen");
        toggle("bar", "Show status bar"); TextView t = text("Symbol already shows the time and battery, so on the home screen the bar blends into the background.", 13, SUB); t.setPadding(0, 0, 0, dp(12)); card.addView(t);
        slider("side", "Side margins", ""); slider("gap", "Space between elements", "");

        group("App list");
        LinearLayout al = action("Edit app list", () -> startActivity(new Intent(this, DrawerActivity.class))); al.addView(text("What a swipe up opens", 14, SUB));

        group("Sound and vibration");
        LinearLayout so = action("Sounds", () -> startActivity(new Intent(this, SoundActivity.class))); so.addView(text(Sound.on(this) ? "Keys" : "Phone default", 14, SUB));

        group("Icons");
        seg("icons", "Style", "None", "Outline", "Gray", "Color");
        if (p.i("icons") == 1) slider("iconRound", "Icon corner radius", "%");

        group("Font");
        int fn = p.i("font"); String mine = p.sp.getString(p.mode() + ".fontFile", ""); LinearLayout fr = action("Font", () -> fonts("Font everywhere", "Symbol 10:45", false, fn + 1, mine, (f, file) -> { if (file != null) p.str2("fontFile", file); p.set("font", f - 1); draw(); }));
        TextView fv = text(fn == 3 ? fontTitle(mine) : new String[]{"Geist", "Geist Mono", "System"}[fn], 15, SUB); fv.setTypeface(p.font()); fr.addView(fv);
        for (String x : ownFonts()) font(fontTitle(x), Prefs.fontFile(this, x), fn == 3 && x.equals(mine), () -> { p.str2("fontFile", x); p.set("font", 3); }, () -> { new java.io.File(Prefs.fontDir(this), x).delete(); Prefs.forgetFont(x); p.touch(); draw(); });
        action("Add a font file", this::addFontFile); TextView ft = text("Used everywhere. Any element can also have its own font in Edit screen.", 13, SUB); ft.setPadding(0, 0, 0, dp(12)); card.addView(ft);

        group("Background");
        toggle("wall", "Show wallpaper");
        if (p.on("wall")) slider("dim", "Wallpaper dimming", "%"); else colors("bg", "Color", 0xFF000000, 0xFF141416, 0xFF0E1A2B, 0xFF10201A, 0xFFE9E9EC, 0xFFFFFFFF);

        group("Theme");
        action("Save theme file", () -> new AlertDialog.Builder(this).setTitle("Save theme file").setMessage("Screens, app list, lock screen, colors, and your own fonts and pictures go into one file.\n\nInclude the choice of apps on your screens? Without it, another phone puts its own apps in the same places.").setNeutralButton("Cancel", null).setNegativeButton("Without apps", (d, w) -> save(SAVE)).setPositiveButton("With apps", (d, w) -> save(SAVE_APPS)).show());
        action("Open theme file", () -> pick(OPEN, "*/*"));
        if (Pack.before(this).isFile()) action("Go back to the previous theme", () -> new AlertDialog.Builder(this).setMessage("Bring back the theme you had before opening the last file? Changes made since then will be lost.").setNegativeButton("Cancel", null).setPositiveButton("Go back", (d, w) -> { try { Pack.back(this); toast("Previous theme is back"); } catch (java.io.IOException | org.json.JSONException | RuntimeException e) { android.util.Log.w("simvol", "theme back", e); toast("Couldn’t bring it back"); } draw(); }).show());
        action("Copy theme code", () -> { getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Symbol", p.export())); toast("Theme code copied"); });
        action("Paste theme code", () -> {
            ClipData d = getSystemService(ClipboardManager.class).getPrimaryClip(); CharSequence s = d == null || d.getItemCount() == 0 ? null : d.getItemAt(0).getText();
            if (s != null && p.load(s.toString())) { draw(); toast("Theme applied"); } else toast("No theme code on the clipboard");
        });
        action("Reset this mode", () -> new AlertDialog.Builder(this).setMessage("Reset " + (p.mode() == 0 ? "Terminal" : "Standard") + " to its original screen and look?").setNegativeButton("Cancel", null).setPositiveButton("Reset", (d, w) -> { p.reset(); draw(); }).show());
        action("Phone setup", () -> startActivity(new Intent(this, SetupActivity.class)));
        action("Take the tour", () -> startActivity(new Intent(this, TourActivity.class)));
        if (home) action("Change home screen", () -> startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS)));
        scroll.post(() -> scroll.scrollTo(0, y));
    }
    static final int[] COLORS = {0xFFFFB224, 0xFFFF8A3D, 0xFFFF5A4F, 0xFFFF7EB6, 0xFFB79CFF, 0xFF8DB8FF, 0xFF5ED3E0, 0xFF5FE08A, 0xFFC6E84A, 0xFFD9C7A0, 0xFFF5F5F7};
    static final String[] COLOR_NAMES = {"Amber", "Orange", "Red", "Pink", "Violet", "Blue", "Cyan", "Green", "Lime", "Sand", "White"};
    private void accent() {
        newCard(14); card.setPadding(dp(10), dp(16), dp(10), dp(10));
        LinearLayout h = new LinearLayout(this); h.setPadding(dp(8), 0, dp(8), dp(8));
        h.addView(text("Accent color", 16, FG), new LinearLayout.LayoutParams(0, -2, 1));
        card.addView(h);
        boolean known = false;
        LinearLayout row = null;
        for (int i = 0; i < 12; i++) {
            if (i % 6 == 0) card.addView(row = new LinearLayout(this), -1, dp(50));
            if (i < 11) { int c = COLORS[i]; known |= c == p.accent(); dot(row, c, c == p.accent(), COLOR_NAMES[i], () -> { p.accent(c); draw(); }); }
            else {
                View plus = rainbow(!known, "Custom color");
                plus.setOnClickListener(v -> wheel("Accent color", p.accent(), p::accent));
                row.addView(plus, new LinearLayout.LayoutParams(0, -1, 1));
            }
        }
    }

    private void font(String name, Typeface face, boolean on, Runnable use, Runnable delete) {
        LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); l.setMinimumHeight(dp(52)); l.setBackground(Ui.press(null));
        TextView t = text(name, 18, on ? p.accent() : FG); if (face != null) t.setTypeface(face); t.setMaxLines(1); t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        l.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); l.setSelected(on);
        if (delete != null) { TextView d = text("Delete", 14, SUB); d.setGravity(Gravity.CENTER); d.setPadding(dp(12), 0, 0, 0); d.setOnClickListener(v -> new AlertDialog.Builder(this).setMessage("Delete the font " + name + "?").setNegativeButton("Cancel", null).setPositiveButton("Delete", (x, w) -> delete.run()).show()); l.addView(d, -2, dp(52)); }
        l.setOnClickListener(v -> { use.run(); draw(); });
        card.addView(l, -1, -2);
    }
    private void colors(String k, String label, int... cs) {
        TextView t = text(label, 16, FG); t.setPadding(0, dp(12), 0, dp(4)); card.addView(t);
        LinearLayout l = new LinearLayout(this);
        boolean known = false;
        for (int c : cs) { known |= c == p.i(k); dot(l, c, c == p.i(k), String.format("#%06X", c & 0xFFFFFF), () -> { p.set(k, c); draw(); }); }
        View own = rainbow(!known, "Custom color");
        own.setOnClickListener(v -> wheel("Background color", p.i(k), c -> p.set(k, c)));
        l.addView(own, new LinearLayout.LayoutParams(0, dp(48), 1));
        card.addView(l, -1, -2);
    }
    private void wheel(String title, int now, java.util.function.IntConsumer set) { Wheel.show(this, title, now, c -> { set.accept(c); preview.show(); }, c -> { set.accept(c); draw(); }, () -> { set.accept(now); draw(); }); }
    /** The real home view, laid out at full screen size and scaled down. Wallpaper shows through it. */
    private final class Preview extends ViewGroup {
        private final Path mask = new Path(); private final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect screen;
        Preview(Context c) { super(c); screen = Ui.screen(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); }
        void show() {
            removeAllViews();
            HomeView h = new HomeView(getContext(), p, apps, apps.layout(p), null);
            h.bars(Ui.dp(getContext(), 30), Ui.dp(getContext(), 20));
            h.setPivotX(0); h.setPivotY(0);
            addView(h);
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return true; }
        @Override protected void onMeasure(int ws, int hs) {
            int h = MeasureSpec.getSize(hs);
            if (getChildCount() > 0) getChildAt(0).measure(MeasureSpec.makeMeasureSpec(screen.width(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(screen.height(), MeasureSpec.EXACTLY));
            setMeasuredDimension(Math.round(h * (float) screen.width() / screen.height()), h);
        }
        @Override protected void onLayout(boolean b, int l, int t, int r, int bt) {
            if (getChildCount() == 0) return;
            View c = getChildAt(0); c.layout(0, 0, screen.width(), screen.height());
            float s = (bt - t) / (float) screen.height(); c.setScaleX(s); c.setScaleY(s);
        }
        @Override protected void dispatchDraw(Canvas g) {
            super.dispatchDraw(g);
            float r = dp(18), w = getWidth(), h = getHeight();
            mask.reset(); mask.setFillType(Path.FillType.EVEN_ODD);
            mask.addRect(0, 0, w, h, Path.Direction.CW); mask.addRoundRect(0, 0, w, h, r, r, Path.Direction.CW);
            q.setStyle(Paint.Style.FILL); q.setColor(Color.BLACK); g.drawPath(mask, q);
            q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(dp(1)); q.setColor(0xFF48484D); g.drawRoundRect(1, 1, w - 1, h - 1, r, r, q);
        }
    }
}
