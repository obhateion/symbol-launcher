package dev.simvol;

import android.content.Context;
import android.text.*;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import java.util.*;

/** The app list that a swipe up opens. It has its own look, set in Edit app list; the same view is the preview there. */
final class Drawer extends LinearLayout {
    interface Host { void open(Apps.App a, View v); void hold(Apps.App a, View v, int from); void sections(); }
    /** A line of the list with sections: an app, a heading, or the words in an empty section. */
    private static final class Row { Apps.App a; Prefs.Sec s; int at = -1, n; String say; }
    final El look; private final Prefs p, q; private final Apps apps; private final Host host; private final int style, rowPx, edge;
    EditText field; GridView list; List<Apps.App> found = new ArrayList<>(); private final List<Apps.App> ribbon = new ArrayList<>(); private final List<Row> rows = new ArrayList<>(); private ArtView field2; private final LinearLayout col;

    Drawer(Context c, Prefs p, Apps apps, HomeView home, Host host) {
        super(c); this.p = p; this.apps = apps; this.host = host; look = p.drawer().copy(); style = look.i("style");
        // Same text, icons and rows as on the home screen when asked, so opening and closing the list does not seem to resize anything.
        int own = 0; El g = null;
        if (look.i("match") != 0) { Prefs u = home == null ? null : home.groupLook(); if (u != null) { g = u.el; own = home.groupCell(style == 2); } else for (El e : apps.layout(p)) if (g == null && e.t.equals("apps")) g = e; }
        if (g != null) { for (String k : new String[]{"cols", "gridIcon", "gridText", "listText", "listIcon", "rowH", "face", "corner"}) look.o.put(k, g.i(k)); if (g.s.containsKey("fontFile")) look.s.put("fontFile", g.s.get("fontFile")); if (g.w < 4) look.o.put("cols", 4); }
        q = p.scope(look); int gs = g == null ? -1 : g.i("style"); float fs = getResources().getConfiguration().fontScale, cell = look.i("gridIcon") + (look.i("labels") != 0 ? 9 + look.i("gridText") * 1.35f * fs : 0);
        rowPx = style == 2 ? g != null ? own > 0 ? own : dp(78) : dp(look.i("sessH")) : style == 1 ? gs == 1 && own > 0 ? own : dp(look.i("rowH")) : g == null ? dp(cell + look.i("gridGap")) : gs == 0 && own > 0 ? Math.max(own, dp(cell + 10)) : dp(cell + 18);
        edge = Math.max(0, dp(p.i("side") - 12));
        setOrientation(VERTICAL); setClickable(true); setBackgroundColor(look.i("own") != 0 ? look.i("color") | 0xFF000000 : p.on("wall") ? 0xD9000000 : p.i("bg"));
        FrameLayout all = new FrameLayout(c); addView(all, new LayoutParams(-1, 0, 1));
        if (look.i("field") > 0) { field2 = ArtView.field(c, q); all.addView(field2, -1, -1); }
        col = new LinearLayout(c); col.setOrientation(VERTICAL); all.addView(col, -1, -1);
        build();
    }
    private int dp(float v) { return Ui.dp(getContext(), v); }
    /** Distance from the screen edges; the ASCII background still reaches them. */
    void bars(int top, int bottom) { col.setPadding(dp(12), top + dp(12), dp(12), bottom); }
    boolean dark() { return q.dark(); }

    private void build() {
        Context c = getContext(); int place = look.i("search");
        LinearLayout s = new LinearLayout(c); s.setGravity(Gravity.CENTER_VERTICAL); s.setPadding(dp(20), 0, dp(20), 0); s.setBackground(Ui.round(q.surf(), dp(new int[]{28, 18, 4}[look.i("corner")]))); s.addView(HomeView.prompt(c, q));
        field = new EditText(c); field.setBackground(null); field.setSingleLine(); field.setTextSize(16); field.setTextColor(q.fg()); field.setHintTextColor(q.sub()); field.setHint("Find an app"); field.setTypeface(q.i("prompt") == 3 ? q.font() : Prefs.face(c, true));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); field.setImeOptions(EditorInfo.IME_ACTION_GO); field.setPadding(dp(12), 0, 0, 0);
        if (host == null) field.setFocusable(false);
        field.setOnEditorActionListener((v, a, e) -> { if (!found.isEmpty() && host != null) host.open(found.get(0), v); return true; });
        field.addTextChangedListener(new TextWatcher() { public void beforeTextChanged(CharSequence x, int a, int b, int d) {} public void onTextChanged(CharSequence x, int a, int b, int d) { filter(x.toString()); } public void afterTextChanged(Editable e) {} });
        s.addView(field, new LayoutParams(0, -1, 1));
        LayoutParams sl = new LayoutParams(-1, dp(56)); sl.setMargins(edge, place == 1 ? dp(8) : 0, edge, dp(12));
        if (place == 2) s.setVisibility(GONE);
        if (style == 2 && look.i("sessHead") != 0) { LinearLayout h = new LinearLayout(c); h.setPadding(edge, dp(4), edge, 0); Ui.heads(h, q); col.addView(h, -1, -2); }
        TextView empty = Ui.text(c, q, "No matching apps", 17, q.sub()); empty.setPadding(dp(12), dp(12), 0, 0);
        list = new GridView(c); list.setNumColumns(style == 2 ? 4 : style == 1 ? 1 : look.i("cols")); list.setSelector(android.R.color.transparent); list.setVerticalScrollBarEnabled(false); list.setClipToPadding(false); list.setPadding(edge, style == 2 ? 0 : dp(8), edge, dp(20));
        list.setAdapter(new BaseAdapter() {
            public int getCount() { return style == 2 ? ribbon.size() : rows.isEmpty() ? found.size() : rows.size(); } @Override public boolean areAllItemsEnabled() { return false; } @Override public boolean isEnabled(int i) { return false; }
            public Object getItem(int i) { return null; } public long getItemId(int i) { return i; }
            public View getView(int i, View old, ViewGroup g) {
                Row w = style == 1 && !rows.isEmpty() ? rows.get(i) : null; if (w != null && w.a == null) return head(w);
                Apps.App a = w != null ? w.a : style == 2 ? ribbon.get(i) : found.get(i); View v = a == null ? new View(c) : style == 2 ? Ui.clip(c, q, apps, a) : Ui.cell(c, q, apps, a, style == 0, style == 1 || look.i("labels") != 0); v.setLayoutParams(new AbsListView.LayoutParams(-1, rowPx));
                if (a != null && host != null) { v.setOnClickListener(x -> host.open(a, x)); v.setOnLongClickListener(x -> { host.hold(a, x, -1); return true; }); }
                return v;
            }
        });
        FrameLayout f = new FrameLayout(c); f.addView(empty, -2, -2); f.addView(list, -1, -1); list.setEmptyView(empty); col.addView(f, new LayoutParams(-1, 0, 1)); col.addView(s, place == 1 ? col.getChildCount() : 0, sl);
        filter("");
    }
    private View head(Row w) {
        Context c = getContext(); if (w.say != null && w.s != null) { TextView v = Ui.text(c, q, w.say, 14, q.sub()); v.setGravity(Gravity.CENTER_VERTICAL); v.setLayoutParams(new AbsListView.LayoutParams(-1, dp(44))); return v; }
        LinearLayout l = new LinearLayout(c); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(0, dp(10), 0, 0); TextView t = Ui.text(c, q, w.s == null ? w.say : w.s.name, 15, q.accent()); t.setMaxLines(1); t.setEllipsize(TextUtils.TruncateAt.END); l.addView(t, new LayoutParams(0, -2, 1));
        if (w.s != null) { l.addView(Ui.text(c, q, w.s.shut ? "Show " + w.n : "Hide", 14, q.sub())); l.setBackground(Ui.press(null)); if (host != null) { l.setOnClickListener(v -> { List<Prefs.Sec> s = p.sections(); if (w.at < s.size()) { s.get(w.at).shut = !w.s.shut; p.sections(s); } refresh(); }); l.setOnLongClickListener(v -> { host.sections(); return true; }); } }
        l.setLayoutParams(new AbsListView.LayoutParams(-1, dp(48))); return l;
    }
    /** Sections changed while the list is open. */
    void refresh() { filter(field.getText().toString()); }
    /** Sections stand first, everything else follows in the usual order. Searching looks through all apps without headings. */
    private void sort(String t) {
        rows.clear(); List<Prefs.Sec> s = style == 1 && t.trim().isEmpty() ? p.sections() : Collections.emptyList(); if (s.isEmpty()) return; Set<String> used = new HashSet<>();
        for (int i = 0; i < s.size(); i++) {
            List<Apps.App> l = apps.of(s.get(i).apps); l.removeIf(a -> !used.add(a.key)); Row h = new Row(); h.s = s.get(i); h.at = i; h.n = l.size(); rows.add(h); if (h.s.shut) continue;
            for (Apps.App a : l) { Row r = new Row(); r.a = a; rows.add(r); } if (l.isEmpty()) { Row r = new Row(); r.s = h.s; r.say = "Hold an app to move it here"; rows.add(r); }
        }
        Row o = new Row(); o.say = look.i("order") == 1 ? "Other apps" : "A to Z"; rows.add(o); for (Apps.App a : found) if (!used.contains(a.key)) { Row r = new Row(); r.a = a; rows.add(r); }
    }
    void filter(String t) {
        found = apps.find(t);
        if (look.i("order") == 1 && t.trim().isEmpty()) { LinkedHashSet<Apps.App> o = new LinkedHashSet<>(); for (El e : apps.layout(p)) o.addAll(apps.of(e.apps)); o.addAll(found); found = new ArrayList<>(o); }
        ribbon.clear(); sort(t);
        if (style == 2) { List<List<Apps.App>> k = apps.tracks(p, found); int rows = 0; for (List<Apps.App> x : k) rows = Math.max(rows, x.size()); for (int r = 0; r < rows; r++) for (int i = 0; i < 4; i++) ribbon.add(r < k.get(i).size() ? k.get(i).get(r) : null); }
        ((BaseAdapter) list.getAdapter()).notifyDataSetChanged();
    }
    /** Search was asked for by name, so show it even when it is normally hidden. */
    void reveal() { ((View) field.getParent()).setVisibility(VISIBLE); field.requestFocus(); }
}
