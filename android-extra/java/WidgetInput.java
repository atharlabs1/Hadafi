package com.atharlabs.hadafi;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import org.json.JSONObject;

/** Opened from a row of the daily widget: the circle ticks or adds one, the name opens a small box to type the value. */
public class WidgetInput extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String gid = getIntent().getStringExtra("gid");
        String day = getIntent().getStringExtra("day");
        String mode = getIntent().getStringExtra("m");
        if (gid == null) {
            end();
            return;
        }
        if (day == null || day.isEmpty()) day = HadafiWidgets.today();
        if (!"edit".equals(mode)) {
            HadafiWidgets.tap(this, gid, day);
            end();
            return;
        }
        int off = (int) (HadafiWidgets.dayNum(HadafiWidgets.today()) - HadafiWidgets.dayNum(day));
        HadafiWidgets.Row w = null;
        if (off >= 0 && off <= HadafiWidgets.MAX_BACK) {
            for (HadafiWidgets.Row r : HadafiWidgets.rows(this, off)) if (gid.equals(r.i)) w = r;
        }
        if (w == null) {
            end();
            return;
        }
        JSONObject d = HadafiWidgets.data(this);
        final boolean en = d != null && d.optInt("en", 0) == 1;
        boolean night = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        AlertDialog.Builder ab = new AlertDialog.Builder(this,
                night ? android.R.style.Theme_DeviceDefault_Dialog_Alert : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
        ab.setTitle(w.n);
        final String dk = day;
        final HadafiWidgets.Row row = w;
        EditText box = null;
        if ("d".equals(w.f) || "w".equals(w.f) || "m".equals(w.f)) {
            ab.setPositiveButton(en ? "Done" : "تم", (x, y) -> keep(dk, row.i, 1));
            ab.setNegativeButton(en ? "Not done" : "لم يتم", (x, y) -> keep(dk, row.i, 0));
        } else if ("p".equals(w.f)) {
            String[] names = en ? new String[] { "Fajr", "Dhuhr", "Asr", "Maghrib", "Isha" }
                    : new String[] { "الفجر", "الظهر", "العصر", "المغرب", "العشاء" };
            final boolean[] on = new boolean[5];
            int bits = (int) w.r;
            for (int i = 0; i < 5; i++) on[i] = (bits & (1 << i)) != 0;
            ab.setMultiChoiceItems(names, on, (x, i, c) -> on[i] = c);
            ab.setPositiveButton(en ? "Save" : "حفظ", (x, y) -> {
                int v = 0;
                for (int i = 0; i < 5; i++) if (on[i]) v |= 1 << i;
                keep(dk, row.i, v);
            });
        } else {
            final EditText e = new EditText(this);
            boolean whole = "s".equals(w.f) || "q".equals(w.f);
            e.setInputType(InputType.TYPE_CLASS_NUMBER | (whole ? 0 : InputType.TYPE_NUMBER_FLAG_DECIMAL));
            if (w.r > 0) e.setText(HadafiWidgets.num(w.r));
            e.setSelectAllOnFocus(true);
            e.setHint((en ? "Target: " : "المستهدف: ") + HadafiWidgets.num(w.t));
            LinearLayout wrap = new LinearLayout(this);
            int p = (int) (22 * getResources().getDisplayMetrics().density);
            wrap.setPadding(p, p / 3, p, 0);
            wrap.addView(e, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
            ab.setMessage(en ? "Type how much you did" : "اكتب كم أنجزت");
            ab.setView(wrap);
            final double max = "q".equals(w.f) ? 604 : 100000;
            ab.setPositiveButton(en ? "Save" : "حفظ", (x, y) -> {
                double v = parse(e.getText().toString());
                if (v >= 0) keep(dk, row.i, Math.min(v, max));
            });
            box = e;
        }
        ab.setNeutralButton(en ? "Cancel" : "إلغاء", null);
        ab.setOnDismissListener(x -> end());
        AlertDialog dlg = ab.create();
        if (box != null && dlg.getWindow() != null) dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dlg.show();
        if (dlg.getWindow() != null) dlg.getWindow().getDecorView().setLayoutDirection(en ? View.LAYOUT_DIRECTION_LTR : View.LAYOUT_DIRECTION_RTL);
        if (box != null) box.requestFocus();
    }

    static double parse(String s) {
        if (s == null) return -1;
        StringBuilder o = new StringBuilder();
        for (char ch : s.trim().toCharArray()) {
            if (ch >= '\u0660' && ch <= '\u0669') o.append((char) ('0' + ch - '\u0660'));
            else if (ch >= '\u06F0' && ch <= '\u06F9') o.append((char) ('0' + ch - '\u06F0'));
            else if (ch == ',' || ch == '\u066B') o.append('.');
            else o.append(ch);
        }
        try {
            return Double.parseDouble(o.toString());
        } catch (Exception e) {
            return -1;
        }
    }

    private void keep(String dk, String gid, double v) {
        HadafiWidgets.addPend(this, dk, gid, v);
        HadafiWidgets.updateAll(this);
    }

    private void end() {
        finish();
        overridePendingTransition(0, 0);
    }
}
