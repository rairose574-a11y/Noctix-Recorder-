package com.noctix.recorder;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.Icon;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.WindowManager;
import android.widget.Toast;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class RecorderService extends Service {
    public static boolean recording = false;
    MediaProjection mp; MediaRecorder rec; VirtualDisplay vd; File out;
    Handler h = new Handler(Looper.getMainLooper());
    boolean cancelled = false, ended = false;
    DisplayMetrics dm = new DisplayMetrics();

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent i, int f, int id) {
        if (i == null) { stopSelf(); return START_NOT_STICKY; }
        String a = i.getAction();
        if ("stop".equals(a)) { cancelled = true; stopRec(); return START_NOT_STICKY; }
        fg();
        ((WindowManager) getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(dm);
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        mp = m.getMediaProjection(i.getIntExtra("code", 0), (Intent) i.getParcelableExtra("data"));
        mp.registerCallback(new MediaProjection.Callback() {
            @Override public void onStop() { h.post(() -> stopRec()); }
        }, h);
        if ("shot".equals(a)) shot();
        else {
            int limit = i.getIntExtra("limit", 0);
            if (limit > 0) h.postDelayed(() -> stopRec(), limit * 1000L + 5000);
            countdown(getSharedPreferences("p", 0).getInt("countdown", 0));
        }
        return START_NOT_STICKY;
    }

    void fg() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("rec", "Recording", NotificationManager.IMPORTANCE_LOW));
        PendingIntent pi = PendingIntent.getService(this, 0, new Intent(this, RecorderService.class).setAction("stop"), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(this, "rec").setSmallIcon(android.R.drawable.presence_video_online)
                .setContentTitle("Noctix Recorder").setContentText("Working…")
                .addAction(new Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_media_pause), "Stop", pi).build()).build();
        startForeground(1, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
    }

    void countdown(int n) {
        if (cancelled) return;
        if (n <= 0) { startRec(); return; }
        Toast.makeText(this, "" + n, Toast.LENGTH_SHORT).show();
        h.postDelayed(() -> countdown(n - 1), 1000);
    }

    void startRec() {
        try {
            SharedPreferences sp = getSharedPreferences("p", 0);
            int res = sp.getInt("res", 1080), mbps = sp.getInt("bitrate", 12), fps = sp.getInt("fps", 30);
            int audio = sp.getInt("audio", 0), orient = sp.getInt("orient", 0);
            int sw = Math.min(dm.widthPixels, dm.heightPixels), lh = Math.max(dm.widthPixels, dm.heightPixels);
            float sc = Math.min(1f, (float) res / sw);
            int s = ((int) (sw * sc)) & ~1, l = ((int) (lh * sc)) & ~1;
            boolean land = orient == 2 || (orient == 0 && dm.widthPixels > dm.heightPixels);
            int w = land ? l : s, hh = land ? s : l;
            out = new File(Util.dir(true), "Noctix_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".mp4");
            rec = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(this) : new MediaRecorder();
            if (audio == 1) rec.setAudioSource(MediaRecorder.AudioSource.MIC);
            rec.setVideoSource(MediaRecorder.VideoSource.SURFACE);
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            rec.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            if (audio == 1) { rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC); rec.setAudioEncodingBitRate(128000); rec.setAudioSamplingRate(44100); }
            rec.setVideoSize(w, hh); rec.setVideoFrameRate(fps); rec.setVideoEncodingBitRate(mbps * 1000000);
            rec.setOutputFile(out.getAbsolutePath());
            rec.prepare();
            vd = mp.createVirtualDisplay("noctix", w, hh, dm.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, rec.getSurface(), null, null);
            rec.start();
            recording = true;
            Toast.makeText(this, "Recording started", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show();
            recording = false; rec = null; stopRec();
        }
    }

    void stopRec() {
        if (ended) return;
        ended = true;
        boolean was = recording;
        recording = false;
        try { if (rec != null) { rec.stop(); } } catch (Exception e) { }
        try { if (rec != null) rec.release(); } catch (Exception e) { }
        try { if (vd != null) vd.release(); } catch (Exception e) { }
        try { if (mp != null) mp.stop(); } catch (Exception e) { }
        if (was && out != null) {
            MediaScannerConnection.scanFile(this, new String[]{out.getAbsolutePath()}, null, null);
            Toast.makeText(this, "Saved: " + out.getName(), Toast.LENGTH_LONG).show();
        }
        stopForeground(true);
        stopSelf();
    }

    void shot() {
        final int w = dm.widthPixels, hh = dm.heightPixels;
        ImageReader ir = ImageReader.newInstance(w, hh, PixelFormat.RGBA_8888, 2);
        vd = mp.createVirtualDisplay("shot", w, hh, dm.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ir.getSurface(), null, h);
        tryShot(ir, 0);
    }

    void tryShot(ImageReader ir, int n) {
        h.postDelayed(() -> {
            Image im = ir.acquireLatestImage();
            if (im == null && n < 12) { tryShot(ir, n + 1); return; }
            if (im != null) {
                try {
                    Image.Plane p = im.getPlanes()[0];
                    int ih = im.getHeight();
                    Bitmap b = Bitmap.createBitmap(p.getRowStride() / p.getPixelStride(), ih, Bitmap.Config.ARGB_8888);
                    b.copyPixelsFromBuffer(p.getBuffer());
                    im.close();
                    Bitmap c = Bitmap.createBitmap(b, 0, 0, dm.widthPixels, ih);
                    File f = new File(Util.dir(false), "Noctix_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date()) + ".png");
                    FileOutputStream fo = new FileOutputStream(f);
                    c.compress(Bitmap.CompressFormat.PNG, 100, fo);
                    fo.close();
                    MediaScannerConnection.scanFile(this, new String[]{f.getAbsolutePath()}, null, null);
                    Toast.makeText(this, "Screenshot saved", Toast.LENGTH_SHORT).show();
                } catch (Exception e) { Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            }
            ir.close();
            stopRec();
        }, n == 0 ? 600 : 150);
    }
}
