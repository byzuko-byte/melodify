package com.melodify.musicapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;
import android.support.v4.media.MediaMetadataCompat;
import android.support.v4.media.session.MediaSessionCompat;
import android.support.v4.media.session.PlaybackStateCompat;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

/**
 * Arka planda çalma servisi.
 *
 * WebView tek başına arka planda tutulmaz: uygulama arka plana geçtiğinde
 * Chromium sesi askıya alabilir ya da süreç öldürülebilir. Foreground servis
 * (mediaPlayback) süreci canlı tutar, MediaSession kilit ekranı/kulaklık
 * kontrollerini web tarafına taşır.
 */
public class MelodifyPlaybackService extends Service {

    public static final String ACTION_START = "com.melodify.musicapp.PLAYBACK_START";
    public static final String ACTION_UPDATE = "com.melodify.musicapp.PLAYBACK_UPDATE";
    public static final String ACTION_STOP = "com.melodify.musicapp.PLAYBACK_STOP";
    public static final String ACTION_CONTROL = "com.melodify.musicapp.PLAYBACK_CONTROL";

    public static final String EXTRA_TITLE = "title";
    public static final String EXTRA_ARTIST = "artist";
    public static final String EXTRA_ART = "art";
    public static final String EXTRA_PLAYING = "playing";
    public static final String EXTRA_ACTION = "action";

    private static final String CHANNEL_ID = "melodify_playback";
    private static final int NOTIFICATION_ID = 4242;

    private MediaSessionCompat session;
    private PowerManager.WakeLock wakeLock;

    private String title = "Melodify";
    private String artist = "Telifsiz müzik akışı";
    private String artUrl = "";
    private boolean playing = true;
    private Bitmap artBitmap;

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createChannel();

        session = new MediaSessionCompat(this, "Melodify");
        session.setFlags(MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS
                | MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setCallback(new MediaSessionCompat.Callback() {
            @Override
            public void onPlay() {
                playing = true;
                pushControl("play");
                updateNotification();
            }

            @Override
            public void onPause() {
                playing = false;
                pushControl("pause");
                updateNotification();
            }

            @Override
            public void onSkipToNext() {
                pushControl("next");
            }

            @Override
            public void onSkipToPrevious() {
                pushControl("prev");
            }

            @Override
            public void onStop() {
                playing = false;
                pushControl("pause");
                updateNotification();
            }
        });
        session.setActive(true);

        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        if (pm != null) {
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Melodify::playback");
            wakeLock.setReferenceCounted(false);
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            if (ACTION_STOP.equals(action)) {
                stopSelf();
                return START_NOT_STICKY;
            }
            if (ACTION_CONTROL.equals(action)) {
                String cmd = intent.getStringExtra(EXTRA_ACTION);
                if (cmd != null) pushControl(cmd);
                return START_STICKY;
            }

            String newTitle = intent.getStringExtra(EXTRA_TITLE);
            String newArtist = intent.getStringExtra(EXTRA_ARTIST);
            String newArt = intent.getStringExtra(EXTRA_ART);
            if (newTitle != null && !newTitle.isEmpty()) title = newTitle;
            if (newArtist != null && !newArtist.isEmpty()) artist = newArtist;
            if (newArt != null && !newArt.equals(artUrl)) {
                artUrl = newArt;
                artBitmap = null;
            }
            if (intent.hasExtra(EXTRA_PLAYING)) playing = intent.getBooleanExtra(EXTRA_PLAYING, true);
        }

        startInForeground();
        acquireWakeLock();
        updateSessionMetadata();
        updateNotification();
        loadArtwork();
        return START_STICKY;
    }

    private void startInForeground() {
        Notification notification = buildNotification();
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (Exception e) {
            // FGS başlatma kısıtı (API 31+ arka plandan başlatma) — sessizce geç
        }
    }

    private void acquireWakeLock() {
        if (wakeLock != null && playing && !wakeLock.isHeld()) {
            try {
                wakeLock.acquire(60 * 60 * 1000L);
            } catch (Exception ignored) {
            }
        } else if (wakeLock != null && !playing && wakeLock.isHeld()) {
            wakeLock.release();
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Çalma", NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Arka planda çalan müzik");
        channel.setShowBadge(false);
        channel.setSound(null, null);
        nm.createNotificationChannel(channel);
    }

    private PendingIntent intentFor(String action, int requestCode) {
        Intent intent = new Intent(this, MelodifyPlaybackService.class);
        intent.setAction(ACTION_CONTROL);
        intent.putExtra(EXTRA_ACTION, action);
        return PendingIntent.getService(this, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(this, 1, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_music)
                .setContentTitle(title)
                .setContentText(artist)
                .setContentIntent(contentIntent)
                .setOngoing(playing)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .addAction(android.R.drawable.ic_media_previous, "Önceki", intentFor("prev", 11))
                .addAction(playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play,
                        playing ? "Duraklat" : "Çal", intentFor(playing ? "pause" : "play", 12))
                .addAction(android.R.drawable.ic_media_next, "Sonraki", intentFor("next", 13));

        if (artBitmap != null) builder.setLargeIcon(artBitmap);

        androidx.media.app.NotificationCompat.MediaStyle style =
                new androidx.media.app.NotificationCompat.MediaStyle()
                        .setMediaSession(session.getSessionToken())
                        .setShowActionsInCompactView(0, 1, 2);
        builder.setStyle(style);
        return builder.build();
    }

    private void updateNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm == null) return;
        try {
            nm.notify(NOTIFICATION_ID, buildNotification());
        } catch (Exception ignored) {
        }
        acquireWakeLock();
        updateSessionMetadata();
    }

    private void updateSessionMetadata() {
        if (session == null) return;
        MediaMetadataCompat.Builder meta = new MediaMetadataCompat.Builder()
                .putString(MediaMetadataCompat.METADATA_KEY_TITLE, title)
                .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, artist);
        if (artBitmap != null) {
            meta.putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, artBitmap);
        }
        session.setMetadata(meta.build());

        PlaybackStateCompat.Builder state = new PlaybackStateCompat.Builder()
                .setActions(PlaybackStateCompat.ACTION_PLAY
                        | PlaybackStateCompat.ACTION_PAUSE
                        | PlaybackStateCompat.ACTION_PLAY_PAUSE
                        | PlaybackStateCompat.ACTION_SKIP_TO_NEXT
                        | PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
                        | PlaybackStateCompat.ACTION_STOP)
                .setState(playing ? PlaybackStateCompat.STATE_PLAYING : PlaybackStateCompat.STATE_PAUSED,
                        PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN, 1f);
        session.setPlaybackState(state.build());
    }

    /** Kilit ekranı / bildirim / kulaklık düğmesi -> web tarafına komut */
    private void pushControl(String action) {
        Intent intent = new Intent(ACTION_CONTROL);
        intent.setPackage(getPackageName());
        intent.putExtra(EXTRA_ACTION, action);
        sendBroadcast(intent);
    }

    private void loadArtwork() {
        if (artUrl == null || artUrl.isEmpty() || artBitmap != null) return;
        final String url = artUrl;
        new Thread(() -> {
            try {
                java.net.HttpURLConnection conn =
                        (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
                conn.setConnectTimeout(6000);
                conn.setReadTimeout(6000);
                conn.setInstanceFollowRedirects(true);
                java.io.InputStream in = conn.getInputStream();
                Bitmap bmp = BitmapFactory.decodeStream(in);
                in.close();
                if (bmp != null) {
                    artBitmap = bmp;
                    updateNotification();
                }
            } catch (Exception ignored) {
            }
        }).start();
    }

    @Override
    public void onTaskRemoved(Intent rootIntent) {
        stopSelf();
        super.onTaskRemoved(rootIntent);
    }

    @Override
    public void onDestroy() {
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        if (session != null) {
            session.setActive(false);
            session.release();
            session = null;
        }
        super.onDestroy();
    }
}
