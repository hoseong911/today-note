package io.github.hoseong911.todaynote;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** 수첩 자료를 위젯에 보일 모양으로 바꾸는 셈. 규칙은 desk.js 와 같아야 한다(함수 이름을 옆에 적어 둔다). */
final class Model {
    static final String[] WD = {"일", "월", "화", "수", "목", "금", "토"};
    static final String[] QUADS = {"중요 긴급", "중요 여유", "일반 긴급", "일반 여유"};
    private static final String[][] BELLS = {{"08:50", "09:35"}, {"09:45", "10:30"}, {"10:40", "11:25"}, {"11:35", "12:20"}, {"13:20", "14:05"}, {"14:15", "15:00"}, {"15:10", "15:55"}};
    private static final Pattern OFF = Pattern.compile("휴업|방학|휴일|공휴|대체|추석|설날|신정|삼일절|어린이날|부처님|현충일|광복절|개천절|한글날|성탄");

    static final class Row {
        boolean head, done, warn;
        String id = "", tag = "", text = "", side = "", url = "";
        static Row of(String tag, String text) { Row r = new Row(); r.tag = tag; r.text = text; return r; }
        static Row head(String text) { Row r = new Row(); r.head = true; r.text = text; return r; }
    }

    static String wd(LocalDate d) { return WD[d.getDayOfWeek().getValue() % 7]; }
    static int dayIdx(LocalDate d) { return d.getDayOfWeek().compareTo(DayOfWeek.FRIDAY) <= 0 ? d.getDayOfWeek().getValue() - 1 : -1; }

    static int toMin(String t) {
        String[] p = t == null ? new String[0] : t.split(":");
        try { return p.length == 2 ? Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]) : -1; } catch (NumberFormatException e) { return -1; }
    }
    static String[][] bells(JSONObject s) {
        JSONArray a = s.optJSONArray("bells");
        if (a == null || a.length() != 7) return BELLS;
        String[][] out = new String[7][2];
        for (int i = 0; i < 7; i++) { JSONObject b = a.optJSONObject(i); out[i][0] = b == null ? "" : b.optString("s"); out[i][1] = b == null ? "" : b.optString("e"); }
        return out;
    }
    /** 35칸 한 줄로 담긴 시간표의 한 칸 */
    static String cell(JSONObject s, String key, int d, int p) {
        JSONArray a = s.optJSONArray(key);
        String v = a == null ? "" : a.optString(d * 7 + p, "").trim();
        return v.replaceAll("^(자율|진로|학급)\\S*활동$", "$1");   // actShort
    }

    static final class Now {
        String main = "", sub = "", next = "";
        int until = -1;          // 이 분(자정부터)까지 남은 시간을 센다. -1 이면 세지 않는다
        int count = 0;
    }
    /** desk.js 의 status() 와 renderNow() */
    static Now now(JSONObject s, LocalDateTime t) {
        Now r = new Now();
        int di = dayIdx(t.toLocalDate());
        if (di < 0) { r.main = "주말입니다"; return r; }
        String[][] b = bells(s);
        int m = t.getHour() * 60 + t.getMinute(), last = -1;
        String[] row = new String[7];
        for (int i = 0; i < 7; i++) {
            if (toMin(b[i][0]) < 0 || toMin(b[i][1]) < 0) { r.main = "종 시간을 확인해 주세요"; return r; }
            row[i] = cell(s, "tt", di, i);
            if (!row[i].isEmpty()) { last = i; r.count++; }
        }
        if (last < 0) { r.main = "오늘은 수업이 없습니다"; return r; }
        if (m < toMin(b[0][0])) {
            int n = nextClass(row, 0);
            r.main = "수업 전"; r.sub = "첫 수업까지"; r.until = toMin(b[n][0]); r.next = nextLine(row, b, n);
            return r;
        }
        for (int i = 0; i <= last; i++) {
            if (m >= toMin(b[i][0]) && m < toMin(b[i][1])) {
                r.main = row[i].isEmpty() ? (i + 1) + "교시 공강" : (i + 1) + "교시 " + row[i];
                r.sub = b[i][1] + " 종료까지"; r.until = toMin(b[i][1]); r.next = nextLine(row, b, nextClass(row, i + 1));
                return r;
            }
            if (i < last && m >= toMin(b[i][1]) && m < toMin(b[i + 1][0])) {
                r.main = toMin(b[i + 1][0]) - toMin(b[i][1]) >= 30 ? "점심시간" : "쉬는 시간";
                r.sub = (i + 2) + "교시 시작까지"; r.until = toMin(b[i + 1][0]); r.next = nextLine(row, b, nextClass(row, i + 1));
                return r;
            }
        }
        r.main = "오늘 수업 끝";
        return r;
    }
    private static int nextClass(String[] row, int from) { for (int j = from; j < 7; j++) if (!row[j].isEmpty()) return j; return -1; }
    private static String nextLine(String[] row, String[][] b, int j) { return j < 0 ? "오늘 남은 수업이 없습니다" : "다음 " + (j + 1) + "교시 " + row[j] + ", " + b[j][0] + " 시작"; }

    /** 다음에 위젯을 다시 그릴 때: 다음 종이 치는 때, 없으면 자정 */
    static LocalDateTime nextTick(JSONObject s, LocalDateTime t) {
        int m = t.getHour() * 60 + t.getMinute(), best = 24 * 60;
        if (dayIdx(t.toLocalDate()) >= 0) for (String[] b : bells(s)) for (String x : b) { int v = toMin(x); if (v > m && v < best) best = v; }
        return t.toLocalDate().atStartOfDay().plusMinutes(best);
    }

    /** 높이 h(dp)에 들어가는 교시 수. head 는 머리줄 수 */
    static int fit(int h, int head, float scale) { return Math.max(1, Math.min(7, (int) (h / (22 * scale)) - head)); }
    /** n 교시만 보일 때 첫 교시(0부터): 아직 안 끝난 교시부터 */
    static int from(String[][] b, int min, int n) {
        int p = 0;
        while (p < 7 && toMin(b[p][1]) <= min) p++;
        return Math.min(p, 7 - n);
    }

    static JSONArray arr(JSONObject o, String key) { JSONArray a = o == null ? null : o.optJSONArray(key); return a == null ? new JSONArray() : a; }
    static JSONArray items(JSONObject doc) { return arr(doc, "items"); }

    /** 할 일 네 칸. 다 한 것은 대시보드처럼 숨기되 방금 위젯에서 누른 것(keep)은 줄을 그어 남긴다(잘못 눌렀을 때 되돌리게). only 가 0~3 이면 그 칸만. */
    static List<Row> todos(JSONObject doc, java.util.Set<String> keep, int only) {
        List<Row> out = new ArrayList<>();
        JSONArray a = items(doc);
        for (int q = 0; q < 4; q++) {
            List<Row> mine = new ArrayList<>();
            for (int i = 0; i < a.length(); i++) {
                JSONObject t = a.optJSONObject(i);
                if (t == null) continue;
                int tq = t.optInt("q", 0);
                if ((tq < 0 || tq > 3 ? 0 : tq) != q) continue;
                boolean done = t.optBoolean("done");
                if (done && !keep.contains(t.optString("id"))) continue;
                Row r = Row.of("", (t.optString("t").isEmpty() ? "" : t.optString("t") + " ") + t.optString("text"));
                r.id = t.optString("id"); r.done = done;
                if (t.optString("d").length() == 10) r.side = md(t.optString("d"));
                mine.add(r);
            }
            if (only == q) return mine;
            if (only < 0 && !mine.isEmpty()) { out.add(Row.head(QUADS[q])); out.addAll(mine); }
        }
        return out;
    }
    static String md(String iso) { return Integer.parseInt(iso.substring(5, 7)) + "." + Integer.parseInt(iso.substring(8)); }

    /** 학사 일정과 D-day, 오늘부터. desk.js 의 allDdays() */
    static List<String[]> ddays(JSONObject cal, JSONObject dd) {
        List<String[]> out = new ArrayList<>();
        java.util.Set<String> have = new java.util.HashSet<>();
        JSONArray a = items(dd), c = items(cal);
        for (int i = 0; i < a.length(); i++) { JSONObject x = a.optJSONObject(i); if (x != null && iso(x.optString("date"))) { out.add(new String[]{x.optString("date"), x.optString("title"), ""}); have.add(x.optString("date") + " " + x.optString("title")); } }
        for (int i = 0; i < c.length(); i++) { JSONObject x = c.optJSONObject(i); if (x != null && iso(x.optString("d")) && !have.contains(x.optString("d") + " " + x.optString("name"))) out.add(new String[]{x.optString("d"), x.optString("name"), "나이스"}); }
        out.sort((x, y) -> x[0].compareTo(y[0]));
        return out;
    }
    static boolean iso(String s) { return s.matches("\\d{4}-\\d{2}-\\d{2}"); }
    static List<Row> ddayRows(JSONObject cal, JSONObject dd, LocalDate today) {
        List<Row> out = new ArrayList<>();
        for (String[] x : ddays(cal, dd)) {
            LocalDate d;
            try { d = LocalDate.parse(x[0]); } catch (Exception e) { continue; }
            long n = ChronoUnit.DAYS.between(today, d);
            if (n < 0 || out.size() >= 80) continue;
            Row r = Row.of(n == 0 ? "D-DAY" : "D-" + n, x[1]);
            r.side = md(x[0]) + " (" + wd(d) + ")"; r.warn = n == 0;
            out.add(r);
        }
        return out;
    }
    static boolean off(String name) { return OFF.matcher(name).find(); }

    /** neis.js 의 cleanDish() */
    static String dish(String s) {
        return s.replaceAll("<[^>]*>", "").replaceAll("\\([^)]*\\)", "").replaceAll("[0-9.]+\\.?$", "").replace("*", "").replaceAll("\\s+", " ").trim();
    }
    /** desk.js 의 wwoToWmo() 와 wxKind() 를 합친 것 */
    static String weather(int c) {
        switch (c) {
            case 113: return "맑음";
            case 116: return "구름 조금";
            case 119: case 122: return "흐림";
            case 143: case 248: case 260: return "안개";
            case 179: case 182: case 227: case 230: case 323: case 326: case 329: case 332: case 335: case 338: case 350: case 362: case 365: case 368: case 371: case 374: case 377: return "눈";
            default: return c == 200 || c >= 386 ? "뇌우" : "비";
        }
    }
    static final class Tile { String kind; float x, y, w, h; }
    /** grid.js 의 DEFAULT_LAYOUT 에서 켜 둔 것 */
    private static final String LAYOUT = "{clock:{x:1,y:1,w:6,h:4},links:{x:1,y:5,w:6,h:4},now:{x:1,y:9,w:6,h:4},periods:{x:1,y:13,w:6,h:4},gcal:{x:13,y:1,w:6,h:8},todos:{x:13,y:9,w:6,h:8},ddays:{x:19,y:1,w:6,h:8},memo:{x:19,y:9,w:6,h:8},tt:{x:7,y:1,w:6,h:16}}";
    /** 수첩의 대시보드 1장 배치(desk_grid)를 위젯 크기(dp)에 맞춘 자리로 바꾼다 */
    static List<Tile> tiles(JSONObject doc, String[] kinds, int w, int h) {
        JSONObject g = doc.optJSONObject("grid"), all = doc.optJSONObject("layout");
        int cols = g == null ? 24 : Math.max(1, g.optInt("cols", 24)), rows = g == null ? 16 : Math.max(1, g.optInt("rows", 16));
        if (all == null || all.length() == 0) { cols = 24; rows = 16; try { all = new JSONObject(LAYOUT); } catch (org.json.JSONException e) { all = new JSONObject(); } }
        List<Tile> out = new ArrayList<>();
        // 세운 화면이면 왼쪽 반을 위에, 오른쪽 반을 아래에 쌓는다. 가운데에 걸친 칸이 있으면 그대로 둔다
        boolean fold = h > w;
        for (String k : kinds) {
            JSONObject t = all.optJSONObject(k);
            if (t == null || !t.optBoolean("on", true) || t.optInt("pg", 1) != 1) continue;
            Tile x = new Tile(); x.kind = k; x.x = t.optInt("x", 1) - 1; x.y = t.optInt("y", 1) - 1; x.w = t.optInt("w", 4); x.h = t.optInt("h", 4);
            fold &= x.x * 2 >= cols || (x.x + x.w) * 2 <= cols;
            out.add(x);
        }
        float cw = (w - 2f * EDGE + GAP) / (fold ? cols / 2f : cols), rh = (h - 2f * EDGE + GAP) / (fold ? rows * 2 : rows);
        for (Tile x : out) {
            if (fold && x.x * 2 >= cols) { x.x -= cols / 2f; x.y += rows; }
            x.x = EDGE + x.x * cw; x.y = EDGE + x.y * rh; x.w = x.w * cw - GAP; x.h = x.h * rh - GAP;
        }
        return out;
    }
    static final int EDGE = 8, GAP = 6;
    private Model() {}
}
