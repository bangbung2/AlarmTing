package com.ringan.alarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import java.util.List;
import java.util.Locale;

public class AlarmReceiver extends BroadcastReceiver {

    private static final String CH = "alarm_silent";

    @Override
    public void onReceive(Context c, Intent in) {
        int id = in.getIntExtra("id", -1);
        List<Alarm> l = Alarm.load(c);
        for (Alarm a : l) {
            if (a.id != id) continue;
            if (!a.on) return;

            notif(c, a);

            // Suara diputar sendiri (1x), notifikasi dibuat senyap
            final PendingResult pr = goAsync();
            final boolean[] fin = {false};
            final Runnable finish = () -> {
                if (!fin[0]) { fin[0] = true; pr.finish(); }
            };
            if (a.say.isEmpty()) Tone.play(c, a.tone, finish);
            else Speak.say(c, a.say, finish);
            new Handler(Looper.getMainLooper()).postDelayed(finish, 9000);

            if (a.timer || a.days == 0) a.on = false; else a.schedule(c);
            Alarm.save(c, l);
            return;
        }
    }

    private static void notif(Context c, Alarm a) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel(CH) == null) {
            // bersihkan channel bernada versi lama
            for (NotificationChannel old : nm.getNotificationChannels()) {
                if (old.getId().startsWith("t")) nm.deleteNotificationChannel(old.getId());
            }
            NotificationChannel ch = new NotificationChannel(CH, "Alarm", NotificationManager.IMPORTANCE_HIGH);
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, CH)
                .setSmallIcon(R.drawable.ic_notif)
                .setContentTitle(a.label.isEmpty() ? (a.timer ? "Timer selesai" : "Alarm") : a.label)
                .setContentText((a.timer ? "Timer " + Alarm.fmtDur(a.dur) : String.format(Locale.US, "%02d:%02d", a.hour, a.min)) + (a.say.isEmpty() ? "" : " — " + a.say))
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build();
        nm.notify(a.id, n);
    }
}
