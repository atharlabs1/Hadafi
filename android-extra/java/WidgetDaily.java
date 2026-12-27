package com.atharlabs.hadafi;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

/** 2x2 widget: today's goals, each with a circle to tick it or add one. */
public class WidgetDaily extends AppWidgetProvider {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent != null && HadafiWidgets.TAP.equals(intent.getAction())) {
            HadafiWidgets.tap(context, intent.getStringExtra("gid"), intent.getStringExtra("day"));
            return;
        }
        if (intent != null && (HadafiWidgets.PREV.equals(intent.getAction()) || HadafiWidgets.NEXT.equals(intent.getAction()))) {
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1);
            if (id != -1) HadafiWidgets.shift(context, id, HadafiWidgets.PREV.equals(intent.getAction()) ? 1 : -1);
            return;
        }
        super.onReceive(context, intent);
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        HadafiWidgets.updateDaily(context, manager, ids);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        HadafiWidgets.updateDaily(context, manager, new int[] { id });
    }
}
