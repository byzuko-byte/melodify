package com.melodify.musicapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;

import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/**
 * web -> native: arka plan çalma servisini başlat/güncelle/durdur
 * native -> web: bildirim ve kilit ekranı düğmeleri ("control" event)
 */
@CapacitorPlugin(name = "BackgroundAudio")
public class BackgroundAudioPlugin extends Plugin {

    private BroadcastReceiver controlReceiver;

    @Override
    public void load() {
        controlReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                String action = intent.getStringExtra(MelodifyPlaybackService.EXTRA_ACTION);
                if (action == null) return;
                JSObject payload = new JSObject();
                payload.put("action", action);
                notifyListeners("control", payload);
            }
        };
        IntentFilter filter = new IntentFilter(MelodifyPlaybackService.ACTION_CONTROL);
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                getContext().registerReceiver(controlReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            } else {
                getContext().registerReceiver(controlReceiver, filter);
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void handleOnDestroy() {
        if (controlReceiver != null) {
            try {
                getContext().unregisterReceiver(controlReceiver);
            } catch (Exception ignored) {
            }
            controlReceiver = null;
        }
        super.handleOnDestroy();
    }

    @PluginMethod
    public void start(PluginCall call) {
        dispatch(MelodifyPlaybackService.ACTION_START, call, true);
        call.resolve();
    }

    @PluginMethod
    public void update(PluginCall call) {
        dispatch(MelodifyPlaybackService.ACTION_UPDATE, call, null);
        call.resolve();
    }

    @PluginMethod
    public void stop(PluginCall call) {
        Intent intent = new Intent(getContext(), MelodifyPlaybackService.class);
        intent.setAction(MelodifyPlaybackService.ACTION_STOP);
        try {
            getContext().startService(intent);
        } catch (Exception ignored) {
        }
        call.resolve();
    }

    private void dispatch(String action, PluginCall call, Boolean defaultPlaying) {
        Intent intent = new Intent(getContext(), MelodifyPlaybackService.class);
        intent.setAction(action);
        String title = call.getString("title");
        String artist = call.getString("artist");
        String art = call.getString("art");
        Boolean playing = call.getBoolean("playing", defaultPlaying);
        if (title != null) intent.putExtra(MelodifyPlaybackService.EXTRA_TITLE, title);
        if (artist != null) intent.putExtra(MelodifyPlaybackService.EXTRA_ARTIST, artist);
        if (art != null) intent.putExtra(MelodifyPlaybackService.EXTRA_ART, art);
        if (playing != null) intent.putExtra(MelodifyPlaybackService.EXTRA_PLAYING, playing.booleanValue());

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                getContext().startForegroundService(intent);
            } else {
                getContext().startService(intent);
            }
        } catch (Exception ignored) {
        }
    }
}
