package io.github.hoseong911.todaynote;

import static org.junit.Assert.*;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;

import java.io.File;
import java.io.FileOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@RunWith(RobolectricTestRunner.class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = 34, qualifiers = "ko-w1280dp-h800dp-land-mdpi")
public class WidgetTest {
    private Context c;
    private static JSONObject settings() throws Exception {
        String[] day = {"3-1", "", "3-2", "3-4", "", "자율자치활동", ""};
        JSONArray tt = new JSONArray(), cls = new JSONArray();
        for (int d = 0; d < 5; d++) for (int p = 0; p < 7; p++) { tt.put(day[(p + d) % 7]); cls.put(p < 6 ? "국어" : ""); }
        return new JSONObject().put("tt", tt).put("ttCls", cls).put("links", new JSONArray()
            .put(new JSONObject().put("name", "업무포털").put("url", "https://ice.eduptl.kr"))
            .put(new JSONObject().put("name", "").put("url", "https://www.padlet.com/x"))
            .put(new JSONObject().put("name", "나쁜 주소").put("url", "javascript:alert(1)")));
    }
    @Before public void fill() throws Exception {
        c = RuntimeEnvironment.getApplication();
        Store.sp(c).edit().putString("rt", "x.y").putString("wx", "3° 구름 조금").commit();
        Store.doc(c, "settings", settings());
        Store.doc(c, "year", new JSONObject().put("current", 2026).put("years", new JSONObject().put("2026", new JSONObject().put("homeroom", "3-9"))));
        LocalDate t = LocalDate.now();
        Store.doc(c, "todos", new JSONObject("{items:[{id:'a',text:'수행평가 채점',q:0,d:'2026-12-30'},{id:'b',text:'생기부 점검 회의 자료를 학년부에 보내기',q:0,t:'14:00'},{id:'c',text:'책 반납',q:3},{id:'d',text:'다 한 일',done:true}]}"));
        Store.doc(c, "ddays", new JSONObject().put("items", new JSONArray().put(new JSONObject().put("date", t.toString()).put("title", "성적 마감")).put(new JSONObject().put("date", t.minusDays(3).toString()).put("title", "지난 일"))));
        Store.doc(c, "cal", new JSONObject().put("items", new JSONArray().put(new JSONObject().put("d", t.plusDays(1).toString()).put("name", "겨울방학식")).put(new JSONObject().put("d", t.toString()).put("name", "성적 마감"))));
        Store.doc(c, "memo", new JSONObject().put("text", "프린터 토너 주문\n교무실 열쇠 반납"));
        Store.doc(c, "meal", new JSONObject().put("day", t.toString()).put("list", new JSONArray().put(new JSONObject().put("kind", "중식").put("dishes", new JSONArray().put("흑미밥").put("미역국").put("제육볶음").put("배추김치")))));
    }

    private static Model.Now at(int h, int m) throws Exception { return Model.now(settings(), LocalDateTime.of(2026, 12, 28, h, m)); }   // 월요일
    @Test public void 지금_수업() throws Exception {
        assertEquals("수업 전", at(8, 0).main); assertEquals(8 * 60 + 50, at(8, 0).until);
        assertEquals("1교시 3-1", at(8, 50).main); assertEquals("09:35 종료까지", at(9, 0).sub); assertEquals("다음 3교시 3-2, 10:40 시작", at(9, 0).next);
        assertEquals("쉬는 시간", at(9, 35).main);
        assertEquals("2교시 공강", at(9, 50).main);
        assertEquals("점심시간", at(12, 30).main); assertEquals(13 * 60 + 20, at(12, 30).until);
        assertEquals("6교시 자율", at(14, 20).main); assertEquals("오늘 남은 수업이 없습니다", at(14, 20).next);
        assertEquals("오늘 수업 끝", at(15, 0).main);
        assertEquals("주말입니다", Model.now(settings(), LocalDateTime.of(2026, 12, 27, 9, 0)).main);
        assertEquals("오늘은 수업이 없습니다", Model.now(new JSONObject(), LocalDateTime.of(2026, 12, 28, 9, 0)).main);
        assertEquals(LocalDateTime.of(2026, 12, 28, 9, 35), Model.nextTick(settings(), LocalDateTime.of(2026, 12, 28, 9, 0)));
        assertEquals(LocalDateTime.of(2026, 12, 29, 0, 0), Model.nextTick(settings(), LocalDateTime.of(2026, 12, 28, 16, 0)));
    }
    @Test public void 작은_칸에_들어갈_교시() throws Exception {
        String[][] b = Model.bells(settings());
        assertEquals(7, Model.fit(300, 1, 1)); assertEquals(1, Model.fit(10, 1, 1)); assertEquals(3, Model.fit(68, 0, 1));
        assertEquals(0, Model.from(b, 8 * 60, 3)); assertEquals("3교시부터", 2, Model.from(b, 10 * 60 + 50, 3));
        assertEquals("끝난 뒤에는 뒤 세 교시", 4, Model.from(b, 17 * 60, 3)); assertEquals(0, Model.from(b, 17 * 60, 7));
    }
    @Test public void 할_일과_일정() throws Exception {
        List<Model.Row> r = Draw.rows(c, "todos");
        assertEquals(5, r.size()); assertTrue(r.get(0).head); assertEquals("중요 긴급", r.get(0).text); assertEquals("12.30", r.get(1).side); assertEquals("14:00 생기부 점검 회의 자료를 학년부에 보내기", r.get(2).text);
        Act.mark(c, "a", true);
        assertTrue("방금 누른 것은 줄을 그어 남긴다", Draw.rows(c, "todos").get(1).done);
        Store.justDone(c, new HashSet<>());
        assertEquals(4, Draw.rows(c, "todos").size());
        r = Draw.rows(c, "ddays");
        assertEquals("지난 것과 겹친 것은 빠진다", 2, r.size()); assertEquals("D-DAY", r.get(0).tag); assertEquals("D-1", r.get(1).tag);
        assertEquals("http 가 아닌 주소는 넣지 않는다", 2, Draw.rows(c, "links").size()); assertEquals("padlet.com", Draw.rows(c, "links").get(1).text);
        assertEquals("흑미밥", Model.dish("흑미밥* (5.6.)")); assertEquals("돈육간장불고기", Model.dish("돈육간장불고기5.6.10."));
    }
    @Test public void 완료_표시만_바꾼다() throws Exception {
        String raw = "{\"name\":\"n\",\"updateTime\":\"u\",\"fields\":{\"at\":{\"integerValue\":\"1\"},\"state\":{\"mapValue\":{\"fields\":{\"items\":{\"arrayValue\":{\"values\":["
            + "{\"mapValue\":{\"fields\":{\"id\":{\"stringValue\":\"a\"},\"text\":{\"stringValue\":\"가\"},\"done\":{\"booleanValue\":false},\"q\":{\"integerValue\":\"2\"},\"새칸\":{\"nullValue\":null}}}},"
            + "{\"mapValue\":{\"fields\":{\"id\":{\"stringValue\":\"b\"},\"text\":{\"stringValue\":\"나\"}}}}]}}}}}}}";
        JSONObject d = new JSONObject(raw);
        assertTrue(Fs.setDone(d, "a", true, 99));
        assertEquals(raw.replace("\"booleanValue\":false", "\"booleanValue\":true").replace("\"integerValue\":\"1\"", "\"integerValue\":\"99\""), d.toString().replace("\\/", "/"));
        assertFalse(Fs.setDone(d, "없는 것", true, 99));
        assertEquals(2, Fs.fields(d.getJSONObject("fields")).getJSONObject("state").getJSONArray("items").getJSONObject(0).getInt("q"));
    }

    /** 위젯을 실제로 그려 build/shots 에 사진으로 남긴다. 그리다 막히면(위젯에 못 쓰는 부품 등) 여기서 걸린다. */
    @Test public void 위젯을_모두_그린다() throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        for (float big : new float[]{1f, 1.5f}) for (Object[] k : Draw.KINDS) for (boolean in : new boolean[]{true, false}) for (int[] wh : new int[][]{size((String) k[0]), {240, 150}, {160, 110}, {150, 70}, {75, 160}, {75, 70}}) {
            String kind = (String) k[0];
            boolean first = wh[0] == size(kind)[0];
            if (!in && !first) continue;
            Store.scale(c, big);
            if (in) Store.sp(c).edit().putString("rt", "x.y").commit(); else Store.sp(c).edit().remove("rt").commit();
            FrameLayout f = new FrameLayout(c);
            View v = Draw.build(c, kind, 1, wh[0], wh[1]).apply(c, f); f.addView(v, new FrameLayout.LayoutParams(-1, -1));
            View list = v.findViewById(R.id.list);
            if (list instanceof AbsListView) {
                ViewGroup p = (ViewGroup) list.getParent(); int at = p.indexOfChild(list);
                LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL);
                for (Model.Row r : Draw.rows(c, kind, wh[1])) l.addView(Draw.row(c, kind, r, wh[0]).apply(c, l));
                p.removeView(list); p.addView(l, at, list.getLayoutParams());
            }
            for (int i = 0; i < 2; i++) { f.measure(View.MeasureSpec.makeMeasureSpec(wh[0], View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(wh[1], View.MeasureSpec.EXACTLY)); f.layout(0, 0, wh[0], wh[1]); }
            Bitmap b = Bitmap.createBitmap(wh[0], wh[1], Bitmap.Config.ARGB_8888);
            f.draw(new Canvas(b));
            try (FileOutputStream o = new FileOutputStream(new File(dir, kind + (big > 1 ? "_big" : "") + (in ? "" : "_out") + (first ? "" : "_" + wh[0] + "x" + wh[1]) + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
            if (!in && !kind.equals("clock")) assertEquals("눌러서 로그인해 주세요.", ((TextView) v.findViewById(R.id.none)).getText().toString());
        }
    }
    @Test public void 앱_화면에서_글자_크기를_고른다() throws Exception {
        Main a = org.robolectric.Robolectric.buildActivity(Main.class).setup().get();
        java.util.ArrayList<View> v = new java.util.ArrayList<>();
        a.getWindow().getDecorView().findViewsWithText(v, "아주 크게", View.FIND_VIEWS_WITH_TEXT);
        assertEquals(1, v.size()); v.get(0).performClick();
        assertEquals(1.5f, Store.scale(c), 0);
    }
    private static int[] size(String k) {
        switch (k) { case "plan": return new int[]{620, 230}; case "tt": return new int[]{400, 300}; case "now": case "links": case "clock": return new int[]{320, 170}; case "periods": return new int[]{300, 300}; default: return new int[]{300, 260}; }
    }
}
