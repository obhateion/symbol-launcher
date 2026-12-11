package dev.simvol;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import java.io.*;
import java.lang.reflect.Field;
import java.net.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.security.cert.X509Certificate;
import java.util.*;
import java.util.zip.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import javax.net.ssl.*;

/** Draws every setup screen without pressing anything, and plays the pairing against a stand-in for the phone's side. */
public final class SetupTest extends Instrumentation {
    private final StringBuilder log = new StringBuilder("\n"); private Context c;
    @Override public void onCreate(Bundle b) { start(); }
    private void ok(String n, boolean b) { log.append(b ? "ok   " : "FAIL ").append(n).append('\n'); }
    private static void set(Object o, String f, Object v) throws Exception { Field x = SetupActivity.class.getDeclaredField(f); x.setAccessible(true); x.set(o, v); }
    private static Object get(Object o, String f) throws Exception { Field x = o.getClass().getDeclaredField(f); x.setAccessible(true); return x.get(o); }
    private static Field port(String n) throws Exception { Field x = SetupService.class.getDeclaredField(n); x.setAccessible(true); return x; }
    /** Pressing Open Settings twice must not lose the ports that were already found. */
    private void service() throws Exception {
        InetSocketAddress a = new InetSocketAddress(InetAddress.getLoopbackAddress(), 1234); runOnMainSync(() -> SetupService.start(c)); for (int i = 0; i < 40 && !port("running").getBoolean(null); i++) Thread.sleep(100); ok("search service runs", port("running").getBoolean(null)); port("pairing").set(null, a); port("link").set(null, a);
        runOnMainSync(() -> SetupService.start(c)); Thread.sleep(600); ok("a second press keeps the found ports", port("pairing").get(null) == a && port("link").get(null) == a && SetupService.state == SetupService.READY);
        runOnMainSync(() -> SetupService.stop(c)); Thread.sleep(800); ok("stopping forgets them", port("pairing").get(null) == null && port("link").get(null) == null && !port("running").getBoolean(null) && SetupService.state == SetupService.LOOKING);
    }
    private void shot(SetupActivity h, String n) throws Exception { runOnMainSync(() -> { h.draw(); View v = h.getWindow().getDecorView(); v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(2340, View.MeasureSpec.EXACTLY)); v.layout(0, 0, 1080, 2340); Bitmap b = Bitmap.createBitmap(540, 1170, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); g.drawColor(Color.BLACK); g.scale(.5f, .5f); v.draw(g); try (OutputStream o = new FileOutputStream(new File(c.getFilesDir(), "shot-setup" + n + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } catch (IOException e) { throw new RuntimeException(e); } }); }
    private static byte[] seal(int m, byte[] k, byte[] b) throws Exception { Cipher x = Cipher.getInstance("AES/GCM/NoPadding"); x.init(m, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, new byte[12])); return x.doFinal(b); }
    private static void send(OutputStream o, int t, byte[] b) throws IOException { o.write(ByteBuffer.allocate(6 + b.length).put((byte) 1).put((byte) t).putInt(b.length).put(b).array()); o.flush(); }
    private static byte[] take(DataInputStream i) throws IOException { i.readShort(); byte[] b = new byte[i.readInt()]; i.readFully(b); return b; }
    /** The phone's side of pairing, as adbd does it. Returns what the client sent, or null after a wrong code. */
    private static String play(String code, String typed) throws Exception {
        Adb a = new Adb(), s = new Adb(); X509ExtendedKeyManager k = new X509ExtendedKeyManager() { public String[] getClientAliases(String t, Principal[] i) { return null; } public String chooseClientAlias(String[] t, Principal[] i, Socket q) { return null; } public String[] getServerAliases(String t, Principal[] i) { return new String[]{"a"}; } public String chooseServerAlias(String t, Principal[] i, Socket q) { return "a"; } public X509Certificate[] getCertificateChain(String x) { return new X509Certificate[]{s.cert}; } public PrivateKey getPrivateKey(String x) { return s.pair.getPrivate(); } };
        X509TrustManager t = new X509TrustManager() { public void checkClientTrusted(X509Certificate[] x, String y) {} public void checkServerTrusted(X509Certificate[] x, String y) {} public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; } };
        SSLContext q = SSLContext.getInstance("TLSv1.3", org.conscrypt.Conscrypt.newProvider()); q.init(new KeyManager[]{k}, new TrustManager[]{t}, null); String[] out = new String[1];
        try (ServerSocket l = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            Thread w = new Thread(() -> { try (Socket r = l.accept(); SSLSocket z = (SSLSocket) q.getSocketFactory().createSocket(r, null, r.getPort(), true)) { z.setUseClientMode(false); z.setNeedClientAuth(true); z.startHandshake(); byte[] own = org.conscrypt.Conscrypt.exportKeyingMaterial(z, "adb-label\0", null, 64), pw = Arrays.copyOf(code.getBytes(), 70); System.arraycopy(own, 0, pw, 6, 64); Spake p = new Spake(false, "adb pair server\0".getBytes(), "adb pair client\0".getBytes(), pw, new SecureRandom()); DataInputStream i = new DataInputStream(z.getInputStream()); OutputStream o = z.getOutputStream(); byte[] m = take(i); send(o, 0, p.message()); byte[] key = Adb.hkdf(p.finish(m), "adb pairing_auth aes-128-gcm key"); byte[] info = seal(Cipher.DECRYPT_MODE, key, take(i)); out[0] = info.length + ":" + info[0] + ":" + new String(info, 1, 900).trim(); send(o, 1, seal(Cipher.ENCRYPT_MODE, key, new byte[8192])); } catch (Exception e) { System.out.println("server: " + e); } });
            w.start(); try { a.pair(InetAddress.getLoopbackAddress(), l.getLocalPort(), typed); } finally { w.join(5000); }
        }
        return out[0];
    }
    /** Pairing needs the network, so it is played outside the app, as the shell user. */
    public static void main(String[] a) throws Exception {
        String got = play("482913", "482913"); System.out.println((got != null && got.startsWith("8192:0:") && got.endsWith(" Symbol") ? "ok   " : "FAIL ") + "pairing with the right code"); boolean wrong = false; try { play("482913", "482914"); } catch (Adb.WrongCode e) { wrong = true; } System.out.println((wrong ? "ok   " : "FAIL ") + "a wrong code is recognised"); System.exit(0);
    }
    @Override public void onStart() {
        Bundle r = new Bundle(); c = getTargetContext(); SetupActivity h = null;
        try {
            ok("root managers are found", Setup.manager(c) != null && Setup.rooted(c)); StringBuilder b = new StringBuilder("     now:"); for (int i = 0; i < Setup.COUNT; i++) b.append(' ').append(Setup.NAMES[i]).append('=').append(Setup.state(c, i)); log.append(b).append('\n'); log.append("     root now: ").append(Setup.Root.allowed(5)).append('\n');
            Prefs.name = "test"; new Prefs(c).sp.edit().putBoolean("themed", true).putBoolean("toured", true).putInt("accent", 0xFFFF8A3D).commit();
            log.append("     network open for Symbol: ").append(Setup.online()).append('\n');
            for (int w : new int[]{1080, 720}) { ByteArrayOutputStream o = new ByteArrayOutputStream(); try (InputStream i = c.getAssets().open("boot.zip")) { Setup.animation(i, o, w); } int n = 0, bad = 0; String desc = ""; try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(o.toByteArray()))) { ZipEntry e; while ((e = z.getNextEntry()) != null) { n++; if (e.getMethod() != ZipEntry.STORED) bad++; ByteArrayOutputStream q = new ByteArrayOutputStream(); byte[] x = new byte[8192]; int k; while ((k = z.read(x)) > 0) q.write(x, 0, k); if (e.getName().equals("desc.txt")) desc = q.toString().split("\n")[0]; else if (n % 40 == 0) { BitmapFactory.Options f = new BitmapFactory.Options(); f.inJustDecodeBounds = true; BitmapFactory.decodeByteArray(q.toByteArray(), 0, q.size(), f); if (f.outWidth != w) bad++; } } } ok("animation " + w + ": " + n + " files, " + desc + ", " + o.size() / 1024 + " KB", n == 143 && bad == 0 && desc.equals(w + " " + w + " 30")); }
            h = (SetupActivity) startActivitySync(new Intent(c, SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); Thread.sleep(1500); int w = Setup.WAIT, d = Setup.DONE;
            shot(h, "0"); set(h, "online", true); set(h, "phase", SetupActivity.CODE); shot(h, "1"); set(h, "phase", SetupActivity.HAND); set(h, "got", new int[]{d, w, w, w, w, w, w}); set(h, "asked", true); shot(h, "2"); set(h, "level", 2); set(h, "phase", SetupActivity.LIST); set(h, "got", new int[7]); shot(h, "3");
            set(h, "phase", SetupActivity.RUN); set(h, "got", new int[]{d, d, d, w, w, w, w}); set(h, "now", 3); shot(h, "4"); set(h, "now", -1); set(h, "phase", SetupActivity.END); set(h, "restart", true); set(h, "got", new int[]{d, d, d, d, d, d, d}); shot(h, "5"); set(h, "got", new int[]{d, d, Setup.FAILED, Setup.NONE, d, Setup.NONE, d}); shot(h, "6"); set(h, "restart", false); set(h, "level", 1); set(h, "got", new int[]{d, d, d, d, d, w, w}); shot(h, "7");
            SetupActivity first = h; runOnMainSync(first::finish); Thread.sleep(800); Setup.sp(c).edit().putBoolean("recent", true).putBoolean("boot", true).putBoolean("color", true).commit(); ok("a phone with everything done counts as complete", Setup.complete(c, 2));
            h = (SetupActivity) startActivitySync(new Intent(c, SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)); Thread.sleep(1000); ok("then the setup opens on its last screen, with Undo all", get(h, "phase").equals(SetupActivity.END) && get(h, "again").equals(true)); shot(h, "8");
            // New colours make Android build the screen again while the setup is still running.
            SetupActivity old = h; set(old, "phase", SetupActivity.RUN); set(old, "now", 3); set(old, "undone", false); runOnMainSync(old::recreate); Thread.sleep(1500); SetupActivity fresh = (SetupActivity) get(old, "heir"); ok("a rebuilt screen goes on with the work", fresh != null && get(fresh, "phase").equals(SetupActivity.RUN) && get(fresh, "now").equals(3)); if (fresh != null) h = fresh;
            java.lang.reflect.Method m = SetupActivity.class.getDeclaredMethod("show", java.util.function.Consumer.class); m.setAccessible(true); java.util.function.Consumer<SetupActivity> end = q -> { try { set(q, "now", -1); set(q, "phase", SetupActivity.END); } catch (Exception x) { throw new RuntimeException(x); } }; m.invoke(old, end); Thread.sleep(500); ok("and the end of the work reaches it", get(h, "phase").equals(SetupActivity.END));
            // Symbol that was switched off must be a home screen again before Android is asked
            android.content.pm.PackageManager pm = c.getPackageManager(); ComponentName hs = new ComponentName(c, HomeActivity.class); Power.sp(c).edit().putBoolean("off", true).commit(); Power.wake(c);
            ok("setup by hand switches Symbol on again", !Power.off(c) && pm.getComponentEnabledSetting(hs) != android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED);
            if (android.app.WallpaperManager.getInstance(c).getWallpaperColors(1) == null) { Power.sp(c).edit().putBoolean("plain", false).commit(); boolean no = !Power.dark(c); Power.sp(c).edit().putBoolean("plain", true).commit(); ok("unknown wallpaper colours: the own note counts", no && Power.dark(c)); Power.sp(c).edit().remove("plain").commit(); }
            // The question about the wallpaper: only without root, and nothing changes before an answer
            SetupActivity ask = h; set(ask, "level", 1); boolean[] went = new boolean[1]; java.lang.reflect.Method q = SetupActivity.class.getDeclaredMethod("paper", Runnable.class); q.setAccessible(true); Setup.sp(c).edit().putBoolean("paperAsked", true).commit(); runOnMainSync(() -> { try { q.invoke(ask, (Runnable) () -> went[0] = true); } catch (Exception x) { throw new RuntimeException(x); } }); ok("the wallpaper question comes only once", went[0]);
            service();
        } catch (Throwable x) { r.putString("error", android.util.Log.getStackTraceString(x)); }
        if (h != null) h.finish(); c.deleteSharedPreferences("test"); c.deleteSharedPreferences("setup-test"); Early.open(c).deleteSharedPreferences("test"); r.putString("log", log.toString()); finish(0, r);
    }
}
