package dev.simvol;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.net.nsd.*;
import android.os.*;
import java.net.*;
import java.util.concurrent.*;

/** Waits for wireless debugging while the person is in Settings, takes the code in a notification and opens the connection. Runs only during setup. */
public final class SetupService extends Service {
    static final int LOOKING = 0, READY = 1, PAIRING = 2, PAIRED = 3, WRONG = 4, BROKEN = 5;
    static volatile int state = LOOKING; static volatile Adb adb; static Runnable changed;
    private static final String CODE = "code", SEND = "dev.simvol.CODE", CHANNEL = "setup", PAIR = "_adb-tls-pairing._tcp", LINK = "_adb-tls-connect._tcp";
    private static volatile InetSocketAddress pairing, link; private static volatile boolean running;
    private final Handler h = new Handler(Looper.getMainLooper()); private final ExecutorService work = Executors.newSingleThreadExecutor(); private NsdManager nsd; private Find a, b;

    /** Pressed again while the search is running, it keeps what was found: Android reports each service only once. */
    static void start(Context c) { if (!running) pairing = link = null; if (state != PAIRING && state != PAIRED) state = pairing != null ? READY : LOOKING; c.startForegroundService(new Intent(c, SetupService.class)); }
    static void stop(Context c) { c.stopService(new Intent(c, SetupService.class)); }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() {
        super.onCreate(); running = true; getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL, "Phone setup", NotificationManager.IMPORTANCE_HIGH));
        if (Build.VERSION.SDK_INT >= 34) startForeground(7, note(), ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE); else startForeground(7, note());
        nsd = getSystemService(NsdManager.class); a = new Find(PAIR); b = new Find(LINK); a.go(); b.go();
    }
    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i != null && SEND.equals(i.getAction())) { Bundle r = RemoteInput.getResultsFromIntent(i); CharSequence s = r == null ? null : r.getCharSequence(CODE); String code = s == null ? "" : s.toString().replaceAll("\\D", ""); if (code.length() == 6) work.execute(() -> pair(code)); else set(WRONG); }
        return START_NOT_STICKY;
    }
    @Override public void onDestroy() { running = false; if (state != PAIRED) state = LOOKING; pairing = link = null; if (a != null) { a.end(); b.end(); } work.shutdown(); h.removeCallbacksAndMessages(null); super.onDestroy(); }
    private void set(int s) { state = s; h.post(() -> { getSystemService(NotificationManager.class).notify(7, note()); if (changed != null) changed.run(); }); }

    private void pair(String code) {
        InetSocketAddress p = pairing; if (p == null) { set(WRONG); return; } set(PAIRING);
        try {
            Adb x = new Adb(); x.pair(p.getAddress(), p.getPort(), code); InetSocketAddress l = null; for (int n = 0; n < 60 && (l = link) == null; n++) SystemClock.sleep(250); if (l == null) throw new java.io.IOException("no debugging port found");
            for (int n = 0; ; n++) try { if (link != null) l = link; x.connect(l.getAddress(), l.getPort()); break; } catch (java.io.IOException e) { if (n == 5) throw e; SystemClock.sleep(700); }
            adb = x; set(PAIRED);
        } catch (Adb.WrongCode e) { set(WRONG); } catch (Throwable e) { android.util.Log.w("simvol", "pairing", e); set(BROKEN); }
    }
    private Notification note() {
        String t = state == LOOKING ? "Open Pair device with pairing code" : state == READY ? "Type the code from Settings here" : state == PAIRING ? "Checking the code" : state == PAIRED ? "Paired. Go back to Symbol" : state == WRONG ? "That code didn’t work. Open a new one" : "Couldn’t connect. Turn wireless debugging off and on";
        Intent open = new Intent(this, SetupActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP); Notification.Builder n = new Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.gear).setContentTitle("Symbol setup").setContentText(t).setOngoing(true).setOnlyAlertOnce(state != READY && state != PAIRED && state != WRONG).setContentIntent(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE));
        if (state == READY || state == WRONG && pairing != null) { PendingIntent s = PendingIntent.getForegroundService(this, 1, new Intent(this, SetupService.class).setAction(SEND), Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE | PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_UPDATE_CURRENT); n.addAction(new Notification.Action.Builder(null, "Enter code", s).addRemoteInput(new RemoteInput.Builder(CODE).setLabel("6 digits").build()).build()); }
        return n.build();
    }
    /** Looks for one kind of service and keeps only those on this very phone: a neighbour's phone on the same Wi-Fi announces itself too. */
    private final class Find implements NsdManager.DiscoveryListener {
        private final String type; private boolean on, busy; Find(String t) { type = t; }
        void go() { try { nsd.discoverServices(type, NsdManager.PROTOCOL_DNS_SD, this); on = true; } catch (RuntimeException e) { android.util.Log.w("simvol", "search", e); } }
        void end() { if (on) try { nsd.stopServiceDiscovery(this); } catch (RuntimeException ignored) {} on = false; }
        @Override public void onServiceFound(NsdServiceInfo i) { h.post(() -> resolve(i, 0)); }
        private void resolve(NsdServiceInfo i, int n) {
            if (!on) return; if (busy) { h.postDelayed(() -> resolve(i, n), 200); return; } busy = true;
            nsd.resolveService(i, new NsdManager.ResolveListener() {
                @Override public void onResolveFailed(NsdServiceInfo s, int e) { h.post(() -> { busy = false; if (n < 5) h.postDelayed(() -> resolve(i, n + 1), 400); }); }
                @Override public void onServiceResolved(NsdServiceInfo s) { h.post(() -> busy = false); InetAddress d = s.getHost(); if (d == null) return; try { if (NetworkInterface.getByInetAddress(d) == null) return; } catch (SocketException e) { return; } InetSocketAddress k = new InetSocketAddress(d, s.getPort()); if (type.equals(PAIR)) { pairing = k; if (state != PAIRING && state != PAIRED) set(READY); } else link = k; }
            });
        }
        @Override public void onServiceLost(NsdServiceInfo i) { if (type.equals(PAIR)) { pairing = null; if (state == READY) set(LOOKING); } else link = null; }
        @Override public void onStartDiscoveryFailed(String t, int e) { on = false; if (running) h.postDelayed(this::go, 1500); } @Override public void onStopDiscoveryFailed(String t, int e) {} @Override public void onDiscoveryStarted(String t) {} @Override public void onDiscoveryStopped(String t) {}
    }
}
