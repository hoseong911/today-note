package io.github.hoseong911.todaynote;

import static org.junit.Assert.*;

import android.app.Application;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.view.WindowManager;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class DeskTest {
    @Test public void 앱은_화면을_켜_두고_위젯이_남긴_것을_지운다() {
        Application c = RuntimeEnvironment.getApplication();
        c.getSharedPreferences("note", Context.MODE_PRIVATE).edit().putString("rt", "x.y").commit();
        Desk d = Robolectric.buildActivity(Desk.class).setup().get();
        assertTrue((d.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0);
        assertTrue(c.getSharedPreferences("note", Context.MODE_PRIVATE).getAll().isEmpty());
    }
    @Test public void 위젯이_없다() throws Exception {
        Application c = RuntimeEnvironment.getApplication();
        PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_RECEIVERS | PackageManager.GET_SERVICES | PackageManager.GET_ACTIVITIES);
        assertNull(p.receivers); assertNull(p.services); assertEquals(1, p.activities.length);
    }
}
