package io.github.hoseong911.todaynote;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.CalendarContract.Calendars;
import android.provider.CalendarContract.Instances;

import org.json.JSONArray;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 기기에 들어 있는 구글 캘린더를 읽는다(쓰지 않는다). 수첩이 구글로 넘긴 계획 캘린더는 뺀다. */
final class Cal {
    static final class Ev { LocalDate from, to; String time = "", title = ""; }

    static boolean allowed(Context c) { return c.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED; }

    static List<Ev> read(Context c, LocalDate from, LocalDate to, JSONArray pick, String planCal) {
        List<Ev> out = new ArrayList<>();
        if (!allowed(c)) return out;
        Set<String> want = new HashSet<>();
        for (int i = 0; pick != null && i < pick.length(); i++) want.add(pick.optString(i));
        Set<Long> show = new HashSet<>();
        try (Cursor q = c.getContentResolver().query(Calendars.CONTENT_URI, new String[]{Calendars._ID, Calendars.OWNER_ACCOUNT, Calendars.ACCOUNT_NAME, Calendars.CALENDAR_DISPLAY_NAME}, null, null, null)) {
            while (q != null && q.moveToNext()) {
                String owner = String.valueOf(q.getString(1));
                boolean primary = owner.equals(q.getString(2));
                if (planCal.isEmpty() ? "교무수첩".equals(q.getString(3)) : owner.equals(planCal)) continue;
                else if (pick == null ? primary : want.contains(owner) || (primary && want.contains("primary"))) show.add(q.getLong(0));
            }
        }
        ZoneId z = ZoneId.systemDefault();
        Uri.Builder u = Instances.CONTENT_URI.buildUpon();
        ContentUris.appendId(u, from.minusDays(1).atStartOfDay(z).toInstant().toEpochMilli());
        ContentUris.appendId(u, to.plusDays(2).atStartOfDay(z).toInstant().toEpochMilli());
        String[] cols = {Instances.CALENDAR_ID, Instances.TITLE, Instances.ALL_DAY, Instances.BEGIN, Instances.START_DAY, Instances.END_DAY};
        try (Cursor q = c.getContentResolver().query(u.build(), cols, null, null, Instances.START_DAY + ", " + Instances.ALL_DAY + " DESC, " + Instances.BEGIN)) {
            while (q != null && q.moveToNext()) {
                long id = q.getLong(0);
                if (!show.contains(id)) continue;
                Ev e = new Ev();
                e.title = q.getString(1) == null ? "" : q.getString(1);
                e.from = LocalDate.ofEpochDay(q.getInt(4) - 2440588L);   // START_DAY 는 율리우스 날수
                e.to = LocalDate.ofEpochDay(q.getInt(5) - 2440588L);
                if (e.to.isBefore(from) || e.from.isAfter(to)) continue;
                if (q.getInt(2) == 0) e.time = Instant.ofEpochMilli(q.getLong(3)).atZone(z).toLocalTime().toString().substring(0, 5);
                out.add(e);
            }
        }
        return out;
    }
    private Cal() {}
}
