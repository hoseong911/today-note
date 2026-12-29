package io.github.hoseong911.todaynote;

import android.Manifest;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 앱 화면: 로그인, 그다음 위젯 고르기. */
public final class Main extends Activity {
    private LinearLayout box;
    private String shown = "";

    @Override protected void onCreate(Bundle b) { super.onCreate(b); draw("");
        // 기기가 앱을 강제로 끄면 새로 받기 예약도 지워지므로 열 때마다 다시 건다
        if (Draw.any(this)) { SyncJob.plan(this); SyncJob.soon(this); Draw.all(this); }
    }
    @Override protected void onResume() { super.onResume(); if (!shown.equals(look())) draw(""); }
    /** 화면을 다시 그려야 하는지 가르는 상태(로그인, 캘린더 허락) */
    private String look() { return Store.signedIn(this) + "|" + Cal.allowed(this); }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        draw("");
        if (Cal.allowed(this)) { Draw.all(this); return; }
        // 두 번 거절하면 안드로이드가 다시 묻지 않으므로 설정 화면을 연다
        if (!shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR))
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private <T extends View> T put(T v, int h, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, h); p.topMargin = dp(top); box.addView(v, p); return v;
    }
    private TextView text(String s, int sp, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(getColor(color)); if (bold) t.setTypeface(null, 1); return t;
    }
    private Button btn(String s, boolean main, View.OnClickListener f) {
        Button x = new Button(this); x.setText(s); x.setTextSize(16); x.setAllCaps(false); x.setStateListAnimator(null);
        x.setBackgroundResource(main ? R.drawable.btn : R.drawable.btn2); x.setTextColor(getColor(main ? R.color.card : R.color.ink)); x.setOnClickListener(f); return x;
    }
    private EditText field(String hint, int type) {
        EditText e = new EditText(this); e.setHint(hint); e.setInputType(type); e.setTextSize(16); e.setTextColor(getColor(R.color.ink));
        e.setBackgroundResource(R.drawable.btn2); e.setPadding(dp(14), 0, dp(14), 0); return e;
    }

    private void draw(String err) {
        shown = look();
        ScrollView s = new ScrollView(this); s.setFillViewport(true); s.setFitsSystemWindows(true);
        LinearLayout mid = new LinearLayout(this); mid.setGravity(Gravity.CENTER_HORIZONTAL);
        box = new LinearLayout(this); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(24), dp(40), dp(24), dp(40));
        mid.addView(box, new LinearLayout.LayoutParams(Math.min(dp(480), getResources().getDisplayMetrics().widthPixels), -2)); s.addView(mid);
        put(text("오늘, 교무노트", 26, R.color.ink, true), -2, 0);
        if (Store.signedIn(this)) home(); else login(err);
        setContentView(s);
    }
    private void login(String err) {
        EditText id = put(field("이메일", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS), dp(50), 24);
        EditText pw = put(field("비밀번호", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD), dp(50), 10);
        id.setAutofillHints(View.AUTOFILL_HINT_EMAIL_ADDRESS); pw.setAutofillHints(View.AUTOFILL_HINT_PASSWORD); pw.setImeOptions(EditorInfo.IME_ACTION_DONE);
        TextView msg = text(err, 14, R.color.red, false);
        Button go = btn("로그인", true, null);
        go.setOnClickListener(v -> {
            String e = id.getText().toString().trim(), p = pw.getText().toString();
            if (e.isEmpty() || p.isEmpty()) { msg.setText("이메일과 비밀번호를 넣어 주세요."); return; }
            go.setEnabled(false); go.setText("로그인하는 중입니다"); msg.setText("");
            Act.LINE.execute(() -> {
                String bad = "";
                try { Api.signIn(getApplicationContext(), e, p); SyncJob.sync(getApplicationContext(), true); }
                catch (Api.Http x) { bad = x.code == 403 ? "이 계정으로는 수첩을 볼 수 없습니다." : x.body.contains("TOO_MANY") ? "여러 번 틀려 잠시 막혔습니다. 조금 뒤에 다시 해 주세요." : "이메일이나 비밀번호가 맞지 않습니다."; }
                catch (Exception x) { bad = "인터넷 연결을 확인해 주세요."; }
                String m = bad;
                runOnUiThread(() -> { if (m.isEmpty()) draw(""); else { msg.setText(m); go.setEnabled(true); go.setText("로그인"); } });
            });
        });
        pw.setOnEditorActionListener((v, a, k) -> { go.performClick(); return true; });
        put(go, dp(50), 16); put(msg, -2, 12);
    }
    private void home() {
        put(btn("수첩 열기", true, v -> startActivity(new Intent(this, Go.class).setData(Uri.parse(Draw.HOME)))), dp(50), 24);
        if (!Cal.allowed(this)) put(btn("캘린더 보기 켜기", false, v -> requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 1)), dp(50), 10);
        put(text("홈 화면에 놓을 위젯", 18, R.color.ink, true), -2, 28);
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        for (Object[] k : Draw.KINDS) put(btn((String) k[1], false, v -> { if (m.isRequestPinAppWidgetSupported()) m.requestPinAppWidget(new ComponentName(this, (Class<?>) k[2]), null, null); }), dp(46), 8);
        put(text("글자 크기", 18, R.color.ink, true), -2, 28);
        LinearLayout row = put(new LinearLayout(this), dp(46), 8);
        String[] names = {"보통", "크게", "아주 크게"};
        for (int i = 0; i < 3; i++) {
            float f = Draw.SCALES[i];
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1); if (i > 0) p.leftMargin = dp(8);
            row.addView(btn(names[i], Store.scale(this) == f, v -> { Store.scale(this, f); Draw.all(this); draw(""); }), p);
        }
        put(btn("로그아웃", false, v -> { Store.signOut(this); Draw.all(this); draw(""); }), dp(46), 28);
    }
}
