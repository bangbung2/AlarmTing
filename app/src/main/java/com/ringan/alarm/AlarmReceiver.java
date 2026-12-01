package com.ringan.alarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import java.util.List;
import java.util.Locale;

public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent in) {
        int id = in.getIntExtra("id", -1);
        List<Alarm> l = Alarm.load(c);
        for (Alarm a : l) {
            if (a.id != id) continue;
            if (!a.on) return;
            ring(c, a);
            if (a.days == 0) a.on = false; else a.schedule(c);
            Alarm.save(c, l);
            return;
        }
    }

    // Bunyi 1x lewat channel notifikasi (suara channel hanya diputar sekali, tanpa loop)
    static void ring(Context c, Alarm a) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        Uri uri = a.tone.isEmpty()
                ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                : Uri.parse(a.tone);
        String chId = "t" + Integer.toHexString(uri.toString().hashCode());

        if (nm.getNotificationChannel(chId) == null) {
            String name = "Nada";
            try {
                Ringtone r = RingtoneManager.getRingtone(c, uri);
                if (r != null) name = r.getTitle(c);
            } catch (Exception ignored) { }
            NotificationChannel ch = new NotificationChannel(chId, "Nada: " + name,
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(uri, new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }

        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, chId)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(a.label.isEmpty() ? "Alarm" : a.label)
                .setContentText(String.format(Locale.US, "%02d:%02d", a.hour, a.min))
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build();
        nm.notify(a.id, n);
    }
}
