package com.atharlabs.hadafi;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import org.json.JSONObject;

/**
 * Counts steps per day from the phone's step counter, which only gives a running total
 * since the phone was last switched on. Each reading adds what is new to today's total.
 * Everything stays on the phone.
 */
public final class StepStore {
    static final String PREFS = "hadafi_steps";
    static final String TICK = "com.atharlabs.hadafi.STEPS_TICK";

    private StepStore() {}

    interface Done {
        void run(boolean ok);
    }

    static boolean available(Context c) {
        SensorManager sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        return sm != null && sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null;
    }

    static boolean granted(Context c) {
        if (Build.VERSION.SDK_INT < 29) return true;
        return c.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED;
    }

    static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    static int bootCount(Context c) {
        try {
            return Settings.Global.getInt(c.getContentResolver(), Settings.Global.BOOT_COUNT);
        } catch (Exception e) {
            return -1;
        }
    }

    static JSONObject days(Context c) {
        try {
            String s = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("days", null);
            return s == null ? new JSONObject() : new JSONObject(s);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static long todaySteps(Context c) {
        return days(c).optLong(today(), 0);
    }

    /** Adds the steps taken since the last reading to today's total. */
    static synchronized void record(Context c, float counter) {
        SharedPreferences p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        float last = p.getFloat("last", -1f);
        int boot = bootCount(c), lastBoot = p.getInt("boot", -2);
        long elapsed = SystemClock.elapsedRealtime();
        long lastElapsed = p.getLong("el", -1);
        boolean rebooted = (boot >= 0 && lastBoot >= 0 && boot != lastBoot) || (lastElapsed >= 0 && elapsed < lastElapsed);
        float delta;
        if (last < 0) delta = 0; // first reading: only start counting from now
        else if (rebooted || counter < last) delta = counter; // the phone restarted, so the counter started again from zero
        else delta = counter - last;
        if (delta < 0 || delta > 100000) delta = 0;
        JSONObject d = days(c);
        String k = today();
        try {
            d.put(k, d.optLong(k, 0) + Math.round(delta));
            // keep about two months
            Calendar cut = Calendar.getInstance();
            cut.add(Calendar.DAY_OF_YEAR, -62);
            String ck = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cut.getTime());
            List<String> old = new ArrayList<>();
            Iterator<String> it = d.keys();
            while (it.hasNext()) {
                String x = it.next();
                if (x.compareTo(ck) < 0) old.add(x);
            }
            for (String x : old) d.remove(x);
        } catch (Exception e) {
            // ignore
        }
        p.edit().putFloat("last", counter).putInt("boot", boot).putLong("el", elapsed).putString("days", d.toString()).apply();
    }

    /** Reads the step counter once, saves the new steps and calls back. Gives up after a few seconds. */
    static void read(Context c, Done done) {
        final Context ac = c.getApplicationContext();
        if (!available(ac) || !granted(ac)) {
            done.run(false);
            return;
        }
        final SensorManager sm = (SensorManager) ac.getSystemService(Context.SENSOR_SERVICE);
        final Sensor s = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER);
        final Handler h = new Handler(Looper.getMainLooper());
        final boolean[] fin = {false};
        final SensorEventListener[] ref = new SensorEventListener[1];
        final Runnable timeout = () -> {
            if (fin[0]) return;
            fin[0] = true;
            try { sm.unregisterListener(ref[0]); } catch (Exception e) { /* ignore */ }
            done.run(false);
        };
        ref[0] = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent e) {
                if (fin[0]) return;
                fin[0] = true;
                h.removeCallbacks(timeout);
                try { sm.unregisterListener(this); } catch (Exception x) { /* ignore */ }
                try { record(ac, e.values[0]); } catch (Exception x) { /* ignore */ }
                done.run(true);
            }

            @Override
            public void onAccuracyChanged(Sensor sensor, int accuracy) {}
        };
        try {
            boolean ok = sm.registerListener(ref[0], s, SensorManager.SENSOR_DELAY_NORMAL, 0, h);
            if (!ok) {
                fin[0] = true;
                done.run(false);
                return;
            }
        } catch (Exception e) {
            fin[0] = true;
            done.run(false);
            return;
        }
        h.postDelayed(timeout, 5000);
    }

    /** Reads the counter about every half hour, so steps land on the right day even when the app is closed. */
    static void schedule(Context c) {
        if (!available(c) || !granted(c)) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, StepsReceiver.class).setAction(TICK);
        PendingIntent pi = PendingIntent.getBroadcast(c, 4242, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setInexactRepeating(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 15 * 60 * 1000L,
                AlarmManager.INTERVAL_HALF_HOUR, pi);
    }
}
