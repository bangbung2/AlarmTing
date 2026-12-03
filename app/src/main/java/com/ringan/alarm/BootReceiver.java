package com.ringan.alarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.List;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        List<Alarm> l = Alarm.load(c);
        boolean changed = false;
        for (Alarm a : l) {
            if (!a.on) continue;
            if (a.timer && a.endAt <= System.currentTimeMillis()) {
                a.on = false; // timer sudah lewat saat HP mati
                changed = true;
                continue;
            }
            a.schedule(c);
        }
        if (changed) Alarm.save(c, l);
    }
}
