package dev.simvol;

import android.app.*;
import android.graphics.*;
import android.os.Bundle;

/** Not a test: puts a made-up photo on the home wallpaper, to try how the setup keeps it. */
public final class Photo extends Instrumentation {
    @Override public void onCreate(Bundle b) { start(); }
    @Override public void onStart() {
        Bundle r = new Bundle(); Bitmap b = Bitmap.createBitmap(1080, 2340, Bitmap.Config.ARGB_8888); Canvas g = new Canvas(b); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, 2340, 0xFFF2A65A, 0xFF7B2D5B, Shader.TileMode.CLAMP)); g.drawPaint(p); p.setShader(null); p.setColor(0xFFFFF1D0); g.drawCircle(540, 900, 260, p);
        try { WallpaperManager.getInstance(getTargetContext()).setBitmap(b, null, true, WallpaperManager.FLAG_SYSTEM); r.putString("log", "set"); } catch (Exception e) { r.putString("error", e.toString()); } finish(0, r);
    }
}
