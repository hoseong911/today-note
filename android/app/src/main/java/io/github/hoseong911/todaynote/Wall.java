package io.github.hoseong911.todaynote;

import android.app.KeyguardManager;
import android.app.WallpaperColors;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Chronometer;

import java.util.ArrayList;
import java.util.List;

/** 대시보드를 그리는 배경 화면. 보이는 동안 1초마다 남은 시간, 1분마다 전체를 다시 그리고 자료를 새로 받는다. */
public final class Wall extends WallpaperService {
    static final int[] DOCK = {48, 104, 150};
    private static final List<E> LIVE = new ArrayList<>();   // 화면 줄기에서만 만진다
    private static final Handler UI = new Handler(Looper.getMainLooper());

    static boolean on(Context c) { WallpaperInfo i = WallpaperManager.getInstance(c).getWallpaperInfo(); return i != null && i.getPackageName().equals(c.getPackageName()); }
    static void redraw() { UI.post(() -> { for (E e : LIVE) e.build(); }); }

    @Override public Engine onCreateEngine() { return new E(); }

    final class E extends Engine {
        private int w, h;
        private boolean shown;
        private long minute, pulled;
        private View board;
        private final Runnable beat = this::beat, pull = this::pull;

        @Override public void onCreate(SurfaceHolder s) { super.onCreate(s); LIVE.add(this); }
        @Override public void onDestroy() { LIVE.remove(this); shown = false; UI.removeCallbacks(beat); UI.removeCallbacks(pull); super.onDestroy(); }
        @Override public void onSurfaceChanged(SurfaceHolder s, int f, int w, int h) { super.onSurfaceChanged(s, f, w, h); this.w = w; this.h = h; build(); }
        @Override public void onSurfaceRedrawNeeded(SurfaceHolder s) { super.onSurfaceRedrawNeeded(s); draw(); }
        @Override public void onVisibilityChanged(boolean v) {
            shown = v;
            UI.removeCallbacks(beat); UI.removeCallbacks(pull);
            if (!v) return;
            build(); beat();
            if (System.currentTimeMillis() - pulled > 3000) pull();
            UI.postDelayed(pull, 6000);   // 앱에서 막 적은 것은 저장되는 데 몇 초 걸린다
        }
        @Override public WallpaperColors onComputeColors() {   // 밝은 바탕이라 아이콘 이름이 어두운 글씨로 나오게
            Bitmap b = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888); b.eraseColor(getColor(R.color.bg));
            return WallpaperColors.fromBitmap(b);
        }

        private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
        private int bar(String name) { int id = getResources().getIdentifier(name, "dimen", "android"); return id == 0 ? 0 : getResources().getDimensionPixelSize(id); }
        /** 위의 시각 줄과 아래 앱 줄을 비켜난 자리 */
        private int top() { return Math.max(dp(24), bar("status_bar_height")); }
        private int tall() { return h - top() - bar("navigation_bar_height") - dp(DOCK[Store.dock(Wall.this)]); }

        void build() {
            if (w == 0 || tall() < dp(80)) return;
            minute = System.currentTimeMillis() / 60000;
            board = Draw.still(Wall.this, w, tall());
            draw();
        }
        private void beat() {
            if (!shown) return;
            long now = System.currentTimeMillis();
            if (now / 60000 != minute) { build(); pull(); }
            else if (board != null) {
                Chronometer c = board.findViewById(R.id.left);
                if (c != null) { c.setBase(c.getBase()); Draw.fit(board, w, tall()); }
                draw();
            }
            UI.postDelayed(beat, 1000 - now % 1000);
        }
        private void pull() {
            pulled = System.currentTimeMillis();
            Context c = getApplicationContext();
            Act.LINE.execute(() -> SyncJob.look(c));
        }
        private void draw() {
            SurfaceHolder s = getSurfaceHolder();
            Canvas k = null;
            try {
                k = s.lockHardwareCanvas();
                if (k == null) return;
                k.drawColor(getColor(R.color.bg));
                // 잠금 화면에는 내용을 보이지 않는다
                if (board != null && !getSystemService(KeyguardManager.class).isKeyguardLocked()) { k.translate(0, top()); board.draw(k); }
            } catch (IllegalStateException | IllegalArgumentException e) { /* 화면이 바뀌는 중이면 다음 번에 그린다 */ }
            finally { if (k != null) try { s.unlockCanvasAndPost(k); } catch (IllegalStateException | IllegalArgumentException e) { /* 위와 같다 */ } }
        }

        /** 홈 화면의 빈 곳을 두드리면 홈 앱이 알려 준다 */
        @Override public Bundle onCommand(String a, int x, int y, int z, Bundle b, boolean r) {
            if (WallpaperManager.COMMAND_TAP.equals(a) && board != null && !isPreview() && y > top() && y < top() + tall()) tap(find(board, x, y - top()));
            return super.onCommand(a, x, y, z, b, r);
        }
        private void tap(View v) {
            Object t = v == null ? null : v.getTag();
            Context c = Wall.this;
            if (t instanceof Model.Row && !((Model.Row) t).id.isEmpty()) { Model.Row r = (Model.Row) t; sendBroadcast(new Intent(c, Act.class).setAction("done").putExtra("id", r.id).putExtra("done", !r.done)); return; }
            if (v != null && v.getId() == R.id.again) { sendBroadcast(new Intent(c, Act.class).setAction("again")); return; }
            Uri u = Uri.parse(t instanceof Model.Row ? ((Model.Row) t).url : Draw.HOME);
            startActivity(new Intent(c, Go.class).setData(u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        }
    }
    /** 누른 자리에 있는 할 일 네모, 바로가기, 새로 받기 단추 */
    static View find(View v, float x, float y) {
        if (v.getVisibility() != View.VISIBLE || x < 0 || y < 0 || x >= v.getWidth() || y >= v.getHeight()) return null;
        if (v.getTag() instanceof Model.Row || v.getId() == R.id.again) return v;
        if (v instanceof ViewGroup) for (int i = ((ViewGroup) v).getChildCount() - 1; i >= 0; i--) {
            View k = ((ViewGroup) v).getChildAt(i), f = find(k, x - k.getLeft(), y - k.getTop());
            if (f != null) return f;
        }
        return null;
    }
}
