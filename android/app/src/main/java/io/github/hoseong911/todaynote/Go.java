package io.github.hoseong911.todaynote;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

/** 위젯에서 누른 것을 연다. 수첩은 앱으로, 바로가기는 브라우저로. */
public final class Go extends Activity {
    static boolean web(String u) { return u.startsWith("https://") || u.startsWith("http://"); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Uri u = getIntent().getData();
        if (u != null && u.toString().startsWith(Draw.HOME)) startActivity(new Intent(this, Desk.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        else if (u != null && web(u.toString())) try {
            startActivity(new Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException e) { /* 브라우저가 없는 기기 */ }
        finish();
    }
}
