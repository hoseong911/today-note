package io.github.hoseong911.todaynote;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

/** 대시보드 위젯. 이것 하나뿐이다. */
public final class W extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { Draw.all(c); SyncJob.plan(c); SyncJob.soon(c, 500); }
    /** 크기를 바꾸면 그 크기에 맞춰 다시 그린다 */
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { Draw.all(c); }
    @Override public void onDisabled(Context c) { if (!Draw.any(c)) SyncJob.stop(c); }
}
