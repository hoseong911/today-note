package io.github.hoseong911.todaynote;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 위젯에서 누른 것(새로 받기, 할 일 체크)과 종 치는 때 다시 그리기. 하나씩 차례로 한다. */
public final class Act extends BroadcastReceiver {
    static final ExecutorService LINE = Executors.newSingleThreadExecutor();

    @Override public void onReceive(Context ctx, Intent i) {
        Context c = ctx.getApplicationContext();
        String a = String.valueOf(i.getAction());
        if (a.equals("tick")) { Draw.all(c); SyncJob.tick(c); return; }
        PendingResult p = goAsync();
        if (a.equals("again")) { LINE.execute(() -> { try { if (!SyncJob.sync(c, true)) say(c, "새로 받지 못했습니다"); } finally { p.finish(); } }); return; }
        String id = i.getStringExtra("id");
        boolean done = i.getBooleanExtra("done", true);
        LINE.execute(() -> {
            try {
                if (id == null) return;
                mark(c, id, done); Draw.todos(c);
                try { Api.setDone(c, id, done); }
                catch (Exception e) { mark(c, id, !done); Draw.todos(c); say(c, "저장하지 못했습니다"); }
            } finally { p.finish(); }
        });
    }
    static void mark(Context c, String id, boolean done) {
        try {
            JSONObject d = Store.doc(c, "todos"); JSONArray a = Model.items(d);
            for (int i = 0; i < a.length(); i++) if (id.equals(a.getJSONObject(i).optString("id"))) a.getJSONObject(i).put("done", done);
            Store.doc(c, "todos", d);
            Set<String> s = Store.justDone(c); s.add(id); Store.justDone(c, s);
        } catch (Exception e) { /* 사본이 깨졌으면 다음 받기에서 바로잡힌다 */ }
    }
    private static void say(Context c, String t) { new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(c, t, Toast.LENGTH_SHORT).show()); }
}
