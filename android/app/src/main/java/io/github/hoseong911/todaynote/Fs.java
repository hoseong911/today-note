package io.github.hoseong911.todaynote;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;

/** 파이어스토어 REST 가 주는 모양({"stringValue":…})을 보통 JSON 으로 편다. */
final class Fs {
    static Object plain(JSONObject v) throws JSONException {
        if (v.has("mapValue")) return fields(v.getJSONObject("mapValue").optJSONObject("fields"));
        if (v.has("arrayValue")) {
            JSONArray out = new JSONArray(), a = v.getJSONObject("arrayValue").optJSONArray("values");
            for (int i = 0; a != null && i < a.length(); i++) out.put(plain(a.getJSONObject(i)));
            return out;
        }
        if (v.has("integerValue")) return Long.parseLong(v.getString("integerValue"));
        for (String k : new String[]{"stringValue", "booleanValue", "doubleValue", "timestampValue"}) if (v.has(k)) return v.get(k);
        return JSONObject.NULL;
    }
    static JSONObject fields(JSONObject f) throws JSONException {
        JSONObject out = new JSONObject();
        if (f != null) for (Iterator<String> it = f.keys(); it.hasNext(); ) { String k = it.next(); out.put(k, plain(f.getJSONObject(k))); }
        return out;
    }
    /** 할 일 하나의 done 만 바꾼다. 나머지 칸은 받은 그대로 돌려보내 모르는 칸을 잃지 않는다. 그 할 일이 없으면 false */
    static boolean setDone(JSONObject doc, String id, boolean done, long now) throws JSONException {
        JSONObject f = doc.getJSONObject("fields"), st = f.getJSONObject("state").getJSONObject("mapValue").getJSONObject("fields");
        JSONArray a = st.getJSONObject("items").getJSONObject("arrayValue").optJSONArray("values");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject t = a.getJSONObject(i).getJSONObject("mapValue").getJSONObject("fields");
            JSONObject tid = t.optJSONObject("id");
            if (tid == null || !id.equals(tid.optString("stringValue"))) continue;
            t.put("done", new JSONObject().put("booleanValue", done));
            f.put("at", new JSONObject().put("integerValue", String.valueOf(now)));
            return true;
        }
        return false;
    }
    private Fs() {}
}
