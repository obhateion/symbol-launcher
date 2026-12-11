package dev.simvol;

import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.*;

/** Shared controls for the settings screen and the editor. get/put decide where a value lives. */
abstract class Sheet extends Activity {
    static final int FG = 0xFFF5F5F7, SUB = 0xFFA8A8AE, CARD = 0xFF1C1C1E;
    static final int HOME = 1, FONT = 2, IMAGE = 3, OPEN = 6;
    Prefs p; Apps apps; LinearLayout body, card;

    @Override protected void attachBaseContext(Context c) { super.attachBaseContext(Ui.pretend == null ? c : c.createConfigurationContext(Ui.pretend)); }
    abstract void draw();
    /** A slider is moving: show the change without rebuilding the controls. */
    abstract void live();
    int get(String k) { return p.i(k); }
    void put(String k, int v) { p.set(k, v); }

    int dp(float v) { return Ui.dp(this, v); }
    View black() { View v = new View(this); v.setBackgroundColor(Color.BLACK); return v; }
    TextView text(String s, float sp, int color) { TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setTypeface(Prefs.face(this, false)); return t; }
    TextView button(String s, int bg, int fg, Runnable r) { TextView t = text(s, 16, fg); t.setGravity(Gravity.CENTER); t.setMaxLines(1); t.setBackground(Ui.press(bg == 0 ? null : Ui.round(bg, dp(26)))); t.setOnClickListener(v -> r.run()); return t; }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    void newCard(int top) { card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setBackground(Ui.round(CARD, dp(22))); card.setPadding(dp(18), dp(4), dp(18), dp(4)); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, -2); l.topMargin = dp(top); body.addView(card, l); }
    void group(String title) { TextView t = text(title, 15, SUB); t.setPadding(dp(16), dp(26), 0, dp(8)); body.addView(t); newCard(0); }
    LinearLayout row(String label) { LinearLayout l = new LinearLayout(this); l.setGravity(Gravity.CENTER_VERTICAL); l.setMinimumHeight(dp(52)); l.addView(text(label, 16, FG), new LinearLayout.LayoutParams(0, -2, 1)); return l; }
    LinearLayout action(String label, Runnable r) { LinearLayout l = row(label); l.setBackground(Ui.press(null)); l.setOnClickListener(v -> r.run()); card.addView(l, -1, -2); return l; }
    Switch sw(boolean on) {
        Switch s = new Switch(this); s.setChecked(on); s.setClickable(false); s.setFocusable(false); s.setBackground(null); int[][] st = {{android.R.attr.state_checked}, {}};
        s.setThumbTintList(new ColorStateList(st, new int[]{p.accent(), 0xFFC4C4CA})); s.setTrackTintList(new ColorStateList(st, new int[]{p.accent(), 0xFF8E8E95})); return s;
    }
    void toggle(String k, String label) { LinearLayout l = row(label); boolean on = get(k) != 0; l.addView(sw(on)); l.setOnClickListener(v -> { put(k, on ? 0 : 1); draw(); }); card.addView(l, -1, -2); }
    void slider(String k, String label, String unit) {
        int[] r = Prefs.range(k);
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(0, dp(12), 0, dp(6));
        LinearLayout l = new LinearLayout(this); l.addView(text(label, 16, FG), new LinearLayout.LayoutParams(0, -2, 1));
        TextView v = text(get(k) + unit, 15, SUB); v.setTypeface(Prefs.face(this, true)); l.addView(v); box.addView(l);
        SeekBar s = new SeekBar(this); s.setMin(r[0]); s.setMax(r[1]); s.setProgress(get(k)); s.setContentDescription(label); s.setPadding(dp(10), 0, dp(10), 0);
        s.setProgressTintList(ColorStateList.valueOf(p.accent())); s.setThumbTintList(ColorStateList.valueOf(FG)); s.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF8E8E95));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar b, int i, boolean user) { if (user) { put(k, i); v.setText(i + unit); live(); } }
            public void onStartTrackingTouch(SeekBar b) { b.getParent().requestDisallowInterceptTouchEvent(true); } public void onStopTrackingTouch(SeekBar b) {}
        });
        box.addView(s, -1, dp(40)); card.addView(box, -1, -2);
    }
    interface Pick { void on(int i); }
    LinearLayout pills(String[] o, int sel, Pick pick, int h) {
        LinearLayout l = new LinearLayout(this); l.setBaselineAligned(false);
        l.setBackground(Ui.round(card == null ? CARD : 0xFF2C2C30, dp(h / 2f))); l.setPadding(dp(3), dp(3), dp(3), dp(3));
        for (int i = 0; i < o.length; i++) {
            final int n = i;
            TextView t = text(o[i], card == null ? 16 : 14, i == sel ? Color.BLACK : FG);
            t.setGravity(Gravity.CENTER); Ui.fit(t, card == null ? 16 : 14, 4); t.setSelected(i == sel);
            if (i == sel) t.setBackground(Ui.round(FG, dp(h / 2f - 3)));
            t.setOnClickListener(v -> pick.on(n));
            l.addView(t, new LinearLayout.LayoutParams(0, -1, o[i].length() > 7 ? 1.3f : 1));
        }
        return l;
    }
    void seg(String k, String label, String... o) {
        TextView t = text(label, 16, FG); t.setPadding(0, dp(12), 0, dp(8)); card.addView(t);
        int per = o.length > 5 ? 3 : o.length;
        if (o.length <= 5) { LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(44)); lp.bottomMargin = dp(10); card.addView(pills(o, get(k), i -> { put(k, i); draw(); }, 44), lp); return; }
        for (int i = 0; i < o.length; i += per) {
            LinearLayout l = new LinearLayout(this); l.setBaselineAligned(false);
            for (int j = i; j < i + per; j++) {
                final int n = j; LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1); if (j > i) lp.leftMargin = dp(6);
                if (j >= o.length) { l.addView(new Space(this), lp); continue; }
                boolean on = get(k) == j; TextView b = text(o[j], 14, on ? Color.BLACK : FG); Ui.fit(b, 14, 6); b.setGravity(Gravity.CENTER); b.setSelected(on); b.setBackground(Ui.round(on ? FG : 0xFF2C2C30, dp(22))); b.setOnClickListener(v -> { put(k, n); draw(); }); l.addView(b, lp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(6); card.addView(l, lp);
        }
    }
    void dot(LinearLayout l, int c, boolean sel, String name, Runnable r) {
        View v = new View(this) {
            final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas g) {
                float x = getWidth() / 2f, y = getHeight() / 2f;
                q.setStyle(Paint.Style.FILL); q.setColor(c); g.drawCircle(x, y, dp(12), q);
                q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(dp(1)); q.setColor(0xFF6C6C72); g.drawCircle(x, y, dp(12), q);
                if (sel) { q.setStrokeWidth(dp(2)); q.setColor(FG); g.drawCircle(x, y, dp(17), q); }
            }
        };
        v.setContentDescription(name); v.setSelected(sel); v.setOnClickListener(x -> r.run());
        l.addView(v, new LinearLayout.LayoutParams(0, dp(48), 1));
    }
    View rainbow(boolean on, String name) {
        View v = new View(this) {
            final Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas g) {
                float x = getWidth() / 2f, y = getHeight() / 2f;
                q.setStyle(Paint.Style.FILL); q.setShader(Wheel.sweep(x, y)); g.drawCircle(x, y, dp(12), q); q.setShader(null);
                q.setColor(CARD); g.drawCircle(x, y, dp(5), q);
                if (on) { q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(dp(2)); q.setColor(FG); g.drawCircle(x, y, dp(17), q); }
            }
        };
        v.setContentDescription(name); v.setSelected(on);
        return v;
    }
    void ask(String title, String now, boolean lines, java.util.function.Consumer<String> set) {
        EditText e = new EditText(this);
        e.setText(now); e.setTypeface(Prefs.face(this, true)); e.setTextSize(lines ? 13 : 16);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS | (lines ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        if (lines) { e.setMinLines(4); e.setMaxLines(12); e.setHorizontallyScrolling(true); }
        e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(10000)});
        FrameLayout b = new FrameLayout(this); b.setPadding(dp(22), dp(8), dp(22), 0); b.addView(e);
        new AlertDialog.Builder(this).setTitle(title).setView(b).setNegativeButton("Cancel", null).setPositiveButton("Done", (d, w) -> { set.accept(e.getText().toString()); }).show();
    }
    /** Checks a theme file, says what is in it, and uses it after a yes. */
    void openTheme(android.net.Uri u, Runnable done) {
        new Thread(() -> {
            Pack k = null; try (java.io.InputStream i = getContentResolver().openInputStream(u)) { k = Pack.read(this, i); } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("simvol", "theme open", e); } Pack f = k;
            runOnUiThread(() -> { if (isFinishing()) return; if (f == null) { toast("That isn’t a Symbol theme file"); return; } String more = (f.fonts() > 0 ? "\nOwn fonts: " + f.fonts() : "") + (f.pictures() > 0 ? "\nPictures: " + f.pictures() : "") + (f.apps ? "\nWith a choice of apps" : "\nYour own apps fill the screens");
                new AlertDialog.Builder(this).setTitle("Use this theme?").setMessage("It replaces both home screens, the app list, the lock screen and the colors. You can go back to your current theme in Settings.\n\nScreens: " + f.screens + more).setNegativeButton("Cancel", null).setPositiveButton("Use theme", (d, w) -> { try { f.apply(this); toast("Theme applied"); done.run(); } catch (java.io.IOException | org.json.JSONException | RuntimeException e) { android.util.Log.w("simvol", "theme apply", e); toast("Couldn’t apply the theme"); } }).show(); });
        }, "open").start();
    }
    void pick(int code, String type, String... more) {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type);
        if (more.length > 0) i.putExtra(Intent.EXTRA_MIME_TYPES, more);
        try { startActivityForResult(i, code); } catch (ActivityNotFoundException e) { toast("No file picker found"); }
    }
    /** Reads a chosen font or picture in the background, so a big or slow file never freezes the screen. done gets its name. */
    void bring(android.net.Uri u, boolean font, java.util.function.Consumer<String> done) {
        new Thread(() -> { String n = font ? addFont(u) : addImage(u); runOnUiThread(() -> { if (n == null || isDestroyed()) return; if (font) Prefs.forgetFont(n); done.accept(n); }); }, "bring").start();
    }
    /** A short message from a background thread. */
    private void tell(String s) { runOnUiThread(() -> { if (!isDestroyed()) toast(s); }); }
    /** Keeps only a small brightness map of the picture, never the picture itself. */
    String addImage(android.net.Uri u) {
        String name = Long.toString(System.currentTimeMillis(), 36);
        try {
            Bitmap b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(), u), (dec, info, src) -> {
                dec.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                float k = Math.min(1, 160f / Math.max(info.getSize().getWidth(), info.getSize().getHeight()));
                dec.setTargetSize(Math.max(1, Math.round(info.getSize().getWidth() * k)), Math.max(1, Math.round(info.getSize().getHeight() * k)));
            });
            int w = b.getWidth(), h = b.getHeight(); int[] v = new int[w * h]; b.getPixels(v, 0, w, 0, 0, w, h);
            for (int i = 0; i < v.length; i++) v[i] = Color.alpha(v[i]) * (Color.red(v[i]) * 30 + Color.green(v[i]) * 59 + Color.blue(v[i]) * 11) / 25500;
            int[] s = v.clone(); Arrays.sort(s); int lo = s[s.length / 50], hi = Math.max(lo + 12, s[s.length - 1 - s.length / 50]);
            try (java.io.DataOutputStream o = new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream(ArtView.picture(this, name))))) {
                o.writeInt(w); o.writeInt(h); for (int x : v) o.writeByte(Math.max(0, Math.min(255, (x - lo) * 255 / (hi - lo))));
            }
            return name;
        } catch (java.io.IOException | RuntimeException e) { tell("Couldn’t read that picture"); return null; }
    }
    /** Copies the chosen font into the app, checks that Android can read it, and switches to it. */
    private static final Object ADD = new Object();
    String addFont(android.net.Uri u) { synchronized (ADD) { return readFont(u); } }
    private String readFont(android.net.Uri u) {
        String name = u.getLastPathSegment(); name = name == null ? "Font.ttf" : name.substring(name.lastIndexOf('/') + 1); if (!name.matches("(?i).+\\.(ttf|otf|ttc)")) name = "Font.ttf";
        try (android.database.Cursor c = getContentResolver().query(u, new String[]{android.provider.OpenableColumns.DISPLAY_NAME}, null, null, null)) { if (c != null && c.moveToFirst() && c.getString(0) != null) name = c.getString(0); }
        catch (RuntimeException e) { android.util.Log.w("simvol", "font name", e); }
        name = Pack.clean(name);
        java.io.File dir = Prefs.fontDir(this), tmp = new java.io.File(dir, ".add"); dir.mkdirs();
        try (java.io.InputStream in = getContentResolver().openInputStream(u); java.io.OutputStream out = new java.io.FileOutputStream(tmp)) {
            byte[] b = new byte[65536]; long n = 0; int k;
            while ((k = in.read(b)) > 0) { if ((n += k) > 30_000_000) throw new java.io.IOException("too big"); out.write(b, 0, k); }
        } catch (java.io.IOException | RuntimeException e) { tmp.delete(); tell("Couldn’t read that file"); return null; }
        Typeface t = null;
        try { if (new android.graphics.fonts.Font.Builder(tmp).build() != null) t = new Typeface.Builder(tmp).build(); } catch (java.io.IOException | RuntimeException e) { android.util.Log.w("simvol", "font", e); }
        if (t == null || !tmp.renameTo(new java.io.File(dir, name))) { tmp.delete(); tell("That file isn’t a font Android can use"); return null; }
        return name;
    }
    void addFontFile() { pick(FONT, "*/*", "font/ttf", "font/otf", "font/collection", "font/sfnt", "application/x-font-ttf", "application/x-font-otf", "application/vnd.ms-opentype", "application/octet-stream"); }
    List<String> ownFonts() { List<String> own = new ArrayList<>(); String[] files = Prefs.fontDir(this).list(); if (files != null) for (String x : files) if (!x.startsWith(".")) own.add(x); Collections.sort(own); return own; }
    /** Names for the four theme columns; an empty one goes back to the usual name. */
    void columns() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(24), dp(8), dp(24), 0); EditText[] f = new EditText[4];
        for (int i = 0; i < 4; i++) { EditText e = f[i] = new EditText(this); e.setText(p.column(i)); e.setHint(Apps.TRACKS[i]); e.setSingleLine(); e.setTypeface(Prefs.face(this, false)); e.setContentDescription("Column " + (i + 1)); e.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(24)}); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); l.addView(e, -1, dp(54)); }
        last = new AlertDialog.Builder(this).setTitle("Column names").setView(l).setNegativeButton("Cancel", null).setPositiveButton("Done", (d, w) -> { for (int i = 0; i < 4; i++) { String s = f[i].getText().toString().trim(); p.column(i, s.equals(Apps.TRACKS[i]) ? "" : s); } renamed(); }).show();
    }
    void renamed() { draw(); }
    interface Face { void on(int face, String file); }
    /** Every font in its own letters, grouped by mood. face: 0 same as screen, 1 Geist, 2 Geist Mono, 3 system, 4 a named font. */
    void fonts(String title, String sample, boolean same, int now, String mine, Face done) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(24), dp(4), dp(24), 0); ScrollView s = new ScrollView(this); s.setVerticalScrollBarEnabled(false); s.addView(l); AlertDialog[] g = new AlertDialog[1]; View[] chosen = new View[1];
        List<Object[]> rows = new ArrayList<>(); rows.add(new Object[]{"Plain"});
        if (same) rows.add(new Object[]{"Same as screen", p.font(), 0, null}); rows.add(new Object[]{"Geist", Prefs.face(this, false), 1, null}); rows.add(new Object[]{"Geist Mono", Prefs.face(this, true), 2, null}); rows.add(new Object[]{"System", Typeface.create("sans-serif", Typeface.NORMAL), 3, null});
        List<String> own = ownFonts(); if (!own.isEmpty()) { rows.add(new Object[]{"Yours"}); for (String f : own) rows.add(new Object[]{fontTitle(f), Prefs.fontFile(this, f), 4, f}); }
        for (String[] m : Prefs.DISPLAY) { rows.add(new Object[]{m[0]}); for (int i = 1; i < m.length; i++) rows.add(new Object[]{m[i], Prefs.fontFile(this, "*" + m[i]), 4, "*" + m[i]}); }
        for (Object[] w : rows) {
            if (w.length == 1) { TextView t = text((String) w[0], 14, SUB); t.setPadding(0, dp(18), 0, dp(4)); l.addView(t); continue; }
            boolean on = now == (int) w[2] && (now < 4 || w[3].equals(mine)); LinearLayout r = new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL); r.setBackground(Ui.press(null)); r.setSelected(on); r.setContentDescription((String) w[0]);
            TextView a = text(sample, 24, on ? p.accent() : FG); if (w[1] != null) a.setTypeface((Typeface) w[1]); a.setMaxLines(1); a.setAutoSizeTextTypeUniformWithConfiguration(12, 26, 1, android.util.TypedValue.COMPLEX_UNIT_SP); a.setGravity(Gravity.CENTER_VERTICAL); r.addView(a, new LinearLayout.LayoutParams(0, -1, 1));
            TextView n = text((String) w[0], 13, on ? p.accent() : SUB); n.setPadding(dp(12), 0, 0, 0); r.addView(n); r.setOnClickListener(v -> { g[0].dismiss(); done.on((int) w[2], (String) w[3]); }); l.addView(r, -1, dp(54)); if (on) chosen[0] = r;
        }
        g[0] = new AlertDialog.Builder(this).setTitle(title).setView(s).setNegativeButton("Cancel", null).setPositiveButton("Add a font file", (d, w) -> addFontFile()).show(); last = g[0];
        if (chosen[0] != null) s.post(() -> s.scrollTo(0, Math.max(0, chosen[0].getTop() - dp(120))));
    }
    AlertDialog last;
    static String fontTitle(String file) { return (file.startsWith("*") ? file.substring(1) : file).replaceAll("(?i)\\.(ttf|otf|ttc)$", ""); }

    /** Apps with icons and search; chosen ones first. single: tap one and it is done. */
    AlertDialog choose(String title, List<String> now, boolean single, java.util.function.Consumer<List<String>> done) {
        List<String> f = new ArrayList<>(now); List<Apps.App> order = new ArrayList<>(apps.of(now)); for (Apps.App a : apps.all) if (!order.contains(a)) order.add(a);
        List<Apps.App> shown = new ArrayList<>(order); AlertDialog[] dlg = new AlertDialog[1];
        LinearLayout box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(8), dp(8), dp(8), 0);
        EditText q = new EditText(this); q.setHint("Search"); q.setSingleLine(); q.setTypeface(Prefs.face(this, false)); q.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        LinearLayout.LayoutParams ql = new LinearLayout.LayoutParams(-1, dp(48)); ql.setMargins(dp(14), 0, dp(14), dp(4)); box.addView(q, ql);
        ListView list = new ListView(this); list.setDivider(null);
        BaseAdapter ad = new BaseAdapter() {
            public int getCount() { return shown.size(); } public Object getItem(int i) { return shown.get(i); } public long getItemId(int i) { return i; }
            public View getView(int i, View was, ViewGroup g) {
                Apps.App a = shown.get(i); LinearLayout l = new LinearLayout(Sheet.this); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(dp(16), 0, dp(10), 0); l.setMinimumHeight(dp(56));
                ImageView ic = new ImageView(Sheet.this); ic.setImageBitmap(apps.icon(a, 3, dp(38), 0, 0, 0)); l.addView(ic, dp(38), dp(38));
                TextView t = text(a.label, 16, FG); t.setMaxLines(1); t.setEllipsize(android.text.TextUtils.TruncateAt.END); LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(0, -2, 1); tl.leftMargin = dp(16); l.addView(t, tl);
                CompoundButton c = single ? new RadioButton(Sheet.this) : new CheckBox(Sheet.this); c.setChecked(f.contains(a.key)); c.setClickable(false); c.setFocusable(false); c.setButtonTintList(new ColorStateList(new int[][]{{android.R.attr.state_checked}, {}}, new int[]{p.accent(), 0xFF6C6C72})); c.jumpDrawablesToCurrentState(); l.addView(c);
                return l;
            }
        };
        list.setAdapter(ad);
        list.setOnItemClickListener((g, v, i, id) -> { String k = shown.get(i).key; if (single) { dlg[0].dismiss(); done.accept(new ArrayList<>(Collections.singletonList(k))); return; } if (!f.remove(k)) f.add(k); ad.notifyDataSetChanged(); });
        q.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {} public void afterTextChanged(android.text.Editable e) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) { shown.clear(); if (c.toString().trim().isEmpty()) shown.addAll(order); else shown.addAll(apps.find(c.toString())); ad.notifyDataSetChanged(); }
        });
        box.addView(list, -1, dp(420));
        AlertDialog.Builder b = new AlertDialog.Builder(this).setTitle(title).setView(box).setNegativeButton("Cancel", null);
        if (!single) b.setPositiveButton("Done", (d, w) -> done.accept(f));
        return dlg[0] = b.show();
    }
}
