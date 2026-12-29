package io.github.hoseong911.todaynote;

import android.app.Activity;
import android.app.role.RoleManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;

/** 앱 아이콘 「교무노트」. 홈 화면이 아니면 홈 화면으로 쓸지 묻고, 이미 홈이면 바로 연다. */
public final class Swap extends Activity {
    private static Intent home() { return new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); }
    static boolean isHome(Context c) {
        ResolveInfo r = c.getPackageManager().resolveActivity(home(), PackageManager.MATCH_DEFAULT_ONLY);
        return r != null && r.activityInfo.packageName.equals(c.getPackageName());
    }
    private static void offer(Context c, boolean on) {
        c.getPackageManager().setComponentEnabledSetting(new ComponentName(c, c.getPackageName() + ".Home"),
            on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
    }
    /** 홈 후보에서 스스로 빠지면 안드로이드가 원래 홈(One UI 홈)으로 되돌린다. 묻는 창이 없다 */
    static void toOther(Context c) { offer(c, false); c.startActivity(home()); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (isHome(this)) { startActivity(home()); finish(); return; }
        if (b != null) return;
        offer(this, true);
        try {
            if (Build.VERSION.SDK_INT >= 29) startActivityForResult(getSystemService(RoleManager.class).createRequestRoleIntent(RoleManager.ROLE_HOME), 1);
            else startActivityForResult(new Intent(Settings.ACTION_HOME_SETTINGS), 1);
        } catch (RuntimeException e) { done(); }
    }
    @Override protected void onActivityResult(int code, int ok, Intent d) { super.onActivityResult(code, ok, d); done(); }
    private void done() {
        if (isHome(this)) startActivity(home());
        else { offer(this, false); startActivity(new Intent(this, Desk.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        finish();
    }
}
