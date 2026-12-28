package io.github.hoseong911.todaynote;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.time.LocalDate;

/** 바깥과 주고받는 곳. 읽는 문서는 암호가 걸리지 않은 여섯뿐이고, 쓰는 것은 할 일의 완료 표시 하나다. */
final class Api {
    // shared/firebase-config.js 와 같은 값
    private static final String KEY = "AIzaSyDAc5S87JK-LtXzk5-iTR9rt7RnHWnUXTQ", PROJECT = "ho0911seong-56638";
    private static final String DB = "projects/" + PROJECT + "/databases/(default)/documents", FS = "https://firestore.googleapis.com/v1/" + DB;
    private static final String[][] DOCS = {{"settings", "desk_settings/general"}, {"year", "desk_years/all"}, {"cal", "desk_calendar/all"}, {"todos", "desk_todos/all"}, {"ddays", "desk_ddays/all"}, {"memo", "desk_memo/all"}};

    static final class Denied extends IOException {}
    static final class Http extends IOException { final int code; final String body; Http(int c, String b) { super("HTTP " + c); code = c; body = b; } }

    private static String idToken = "";
    private static long idUntil = 0;
    static synchronized void forget() { idToken = ""; idUntil = 0; }

    static String call(String method, String url, String type, String body, String token) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        try {
            h.setConnectTimeout(8000); h.setReadTimeout(12000);
            if (method.equals("PATCH")) { h.setRequestMethod("POST"); h.setRequestProperty("X-HTTP-Method-Override", "PATCH"); } else h.setRequestMethod(method);
            if (token != null) h.setRequestProperty("Authorization", "Bearer " + token);
            if (body != null) {
                h.setDoOutput(true); h.setRequestProperty("Content-Type", type);
                try (OutputStream o = h.getOutputStream()) { o.write(body.getBytes("UTF-8")); }
            }
            int code = h.getResponseCode();
            InputStream in = code < 400 ? h.getInputStream() : h.getErrorStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] buf = new byte[8192];
            if (in != null) for (int n; (n = in.read(buf)) > 0; ) b.write(buf, 0, n);
            if (code >= 400) throw new Http(code, b.toString("UTF-8"));
            return b.toString("UTF-8");
        } finally { h.disconnect(); }
    }
    private static final String JSON = "application/json; charset=utf-8";

    static void signIn(Context c, String email, String pass) throws Exception {
        JSONObject r = new JSONObject(call("POST", "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=" + KEY, JSON,
            new JSONObject().put("email", email).put("password", pass).put("returnSecureToken", true).toString(), null));
        String id = r.getString("idToken");
        // 이 계정이 수첩을 읽을 수 있는지 먼저 본다. 다른 계정이면 로그인을 남기지 않는다
        call("GET", FS + "/desk_years/all", null, null, id);
        Store.token(c, r.getString("refreshToken"));
        synchronized (Api.class) { idToken = id; idUntil = System.currentTimeMillis() + 50 * 60000L; }
    }
    private static synchronized String token(Context c) throws Exception {
        if (System.currentTimeMillis() < idUntil) return idToken;
        String rt = Store.token(c);
        try {
            JSONObject r = new JSONObject(call("POST", "https://securetoken.googleapis.com/v1/token?key=" + KEY, "application/x-www-form-urlencoded",
                "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(rt, "UTF-8"), null));
            idToken = r.getString("id_token"); idUntil = System.currentTimeMillis() + 50 * 60000L;
            if (!r.optString("refresh_token").isEmpty() && !rt.equals(r.optString("refresh_token"))) Store.token(c, r.getString("refresh_token"));
            return idToken;
        } catch (Http e) {
            if (e.code == 400 || e.code == 403) throw new Denied();
            throw e;
        }
    }

    static void docs(Context c) throws Exception {
        JSONArray names = new JSONArray();
        for (String[] d : DOCS) names.put(DB + "/" + d[1]);
        JSONArray r = new JSONArray(call("POST", FS + ":batchGet", JSON, new JSONObject().put("documents", names).toString(), token(c)));
        for (int i = 0; i < r.length(); i++) {
            JSONObject f = r.getJSONObject(i).optJSONObject("found");
            if (f == null) continue;
            for (String[] d : DOCS) if (f.getString("name").endsWith("/" + d[1])) {
                JSONObject st = Fs.fields(f.optJSONObject("fields")).optJSONObject("state");
                Store.doc(c, d[0], st == null ? new JSONObject() : st);
            }
        }
    }

    /** 읽은 뒤 다른 기기가 먼저 고쳤으면(updateTime 이 다르면) 서버가 거절하므로 새로 읽어 다시 한다. */
    static void setDone(Context c, String id, boolean done) throws Exception {
        for (int i = 0; ; i++) {
            JSONObject doc = new JSONObject(call("GET", FS + "/desk_todos/all", null, null, token(c)));
            if (!Fs.setDone(doc, id, done, System.currentTimeMillis())) return;
            try {
                call("PATCH", FS + "/desk_todos/all?currentDocument.updateTime=" + URLEncoder.encode(doc.getString("updateTime"), "UTF-8"), JSON,
                    new JSONObject().put("fields", doc.getJSONObject("fields")).toString(), token(c));
                return;
            } catch (Http e) {
                boolean late = e.code == 409 || (e.code == 400 && e.body.contains("FAILED_PRECONDITION"));
                if (!late || i >= 3) throw e;
            }
        }
    }

    static void weather(Context c) throws Exception {
        JSONObject r = new JSONObject(call("GET", "https://wttr.in/Incheon?format=j1", null, null, null)).getJSONArray("current_condition").getJSONObject(0);
        Store.sp(c).edit().putString("wx", Math.round(Double.parseDouble(r.getString("temp_C"))) + "° " + Model.weather(Integer.parseInt(r.getString("weatherCode")))).putLong("wxAt", System.currentTimeMillis()).apply();
    }

    static void meal(Context c) throws Exception {
        JSONObject n = Store.doc(c, "settings").optJSONObject("neis"), sc = n == null ? null : n.optJSONObject("school");
        String day = LocalDate.now().toString();
        if (sc == null || Store.doc(c, "meal").optString("day").equals(day)) return;
        String u = "https://open.neis.go.kr/hub/mealServiceDietInfo?Type=json&pIndex=1&pSize=10&ATPT_OFCDC_SC_CODE=" + URLEncoder.encode(sc.optString("atpt"), "UTF-8")
            + "&SD_SCHUL_CODE=" + URLEncoder.encode(sc.optString("code"), "UTF-8") + "&MLSV_YMD=" + day.replace("-", "")
            + (n.optString("key").isEmpty() ? "" : "&KEY=" + URLEncoder.encode(n.optString("key"), "UTF-8"));
        JSONObject r = new JSONObject(call("GET", u, null, null, null));
        JSONArray body = r.optJSONArray("mealServiceDietInfo"), out = new JSONArray();
        if (body == null && !"INFO-200".equals(r.optJSONObject("RESULT") == null ? "" : r.getJSONObject("RESULT").optString("CODE"))) throw new IOException("급식");
        for (int i = 0; body != null && i < body.length(); i++) {
            JSONArray rows = body.getJSONObject(i).optJSONArray("row");
            for (int j = 0; rows != null && j < rows.length(); j++) {
                JSONObject x = rows.getJSONObject(j); JSONArray dishes = new JSONArray();
                for (String d : x.optString("DDISH_NM").split("<br/>")) if (!Model.dish(d).isEmpty()) dishes.put(Model.dish(d));
                out.put(new JSONObject().put("kind", x.optString("MMEAL_SC_NM")).put("dishes", dishes));
            }
        }
        Store.doc(c, "meal", new JSONObject().put("day", day).put("list", out));
    }
    private Api() {}
}
