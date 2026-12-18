package com.noctix.recorder;

import android.media.*;
import android.os.Environment;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.*;

public class Util {
    public static File dir(boolean video) {
        File d = new File(Environment.getExternalStoragePublicDirectory(video ? Environment.DIRECTORY_MOVIES : Environment.DIRECTORY_PICTURES), "NoctixRecorder");
        d.mkdirs();
        return d;
    }
    public static List<File> files(boolean video) {
        File[] a = dir(video).listFiles();
        List<File> l = new ArrayList<>();
        if (a != null) for (File f : a) if (f.isFile()) l.add(f);
        Collections.sort(l, (x, y) -> Long.compare(y.lastModified(), x.lastModified()));
        return l;
    }
    public static void trim(File in, File out, long startSec, long endSec) throws Exception {
        MediaExtractor ex = new MediaExtractor();
        ex.setDataSource(in.getPath());
        MediaMuxer mx = new MediaMuxer(out.getPath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
        int n = ex.getTrackCount();
        int[] map = new int[n];
        for (int i = 0; i < n; i++) { ex.selectTrack(i); map[i] = mx.addTrack(ex.getTrackFormat(i)); }
        mx.start();
        ex.seekTo(startSec * 1000000L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
        ByteBuffer buf = ByteBuffer.allocate(2 << 20);
        MediaCodec.BufferInfo bi = new MediaCodec.BufferInfo();
        long base = -1;
        while (true) {
            int sz = ex.readSampleData(buf, 0);
            if (sz < 0) break;
            long t = ex.getSampleTime();
            if (t > endSec * 1000000L) break;
            if (base < 0) base = t;
            bi.offset = 0; bi.size = sz;
            bi.presentationTimeUs = Math.max(0, t - base);
            bi.flags = ex.getSampleFlags();
            mx.writeSampleData(map[ex.getSampleTrackIndex()], buf, bi);
            ex.advance();
        }
        mx.stop(); mx.release(); ex.release();
    }
}
