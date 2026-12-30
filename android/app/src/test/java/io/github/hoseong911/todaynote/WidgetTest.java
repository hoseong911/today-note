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
        assertEquals("네 칸으로 가르면 묶음 이름 없이 그 칸만", 2, Draw.rows(c, "q0").size()); assertEquals(1, Draw.rows(c, "q3").size());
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

    @Test public void 수첩의_배치를_따른다() throws Exception {
        List<Model.Tile> t = Model.tiles(new JSONObject(), Draw.kinds(), 1200, 700);
        assertEquals("배치를 못 받았으면 기본 아홉 칸", 9, t.size());
        JSONObject g = new JSONObject("{grid:{cols:10,rows:10},pages:2,layout:{clock:{pg:1,x:1,y:1,w:5,h:5,on:true},memo:{pg:1,x:6,y:1,w:5,h:10,on:true},tt:{pg:2,x:1,y:1,w:10,h:10,on:true},links:{pg:1,x:1,y:6,w:5,h:5,on:false}}}");
        t = Model.tiles(g, Draw.kinds(), 1010, 510);
        assertEquals("1장에 켜 둔 것만", 2, t.size());
        assertEquals("clock", t.get(0).kind); assertEquals(8, t.get(0).x, .1); assertEquals(494, t.get(0).w, .1); assertEquals(1002, t.get(1).x + t.get(1).w, .1); assertEquals(502, t.get(1).y + t.get(1).h, .1);
        t = Model.tiles(g, Draw.kinds(), 500, 900);
        assertEquals("세우면 오른쪽 반이 아래로", 8, t.get(1).x, .1); assertEquals(484, t.get(1).w, .1); assertTrue(t.get(1).y > t.get(0).y + t.get(0).h);
    }
    private static final String[] LISTS = {"todos", "ddays", "gcal", "memo", "meal", "links", "q0", "q1", "q2", "q3"};
    private static final int[] IDS = {R.id.l_todos, R.id.l_ddays, R.id.l_gcal, R.id.l_memo, R.id.l_meal, R.id.l_links, R.id.l_q0, R.id.l_q1, R.id.l_q2, R.id.l_q3};
    /** 위젯을 실제로 그려 build/shots 에 사진으로 남긴다. 그리다 막히면(위젯에 못 쓰는 부품 등) 여기서 걸린다. */
    @Test public void 대시보드를_통째로_그린다() throws Exception {
        File dir = new File("build/shots"); dir.mkdirs();
        JSONObject all = new JSONObject("{grid:{cols:24,rows:16},layout:{clock:{x:1,y:1,w:6,h:4},meal:{x:1,y:5,w:6,h:4},todos:{x:7,y:1,w:9,h:6},ddays:{x:16,y:1,w:9,h:6},periods:{x:1,y:9,w:6,h:8},plan:{x:7,y:7,w:18,h:5},tt:{x:7,y:12,w:12,h:5},memo:{x:19,y:12,w:6,h:5}}}");
        for (float big : new float[]{1f, 1.5f}) for (int mode = 0; mode < 3; mode++) for (int[] wh : new int[][]{{1180, 640}, {760, 420}, {740, 1060}, {330, 220}}) {
            Store.scale(c, big); Store.doc(c, "grid", mode == 1 ? all : new JSONObject());
            if (mode < 2) Store.sp(c).edit().putString("rt", "x.y").commit(); else Store.sp(c).edit().remove("rt").commit();
            FrameLayout f = new FrameLayout(c);
            View v = Draw.board(c, wh[0], wh[1]).apply(c, f); f.addView(v, new FrameLayout.LayoutParams(-1, -1));
            for (int i = 0; i < IDS.length; i++) {
                View list = v.findViewById(IDS[i]);
                if (!(list instanceof AbsListView)) continue;
                ViewGroup p = (ViewGroup) list.getParent(); int at = p.indexOfChild(list), wide = Math.max(60, wh[0] / 4 - 30);
                LinearLayout l = new LinearLayout(c); l.setOrientation(LinearLayout.VERTICAL);
                for (Model.Row r : Draw.rows(c, LISTS[i], 400)) l.addView(Draw.row(c, LISTS[i], r, LISTS[i].startsWith("q") ? wide / 2 : wide).apply(c, l));
                p.removeView(list); p.addView(l, at, list.getLayoutParams());
            }
            for (int i = 0; i < 2; i++) { f.measure(View.MeasureSpec.makeMeasureSpec(wh[0], View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(wh[1], View.MeasureSpec.EXACTLY)); f.layout(0, 0, wh[0], wh[1]); }
            Bitmap b = Bitmap.createBitmap(wh[0], wh[1], Bitmap.Config.ARGB_8888);
            f.draw(new Canvas(b));
            try (FileOutputStream o = new FileOutputStream(new File(dir, "board" + mode + (big > 1 ? "_big" : "") + "_" + wh[0] + "x" + wh[1] + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
            if (mode == 2) assertEquals("눌러서 로그인해 주세요.", ((TextView) v.findViewById(R.id.none)).getText().toString());
        }
    }
    /** 굴릴 수 없는 배경 화면: 줄이 잘리지 않고, 누른 자리의 할 일과 바로가기를 찾는다 */
    @Test public void 배경_화면으로_그린다() throws Exception {
        for (int[] wh : new int[][]{{1280, 650}, {800, 1130}}) {
            View f = Draw.still(c, wh[0], wh[1]);
            Bitmap b = Bitmap.createBitmap(wh[0], wh[1], Bitmap.Config.ARGB_8888); b.eraseColor(c.getColor(R.color.bg));
            f.draw(new Canvas(b));
            new File("build/shots").mkdirs();
            try (FileOutputStream o = new FileOutputStream("build/shots/wall_" + wh[0] + "x" + wh[1] + ".png")) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
            Set<String> hit = new HashSet<>();
            for (int y = 0; y < wh[1]; y += 4) for (int x = 0; x < wh[0]; x += 4) { View v = Wall.find(f, x, y); if (v != null) hit.add(v.getId() == R.id.again ? "again" : ((Model.Row) v.getTag()).id + ((Model.Row) v.getTag()).url); }
            assertTrue(hit.toString(), hit.contains("again") && hit.contains("a") && hit.contains("c") && hit.contains("https://ice.eduptl.kr"));
            assertFalse("할 일 글이나 빈 곳은 앱을 연다", hit.contains(""));
        }
        StringBuilder many = new StringBuilder(); for (int i = 0; i < 60; i++) many.append(i).append("째 줄\n");
        Store.doc(c, "memo", new JSONObject().put("text", many.toString()));
        Store.doc(c, "grid", new JSONObject("{grid:{cols:2,rows:2},layout:{memo:{x:1,y:1,w:2,h:2}}}"));
        ViewGroup box = (ViewGroup) ((ViewGroup) Draw.still(c, 600, 400).findViewById(R.id.box)).getChildAt(0);
        int seen = 0; for (int i = 0; i < box.getChildCount(); i++) if (box.getChildAt(i).getVisibility() == View.VISIBLE) { seen++; assertTrue(box.getChildAt(i).getBottom() <= box.getHeight()); }
        assertTrue("" + seen, seen > 3 && seen < 30);
    }
    @Test public void 위젯_설정에서_글자_크기를_고른다() throws Exception {
        Main a = org.robolectric.Robolectric.buildActivity(Main.class).setup().get();
        java.util.ArrayList<View> v = new java.util.ArrayList<>();
        a.getWindow().getDecorView().findViewsWithText(v, "아주 크게", View.FIND_VIEWS_WITH_TEXT);
        assertEquals(1, v.size()); v.get(0).performClick();
        assertEquals(1.5f, Store.scale(c), 0);
    }
}
