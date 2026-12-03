package com.ringan.alarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

final class Alarm {
    int id, hour, min;
    int days;          // bitmask: bit0=Senin ... bit6=Minggu, 0 = sekali
    boolean on;
    String tone = "";  // URI nada, kosong = default notifikasi
    String label = "";
    boolean timer;     // true = timer hitung mundur
    long endAt;        // waktu selesai timer (epoch ms)
    int dur;           // durasi timer (detik)
    String say = "";   // teks yang diucapkan (TTS), kosong = pakai nada

    private static int idx(int calDay) { return (calDay + 5) % 7; }

    long nextTrigger() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, min);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 8; i++) {
            boolean dayOk = days == 0 || (days & (1 << idx(c.get(Calendar.DAY_OF_WEEK)))) != 0;
            if (dayOk && c.getTimeInMillis() > now) return c.getTimeInMillis();
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        return -1;
    }

    static String fmtDur(int s) {
        int h = s / 3600, m = (s % 3600) / 60, x = s % 60;
        return h > 0 ? String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, x)
                : String.format(java.util.Locale.US, "%02d:%02d", m, x);
    }

    String daysText() {
        if (days == 0) return "Sekali";
        if (days == 127) return "Setiap hari";
        String[] n = {"Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min"};
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((days & (1 << i)) != 0) {
                if (sb.length() > 0) sb.append(", ");
                sb.append(n[i]);
            }
        }
        return sb.toString();
    }

    private PendingIntent pi(Context c) {
        Intent in = new Intent(c, AlarmReceiver.class).putExtra("id", id);
        return PendingIntent.getBroadcast(c, id, in,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    void cancel(Context c) {
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(pi(c));
    }

    void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (!on) { am.cancel(pi(c)); return; }
        if (timer) {
            try {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pi(c));
            } catch (SecurityException e) {
                android.widget.Toast.makeText(c, "Izin alarm ditolak sistem", android.widget.Toast.LENGTH_LONG).show();
            }
            return;
        }
        long t = nextTrigger();
        if (t < 0) return;
        PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(t, show), pi(c));
        } catch (SecurityException e) {
            android.widget.Toast.makeText(c, "Izin alarm ditolak sistem", android.widget.Toast.LENGTH_LONG).show();
        }
    }

    static List<Alarm> load(Context c) {
        List<Alarm> l = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(c.getSharedPreferences("a", 0).getString("l", "[]"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Alarm x = new Alarm();
                x.id = o.getInt("i");
                x.hour = o.getInt("h");
                x.min = o.getInt("m");
                x.days = o.getInt("d");
                x.on = o.getBoolean("o");
                x.tone = o.optString("t", "");
                x.label = o.optString("n", "");
                x.say = o.optString("s", "");
                x.timer = o.optBoolean("T", false);
                x.endAt = o.optLong("e", 0);
                x.dur = o.optInt("u", 0);
                l.add(x);
            }
        } catch (JSONException ignored) { }
        return l;
    }

    static void save(Context c, List<Alarm> l) {
        JSONArray a = new JSONArray();
        try {
            for (Alarm x : l) {
                JSONObject o = new JSONObject();
                o.put("i", x.id);
                o.put("h", x.hour);
                o.put("m", x.min);
                o.put("d", x.days);
                o.put("o", x.on);
                o.put("t", x.tone);
                o.put("n", x.label);
                o.put("s", x.say);
                o.put("T", x.timer);
                o.put("e", x.endAt);
                o.put("u", x.dur);
                a.put(o);
            }
        } catch (JSONException ignored) { }
        c.getSharedPreferences("a", 0).edit().putString("l", a.toString()).apply();
    }
}
