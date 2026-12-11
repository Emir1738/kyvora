package com.docmind.kyvora;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

/**
 * Arama surerken uygulama arka plana alinsa bile calisan servis.
 *
 * Neden gerekli: Android, on-planda olmayan bir uygulamanin mikrofonuna ve ag
 * baglantisina erisimini kisitlar. Boyle bir servis olmadan karsi tarafin sesi
 * kesiliyor, kendi sesimiz de karsi tarafa gitmiyor.
 *
 * Bu servis:
 *  - uygulamayi "on planda calisiyor" saydirir (mikrofon + ag acik kalir),
 *  - kalici bir bildirim gosterir (arama oldugu belli olur),
 *  - ekran kapanirsa CPU'yu uyutmayan bir wake lock tutar.
 */
public class CallService extends Service {

    public static final String CHANNEL = "kyvora_call";
    public static final int NOTIF_ID = 4711;
    public static volatile boolean running = false;

    private PowerManager.WakeLock wake;

    /** Arama basladiginda cagrilir. */
    public static void start(Context c, String text) {
        try {
            Intent i = new Intent(c, CallService.class);
            i.putExtra("text", text == null ? "" : text);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception ignored) {}
    }

    /** Arama bitince cagrilir. */
    public static void stop(Context c) {
        try { c.stopService(new Intent(c, CallService.class)); } catch (Exception ignored) {}
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String text = intent != null && intent.hasExtra("text") ? intent.getStringExtra("text") : "";
        if (text == null || text.isEmpty()) text = "Kyvora";

        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL, "Calls", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("Ongoing voice call");
            ch.setShowBadge(false);
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }

        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int pf = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0;
        PendingIntent pi = PendingIntent.getActivity(this, 0, open, pf);

        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CHANNEL);
        else b = new Notification.Builder(this);

        b.setContentTitle(text)
                .setContentText("Call running in the background")
                .setSmallIcon(android.R.drawable.stat_sys_phone_call)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
                .setPriority(Notification.PRIORITY_LOW)
                .setCategory(Notification.CATEGORY_CALL);
        // not: metinler bilincli olarak sade; JS tarafi basligi kendi dilinde verir.
        if (Build.VERSION.SDK_INT < 26) b.setSound(null);

        Notification n = b.build();

        try {
            if (Build.VERSION.SDK_INT >= 29) {
                int types = ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE;
                try {
                    // goruntulu arama: kamera izinli servis tipi de gerekir (Android 14+)
                    types |= ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA;
                } catch (Exception ignored) {}
                startForeground(NOTIF_ID, n, types);
            } else {
                startForeground(NOTIF_ID, n);
            }
        } catch (Exception e) {
            try { startForeground(NOTIF_ID, n); } catch (Exception ignored) {}
        }

        // ekran kapansa da arama surmeli
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null) {
                wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kyvora:call");
                wake.setReferenceCounted(false);
                wake.acquire(60 * 60 * 1000L); // en fazla 1 saat
            }
        } catch (Exception ignored) {}

        running = true;
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        try {
            if (wake != null && wake.isHeld()) wake.release();
        } catch (Exception ignored) {}
        wake = null;
        try {
            if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
            else stopForeground(true);
        } catch (Exception ignored) {}
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
