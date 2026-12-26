package com.atharlabs.hadafi;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONObject;

/** Shown when a one-goal widget is placed: the person picks which goal it follows. */
public class WidgetGoalConfig extends Activity {
    private int widgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setResult(RESULT_CANCELED);
        Intent in = getIntent();
        if (in != null && in.getExtras() != null) {
            widgetId = in.getExtras().getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID);
        }
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish();
            return;
        }
        JSONObject d = HadafiWidgets.data(this);
        boolean en = d != null ? d.optInt("en", 0) == 1 : !"ar".equals(Locale.getDefault().getLanguage());
        float dp = getResources().getDisplayMetrics().density;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0C4A40);
        box.setLayoutDirection(en ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        int pad = Math.round(16 * dp);
        box.setPadding(pad, pad, pad, pad);

        TextView h = new TextView(this);
        h.setText(en ? "Which goal should this widget show?" : "اختر الهدف اللي تتابعه في الويدجت");
        h.setTextColor(Color.WHITE);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        h.setPadding(0, 0, 0, Math.round(10 * dp));
        box.addView(h);

        JSONArray al = d != null ? d.optJSONArray("al") : null;
        if (al == null || al.length() == 0) {
            TextView t = new TextView(this);
            t.setText(en ? "Open Hadafi once and add your goals first, then add this widget again."
                    : "افتح هدفي مرة وأضف أهدافك الأول، وبعدين ضيف الويدجت تاني.");
            t.setTextColor(0xFFCFEEDD);
            t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            box.addView(t);
            TextView ok = row(en ? "OK" : "تمام", null, dp);
            ok.setGravity(Gravity.CENTER);
            ok.setOnClickListener(v -> finish());
            box.addView(ok);
        } else {
            for (int i = 0; i < al.length(); i++) {
                JSONObject g = al.optJSONObject(i);
                if (g == null) continue;
                final String gid = g.optString("i");
                TextView r = row(g.optString("n"), g.optString("a"), dp);
                r.setOnClickListener(v -> pick(gid));
                box.addView(r);
            }
        }
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(0xFF0C4A40);
        sv.addView(box);
        setContentView(sv);
    }

    private TextView row(String name, String area, float dp) {
        TextView r = new TextView(this);
        String txt = area == null || area.isEmpty() ? name : name + "\n" + area;
        r.setText(txt);
        r.setTextColor(Color.WHITE);
        r.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        r.setMinHeight(Math.round(52 * dp));
        r.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        int p = Math.round(12 * dp);
        r.setPadding(p, p, p, p);
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(0x1FFFFFFF);
        bg.setCornerRadius(14 * dp);
        r.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(8 * dp);
        r.setLayoutParams(lp);
        r.setClickable(true);
        r.setFocusable(true);
        return r;
    }

    private void pick(String gid) {
        HadafiWidgets.setGoal(this, widgetId, gid);
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        HadafiWidgets.update(this, m, new int[] { widgetId }, HadafiWidgets.GOAL);
        Intent out = new Intent();
        out.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        setResult(RESULT_OK, out);
        finish();
    }
}
