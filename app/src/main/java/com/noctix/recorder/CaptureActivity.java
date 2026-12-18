package com.noctix.recorder;

import android.app.Activity;
import android.content.Intent;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;

public class CaptureActivity extends Activity {
    String mode;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        mode = getIntent().getStringExtra("mode");
        MediaProjectionManager m = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(m.createScreenCaptureIntent(), 1);
    }
    @Override protected void onActivityResult(int rq, int rc, Intent d) {
        if (rc == RESULT_OK && d != null) {
            Intent s = new Intent(this, RecorderService.class).setAction(mode);
            s.putExtra("code", rc); s.putExtra("data", d);
            s.putExtra("limit", getIntent().getIntExtra("limit", 0));
            startForegroundService(s);
            if ("record".equals(mode)) {
                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
        }
        finish();
    }
}
