package io.github.hoseong911.todaynote;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 위젯을 길게 눌러 나오는 설정: 글자 크기. */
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
    private void draw() {
        LinearLayout mid = new LinearLayout(this), box = new LinearLayout(this), row = new LinearLayout(this);
        mid.setGravity(Gravity.CENTER); mid.setFitsSystemWindows(true);
        box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(24), dp(24), dp(24), dp(24));
        TextView t = new TextView(this); t.setText("위젯 글자 크기"); t.setTextSize(20); t.setTextColor(getColor(R.color.ink)); t.setTypeface(null, 1);
        box.addView(t);
        String[] names = {"보통", "크게", "아주 크게"};
        for (int i = 0; i < 3; i++) {
            float f = Draw.SCALES[i];
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, dp(50), 1); if (i > 0) p.leftMargin = dp(8);
            row.addView(btn(names[i], Store.scale(this) == f, v -> { Store.scale(this, f); Draw.all(this); finish(); }), p);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(16); box.addView(row, p);
        mid.addView(box, new LinearLayout.LayoutParams(Math.min(dp(480), getResources().getDisplayMetrics().widthPixels), -2));
        setContentView(mid);
    }
}
