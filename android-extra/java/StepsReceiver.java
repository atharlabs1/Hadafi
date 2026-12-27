package com.atharlabs.hadafi;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Wakes about every half hour (and after a restart) to save new steps and refresh the widgets. */
public class StepsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        final Context c = context.getApplicationContext();
        String a = intent != null ? intent.getAction() : null;
        if (Intent.ACTION_BOOT_COMPLETED.equals(a) || "android.intent.action.MY_PACKAGE_REPLACED".equals(a)) {
            StepStore.schedule(c);
        }
        final PendingResult pr = goAsync();
        try {
            StepStore.read(c, ok -> {
                try { HadafiWidgets.updateAll(c); } catch (Exception e) { /* ignore */ }
                pr.finish();
            });
        } catch (Exception e) {
            pr.finish();
        }
    }
}
