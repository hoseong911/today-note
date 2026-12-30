package io.github.hoseong911.todaynote;

import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import java.util.ArrayList;
import java.util.List;

/** 굴려 보는 목록(할 일, 학사 일정, 메모 등)의 줄을 대 준다. */
public final class Rows extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i) { return new F(getApplicationContext(), i.getData().getHost(), Integer.parseInt(i.getData().getPathSegments().get(0)), Integer.parseInt(i.getData().getPathSegments().get(1))); }

    static final class F implements RemoteViewsFactory {
        private final Context c; private final String kind; private final int w, h;
        private List<Model.Row> rows = new ArrayList<>();
        F(Context c, String kind, int w, int h) { this.c = c; this.kind = kind; this.w = w; this.h = h; }
        @Override public void onCreate() {}
        @Override public void onDataSetChanged() { rows = Draw.rows(c, kind, h); }
        @Override public void onDestroy() {}
        @Override public int getCount() { return rows.size(); }
        @Override public RemoteViews getViewAt(int i) { return i < rows.size() ? Draw.row(c, kind, rows.get(i), w) : null; }
        @Override public RemoteViews getLoadingView() { return new RemoteViews(c.getPackageName(), R.layout.r_head); }
        @Override public int getViewTypeCount() { return 3; }
        @Override public long getItemId(int i) { return i; }
        @Override public boolean hasStableIds() { return false; }
    }
}
