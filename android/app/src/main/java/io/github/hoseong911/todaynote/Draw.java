package io.github.hoseong911.todaynote;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.RemoteViews;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** 대시보드 위젯을 그린다. kind 는 grid.js 의 위젯 이름과 같다. */
final class Draw {
    static final String HOME = "https://hoseong911.github.io/today-note/";
    static final float[] SCALES = {1f, 1.25f, 1.5f};
    private static final int TITLE = 17, BODY = 19, SUB = 15;
    private static void sp(RemoteViews v, int id, float size) { v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, size); }
    /** 표 한 칸(dp)에 들어가는 가장 큰 글자. 칸이 크면 같이 커진다 */
    private static float cell(float w, float h, float scale, String... texts) {
        Paint p = new Paint(); p.setTextSize(100);
        float wide = 100;
        for (String t : texts) wide = Math.max(wide, p.measureText(t));
        return Math.max(8, Math.min(Math.min(26 * scale, h * .66f), (w - 5) * 95 / wide));
    }
    private static void size(RemoteViews v, int id, float dp) { v.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, dp); }

    static final String[][] KINDS = {{"clock", "시계"}, {"now", "지금 수업"}, {"periods", "오늘 시간표"}, {"tt", "주간 시간표"}, {"todos", "업무 할 일"}, {"plan", "주간 계획"},
        {"ddays", "학사 일정 D-day"}, {"gcal", "구글 캘린더"}, {"memo", "메모"}, {"meal", "오늘 급식"}, {"links", "바로가기"}};
    static String[] kinds() { String[] k = new String[KINDS.length]; for (int i = 0; i < k.length; i++) k[i] = KINDS[i][0]; return k; }
    private static final int[] Q = {R.id.l_q0, R.id.l_q1, R.id.l_q2, R.id.l_q3}, QN = {R.id.n_q0, R.id.n_q1, R.id.n_q2, R.id.n_q3};
    private static final int[] TODO = {R.id.l_todos, Q[0], Q[1], Q[2], Q[3]}, LISTS = {R.id.l_ddays, R.id.l_gcal, R.id.l_memo, R.id.l_meal, R.id.l_links};

    private static int[] ids(Context c) { return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, W.class)); }
    static void all(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        for (int id : ids(c)) m.updateAppWidget(id, build(c, id));
        for (int l : LISTS) m.notifyAppWidgetViewDataChanged(ids(c), l);
        todos(c);
    }
    /** 할 일 줄만 새로. 전체를 다시 그리면 다른 목록이 맨 위로 굴러 올라간다 */
    static void todos(Context c) { for (int l : TODO) AppWidgetManager.getInstance(c).notifyAppWidgetViewDataChanged(ids(c), l); Wall.redraw(); }
    static boolean any(Context c) { return ids(c).length > 0 || Wall.on(c); }
    /** 낮은 칸에서는 묶음 이름을 빼고 내용부터 보인다. 구글 캘린더는 날짜라 남긴다 */
    static List<Model.Row> rows(Context c, String kind, int h) {
        List<Model.Row> r = new ArrayList<>(rows(c, kind));
        if (h < 130 && !kind.equals("gcal")) r.removeIf(x -> x.head);
        return r;
    }
    static String name(String kind) { for (String[] k : KINDS) if (k[0].equals(kind)) return k[1]; return ""; }

    private static final int FIX = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
    static PendingIntent open(Context c, String url) {
        return PendingIntent.getActivity(c, 0, new Intent(c, Go.class).setData(Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), FIX);
    }
    /** 놓인 크기(dp)에 맞춰 그린다. 눕힌 화면과 세운 화면의 크기가 달라 둘 다 만들어 두면 안드로이드가 고른다. */
    static RemoteViews build(Context c, int id) {
        Bundle o = AppWidgetManager.getInstance(c).getAppWidgetOptions(id);
        int w1 = opt(o, AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH), w2 = opt(o, AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH);
        int h1 = opt(o, AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT), h2 = opt(o, AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT);
        RemoteViews land = board(c, w2, h1);
        return w1 == w2 && h1 == h2 ? land : new RemoteViews(land, board(c, w1, h2));
    }
    private static int opt(Bundle o, String key) { int v = o == null ? 0 : o.getInt(key); return v > 0 ? v : 400; }

    /** 대시보드 1장을 통째로. 칸의 자리와 크기는 수첩의 배치를 따른다 */
    static RemoteViews board(Context c, int w, int h) {
        List<Object[]> lists = new ArrayList<>();
        RemoteViews v = tiles(c, w, h, lists);
        // 안쪽 조각에서 이으면 안드로이드 12 에서 목록이 비므로, 다 넣은 뒤 바깥에서 잇는다
        for (Object[] l : lists) fill(c, v, (int) l[0], (String) l[1], (int) l[2], (int) l[3]);
        return v;
    }
    private static RemoteViews tiles(Context c, int w, int h, List<Object[]> lists) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.w_board);
        v.removeAllViews(R.id.board);
        v.setOnClickPendingIntent(R.id.board, open(c, HOME));
        List<Model.Tile> all = Model.tiles(Store.doc(c, "grid"), kinds(), w, h);
        String again = "";   // 새로 받기 단추는 한 칸에만 둔다
        for (String k : new String[]{"gcal", "todos", "ddays", "tt", "periods", "plan", "now", "memo", "meal", "links"}) for (Model.Tile t : all) if (again.isEmpty() && t.kind.equals(k) && head((int) t.w, (int) t.h)) again = k;
        float d = c.getResources().getDisplayMetrics().density;
        for (Model.Tile t : all) {
            RemoteViews s = new RemoteViews(c.getPackageName(), R.layout.w_slot);
            s.setViewPadding(R.id.slot, Math.round(t.x * d), Math.round(t.y * d), Math.round((w - t.x - t.w) * d), Math.round((h - t.y - t.h) * d));
            s.addView(R.id.slot, tile(c, t.kind, (int) t.w, (int) t.h, t.kind.equals(again), lists));
            v.addView(R.id.board, s);
        }
        return v;
    }
    /** 배경 화면에 그릴 한 장(px). 굴릴 수 없으므로 목록은 다 들어가는 줄까지만 보인다 */
    static View still(Context c, int w, int h) {
        float d = c.getResources().getDisplayMetrics().density;
        List<Object[]> lists = new ArrayList<>();
        FrameLayout f = new FrameLayout(c);
        View v = tiles(c, Math.round(w / d), Math.round(h / d), lists).apply(c, f);
        v.setBackground(null);
        f.addView(v, new FrameLayout.LayoutParams(-1, -1));
        LocalDateTime t = LocalDateTime.now();
        // 화면에 붙지 않은 시계는 스스로 가지 않는다
        TextView time = f.findViewById(R.id.time), date = f.findViewById(R.id.date);
        if (time != null) { time.setText(String.format(Locale.KOREA, "%02d:%02d", t.getHour(), t.getMinute())); date.setText(t.getYear() + "년 " + t.getMonthValue() + "월 " + t.getDayOfMonth() + "일 (" + Model.wd(t.toLocalDate()) + ")"); }
        List<LinearLayout> made = new ArrayList<>();
        for (Object[] l : lists) {
            String kind = (String) l[1];
            int lw = Math.round((int) l[2] * d), cols = kind.equals("links") ? Math.max(1, ((int) l[2] + 6) / 102) : 1, gap = kind.equals("links") ? Math.round(6 * d) : 0;
            View old = f.findViewById((int) l[0]);
            ViewGroup p = (ViewGroup) old.getParent(); int at = p.indexOfChild(old);
            LinearLayout box = new LinearLayout(c), line = null; box.setOrientation(LinearLayout.VERTICAL);
            int i = 0;
            for (Model.Row r : rows(c, kind, (int) l[3])) {
                View x = row(c, kind, r, (int) l[2]).apply(c, box);
                View hit = r.id.isEmpty() ? r.url.isEmpty() ? null : x : x.findViewById(R.id.check);
                if (hit != null) hit.setTag(r);
                int one = (lw - gap * (cols - 1)) / cols;
                x.measure(View.MeasureSpec.makeMeasureSpec(one, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED);
                if (i % cols == 0) { line = new LinearLayout(c); LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(-1, x.getMeasuredHeight()); q.topMargin = i > 0 ? gap : 0; box.addView(line, q); }
                LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(one, -1); q.leftMargin = i % cols > 0 ? gap : 0; line.addView(x, q);
                i++;
            }
            p.removeView(old); p.addView(box, at, old.getLayoutParams()); made.add(box);
        }
        fit(f, w, h);
        for (LinearLayout b : made) for (int i = 0; i < b.getChildCount(); i++) if (b.getChildAt(i).getBottom() > b.getHeight()) b.getChildAt(i).setVisibility(View.INVISIBLE);
        return f;
    }
    /** 글자 크기가 스스로 맞는 칸은 자리를 잡은 뒤 한 번 더 재야 맞는다 */
    static void fit(View f, int w, int h) {
        for (int i = 0; i < 2; i++) { f.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); f.layout(0, 0, w, h); }
    }
    /** 작으면 제목 줄을 접어 내용에 자리를 준다 */
    private static boolean head(int w, int h) { return h >= 110 && w >= 140; }

    static RemoteViews tile(Context c, String kind, int w, int h, boolean again, List<Object[]> lists) {
        LocalDateTime t = LocalDateTime.now();
        boolean in = Store.signedIn(c);
        if (kind.equals("clock")) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.w_clock);
            v.setTextViewText(R.id.wx, Store.sp(c).getString("wx", ""));
            v.setViewVisibility(R.id.wx, h < 75 ? View.GONE : View.VISIBLE);
            pad(c, v, w < 130 || h < 90 ? 6 : 12);
            v.setOnClickPendingIntent(R.id.root, open(c, HOME));
            return v;
        }
        int layout = kind.equals("now") ? R.layout.w_now : kind.equals("plan") ? R.layout.w_cols
            : kind.equals("tt") || kind.equals("periods") ? R.layout.w_box : R.layout.w_list;
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        boolean head = head(w, h);
        int pad = w < 130 || h < 110 ? 8 : 12, inW = w - pad * 2, inH = h - pad * 2 - (head ? 32 : 0);
        pad(c, v, pad);
        float f = Store.scale(c);
        sp(v, R.id.title, TITLE * Math.min(f, 1.2f)); sp(v, R.id.aside, SUB * Math.min(f, 1.2f)); sp(v, R.id.none, SUB * f);
        v.setViewVisibility(R.id.head, head ? View.VISIBLE : View.GONE);
        v.setTextViewText(R.id.title, name(kind));
        v.setOnClickPendingIntent(R.id.root, open(c, HOME));
        v.setViewVisibility(R.id.again, again ? View.VISIBLE : View.GONE);
        v.setOnClickPendingIntent(R.id.again, PendingIntent.getBroadcast(c, 0, new Intent(c, Act.class).setAction("again"), FIX));
        boolean quads = in && kind.equals("todos") && inW >= 230 && inH >= 170;   // 넉넉하면 대시보드처럼 네 칸으로
        String none = in ? "" : "눌러서 로그인해 주세요.", aside = in && again && Store.sp(c).getBoolean("fail", false) ? "새로 받지 못했습니다" : "";
        if (in) switch (kind) {
            case "now": aside = now(c, v, t, aside, inW, inH); break;
            case "tt": week(c, v, t, inW, inH); break;
            case "periods":
                if (Model.dayIdx(t.toLocalDate()) < 0) none = "주말에는 수업이 없습니다."; else { periods(c, v, t, inW, inH); if (aside.isEmpty()) aside = Model.wd(t.toLocalDate()) + "요일"; }
                break;
            case "plan": plan(c, v, t.toLocalDate(), inW); if (!Cal.allowed(c)) aside = "앱에서 구글 캘린더를 연결해 주세요"; break;
            default:
                List<Model.Row> rows = rows(c, kind);
                if (rows.isEmpty() && !quads) none = empty(c, kind);
        } else if (kind.equals("now")) { v.setTextViewText(R.id.main, ""); v.setViewVisibility(R.id.leftbox, View.GONE); }
        v.setTextViewText(R.id.aside, aside);
        v.setTextViewText(R.id.none, none);
        v.setViewVisibility(R.id.none, none.isEmpty() ? View.GONE : View.VISIBLE);
        if (layout == R.layout.w_list) {
            v.removeAllViews(R.id.box);
            if (quads) {
                RemoteViews q = new RemoteViews(c.getPackageName(), R.layout.l_quads);
                for (int i = 0; i < 4; i++) { q.setTextViewText(QN[i], Model.QUADS[i]); sp(q, QN[i], SUB * Math.min(f, 1.2f)); lists.add(new Object[]{Q[i], "q" + i, inW / 2 - 20, inH / 2}); }
                v.addView(R.id.box, q);
            } else {
                int[] l = kind.equals("todos") ? new int[]{R.layout.l_todos, R.id.l_todos} : kind.equals("ddays") ? new int[]{R.layout.l_ddays, R.id.l_ddays} : kind.equals("gcal") ? new int[]{R.layout.l_gcal, R.id.l_gcal}
                    : kind.equals("memo") ? new int[]{R.layout.l_memo, R.id.l_memo} : kind.equals("meal") ? new int[]{R.layout.l_meal, R.id.l_meal} : new int[]{R.layout.l_links, R.id.l_links};
                v.addView(R.id.box, new RemoteViews(c.getPackageName(), l[0]));
                lists.add(new Object[]{l[1], kind, inW, h});
            }
        }
        return v;
    }
    /** 목록에 줄을 대는 길(Rows)과 눌렀을 때 할 일을 단다. 주소가 달라야 목록이 따로 산다 */
    private static void fill(Context c, RemoteViews v, int list, String kind, int w, int h) {
        v.setRemoteAdapter(list, new Intent(c, Rows.class).setData(Uri.parse("note://" + kind + "/" + w + "/" + h)));
        int mut = PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        v.setPendingIntentTemplate(list, kind.equals("todos") || kind.startsWith("q")
            ? PendingIntent.getBroadcast(c, 2, new Intent(c, Act.class).setAction("done"), mut)
            : PendingIntent.getActivity(c, 3, new Intent(c, Go.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), mut));
    }

    private static void pad(Context c, RemoteViews v, int dp) { int p = Math.round(dp * c.getResources().getDisplayMetrics().density); v.setViewPadding(R.id.root, p, p, p, p); }

    private static String empty(Context c, String kind) {
        switch (kind) {
            case "todos": return "할 일이 없습니다.";
            case "gcal": return Cal.allowed(c) ? "일정이 없습니다." : "앱에서 구글 캘린더를 연결해 주세요.";
            case "ddays": return "일정이 없습니다.";
            case "memo": return "메모가 없습니다.";
            case "links": return "바로가기가 없습니다.";
            case "meal": return Store.doc(c, "meal").optString("day").equals(LocalDate.now().toString()) ? "오늘 급식이 없습니다." : "급식을 받지 못했습니다.";
            default: return "";
        }
    }

    /** 목록 위젯의 줄 */
    static List<Model.Row> rows(Context c, String kind) {
        List<Model.Row> out = new ArrayList<>();
        if (!Store.signedIn(c)) return out;
        LocalDate today = LocalDate.now();
        switch (kind) {
            case "todos": return Model.todos(Store.doc(c, "todos"), Store.justDone(c), -1);
            case "q0": case "q1": case "q2": case "q3": return Model.todos(Store.doc(c, "todos"), Store.justDone(c), kind.charAt(1) - '0');
            case "ddays": return Model.ddayRows(Store.doc(c, "cal"), Store.doc(c, "ddays"), today);
            case "memo":
                String text = Store.doc(c, "memo").optString("text").trim();
                if (!text.isEmpty()) for (String line : text.split("\n")) out.add(Model.Row.of("", line));
                return out;
            case "links":
                JSONArray a = Store.doc(c, "settings").optJSONArray("links");
                for (int i = 0; a != null && i < a.length(); i++) {
                    JSONObject l = a.optJSONObject(i);
                    if (l == null || !Go.web(l.optString("url"))) continue;
                    String host = Uri.parse(l.optString("url")).getHost();
                    Model.Row r = Model.Row.of("", l.optString("name").isEmpty() ? String.valueOf(host).replaceFirst("^www\\.", "") : l.optString("name"));
                    r.url = l.optString("url"); out.add(r);
                }
                return out;
            case "meal":
                JSONObject m = Store.doc(c, "meal");
                if (!m.optString("day").equals(today.toString())) return out;
                JSONArray list = Model.arr(m, "list");
                for (int i = 0; i < list.length(); i++) {
                    if (list.length() > 1) out.add(Model.Row.head(list.optJSONObject(i).optString("kind")));
                    JSONArray d = Model.arr(list.optJSONObject(i), "dishes");
                    for (int j = 0; j < d.length(); j++) out.add(Model.Row.of("", d.optString(j)));
                }
                return out;
            case "gcal":
                List<Cal.Ev> evs = Cal.read(c, today, today.plusDays(20));
                for (LocalDate d = today; !d.isAfter(today.plusDays(20)); d = d.plusDays(1)) {
                    boolean head = false;
                    for (Cal.Ev e : evs) {
                        if (e.plan || e.from.isAfter(d) || e.to.isBefore(d)) continue;
                        if (!head) { out.add(Model.Row.head(d.equals(today) ? "오늘" : d.getMonthValue() + "월 " + d.getDayOfMonth() + "일 (" + Model.wd(d) + ")")); head = true; }
                        out.add(Model.Row.of(e.time.isEmpty() || !e.from.equals(d) ? "종일" : e.time, e.title));
                    }
                }
                return out;
            default: return Collections.emptyList();
        }
    }
    static RemoteViews row(Context c, String kind, Model.Row r, int w) {
        float f = Store.scale(c);
        if (r.head) { RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.r_head); sp(v, R.id.text, SUB * f); v.setTextViewText(R.id.text, r.text); return v; }
        if (kind.equals("links")) {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.r_link);
            v.setTextViewText(R.id.text, r.text); sp(v, R.id.text, BODY * Math.min(f, 1.25f));
            v.setOnClickFillInIntent(R.id.text, new Intent().setData(Uri.parse(r.url)));
            return v;
        }
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.r_row);
        boolean todo = kind.equals("todos") || kind.startsWith("q");
        v.setViewVisibility(R.id.check, todo ? View.VISIBLE : View.GONE);
        sp(v, R.id.tag, SUB * f); sp(v, R.id.side, SUB * f);
        boolean tight = w < 160 * f;   // 좁으면 앞 글자를 글 안에 붙인다
        v.setViewVisibility(R.id.tag, tight || r.tag.isEmpty() ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.tag, r.tag);
        v.setTextColor(R.id.tag, c.getColor(kind.equals("gcal") ? R.color.blue : R.color.red));
        v.setViewVisibility(R.id.side, r.side.isEmpty() || w < 230 * f ? View.GONE : View.VISIBLE);
        v.setTextViewText(R.id.side, r.side);
        SpannableStringBuilder s = new SpannableStringBuilder();
        if (tight && !r.tag.isEmpty()) add(s, r.tag + " ", c.getColor(kind.equals("gcal") ? R.color.blue : R.color.red), true, false);
        add(s, r.text, c.getColor(r.done ? R.color.faint : R.color.ink), r.warn, r.done);
        v.setTextViewText(R.id.text, s);
        sp(v, R.id.text, (tight ? 16 : BODY) * f);
        if (todo) {
            v.setImageViewResource(R.id.check, r.done ? R.drawable.ic_on : R.drawable.ic_off);
            v.setContentDescription(R.id.check, r.done ? "완료 풀기" : "완료로 표시");
            v.setOnClickFillInIntent(R.id.check, new Intent().putExtra("id", r.id).putExtra("done", !r.done));
        } else v.setOnClickFillInIntent(R.id.r, new Intent().setData(Uri.parse(HOME)));
        return v;
    }
    private static void add(SpannableStringBuilder s, String text, int color, boolean bold, boolean strike) {
        int a = s.length(); s.append(text);
        s.setSpan(new ForegroundColorSpan(color), a, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) s.setSpan(new StyleSpan(Typeface.BOLD), a, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (strike) s.setSpan(new StrikethroughSpan(), a, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static String now(Context c, RemoteViews v, LocalDateTime t, String aside, int w, int h) {
        float f = Store.scale(c);
        Model.Now n = Model.now(Store.doc(c, "settings"), t);
        v.setTextViewText(R.id.main, n.main);
        v.setTextViewText(R.id.sub, n.sub);
        v.setTextViewText(R.id.next, n.next);
        v.setViewVisibility(R.id.leftbox, n.until < 0 ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.sub, w < 200 * f ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.next, n.next.isEmpty() || h < 90 * f || w < 240 * f ? View.GONE : View.VISIBLE);
        // 남은 시간은 안드로이드가 스스로 1초씩 줄인다
        long left = n.until < 0 ? 0 : (n.until * 60L - t.toLocalTime().toSecondOfDay()) * 1000;
        sp(v, R.id.sub, BODY * f); sp(v, R.id.next, SUB * f); sp(v, R.id.left, w < 90 ? 13 : Math.min(BODY * f, h * .3f));
        v.setViewPadding(R.id.leftbox, 0, 0, w < 200 * f ? Math.round(8 * c.getResources().getDisplayMetrics().density) : 0, 0);
        v.setChronometerCountDown(R.id.left, true);
        v.setChronometer(R.id.left, SystemClock.elapsedRealtime() + left, null, n.until >= 0);
        return aside.isEmpty() && n.count > 0 ? "오늘 수업 " + n.count + "시간" : aside;
    }
    private static final int[] C = {R.id.c0, R.id.c1, R.id.c2, R.id.c3, R.id.c4, R.id.c5};
    private static void week(Context c, RemoteViews v, LocalDateTime t, int w, int h) {
        JSONObject s = Store.doc(c, "settings");
        String[][] b = Model.bells(s);
        int di = Model.dayIdx(t.toLocalDate()), m = t.getHour() * 60 + t.getMinute();
        v.removeAllViews(R.id.box);
        // 좁으면 오늘부터 들어가는 요일만, 낮으면 지금 교시부터 들어가는 교시만
        float f = Store.scale(c);
        int days = Math.max(1, Math.min(5, (int) ((w - 22) / (36 * f)))), d0 = Math.min(Math.max(di, 0), 5 - days);
        int n = Model.fit(h, 1, f), p0 = Model.from(b, di < 0 ? -1 : m, n);
        List<String> seen = new ArrayList<>();
        for (int d = d0; d < d0 + days; d++) for (int p = 0; p < 7; p++) seen.add(Model.cell(s, "tt", d, p));
        float rowH = h / (n + 1f), dp = cell(w / (days + .7f), rowH, f, seen.toArray(new String[0]));
        for (int q = -1; q < n; q++) {
            int p = q < 0 ? -1 : p0 + q;
            RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.r_tt);
            r.setTextViewText(R.id.c0, p < 0 ? "" : String.valueOf(p + 1));
            r.setTextColor(R.id.c0, c.getColor(R.color.sub));
            for (int id : C) size(r, id, dp);
            for (int d = 0; d < 5; d++) {
                String x = p < 0 ? Model.WD[d + 1] : Model.cell(s, "tt", d, p);
                boolean on = p >= 0 && d == di && !x.isEmpty() && Model.toMin(b[p][0]) <= m && m < Model.toMin(b[p][1]);
                r.setViewVisibility(C[d + 1], d < d0 || d >= d0 + days ? View.GONE : View.VISIBLE);
                r.setTextViewText(C[d + 1], x);
                r.setTextColor(C[d + 1], c.getColor(on ? R.color.card : p < 0 ? (d == di ? R.color.red : R.color.sub) : R.color.ink));
                if (on) r.setInt(C[d + 1], "setBackgroundColor", c.getColor(R.color.red));
                else if (d == di) r.setInt(C[d + 1], "setBackgroundColor", c.getColor(R.color.red_soft));
            }
            v.addView(R.id.box, r);
        }
    }
    private static void periods(Context c, RemoteViews v, LocalDateTime t, int w, int h) {
        JSONObject s = Store.doc(c, "settings"), y = Store.doc(c, "year"), ys = y.optJSONObject("years"), cfg = ys == null ? null : ys.optJSONObject(y.optString("current"));
        String home = cfg == null ? "" : cfg.optString("homeroom");
        String[][] b = Model.bells(s);
        int di = Model.dayIdx(t.toLocalDate()), m = t.getHour() * 60 + t.getMinute();
        boolean two = false;
        if (!home.isEmpty()) for (int p = 0; p < 7; p++) two |= !Model.cell(s, "ttCls", di, p).isEmpty();
        float f = Store.scale(c);
        two &= w >= 140 * f;
        boolean time = w >= 230 * f;
        v.removeAllViews(R.id.box);
        int n = Model.fit(h, two ? 1 : 0, f), p0 = Model.from(b, m, n);
        List<String> seen = new ArrayList<>();
        for (int p = 0; p < 7; p++) { seen.add(Model.cell(s, "tt", di, p)); if (two) seen.add(Model.cell(s, "ttCls", di, p)); }
        float unit = w / (.8f + 1.5f + (time ? 1.5f : 0) + (two ? 1.5f : 0)), rowH = h / (n + (two ? 1f : 0)), dp = cell(unit * 1.5f, rowH, f, seen.toArray(new String[0]));
        for (int q = two ? -1 : 0; q < n; q++) {
            int p = q < 0 ? -1 : p0 + q;
            RemoteViews r = new RemoteViews(c.getPackageName(), R.layout.r_period);
            String[] x = p < 0 ? new String[]{"", "", "내 수업", home.replace("-", "학년 ") + "반"}
                : new String[]{(p + 1) + (w < 130 ? "" : "교시"), b[p][0] + "~" + b[p][1], Model.cell(s, "tt", di, p), Model.cell(s, "ttCls", di, p)};
            boolean on = p >= 0 && Model.toMin(b[p][0]) <= m && m < Model.toMin(b[p][1]), past = p >= 0 && Model.toMin(b[p][1]) <= m;
            for (int i = 0; i < 4; i++) {
                r.setTextViewText(C[i], x[i]);
                size(r, C[i], i > 1 && p >= 0 ? dp : Math.min(dp, cell(unit * (i == 0 ? .8f : 1.5f), rowH, f, x[i])));
                r.setTextColor(C[i], c.getColor(on ? R.color.red : past ? R.color.faint : i < 2 || p < 0 ? R.color.sub : R.color.ink));
            }
            r.setViewVisibility(R.id.c1, time ? View.VISIBLE : View.GONE);
            r.setViewVisibility(R.id.c3, two ? View.VISIBLE : View.GONE);
            if (on) r.setInt(R.id.r, "setBackgroundColor", c.getColor(R.color.red_soft));
            v.addView(R.id.box, r);
        }
    }
    /** 일요일부터 토요일까지. desk.js 의 renderWeekPlan() 과 같은 차례(학사 일정, D-day, 구글, 계획) */
    private static void plan(Context c, RemoteViews v, LocalDate today, int w) {
        float f = Store.scale(c);
        int days = w >= 440 * f ? 7 : Math.max(1, Math.min(6, (int) (w / (74 * f))));   // 이레가 안 들어가면 오늘부터 들어가는 날만
        LocalDate sun = days == 7 ? today.minusDays(today.getDayOfWeek().getValue() % 7) : today;
        List<Cal.Ev> evs = Cal.read(c, sun, sun.plusDays(6));
        List<String[]> dd = Model.ddays(Store.doc(c, "cal"), Store.doc(c, "ddays"));
        v.removeAllViews(R.id.box);
        for (int k7 = 0; k7 < days; k7++) {
            LocalDate d = sun.plusDays(k7);
            int i = d.getDayOfWeek().getValue() % 7;
            SpannableStringBuilder s = new SpannableStringBuilder();
            add(s, Model.WD[i], c.getColor(i == 0 ? R.color.red : i == 6 ? R.color.blue : R.color.ink), true, false);
            add(s, " " + d.getMonthValue() + "." + d.getDayOfMonth(), c.getColor(R.color.sub), false, false);
            for (String[] x : dd) if (x[0].equals(d.toString())) add(s, "\n" + x[1], c.getColor(x[2].isEmpty() ? R.color.red : Model.off(x[1]) ? R.color.warn : R.color.green), false, false);
            for (int k = 0; k < 2; k++) for (Cal.Ev e : evs) if (e.plan == (k == 1) && !e.from.isAfter(d) && !e.to.isBefore(d))
                add(s, "\n" + (e.time.isEmpty() || !e.from.equals(d) ? "" : e.time + " ") + e.title, c.getColor(e.done ? R.color.faint : e.plan ? R.color.ink : R.color.blue), false, e.done);
            RemoteViews r = new RemoteViews(c.getPackageName(), days == 7 && (i == 0 || i == 6) ? R.layout.c_we : R.layout.c_day);
            r.setTextViewText(R.id.c0, s); sp(r, R.id.c0, 16 * f);
            if (d.equals(today)) r.setInt(R.id.c0, "setBackgroundResource", R.drawable.today);
            v.addView(R.id.box, r);
        }
    }
    private Draw() {}
}
