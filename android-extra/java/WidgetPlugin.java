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
}
