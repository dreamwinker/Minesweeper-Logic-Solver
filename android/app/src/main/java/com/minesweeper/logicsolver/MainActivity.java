package com.minesweeper.logicsolver;

import com.getcapacitor.BridgeActivity;
import android.os.Bundle;
import com.minesweeper.logicsolver.overlay.OverlayPlugin;

public class MainActivity extends BridgeActivity {
    @Override public void onCreate(Bundle savedInstanceState) {
        registerPlugin(OverlayPlugin.class);
        super.onCreate(savedInstanceState);
    }
}
