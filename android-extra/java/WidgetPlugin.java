package com.atharlabs.hadafi;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Receives a small summary from the app and refreshes the home-screen widgets. */
@CapacitorPlugin(name = "HadafiWidget")
public class WidgetPlugin extends Plugin {
    @PluginMethod
    public void update(PluginCall call) {
        String data = call.getString("data");
        if (data != null) {
            HadafiWidgets.save(getContext(), data);
        }
        call.resolve();
    }

    /** Hands the app the taps made on the 2x2 widget since it last looked, and forgets them. */
    @PluginMethod
    public void pending(PluginCall call) {
        com.getcapacitor.JSObject r = new com.getcapacitor.JSObject();
        try {
            r.put("items", new com.getcapacitor.JSArray(HadafiWidgets.takePend(getContext()).toString()));
        } catch (Exception e) {
            r.put("items", new com.getcapacitor.JSArray());
        }
        call.resolve(r);
    }
}
