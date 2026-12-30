package io.github.hoseong911.todaynote;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import org.json.JSONObject;

import java.security.KeyStore;
import java.util.HashSet;
import java.util.Set;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** 기기에 남기는 것: 받은 자료의 사본, 로그인 표(기기 열쇠로 잠근다). 비밀번호는 남기지 않는다. */
final class Store {
    private static final String KEY = "login";
    static SharedPreferences sp(Context c) { return c.getSharedPreferences("note", Context.MODE_PRIVATE); }

    static JSONObject doc(Context c, String name) {
        try { return new JSONObject(sp(c).getString("doc_" + name, "{}")); } catch (Exception e) { return new JSONObject(); }
    }
    static void doc(Context c, String name, JSONObject v) { sp(c).edit().putString("doc_" + name, v.toString()).apply(); }

    /** 화면에 보이는 자료를 한 줄로. 새로 받은 것이 전과 같은지 견준다 */
    static String all(Context c) {
        StringBuilder s = new StringBuilder();
        for (String k : new String[]{"doc_settings", "doc_year", "doc_cal", "doc_todos", "doc_ddays", "doc_memo", "doc_grid", "doc_meal", "wx"}) s.append(sp(c).getString(k, "")).append('|');
        return s.append(sp(c).getBoolean("fail", false)).append(signedIn(c)).toString();
    }

    static Set<String> justDone(Context c) { return new HashSet<>(sp(c).getStringSet("just", new HashSet<>())); }
    static void justDone(Context c, Set<String> v) { sp(c).edit().putStringSet("just", v).apply(); }

    /** 글자 크기 배율. 앱의 「글자 크기」에서 고른다 */
    static float scale(Context c) { return sp(c).getFloat("scale", 1f); }
    static void scale(Context c, float v) { sp(c).edit().putFloat("scale", v).commit(); }

    /** 배경 화면 아래에 앱 줄 자리로 비워 둘 높이(Wall.DOCK 의 번호) */
    static int dock(Context c) { return sp(c).getInt("dock", 1); }
    static void dock(Context c, int v) { sp(c).edit().putInt("dock", v).commit(); }

    static boolean signedIn(Context c) { return sp(c).contains("rt"); }
    static void signOut(Context c) { sp(c).edit().clear().commit(); Api.forget(); }

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
        if (ks.containsAlias(KEY)) return (SecretKey) ks.getKey(KEY, null);
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    static void token(Context c, String rt) throws Exception {
        Cipher x = Cipher.getInstance("AES/GCM/NoPadding"); x.init(Cipher.ENCRYPT_MODE, key());
        String v = Base64.encodeToString(x.getIV(), Base64.NO_WRAP) + "." + Base64.encodeToString(x.doFinal(rt.getBytes("UTF-8")), Base64.NO_WRAP);
        sp(c).edit().putString("rt", v).commit();
    }
    static String token(Context c) throws Exception {
        String[] p = sp(c).getString("rt", "").split("\\.");
        if (p.length != 2) throw new Api.Denied();
        Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
        x.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Base64.decode(p[0], Base64.NO_WRAP)));
        return new String(x.doFinal(Base64.decode(p[1], Base64.NO_WRAP)), "UTF-8");
    }
    private Store() {}
}
