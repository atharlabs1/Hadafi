package com.atharlabs.hadafi;

import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import java.util.ArrayList;
import java.util.List;

/** Supplies the rows of the 2x2 daily goals widget. */
public class DailyService extends RemoteViewsService {
    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        return new Factory(getApplicationContext(), intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, 0));
    }

    static class Factory implements RemoteViewsFactory {
        private final Context c;
        private List<HadafiWidgets.Row> rows = new ArrayList<>();

        private final int id;

        Factory(Context c, int id) {
            this.c = c;
            this.id = id;
        }

        @Override
        public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            try {
                rows = HadafiWidgets.rows(c, HadafiWidgets.offset(c, id));
            } catch (Exception e) {
                rows = new ArrayList<>();
            }
        }

        @Override
        public void onDestroy() {}

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public RemoteViews getViewAt(int pos) {
            RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_daily_row);
            if (pos < 0 || pos >= rows.size()) return rv;
            HadafiWidgets.Row w = rows.get(pos);
            boolean on = w.x >= 0.999;
            rv.setTextViewText(R.id.w_name, w.n);
            rv.setTextViewText(R.id.w_prog, w.prog);
            rv.setViewVisibility(R.id.w_prog, w.prog.isEmpty() ? android.view.View.GONE : android.view.View.VISIBLE);
            rv.setTextViewText(R.id.w_chk, on ? "✓" : ("c".equals(w.f) || "q".equals(w.f) ? "+1" : ""));
            rv.setInt(R.id.w_chk, "setBackgroundResource", on ? R.drawable.w_chk_on : R.drawable.w_chk_off);
            rv.setTextColor(R.id.w_name, on ? 0xB3FFFFFF : 0xFFFFFFFF);
            rv.setInt(R.id.w_bar, "setColorFilter", w.col);
            if (!"s".equals(w.f)) {
                Intent fill = new Intent();
                fill.putExtra("gid", w.i);
                fill.putExtra("day", w.day);
                fill.putExtra("m", "tap");
                rv.setOnClickFillInIntent(R.id.w_chk, fill);
            }
            Intent ed = new Intent();
            ed.putExtra("gid", w.i);
            ed.putExtra("day", w.day);
            ed.putExtra("m", "edit");
            rv.setOnClickFillInIntent(R.id.w_txt, ed);
            return rv;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 1;
        }

        @Override
        public long getItemId(int pos) {
            return pos;
        }

        @Override
        public boolean hasStableIds() {
            return false;
        }
    }
}
