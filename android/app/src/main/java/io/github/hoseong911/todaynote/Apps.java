package io.github.hoseong911.todaynote;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.GridView;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 기기에 깔린 앱 목록. 홈 화면으로 쓰는 동안 다른 앱을 여는 길이다. */
public final class Apps extends Activity {
    static final class App { String name; Drawable icon; ComponentName at; }
    private final List<App> list = new ArrayList<>();

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    static List<App> all(PackageManager m, String mine) {
        List<App> out = new ArrayList<>();
        for (ResolveInfo r : m.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) {
            App a = new App();
            a.at = new ComponentName(r.activityInfo.packageName, r.activityInfo.name);
            if (a.at.getPackageName().equals(mine) && a.at.getClassName().endsWith(".Swap")) continue;
            a.name = r.loadLabel(m).toString(); a.icon = r.loadIcon(m);
            out.add(a);
        }
        Collator k = Collator.getInstance(Locale.KOREAN);
        out.sort((x, y) -> k.compare(x.name, y.name));
        return out;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        GridView g = new GridView(this);
        g.setFitsSystemWindows(true); g.setClipToPadding(false);
        g.setNumColumns(GridView.AUTO_FIT); g.setColumnWidth(dp(112)); g.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        g.setVerticalSpacing(dp(12)); g.setBackgroundResource(R.color.bg); g.setVerticalScrollBarEnabled(false);
        BaseAdapter ad = new BaseAdapter() {
            @Override public int getCount() { return list.size(); }
            @Override public Object getItem(int i) { return list.get(i); }
            @Override public long getItemId(int i) { return i; }
            @Override public View getView(int i, View old, ViewGroup p) {
                TextView t = old instanceof TextView ? (TextView) old : new TextView(Apps.this);
                if (old == null) { t.setGravity(Gravity.CENTER_HORIZONTAL); t.setTextSize(14); t.setTextColor(getColor(R.color.ink)); t.setLines(2); t.setEllipsize(TextUtils.TruncateAt.END); t.setPadding(dp(6), dp(14), dp(6), dp(4)); t.setCompoundDrawablePadding(dp(8)); }
                App a = list.get(i);
                a.icon.setBounds(0, 0, dp(56), dp(56));
                t.setText(a.name); t.setCompoundDrawables(null, a.icon, null, null);
                return t;
            }
        };
        g.setAdapter(ad);
        g.setOnItemClickListener((p, v, i, id) -> {
            try { startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(list.get(i).at).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)); finish(); }
            catch (ActivityNotFoundException | SecurityException e) { /* 그사이 지운 앱 */ }
        });
        setContentView(g);
        new Thread(() -> {
            List<App> got = all(getPackageManager(), getPackageName());
            runOnUiThread(() -> { list.addAll(got); ad.notifyDataSetChanged(); });
        }).start();
    }
}
