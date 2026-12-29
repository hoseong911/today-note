package io.github.hoseong911.todaynote;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** 위젯 목록에 뜨는 것 하나마다 클래스 하나. 하는 일은 같다. */
abstract class W extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        draw(c, m, ids);
        SyncJob.plan(c); SyncJob.soon(c);
    }
    /** 크기를 바꾸면 그 크기에 맞춰 다시 그린다 */
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { draw(c, m, id); }
    private void draw(Context c, AppWidgetManager m, int... ids) {
        String kind = "";
        for (Object[] k : Draw.KINDS) if (k[2] == getClass()) kind = (String) k[0];
        for (int id : ids) m.updateAppWidget(id, Draw.build(c, kind, id));
        m.notifyAppWidgetViewDataChanged(ids, R.id.list);
    }
    @Override public void onDisabled(Context c) { if (!Draw.any(c)) SyncJob.stop(c); }

    public static final class Clock extends W {}
    public static final class Links extends W {}
    public static final class Now extends W {}
    public static final class Periods extends W {}
    public static final class Gcal extends W {}
    public static final class Todos extends W {}
    public static final class Ddays extends W {}
    public static final class Memo extends W {}
    public static final class Week extends W {}
    public static final class Meal extends W {}
    public static final class Plan extends W {}
}
