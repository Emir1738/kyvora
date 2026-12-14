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
 * Oda acikken WebView/MQTT motorunun Android arka plan kisitlarinda uyutulmasini
 * engelleyen foreground service. Mesaj veya anahtar saklamaz; yalnizca process,
 * ag ve JS pompasinin calisabilecegi yasam onceligini korur.
 */
public class RoomService extends Service {

    public static final String CHANNEL = "kyvora_room";
    public static final String JOIN_CHANNEL = "kyvora_join_request";
    public static final int NOTIF_ID = 4810;
    public static final int JOIN_NOTIF_ID = 4811;
    public static volatile boolean running = false;

    private PowerManager.WakeLock wake;

    public static void start(Context c, String label) {
        try {
            Intent i = new Intent(c, RoomService.class);
            i.putExtra("label", label == null ? "" : label);
            if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
            else c.startService(i);
        } catch (Exception ignored) {}
    }

    public static void stop(Context c) {
        try { c.stopService(new Intent(c, RoomService.class)); } catch (Exception ignored) {}
        clearJoinRequest(c);
    }

    public static void notifyJoinRequest(Context c, String text) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            ensureChannels(nm);
            Intent open = new Intent(c, MainActivity.class);
            open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pi = PendingIntent.getActivity(c, 11, open, flags);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, JOIN_CHANNEL)
                    : new Notification.Builder(c);
            b.setContentTitle("Kyvora")
                    .setContentText((text == null || text.isEmpty()) ? "Join request" : text)
                    .setSmallIcon(android.R.drawable.stat_notify_chat)
                    .setAutoCancel(true)
                    .setContentIntent(pi)
                    .setPriority(Notification.PRIORITY_HIGH)
                    .setCategory(Notification.CATEGORY_MESSAGE);
            nm.notify(JOIN_NOTIF_ID, b.build());
        } catch (Exception ignored) {}
    }

    public static void clearJoinRequest(Context c) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(JOIN_NOTIF_ID);
        } catch (Exception ignored) {}
    }

    private static void ensureChannels(NotificationManager nm) {
        if (Build.VERSION.SDK_INT < 26 || nm == null) return;
        NotificationChannel room = new NotificationChannel(
                CHANNEL, "Active room", NotificationManager.IMPORTANCE_LOW);
        room.setDescription("Keeps the encrypted room connected in the background");
        room.setShowBadge(false);
        room.setSound(null, null);
        room.enableVibration(false);
        nm.createNotificationChannel(room);

        NotificationChannel join = new NotificationChannel(
                JOIN_CHANNEL, "Join requests", NotificationManager.IMPORTANCE_HIGH);
        join.setDescription("Alerts when someone requests access to an approved room");
        join.setShowBadge(true);
        nm.createNotificationChannel(join);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String label = intent != null ? intent.getStringExtra("label") : null;
        if (label == null || label.trim().isEmpty()) label = "Kyvora";
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        ensureChannels(nm);

        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int pf = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) pf |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 10, open, pf);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);
        b.setContentTitle(label)
                .setContentText("Encrypted room active in background")
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(pi)
                .setPriority(Notification.PRIORITY_LOW)
                .setCategory(Notification.CATEGORY_SERVICE);
        if (Build.VERSION.SDK_INT < 26) b.setSound(null);

        Notification n = b.build();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING);
            } else {
                startForeground(NOTIF_ID, n);
            }
        } catch (Exception e) {
            try { startForeground(NOTIF_ID, n); } catch (Exception ignored) {}
        }

        try {
            if (wake == null) {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm != null) {
                    wake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kyvora:room");
                    wake.setReferenceCounted(false);
                    wake.acquire();
                }
            }
        } catch (Exception ignored) {}

        running = true;
        /* Process zorla oldurulurse sifresiz oda durumu geri kurulamaz; yanlis bir
           "oda aktif" bildirimi gostermemek icin sistemi otomatik yeniden baslatma. */
        return START_NOT_STICKY;
    }

    @Override
    public void onDestroy() {
        running = false;
        try { if (wake != null && wake.isHeld()) wake.release(); } catch (Exception ignored) {}
        wake = null;
        clearJoinRequest(this);
        try {
            if (Build.VERSION.SDK_INT >= 24) stopForeground(STOP_FOREGROUND_REMOVE);
            else stopForeground(true);
        } catch (Exception ignored) {}
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }
}
