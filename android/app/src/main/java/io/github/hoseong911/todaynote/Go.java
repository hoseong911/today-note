package io.github.hoseong911.todaynote;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;

/** 위젯에서 누른 주소를 연다. 수첩을 홈 화면에 설치해 두었으면 그 앱으로, 아니면 브라우저로 열린다. */
public final class Go extends Activity {
    static boolean web(String u) { return u.startsWith("https://") || u.startsWith("http://"); }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Uri u = getIntent().getData();
        if (u != null && web(u.toString())) try {
            startActivity(new Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (ActivityNotFoundException e) { /* 브라우저가 없는 기기 */ }
        finish();
    }
}
