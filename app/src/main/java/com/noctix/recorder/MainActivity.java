package com.noctix.recorder;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

public class MainActivity extends Activity {
    static final int BG = 0xFF0E0B1A, CARD = 0xFF1A1530, PRI = 0xFF7C4DFF, ACC = 0xFF00E5FF, SUB = 0xFF9A93B8;
    SharedPreferences sp; FrameLayout content; TextView fab; int tab = 0, pendingLimit = 0;
    TextView[] navT = new TextView[4]; Handler h = new Handler(Looper.getMainLooper());

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    TextView tv(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    GradientDrawable shape(int color, int radius, boolean oval) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(oval ? GradientDrawable.OVAL : GradientDrawable.RECTANGLE);
        g.setColor(color); g.setCornerRadius(dp(radius));
        return g;
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    void soon() { toast("Coming soon"); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        sp = getSharedPreferences("p", 0);
        getWindow().setStatusBarColor(BG); getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(BG);
        LinearLayout hd = new LinearLayout(this); hd.setPadding(dp(20), dp(16), dp(20), dp(8));
        hd.addView(tv("Noctix ", 24, 0xFFFFFFFF, true)); hd.addView(tv("Recorder", 24, PRI, true));
        root.addView(hd);
        root.addView(tools());
        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        root.addView(navBar());
        fab = new TextView(this); fab.setGravity(Gravity.CENTER); fab.setTextColor(0xFFFFFFFF); fab.setTextSize(18);
        fab.setTypeface(Typeface.DEFAULT_BOLD);
        fab.setOnClickListener(v -> startRecord(0));
        setContentView(root);
        show(0);
    }

    @Override protected void onResume() { super.onResume(); if (fab != null) updateFab(); }

    View tools() {
        LinearLayout r = new LinearLayout(this); r.setPadding(0, dp(8), 0, dp(8));
        String[][] t = {{"🖌", "Brush"}, {"📹", "Facecam"}, {"📷", "Screenshot"}, {"◉", "Floating Ball"}};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView ic = tv(t[i][0], 22, 0xFFFFFFFF, false); ic.setGravity(Gravity.CENTER);
            ic.setBackground(shape(i == 3 ? PRI : CARD, 0, true));
            c.addView(ic, new LinearLayout.LayoutParams(dp(56), dp(56)));
            TextView l = tv(t[i][1], 12, SUB, false); l.setPadding(0, dp(4), 0, 0); c.addView(l);
            c.setOnClickListener(v -> {
                if (k == 2) startActivity(new Intent(this, CaptureActivity.class).putExtra("mode", "shot"));
                else if (k == 3) toggleBall();
                else soon();
            });
            r.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
        }
        return r;
    }

    View navBar() {
        LinearLayout n = new LinearLayout(this); n.setBackgroundColor(CARD); n.setGravity(Gravity.CENTER_VERTICAL);
        String[] names = {"Video", "Photo", "Edit", "Settings"};
        for (int i = 0; i < 4; i++) {
            final int k = i;
            if (i == 2) {
                TextView p = tv("+", 28, 0xFFFFFFFF, false); p.setGravity(Gravity.CENTER);
                p.setOnClickListener(v -> plusMenu());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), dp(52)); lp.setMargins(dp(8), dp(6), dp(8), dp(6));
                GradientDrawable g = shape(0, 26, false); g.setStroke(dp(2), 0xFFFFFFFF); p.setBackground(g);
                n.addView(p, lp);
            }
            navT[i] = tv(names[i], 13, SUB, true); navT[i].setGravity(Gravity.CENTER); navT[i].setPadding(0, dp(18), 0, dp(18));
            navT[i].setOnClickListener(v -> show(k));
            n.addView(navT[i], new LinearLayout.LayoutParams(0, -2, 1));
        }
        return n;
    }

    void show(int t) {
        tab = t; content.removeAllViews();
        View b = t == 0 ? list(true) : t == 1 ? list(false) : t == 2 ? edit() : settings();
        content.addView(b, new FrameLayout.LayoutParams(-1, -1));
        content.addView(fab);
        updateFab();
        for (int i = 0; i < 4; i++) navT[i].setTextColor(i == t ? PRI : SUB);
    }

    void updateFab() {
        boolean rec = RecorderService.recording;
        FrameLayout.LayoutParams p;
        GradientDrawable g;
        if (tab == 0) {
            fab.setText(rec ? "■   Stop" : "●   Record");
            p = new FrameLayout.LayoutParams(-1, dp(56)); p.setMargins(dp(20), 0, dp(20), dp(16));
            p.gravity = Gravity.BOTTOM;
            g = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{PRI, 0xFF3D5AFE});
            g.setCornerRadius(dp(28));
        } else {
            fab.setText(rec ? "■" : "●");
            p = new FrameLayout.LayoutParams(dp(60), dp(60)); p.setMargins(0, 0, dp(20), dp(16));
            p.gravity = Gravity.BOTTOM | Gravity.END;
            g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{PRI, 0xFF3D5AFE}); g.setShape(GradientDrawable.OVAL);
        }
        fab.setLayoutParams(p); fab.setBackground(g);
    }

    View list(boolean video) {
        List<File> files = Util.files(video);
        if (files.isEmpty()) {
            TextView e = tv(video ? "No recordings yet" : "No screenshots yet", 16, SUB, false); e.setGravity(Gravity.CENTER);
            return e;
        }
        ListView lv = new ListView(this); lv.setDivider(null); lv.setPadding(0, 0, 0, dp(90)); lv.setClipToPadding(false);
        lv.setAdapter(new BaseAdapter() {
            public int getCount() { return files.size(); }
            public Object getItem(int i) { return files.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View cv, ViewGroup pr) {
                File f = files.get(i);
                LinearLayout r = new LinearLayout(MainActivity.this); r.setOrientation(LinearLayout.VERTICAL);
                r.setPadding(dp(20), dp(12), dp(20), dp(12));
                r.addView(tv(f.getName(), 16, 0xFFFFFFFF, false));
                r.addView(tv(String.format(Locale.US, "%.1f MB  •  %s", f.length() / 1048576.0, new SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US).format(new Date(f.lastModified()))), 12, SUB, false));
                return r;
            }
        });
        lv.setOnItemClickListener((a, v, i, id) -> open(files.get(i), video ? "video/mp4" : "image/*"));
        lv.setOnItemLongClickListener((a, v, i, id) -> {
            File f = files.get(i);
            new AlertDialog.Builder(this).setTitle(f.getName()).setItems(new String[]{"Share", "Delete"}, (d, w) -> {
                if (w == 0) share(f, video ? "video/mp4" : "image/*");
                else { f.delete(); show(tab); }
            }).show();
            return true;
        });
        return lv;
    }

    Uri uri(File f) { return FileProvider.getUriForFile(this, getPackageName() + ".fp", f); }
    void open(File f, String type) {
        try { startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri(f), type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
        catch (Exception e) { toast("No app to open"); }
    }
    void share(File f, String type) {
        Intent i = new Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri(f)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(i, "Share"));
    }

    View edit() {
        ScrollView sv = new ScrollView(this);
        LinearLayout g = new LinearLayout(this); g.setOrientation(LinearLayout.VERTICAL); g.setPadding(dp(16), dp(8), dp(16), dp(100));
        String[][] it = {{"🎞", "Edit Video"}, {"✂", "Trim Video"}, {"➕", "Merge Video & Photo"}, {"AI", "Auto Captions"},
                {"⇲", "Video Compress"}, {"🖼", "Edit Photo"}, {"GIF", "Video to GIF"}};
        LinearLayout row = null;
        for (int i = 0; i < it.length; i++) {
            if (i % 2 == 0) { row = new LinearLayout(this); g.addView(row); }
            final int k = i;
            LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL); c.setGravity(Gravity.CENTER);
            c.setBackground(shape(CARD, 20, false)); c.setPadding(dp(8), dp(20), dp(8), dp(20));
            TextView ic = tv(it[i][0], 30, ACC, true); ic.setGravity(Gravity.CENTER); c.addView(ic);
            TextView l = tv(it[i][1], 14, 0xFFFFFFFF, false); l.setGravity(Gravity.CENTER); l.setPadding(0, dp(8), 0, 0); c.addView(l);
            c.setOnClickListener(v -> { if (k == 1) trimFlow(); else soon(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.setMargins(dp(6), dp(6), dp(6), dp(6));
            row.addView(c, lp);
        }
        sv.addView(g);
        return sv;
    }

    void trimFlow() {
        List<File> fl = Util.files(true);
        if (fl.isEmpty()) { toast("No videos"); return; }
        String[] names = new String[fl.size()];
        for (int i = 0; i < names.length; i++) names[i] = fl.get(i).getName();
        new AlertDialog.Builder(this).setTitle("Select video").setItems(names, (d, w) -> {
            File f = fl.get(w);
            LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(24), dp(8), dp(24), 0);
            EditText s = new EditText(this); s.setHint("Start (seconds)"); s.setInputType(InputType.TYPE_CLASS_NUMBER);
            EditText e = new EditText(this); e.setHint("End (seconds)"); e.setInputType(InputType.TYPE_CLASS_NUMBER);
            l.addView(s); l.addView(e);
            new AlertDialog.Builder(this).setTitle("Trim").setView(l).setPositiveButton("Trim", (d2, w2) -> {
                try {
                    long a = Long.parseLong(s.getText().toString()), b = Long.parseLong(e.getText().toString());
                    File o = new File(f.getParentFile(), "Trim_" + f.getName());
                    toast("Trimming…");
                    new Thread(() -> {
                        try { Util.trim(f, o, a, b); runOnUiThread(() -> { toast("Saved " + o.getName()); show(0); }); }
                        catch (Exception ex) { runOnUiThread(() -> toast("Error: " + ex.getMessage())); }
                    }).start();
                } catch (Exception ex) { toast("Enter valid numbers"); }
            }).setNegativeButton("Cancel", null).show();
        }).show();
    }

    View settings() {
        ScrollView sv = new ScrollView(this);
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(0, 0, 0, dp(100));
        l.addView(sec("Video"));
        l.addView(row("Audio Settings", "audio", new String[]{"None", "Microphone"}, new int[]{0, 1}, 0));
        l.addView(row("Resolution", "res", new String[]{"480P", "720P", "1080P", "1440P"}, new int[]{480, 720, 1080, 1440}, 1080));
        l.addView(row("Bitrate", "bitrate", new String[]{"4 Mbps", "8 Mbps", "12 Mbps", "16 Mbps", "24 Mbps", "48 Mbps"}, new int[]{4, 8, 12, 16, 24, 48}, 12));
        l.addView(row("FPS", "fps", new String[]{"24 FPS", "30 FPS", "60 FPS"}, new int[]{24, 30, 60}, 30));
        l.addView(row("Orientation", "orient", new String[]{"Auto", "Portrait", "Landscape"}, new int[]{0, 1, 2}, 0));
        l.addView(sec("Control"));
        l.addView(row("Countdown", "countdown", new String[]{"Off", "3 s", "5 s", "10 s"}, new int[]{0, 3, 5, 10}, 0));
        l.addView(sec("Others"));
        l.addView(info("Save Location", "Internal /storage/Movies/NoctixRecorder"));
        l.addView(info("Version", "1.0"));
        sv.addView(l);
        return sv;
    }
    View sec(String s) { TextView t = tv(s, 14, SUB, false); t.setPadding(dp(20), dp(20), dp(20), dp(4)); return t; }
    View info(String a, String b) {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.VERTICAL); r.setPadding(dp(20), dp(14), dp(20), dp(14));
        r.addView(tv(a, 17, 0xFFFFFFFF, false)); r.addView(tv(b, 14, SUB, false)); return r;
    }
    View row(String title, String key, String[] labels, int[] vals, int def) {
        int cur = sp.getInt(key, def), idx = 0;
        for (int i = 0; i < vals.length; i++) if (vals[i] == cur) idx = i;
        View r = info(title, labels[idx]);
        r.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(title).setItems(labels, (d, w) -> {
            sp.edit().putInt(key, vals[w]).apply(); show(3);
        }).show());
        return r;
    }

    void plusMenu() {
        String[] it = {"Recording", "Region Recording", "Timed Recording", "YouTube Live", "RTMP"};
        new AlertDialog.Builder(this).setItems(it, (d, w) -> {
            if (w == 0) startRecord(0);
            else if (w == 2) {
                EditText e = new EditText(this); e.setHint("Minutes"); e.setInputType(InputType.TYPE_CLASS_NUMBER);
                new AlertDialog.Builder(this).setTitle("Timed Recording").setView(e).setPositiveButton("Start", (d2, w2) -> {
                    try { startRecord(Integer.parseInt(e.getText().toString()) * 60); } catch (Exception ex) { toast("Enter minutes"); }
                }).show();
            } else soon();
        }).show();
    }

    void startRecord(int limit) {
        if (RecorderService.recording) {
            startService(new Intent(this, RecorderService.class).setAction("stop"));
            h.postDelayed(this::updateFab, 1200);
            return;
        }
        if (sp.getInt("audio", 0) == 1 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            pendingLimit = limit;
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 2);
            return;
        }
        startActivity(new Intent(this, CaptureActivity.class).putExtra("mode", "record").putExtra("limit", limit));
    }

    @Override public void onRequestPermissionsResult(int rq, String[] p, int[] r) {
        if (rq == 2) {
            if (r.length == 0 || r[0] != PackageManager.PERMISSION_GRANTED) { sp.edit().putInt("audio", 0).apply(); toast("Mic denied, audio off"); }
            startRecord(pendingLimit);
        }
    }

    void toggleBall() {
        if (BallService.running) { stopService(new Intent(this, BallService.class)); toast("Floating ball off"); return; }
        if (!Settings.canDrawOverlays(this)) {
            toast("Allow 'display over other apps'");
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            return;
        }
        startForegroundService(new Intent(this, BallService.class)); toast("Floating ball on");
    }
}
