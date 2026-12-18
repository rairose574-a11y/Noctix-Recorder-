package com.noctix.recorder;

import android.app.*;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;

public class BallService extends Service {
    public static boolean running;
    WindowManager wm; LinearLayout box, menu; WindowManager.LayoutParams lp; TextView recBtn;
    Handler h = new Handler(Looper.getMainLooper());

    @Override public IBinder onBind(Intent i) { return null; }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    TextView circle(String g, int color, int size, View.OnClickListener c) {
        TextView t = new TextView(this);
        t.setText(g); t.setTextColor(0xFFFFFFFF); t.setTextSize(20); t.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable(); d.setShape(GradientDrawable.OVAL); d.setColor(color);
        t.setBackground(d);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(dp(size), dp(size));
        p.topMargin = dp(6);
        t.setLayoutParams(p);
        if (c != null) t.setOnClickListener(c);
        return t;
    }

    @Override public void onCreate() {
        super.onCreate();
        running = true;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("ball", "Floating ball", NotificationManager.IMPORTANCE_LOW));
        Notification n = new Notification.Builder(this, "ball").setSmallIcon(android.R.drawable.presence_video_online).setContentTitle("Noctix floating ball").build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(2, n, 0x40000000); else startForeground(2, n);
        wm = (WindowManager) getSystemService(WINDOW_SERVICE);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL);
        TextView ball = circle("◉", 0xCC7C4DFF, 52, null);
        menu = new LinearLayout(this); menu.setOrientation(LinearLayout.VERTICAL); menu.setVisibility(View.GONE);
        recBtn = circle("●", 0xFFFF4081, 44, v -> {
            toggleMenu();
            if (RecorderService.recording) startService(new Intent(this, RecorderService.class).setAction("stop"));
            else startActivity(new Intent(this, CaptureActivity.class).putExtra("mode", "record").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        menu.addView(recBtn);
        menu.addView(circle("📷", 0xFF3D2A7A, 44, v -> {
            toggleMenu();
            box.setVisibility(View.INVISIBLE);
            h.postDelayed(() -> box.setVisibility(View.VISIBLE), 3000);
            startActivity(new Intent(this, CaptureActivity.class).putExtra("mode", "shot").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }));
        menu.addView(circle("⌂", 0xFF3D2A7A, 44, v -> {
            toggleMenu();
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }));
        menu.addView(circle("✕", 0xFF3D2A7A, 44, v -> stopSelf()));
        box.addView(ball); box.addView(menu);
        lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START; lp.x = 0; lp.y = dp(200);
        ball.setOnTouchListener(new View.OnTouchListener() {
            float dx, dy; int sx, sy; boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN: sx = lp.x; sy = lp.y; dx = e.getRawX(); dy = e.getRawY(); moved = false; return true;
                    case MotionEvent.ACTION_MOVE:
                        float mx = e.getRawX() - dx, my = e.getRawY() - dy;
                        if (Math.abs(mx) > 10 || Math.abs(my) > 10) moved = true;
                        if (moved) { lp.x = (int) (sx + mx); lp.y = (int) (sy + my); wm.updateViewLayout(box, lp); }
                        return true;
                    case MotionEvent.ACTION_UP: if (!moved) toggleMenu(); return true;
                }
                return false;
            }
        });
        wm.addView(box, lp);
    }

    void toggleMenu() {
        boolean open = menu.getVisibility() == View.VISIBLE;
        recBtn.setText(RecorderService.recording ? "■" : "●");
        menu.setVisibility(open ? View.GONE : View.VISIBLE);
    }

    @Override public void onDestroy() {
        running = false;
        try { wm.removeView(box); } catch (Exception e) { }
        super.onDestroy();
    }
}
