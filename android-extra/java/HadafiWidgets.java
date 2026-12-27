package com.atharlabs.hadafi;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;
import org.json.JSONArray;
import org.json.JSONObject;

/** Draws the three home-screen widgets from the summary the app saves. */
public final class HadafiWidgets {
    static final String PREFS = "hadafi_widget";
    static final int TODAY = 0, LIST = 1, YEAR = 2, GOAL = 3, DAILY = 4;
    static final String TAP = "com.atharlabs.hadafi.WIDGET_TAP";
    static final String PREV = "com.atharlabs.hadafi.WIDGET_PREV", NEXT = "com.atharlabs.hadafi.WIDGET_NEXT";
    static final int MAX_BACK = 6;

    private HadafiWidgets() {}

    static void save(Context c, String data) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("data", data).apply();
        updateAll(c);
    }

    static void updateAll(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        update(c, m, m.getAppWidgetIds(new ComponentName(c, WidgetToday.class)), TODAY);
        update(c, m, m.getAppWidgetIds(new ComponentName(c, WidgetList.class)), LIST);
        update(c, m, m.getAppWidgetIds(new ComponentName(c, WidgetYear.class)), YEAR);
        update(c, m, m.getAppWidgetIds(new ComponentName(c, WidgetGoal.class)), GOAL);
        updateDaily(c, m, m.getAppWidgetIds(new ComponentName(c, WidgetDaily.class)));
    }

    static void updateDaily(Context c, AppWidgetManager m, int[] ids) {
        if (ids == null || ids.length == 0) return;
        for (int id : ids) {
            try {
                m.updateAppWidget(id, buildDaily(c, id));
            } catch (Exception e) {
                // keep the last good view
            }
        }
        try {
            m.notifyAppWidgetViewDataChanged(ids, R.id.w_list);
        } catch (Exception e) {
            // ignore
        }
    }

    // ---------- taps on the widget, waiting for the app to pick them up ----------
    static JSONArray pend(Context c) {
        try {
            String s = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("pend", null);
            return s == null ? new JSONArray() : new JSONArray(s);
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    static synchronized void addPend(Context c, String d, String gid, double v) {
        JSONArray a = pend(c), out = new JSONArray();
        try {
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o == null) continue;
                if (d.equals(o.optString("d")) && gid.equals(o.optString("i"))) continue;
                out.put(o);
            }
            JSONObject o = new JSONObject();
            o.put("d", d);
            o.put("i", gid);
            o.put("v", v);
            out.put(o);
        } catch (Exception e) {
            // ignore
        }
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("pend", out.toString()).apply();
    }

    static synchronized JSONArray takePend(Context c) {
        JSONArray a = pend(c);
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("pend").apply();
        return a;
    }

    /** Today's raw value for one goal: a tap on the widget wins, then what the app saved today. */
    static double raw(Context c, JSONObject g, String tk, boolean fresh) {
        String gid = g.optString("i", "");
        double r = fresh ? g.optDouble("r", 0) : 0;
        return rawWith(c, g, tk, gid, r);
    }

    /** A goal's raw value on any day: from the history the app saved, then a widget tap, then the step sensor. */
    static double rawOn(Context c, JSONObject d, JSONObject g, String dk) {
        double r = 0;
        JSONArray h = g.optJSONArray("h");
        long idx = dayNum(d.optString("d", "")) - dayNum(dk);
        if (h != null && idx >= 0 && idx < h.length()) r = h.optDouble((int) idx, 0);
        else if (idx == 0) r = g.optDouble("r", 0);
        return rawWith(c, g, dk, g.optString("i", ""), r);
    }

    static double rawWith(Context c, JSONObject g, String tk, String gid, double r) {
        if (!gid.isEmpty()) {
            JSONArray a = pend(c);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.optJSONObject(i);
                if (o != null && tk.equals(o.optString("d")) && gid.equals(o.optString("i"))) r = o.optDouble("v", r);
            }
        }
        if ("s".equals(g.optString("f"))) r = Math.max(r, tk.equals(today()) ? StepStore.todaySteps(c) : StepStore.days(c).optLong(tk, 0));
        return r;
    }

    static double xOf(String f, double r, double t) {
        if ("d".equals(f) || "w".equals(f) || "m".equals(f)) return r > 0 ? 1 : 0;
        if ("p".equals(f)) return Integer.bitCount((int) r) / 5.0;
        return t > 0 ? Math.min(r / t, 1) : 0;
    }

    static String steps(double v) {
        return String.format(Locale.US, "%,d", Math.round(v));
    }

    /** Weekly and monthly goals show on a day only when they are still due that day, or were done that day. */
    static boolean due(JSONObject d, JSONObject g, String dk) {
        String f = g.optString("f", "d");
        if (!"w".equals(f) && !"m".equals(f)) return true;
        long idx = dayNum(d.optString("d", "")) - dayNum(dk);
        if (idx < 0) return true;
        JSONArray u = g.optJSONArray("u");
        return u != null && idx < u.length() && u.optInt((int) idx, 0) == 1;
    }

    static class Row {
        String i, n, f, prog, day;
        double r, t, x;
        int col;
    }

    static String dayKey(int off) {
        Calendar k = Calendar.getInstance();
        k.add(Calendar.DAY_OF_MONTH, -off);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(k.getTime());
    }

    /** How many days back this widget is showing; it goes back to today on a new day. */
    static int offset(Context c, int id) {
        String s = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("off" + id, "");
        int bar = s.indexOf('|');
        if (bar < 0 || !today().equals(s.substring(0, bar))) return 0;
        try {
            return Math.max(0, Math.min(MAX_BACK, Integer.parseInt(s.substring(bar + 1))));
        } catch (Exception e) {
            return 0;
        }
    }

    static void shift(Context c, int id, int by) {
        int o = Math.max(0, Math.min(MAX_BACK, offset(c, id) + by));
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("off" + id, today() + "|" + o).apply();
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m != null) updateDaily(c, m, new int[] { id });
    }

    static int parseCol(String s) {
        try {
            return android.graphics.Color.parseColor(s);
        } catch (Exception e) {
            return 0xFF4FBF8F;
        }
    }

    static List<Row> rows(Context c) {
        return rows(c, 0);
    }

    /** The daily goals of one day, off days before today, in the app's order. */
    static List<Row> rows(Context c, int off) {
        List<Row> out = new ArrayList<>();
        JSONObject d = data(c);
        JSONArray gs = d != null ? d.optJSONArray("g") : null;
        if (gs == null) return out;
        String tk = dayKey(off);
        Calendar dc = Calendar.getInstance();
        dc.add(Calendar.DAY_OF_MONTH, -off);
        int dow = dc.get(Calendar.DAY_OF_WEEK) - 1;
        boolean en = d.optInt("en", 0) == 1;
        for (int k = 0; k < gs.length(); k++) {
            JSONObject g = gs.optJSONObject(k);
            if (g == null || !g.has("i")) continue;
            if ((g.optInt("m", 127) & (1 << dow)) == 0) continue;
            if (!due(d, g, tk)) continue;
            String gc = g.optString("c", "");
            if (!gc.isEmpty() && gc.compareTo(tk) > 0) continue;
            Row w = new Row();
            w.day = tk;
            w.col = parseCol(g.optString("k", "#4fbf8f"));
            w.i = g.optString("i");
            w.n = g.optString("n", "");
            w.f = g.optString("f", "d");
            w.t = g.optDouble("t", 1);
            w.r = rawOn(c, d, g, tk);
            w.x = xOf(w.f, w.r, w.t);
            if ("d".equals(w.f) || "w".equals(w.f) || "m".equals(w.f)) w.prog = g.optString("a", "");
            else if ("p".equals(w.f)) w.prog = Integer.bitCount((int) w.r) + "/5";
            else if ("s".equals(w.f)) w.prog = steps(w.r) + "/" + steps(w.t);
            else w.prog = num(w.r) + "/" + num(w.t);
            out.add(w);
        }
        return out;
    }

    /** A tap on a goal's circle: tick or untick, add one to a count, or mark the next prayer. */
    static void tap(Context c, String gid) {
        tap(c, gid, today());
    }

    static void tap(Context c, String gid, String dk) {
        if (gid == null) return;
        if (dk == null || dk.isEmpty()) dk = today();
        int off = (int) (dayNum(today()) - dayNum(dk));
        if (off < 0 || off > MAX_BACK) return;
        for (Row w : rows(c, off)) {
            if (!gid.equals(w.i)) continue;
            double v;
            if ("d".equals(w.f) || "w".equals(w.f) || "m".equals(w.f)) v = w.r > 0 ? 0 : 1;
            else if ("c".equals(w.f) || "q".equals(w.f)) v = w.r + 1;
            else if ("p".equals(w.f)) {
                int b = (int) w.r;
                if (b >= 31) return;
                int bit = 0;
                while (bit < 5 && (b & (1 << bit)) != 0) bit++;
                v = b | (1 << bit);
            } else return;
            addPend(c, dk, gid, v);
            updateAll(c);
            return;
        }
    }

    static RemoteViews buildDaily(Context c, int id) {
        JSONObject d = data(c);
        boolean en = d != null ? d.optInt("en", 0) == 1 : !"ar".equals(Locale.getDefault().getLanguage());
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_daily);
        Intent it = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (it == null) it = new Intent(c, MainActivity.class);
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent open = PendingIntent.getActivity(c, 2000 + id, it,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.w_head, open);
        rv.setOnClickPendingIntent(R.id.w_empty, open);

        int off = offset(c, id);
        List<Row> rs = rows(c, off);
        int n = 0;
        for (Row w : rs) if (w.x >= 0.999) n++;
        rv.setTextViewText(R.id.w_title, dayLabel(off, en));
        boolean rtl = !en;
        rv.setImageViewResource(R.id.w_prev, rtl ? R.drawable.w_chev_r : R.drawable.w_chev_l);
        rv.setImageViewResource(R.id.w_next, rtl ? R.drawable.w_chev_l : R.drawable.w_chev_r);
        rv.setInt(R.id.w_prev, "setImageAlpha", off >= MAX_BACK ? 70 : 255);
        rv.setInt(R.id.w_next, "setImageAlpha", off <= 0 ? 70 : 255);
        rv.setOnClickPendingIntent(R.id.w_prev, PendingIntent.getBroadcast(c, 4000 + id,
                new Intent(c, WidgetDaily.class).setAction(PREV).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        rv.setOnClickPendingIntent(R.id.w_next, PendingIntent.getBroadcast(c, 5000 + id,
                new Intent(c, WidgetDaily.class).setAction(NEXT).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        rv.setTextViewText(R.id.w_sub, rs.isEmpty() ? "" : n + "/" + rs.size());
        rv.setTextViewText(R.id.w_empty, d == null ? (en ? "Open Hadafi" : "افتح هدفي") : (en ? "No daily goals on this day" : "لا أهداف يومية في هذا اليوم"));

        Intent svc = new Intent(c, DailyService.class);
        svc.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        svc.setData(android.net.Uri.parse("hadafi://daily/" + id + "/" + off));
        rv.setRemoteAdapter(R.id.w_list, svc);
        rv.setEmptyView(R.id.w_list, R.id.w_empty);

        Intent tp = new Intent(c, WidgetInput.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        int fl = PendingIntent.FLAG_UPDATE_CURRENT | (android.os.Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
        rv.setPendingIntentTemplate(R.id.w_list, PendingIntent.getActivity(c, 3000 + id, tp, fl));
        return rv;
    }

    static String dayLabel(int off, boolean en) {
        if (off == 0) return en ? "Today" : "اليوم";
        if (off == 1) return en ? "Yesterday" : "أمس";
        Calendar k = Calendar.getInstance();
        k.add(Calendar.DAY_OF_MONTH, -off);
        String[] ar = { "الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت" };
        String[] eg = { "Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat" };
        int w = k.get(Calendar.DAY_OF_WEEK) - 1;
        String dm = k.get(Calendar.DAY_OF_MONTH) + "/" + (k.get(Calendar.MONTH) + 1);
        return (en ? eg[w] : ar[w]) + " " + dm;
    }

    static void update(Context c, AppWidgetManager m, int[] ids, int kind) {
        if (ids == null || ids.length == 0) return;
        for (int id : ids) {
            try {
                m.updateAppWidget(id, kind == GOAL ? buildGoal(c, id) : build(c, kind));
            } catch (Exception e) {
                // keep the last good view
            }
        }
    }

    // ---------- data ----------
    static JSONObject data(Context c) {
        try {
            String s = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("data", null);
            return s == null ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    /** Day number for a yyyy-MM-dd key, so two keys can be subtracted. */
    static long dayNum(String k) {
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            Date d = f.parse(k);
            return d == null ? Long.MIN_VALUE : d.getTime() / 86400000L;
        } catch (Exception e) {
            return Long.MIN_VALUE;
        }
    }

    static String arDays(long k) {
        if (k == 1) return "يوم واحد";
        if (k == 2) return "يومين";
        if (k >= 3 && k <= 10) return k + " أيام";
        return k + " يومًا";
    }

    static String enDays(long k) {
        return k + (k == 1 ? " day" : " days");
    }

    // ---------- colours and ring ----------
    static final double[] STOPS = {0, .35, .6, .85, 1};
    static final int[] COLS = {0xFFE5533D, 0xFFF08A2C, 0xFFEAB43F, 0xFF9AD35A, 0xFF3ECF7A};

    /** Same colour scale as the app: red-orange at the start, gold in the middle, green at 100%. */
    static int color(double v) {
        if (v <= 0) return COLS[0];
        for (int i = 1; i < STOPS.length; i++) {
            if (v <= STOPS[i]) {
                double f = (v - STOPS[i - 1]) / (STOPS[i] - STOPS[i - 1]);
                int a = COLS[i - 1], b = COLS[i];
                int r = (int) Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * f);
                int g = (int) Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * f);
                int bl = (int) Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f);
                return Color.rgb(r, g, bl);
            }
        }
        return COLS[COLS.length - 1];
    }

    static Bitmap ring(Context c, double p) {
        return ring(c, p, null);
    }

    static Bitmap ring(Context c, double p, String sub) {
        float dp = c.getResources().getDisplayMetrics().density;
        int s = Math.max(64, Math.round(92 * dp));
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        float w = 9 * dp, r = s / 2f - w / 2f - dp;
        RectF o = new RectF(s / 2f - r, s / 2f - r, s / 2f + r, s / 2f + r);
        Paint pa = new Paint(Paint.ANTI_ALIAS_FLAG);
        pa.setStyle(Paint.Style.STROKE);
        pa.setStrokeWidth(w);
        pa.setColor(0x2EFFFFFF);
        cv.drawArc(o, 0, 360, false, pa);
        double v = p < 0 ? 0 : Math.min(1, p);
        if (v > 0) {
            pa.setStrokeCap(Paint.Cap.ROUND);
            pa.setColor(color(v));
            cv.drawArc(o, -90, (float) Math.max(2, 360 * v), false, pa);
        }
        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);
        tp.setColor(Color.WHITE);
        tp.setTextAlign(Paint.Align.CENTER);
        tp.setTypeface(Typeface.DEFAULT_BOLD);
        tp.setTextSize(23 * dp);
        String txt = p < 0 ? "—" : Math.round(v * 100) + "%";
        Paint.FontMetrics fm = tp.getFontMetrics();
        if (sub == null || sub.isEmpty()) {
            cv.drawText(txt, s / 2f, s / 2f - (fm.ascent + fm.descent) / 2f, tp);
            return b;
        }
        tp.setTextSize(21 * dp);
        fm = tp.getFontMetrics();
        cv.drawText(txt, s / 2f, s / 2f - 3 * dp, tp);
        Paint sp = new Paint(Paint.ANTI_ALIAS_FLAG);
        sp.setColor(0xCCFFFFFF);
        sp.setTextAlign(Paint.Align.CENTER);
        sp.setTextSize(12 * dp);
        float maxW = 2 * r - 2 * w;
        while (sp.measureText(sub) > maxW && sp.getTextSize() > 7 * dp) sp.setTextSize(sp.getTextSize() - dp);
        cv.drawText(sub, s / 2f, s / 2f + 13 * dp, sp);
        return b;
    }

    // ---------- views ----------
    static RemoteViews build(Context c, int kind) {
        JSONObject d = data(c);
        boolean en = d != null ? d.optInt("en", 0) == 1 : !"ar".equals(Locale.getDefault().getLanguage());
        String tk = today();
        boolean fresh = d != null && tk.equals(d.optString("d", ""));

        int layout = kind == LIST ? R.layout.widget_list : kind == YEAR ? R.layout.widget_year : R.layout.widget_today;
        RemoteViews rv = new RemoteViews(c.getPackageName(), layout);

        Intent it = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (it == null) it = new Intent(c, MainActivity.class);
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(c, 100 + kind, it,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.w_root, pi);

        if (kind == YEAR) {
            fillYear(c, rv, d, en, tk);
            return rv;
        }

        // Today's daily goals. If the app has not been opened today, nothing is ticked yet.
        int dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1; // 0 = Sunday, like the app
        int t = 0, n = 0;
        double sum = 0;
        List<String> left = new ArrayList<>();
        JSONArray gs = d != null ? d.optJSONArray("g") : null;
        if (gs != null) {
            for (int i = 0; i < gs.length(); i++) {
                JSONObject g = gs.optJSONObject(i);
                if (g == null) continue;
                if ((g.optInt("m", 127) & (1 << dow)) == 0) continue;
                if (!due(d, g, tk)) continue;
                double x = g.has("i") ? xOf(g.optString("f", "d"), raw(c, g, tk, fresh), g.optDouble("t", 1)) : (fresh ? g.optDouble("x", 0) : 0);
                t++;
                sum += x;
                if (x >= 0.999) n++;
                else left.add(g.optString("n", ""));
            }
        }
        double p = t > 0 ? (double) n / t : -1;
        rv.setImageViewBitmap(R.id.w_ring, ring(c, p));

        String count;
        if (d == null) count = en ? "Open Hadafi" : "افتح هدفي";
        else if (t == 0) count = en ? "No goals today" : "لا أهداف اليوم";
        else count = en ? n + " of " + t + " done" : n + " من " + t + " مكتملة";

        if (kind == TODAY) {
            rv.setTextViewText(R.id.w_l1, count);
            return rv;
        }

        // LIST
        rv.setTextViewText(R.id.w_title, en ? "Today's goals" : "أهداف اليوم");
        rv.setTextViewText(R.id.w_sub, count);
        int[] rows = {R.id.w_g1, R.id.w_g2, R.id.w_g3};
        String[] txt = new String[3];
        if (t > 0 && left.isEmpty()) {
            txt[0] = en ? "Well done, all of today's goals are done" : "أحسنت، أنجزت كل أهداف اليوم";
        } else if (d == null) {
            txt[0] = en ? "Tap to start" : "اضغط للبدء";
        } else {
            int show = left.size() > 3 ? 2 : left.size();
            for (int i = 0; i < show; i++) txt[i] = "○  " + left.get(i);
            if (left.size() > 3) {
                int more = left.size() - 2;
                txt[2] = en ? "+ " + more + " more" : "+ " + more + " أخرى";
            }
        }
        for (int i = 0; i < 3; i++) {
            if (txt[i] == null) {
                rv.setViewVisibility(rows[i], View.GONE);
            } else {
                rv.setViewVisibility(rows[i], View.VISIBLE);
                rv.setTextViewText(rows[i], txt[i]);
            }
        }
        return rv;
    }

    static void fillYear(Context c, RemoteViews rv, JSONObject d, boolean en, String tk) {
        double yp = d != null ? d.optDouble("yp", -1) : -1;
        if (Double.isNaN(yp)) yp = -1;
        rv.setImageViewBitmap(R.id.w_ring, ring(c, yp));
        int y = d != null ? d.optInt("y", 0) : 0;
        String l1 = y > 0 ? (en ? "Year " + y : "عام " + y) : (en ? "Your year" : "عامك");
        String l2 = "", l3 = "";
        long td = dayNum(tk);
        if (d != null) {
            long ys = dayNum(d.optString("ys", "")), ye = dayNum(d.optString("ye", ""));
            if (ys != Long.MIN_VALUE && ye != Long.MIN_VALUE) {
                if (td < ys) {
                    long k = ys - td;
                    l2 = en ? "Starts in " + enDays(k) : "يبدأ بعد " + arDays(k);
                } else if (td < ye) {
                    long k = td - ys + 1;
                    l2 = en ? "Day " + k + " of " + (ye - ys) : "اليوم " + k + " من " + (ye - ys);
                }
            }
            String rs = d.optString("rs", "");
            long r0 = dayNum(rs);
            int rl = d.optInt("rl", 30);
            if (r0 != Long.MIN_VALUE) {
                if (td >= r0 && td < r0 + rl) {
                    long k = td - r0 + 1;
                    l3 = en ? "Ramadan · day " + k : "رمضان · اليوم " + k;
                } else if (td < r0) {
                    long k = r0 - td;
                    l3 = en ? "Ramadan in about " + enDays(k) : "رمضان بعد " + arDays(k) + " تقريبًا";
                }
            }
        } else {
            l2 = en ? "Open Hadafi" : "افتح هدفي";
        }
        rv.setTextViewText(R.id.w_l1, l1);
        rv.setTextViewText(R.id.w_l2, l2);
        rv.setViewVisibility(R.id.w_l2, l2.isEmpty() ? View.GONE : View.VISIBLE);
        rv.setTextViewText(R.id.w_l3, l3);
        rv.setViewVisibility(R.id.w_l3, l3.isEmpty() ? View.GONE : View.VISIBLE);
    }

    // ---------- one goal (1x1) ----------
    static String goalKey(int id) {
        return "goal_" + id;
    }

    static void setGoal(Context c, int id, String goalId) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(goalKey(id), goalId).apply();
    }

    static void forget(Context c, int[] ids) {
        android.content.SharedPreferences.Editor e = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        for (int id : ids) e.remove(goalKey(id));
        e.apply();
    }

    static JSONObject findGoal(JSONObject d, String gid) {
        JSONArray al = d != null ? d.optJSONArray("al") : null;
        if (al == null || gid == null) return null;
        for (int i = 0; i < al.length(); i++) {
            JSONObject g = al.optJSONObject(i);
            if (g != null && gid.equals(g.optString("i"))) return g;
        }
        return null;
    }

    static String num(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.005) return String.valueOf((long) Math.rint(v));
        return String.format(Locale.US, "%.1f", v);
    }

    static RemoteViews buildGoal(Context c, int id) {
        JSONObject d = data(c);
        boolean en = d != null ? d.optInt("en", 0) == 1 : !"ar".equals(Locale.getDefault().getLanguage());
        RemoteViews rv = new RemoteViews(c.getPackageName(), R.layout.widget_goal);
        Intent it = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
        if (it == null) it = new Intent(c, MainActivity.class);
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent pi = PendingIntent.getActivity(c, 1000 + id, it,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        rv.setOnClickPendingIntent(R.id.w_root, pi);

        String gid = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(goalKey(id), null);
        JSONObject g = findGoal(d, gid);
        if (g == null) {
            rv.setImageViewBitmap(R.id.w_ring, ring(c, -1));
            rv.setTextViewText(R.id.w_l1, d == null ? (en ? "Open Hadafi" : "افتح هدفي") : (en ? "Pick a goal" : "اختر هدفًا"));
            return rv;
        }
        String tk = today();
        boolean stale = dayNum(tk) > dayNum(g.optString("e", tk));
        double p = stale ? 0 : g.optDouble("p", 0);
        double cnt = stale ? 0 : g.optDouble("c", 0);
        double t = g.optDouble("t", 1);
        String f = g.optString("f", "");
        if (g.has("r") && "dcpqs".contains(f) && f.length() == 1) {
            double r = raw(c, g, tk, !stale);
            p = xOf(f, r, t);
            cnt = "p".equals(f) ? Integer.bitCount((int) r) : r;
        }
        String sub;
        if ("s".equals(f) && !(g.optInt("o", 0) == 1 && !stale)) {
            sub = steps(cnt);
        } else if (g.optInt("o", 0) == 1 && !stale) {
            p = -1;
            sub = en ? "Rest day" : "راحة اليوم";
        } else if (g.optInt("dl", 0) == 1) {
            sub = p >= 0.999 ? "✓" : "";
        } else {
            sub = num(Math.min(cnt, 999999)) + "/" + num(t);
        }
        rv.setImageViewBitmap(R.id.w_ring, ring(c, p, sub));
        rv.setTextViewText(R.id.w_l1, g.optString("n", ""));
        return rv;
    }
}
