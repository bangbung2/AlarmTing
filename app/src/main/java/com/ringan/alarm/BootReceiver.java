package com.ringan.alarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent in) {
        for (Alarm a : Alarm.load(c)) {
            if (a.on) a.schedule(c);
        }
    }
}
