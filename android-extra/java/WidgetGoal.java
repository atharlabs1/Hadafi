package com.atharlabs.hadafi;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

public class WidgetGoal extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        HadafiWidgets.update(context, manager, ids, HadafiWidgets.GOAL);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager manager, int id, Bundle options) {
        HadafiWidgets.update(context, manager, new int[] { id }, HadafiWidgets.GOAL);
    }

    @Override
    public void onDeleted(Context context, int[] ids) {
        HadafiWidgets.forget(context, ids);
    }
}
