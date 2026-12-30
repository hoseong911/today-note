package io.github.hoseong911.todaynote;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.time.LocalDate;

/** 앱 「교무노트」. 수첩 화면(웹판)을 통째로 띄운다. */
public final class Desk extends Activity {
    private static final long READY_MS = 40_000, AWAY_MS = 30 * 60_000, OLD_MS = 6 * 3600_000;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private FrameLayout root;
    private WebView web;
    private LinearLayout panel;
    private TextView why;
    private ValueCallback<Uri[]> picking;
    private ConnectivityManager.NetworkCallback net;
    private boolean failed;
    private long loadedAt, leftAt;
    private static long goneAt;
    private final Runnable retry = this::load;
    // 느려서 늦는 것이면 곧 열리므로(그때 ready 가 안내를 걷는다) 처음부터 다시 받는 것은 한참 뒤에 한다
    private final Runnable late = () -> { fail("수첩을 여는 데 오래 걸리고 있습니다."); ui.removeCallbacks(retry); ui.postDelayed(retry, 180_000); };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);   // 열어 둔 동안 화면이 꺼지지 않는다
        root = new FrameLayout(this);
        root.setBackgroundResource(R.color.bg);
        setContentView(root);
        full();
        makePanel();
        try { makeWeb(); } catch (RuntimeException e) { web = null; fail("이 기기에서 웹 화면을 열지 못했습니다."); return; }
        load();
        if (Draw.any(this)) { SyncJob.plan(this); Draw.all(this); }   // 기기가 앱을 강제로 끄면 예약이 지워져 열 때마다 다시 건다
        net = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network n) { ui.post(() -> { if (failed) load(); }); }
        };
        getSystemService(ConnectivityManager.class).registerDefaultNetworkCallback(net);
    }
    @Override protected void onStart() {
        super.onStart();
        if (web == null) return;
        web.onResume();
        long now = SystemClock.elapsedRealtime();
        // 며칠씩 켜 두는 화면이라, 오래 떠나 있다 돌아오면 새 판으로 다시 연다
        if (leftAt > 0 && now - leftAt > AWAY_MS && now - loadedAt > OLD_MS)
            web.evaluateJavascript("!!document.querySelector('.modal-back')", r -> { if (!"true".equals(r)) load(); });   // 적던 창이 열려 있으면 그대로 둔다
    }
    @Override protected void onStop() { super.onStop(); if (Draw.any(this)) SyncJob.soon(this, 2000); leftAt = SystemClock.elapsedRealtime(); if (web != null) web.onPause(); }
    @Override protected void onDestroy() {
        if (net != null) getSystemService(ConnectivityManager.class).unregisterNetworkCallback(net);
        ui.removeCallbacksAndMessages(null);
        if (web != null) { root.removeView(web); web.destroy(); web = null; }
        super.onDestroy();
    }
    @Override public void onWindowFocusChanged(boolean on) { super.onWindowFocusChanged(on); if (on) hideBar(); }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        if (web == null || failed) { leave(); return; }
        web.evaluateJavascript("window.gyomuBack ? gyomuBack() : false", r -> { if (!"true".equals(r)) leave(); });
    }
    private void leave() { moveTaskToBack(true); }

    /* ---------- 화면 ---------- */
    private void full() {
        root.setOnApplyWindowInsetsListener((v, in) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets p = in.getInsets(WindowInsets.Type.navigationBars() | WindowInsets.Type.ime() | WindowInsets.Type.displayCutout());
                v.setPadding(p.left, p.top, p.right, p.bottom);
                return WindowInsets.CONSUMED;
            }
            v.setPadding(in.getSystemWindowInsetLeft(), 0, in.getSystemWindowInsetRight(), in.getSystemWindowInsetBottom());
            return in.consumeSystemWindowInsets();
        });
        if (Build.VERSION.SDK_INT >= 30) getWindow().setDecorFitsSystemWindows(false);
        hideBar();
    }
    @SuppressWarnings("deprecation")
    private void hideBar() {
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = root.getWindowInsetsController();
            if (c == null) return;
            c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            c.hide(WindowInsets.Type.statusBars());
        } else root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private Button btn(String s, boolean main, View.OnClickListener f) {
        Button x = new Button(this); x.setText(s); x.setTextSize(16); x.setAllCaps(false); x.setStateListAnimator(null); x.setPadding(dp(20), 0, dp(20), 0);
        x.setBackgroundResource(main ? R.drawable.btn : R.drawable.btn2); x.setTextColor(getColor(main ? R.color.card : R.color.ink)); x.setOnClickListener(f); return x;
    }
    private void makePanel() {
        panel = new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL); panel.setGravity(Gravity.CENTER);
        panel.setBackgroundResource(R.color.bg); panel.setClickable(true);
        why = new TextView(this); why.setTextSize(20); why.setTextColor(getColor(R.color.ink)); why.setGravity(Gravity.CENTER);
        panel.addView(why);
        LinearLayout row = new LinearLayout(this); row.setPadding(0, dp(24), 0, 0); row.setGravity(Gravity.CENTER);
        View[] bs = {btn("다시 열기", true, v -> { if (web == null) recreate(); else load(); })};
        for (View x : bs) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(50)); p.setMargins(dp(5), 0, dp(5), 0); row.addView(x, p); }
        panel.addView(row);
        panel.setVisibility(View.GONE);
        root.addView(panel, new FrameLayout.LayoutParams(-1, -1));
    }
    private void fail(String s) {
        ui.removeCallbacks(late); ui.removeCallbacks(retry);
        failed = true; why.setText(s); panel.setVisibility(View.VISIBLE);
        if (web != null) ui.postDelayed(retry, 60_000);
    }

    /* ---------- 웹 ---------- */
    private void makeWeb() {
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.bg));
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setTextZoom(100);
        s.setUseWideViewPort(true); s.setLoadWithOverviewMode(true); s.setSupportZoom(false);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Bridge(), "GyomuHome");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String u = r.getUrl().toString();
                if (!r.isForMainFrame() || u.startsWith(Draw.HOME)) return false;
                // 수첩 밖은 브라우저로. 수첩에만 열어 준 통로(Bridge)를 다른 곳이 쓰지 못하게 하는 뜻도 있다
                if (Go.web(u)) try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (ActivityNotFoundException e) { say("열 수 있는 브라우저가 없습니다."); }
                return true;
            }
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) { if (r.isForMainFrame()) fail("인터넷에 연결되면 수첩이 열립니다."); }
            @Override public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse e) { if (r.isForMainFrame()) fail("수첩을 받지 못했습니다. 잠시 뒤 다시 엽니다."); }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                root.removeView(v); v.destroy(); web = null;
                // 잇따라 죽으면 되풀이하지 않고 안내 화면을 둔다
                long now = SystemClock.elapsedRealtime();
                boolean again = goneAt > 0 && now - goneAt < 120_000;
                goneAt = now;
                if (again) fail("수첩 화면이 자꾸 멈춥니다."); else ui.postDelayed(Desk.this::recreate, 1000);
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (picking != null) picking.onReceiveValue(null);
                picking = cb;
                // 한글, 엑셀 파일은 기기가 종류를 몰라 흐리게 막는 일이 있어 모든 파일을 연다
                try { startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 1); }
                catch (ActivityNotFoundException e) { picking = null; return false; }
                return true;
            }
        });
        root.addView(web, 0, new FrameLayout.LayoutParams(-1, -1));
    }
    private void load() {
        if (web == null) return;
        ui.removeCallbacks(late); ui.removeCallbacks(retry);
        failed = false; loadedAt = SystemClock.elapsedRealtime();
        // 끊겨 있으면 전에 받아 둔 화면이라도 연다
        web.getSettings().setCacheMode(online() ? WebSettings.LOAD_DEFAULT : WebSettings.LOAD_CACHE_ELSE_NETWORK);
        web.loadUrl(Draw.HOME);
        ui.postDelayed(late, READY_MS);
    }
    private boolean online() {
        ConnectivityManager m = getSystemService(ConnectivityManager.class);
        NetworkCapabilities c = m.getNetworkCapabilities(m.getActiveNetwork());
        return c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }
    private void tell(String event) { if (web != null) web.evaluateJavascript("window.dispatchEvent(new Event('" + event + "'))", null); }
    private void say(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override protected void onActivityResult(int code, int ok, Intent d) {
        super.onActivityResult(code, ok, d);
        if (code != 1 || picking == null) return;
        picking.onReceiveValue(ok == RESULT_OK && d != null && d.getData() != null ? new Uri[]{d.getData()} : null);
        picking = null;
    }
    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        if (Cal.allowed(this)) { Draw.all(this); tell("gyomu-cal"); return; }
        if (!shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR))
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
    }


    /** 수첩(desk.js)이 window.GyomuHome 으로 부르는 것들. 바꾸면 desk.js 도 같이 고친다 */
    final class Bridge {
        @JavascriptInterface public void ready() { ui.post(() -> { ui.removeCallbacks(late); ui.removeCallbacks(retry); failed = false; panel.setVisibility(View.GONE); }); }
        /** 로그인과 나가기를 위젯도 같이 한다 */
        @JavascriptInterface public void login(String rt) {
            Context c = getApplicationContext();
            if (rt != null && !rt.isEmpty()) Act.LINE.execute(() -> { try { Api.login(c, rt); if (Draw.any(c)) SyncJob.sync(c, false); } catch (Exception e) { /* 위젯만 로그인 안내로 남는다 */ } });
        }
        @JavascriptInterface public void logout() { Context c = getApplicationContext(); Act.LINE.execute(() -> { Store.signOut(c); Draw.all(c); }); }
        @JavascriptInterface public void wall() { ui.post(() -> startActivity(new Intent(Desk.this, Main.class))); }
        @JavascriptInterface public boolean calOk() { return Cal.allowed(Desk.this); }
        @JavascriptInterface public void askCal() { ui.post(() -> requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, 2)); }
        /** 기기에 든 구글 캘린더 일정. 모양은 gcal.js 의 listEvents 와 같다 */
        @JavascriptInterface public String events(String from, String to, String pick, String planCal) {
            JSONArray out = new JSONArray();
            try {
                for (Cal.Ev e : Cal.read(Desk.this, LocalDate.parse(from), LocalDate.parse(to), new JSONArray(pick), planCal)) {
                    if (e.plan) continue;
                    out.put(new JSONObject().put("at", e.from.toString()).put("allDay", e.time.isEmpty()).put("time", e.time).put("title", e.title.isEmpty() ? "(제목 없음)" : e.title));
                }
            } catch (Exception e) { return "[]"; }
            return out.toString();
        }
        @JavascriptInterface public void save(String name, String b64) {
            boolean ok = false;
            try { ok = store(name, Base64.decode(b64, Base64.DEFAULT)); } catch (Exception e) { /* 아래에서 알린다 */ }
            boolean done = ok;
            ui.post(() -> say(done ? "내려받기 폴더에 저장했습니다: " + name : "파일을 저장하지 못했습니다."));
        }
    }
    private boolean store(String name, byte[] body) throws Exception {
        if (Build.VERSION.SDK_INT < 29) return false;
        ContentValues v = new ContentValues();
        v.put(MediaStore.Downloads.DISPLAY_NAME, name);
        v.put(MediaStore.Downloads.MIME_TYPE, name.endsWith(".json") ? "application/json" : "application/octet-stream");
        Uri u = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
        if (u == null) return false;
        try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(body); }
        return true;
    }
}
