package com.atharlabs.hadafi;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(WidgetPlugin.class);
        registerPlugin(StepsPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
