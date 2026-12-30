package io.github.hoseong911.todaynote;

import android.app.Activity;
import android.app.WallpaperManager;
import android.appwidget.AppWidgetManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.function.IntConsumer;

/** 배경 화면과 위젯 설정. 수첩의 설정과 위젯을 길게 누른 메뉴에서 열린다. */
public final class Main extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 처음 놓을 때 이 화면이 먼저 뜨는 기기에서는 이 답이 있어야 위젯이 놓인다
        setResult(RESULT_OK, new Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, getIntent().getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0)));
        draw();
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private Button btn(String s, boolean main, View.OnClickListener f) {
        Button x = new Button(this); x.setText(s); x.setTextSize(16); x.setAllCaps(false); x.setStateListAnimator(null);
        x.setBackgroundResource(main ? R.drawable.btn : R.drawable.btn2); x.setTextColor(getColor(main ? R.color.card : R.color.ink)); x.setOnClickListener(f); return x;
    }
    private LinearLayout box;
    private void title(String s, int top) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(18); t.setTextColor(getColor(R.color.ink)); t.setTypeface(null, 1); t.setPadding(0, dp(top), 0, dp(10)); box.addView(t);
    }
    private void pick(String[] names, int now, IntConsumer f) {
        LinearLayout row = new LinearLayout(this);
        for (int i = 0; i < names.length; i++) {
            int n = i;
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(50), 1); if (i > 0) p.leftMargin = dp(8);
            row.addView(btn(names[i], i == now, v -> { f.accept(n); Draw.all(this); draw(); }), p);
        }
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
    }
    private void draw() {
        LinearLayout mid = new LinearLayout(this);
        mid.setGravity(Gravity.CENTER); mid.setFitsSystemWindows(true);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(24), dp(24), dp(24), dp(24));
        box.addView(btn("대시보드를 배경 화면으로 깔기", true, v -> lay()), new LinearLayout.LayoutParams(-1, dp(54)));
        title("배경 화면 아래에 비울 앱 줄 자리", 28);
        pick(new String[]{"좁게", "보통", "넓게"}, Store.dock(this), n -> Store.dock(this, n));
        title("글자 크기", 28);
        int now = 0; for (int i = 0; i < 3; i++) if (Draw.SCALES[i] == Store.scale(this)) now = i;
        pick(new String[]{"보통", "크게", "아주 크게"}, now, n -> Store.scale(this, Draw.SCALES[n]));
        mid.addView(box, new LinearLayout.LayoutParams(Math.min(dp(480), getResources().getDisplayMetrics().widthPixels), -2));
        setContentView(mid);
    }
    private void lay() {
        Intent i = new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, new ComponentName(this, Wall.class));
        try { startActivity(i); }
        catch (ActivityNotFoundException | SecurityException e) {
            try { startActivity(new Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)); }
            catch (ActivityNotFoundException | SecurityException x) { Toast.makeText(this, "이 기기에서는 배경 화면으로 깔 수 없습니다.", Toast.LENGTH_LONG).show(); }
        }
    }
}
