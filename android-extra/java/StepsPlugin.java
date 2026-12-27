package com.atharlabs.hadafi;

import android.Manifest;
import android.os.Build;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.util.Iterator;
import org.json.JSONObject;

/** Lets the app read today's steps from the phone's step counter. */
@CapacitorPlugin(name = "HadafiSteps", permissions = { @Permission(strings = { Manifest.permission.ACTIVITY_RECOGNITION }, alias = "act") })
public class StepsPlugin extends Plugin {

    private JSObject status() {
        JSObject r = new JSObject();
        r.put("available", StepStore.available(getContext()));
        r.put("granted", StepStore.granted(getContext()));
        return r;
    }

    @PluginMethod
    public void status(PluginCall call) {
        call.resolve(status());
    }

    @PluginMethod
    public void request(PluginCall call) {
        if (!StepStore.available(getContext()) || Build.VERSION.SDK_INT < 29 || getPermissionState("act") == PermissionState.GRANTED) {
            StepStore.schedule(getContext());
            call.resolve(status());
            return;
        }
        requestPermissionForAlias("act", call, "actDone");
    }

    @PermissionCallback
    private void actDone(PluginCall call) {
        StepStore.schedule(getContext());
        call.resolve(status());
    }

    @PluginMethod
    public void read(PluginCall call) {
        StepStore.read(getContext(), ok -> {
            JSObject r = status();
            r.put("ok", ok);
            JSObject days = new JSObject();
            JSONObject d = StepStore.days(getContext());
            Iterator<String> it = d.keys();
            while (it.hasNext()) {
                String k = it.next();
                days.put(k, d.optLong(k, 0));
            }
            r.put("days", days);
            r.put("today", StepStore.today());
            if (ok) StepStore.schedule(getContext());
            call.resolve(r);
        });
    }
}
