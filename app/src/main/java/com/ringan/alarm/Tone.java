package com.ringan.alarm;

import android.content.Context;
import android.database.Cursor;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class Tone {

    static final class Item {
        final String title, uri;
        Item(String t, String u) { title = t; uri = u; }
    }

    // Semua nada notifikasi + alarm bawaan HP. Item pertama = default (uri kosong).
    static List<Item> list(Context c) {
        List<Item> l = new ArrayList<>();
        l.add(new Item("Default", ""));
        Set<String> seen = new HashSet<>();
        int[] types = {RingtoneManager.TYPE_NOTIFICATION, RingtoneManager.TYPE_ALARM};
        for (int t : types) {
            try {
                RingtoneManager rm = new RingtoneManager(c);
                rm.setType(t);
                Cursor cur = rm.getCursor();
                while (cur.moveToNext()) {
                    String title = cur.getString(RingtoneManager.TITLE_COLUMN_INDEX);
                    String uri = rm.getRingtoneUri(cur.getPosition()).toString();
                    if (seen.add(uri)) l.add(new Item(title, uri));
                }
            } catch (Exception ignored) { }
        }
        return l;
    }

    // Putar 1x lewat volume alarm. done dipanggil saat selesai / gagal.
    static MediaPlayer play(Context c, String tone, final Runnable done) {
        Uri u = tone.isEmpty()
                ? RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                : Uri.parse(tone);
        try {
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build());
            mp.setDataSource(c, u);
            mp.setLooping(false);
            mp.setOnCompletionListener(m -> {
                m.release();
                if (done != null) done.run();
            });
            mp.setOnErrorListener((m, what, extra) -> {
                m.release();
                if (done != null) done.run();
                return true;
            });
            mp.prepare();
            mp.start();
            return mp;
        } catch (Exception e) {
            if (done != null) done.run();
            return null;
        }
    }
}
