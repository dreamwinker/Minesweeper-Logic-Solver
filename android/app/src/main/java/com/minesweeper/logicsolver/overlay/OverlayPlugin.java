package com.minesweeper.logicsolver.overlay;

import android.content.Intent;
import android.content.Context;
import android.net.Uri;
import android.widget.Toast;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

@CapacitorPlugin(name = "MineOverlay")
public final class OverlayPlugin extends Plugin {
    static final String REPOSITORY="https://github.com/dreamwinker/Minesweeper-Logic-Solver";
    static boolean openRepository(Context context) {
        try {
            context.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(REPOSITORY)));
            return true;
        } catch (RuntimeException e) {
            Toast.makeText(context,"无法打开项目地址",Toast.LENGTH_SHORT).show(); return false;
        }
    }
    @PluginMethod public void open(PluginCall call) {
        getActivity().startActivity(new Intent(getActivity(), HelperActivity.class));
        call.resolve();
    }
    @PluginMethod public void openRepository(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            if (openRepository(getActivity())) call.resolve(); else call.reject("无法打开项目地址");
        });
    }
}
