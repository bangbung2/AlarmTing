package com.ringan.alarm;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.TimePickerDialog;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.NumberPicker;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntConsumer;

public class MainActivity extends Activity {

    private final List<Alarm> list = new ArrayList<>();   // semua alarm + timer
    private final List<Alarm> shown = new ArrayList<>();  // sesuai tab aktif
    private final Map<Integer, TextView> timeViews = new HashMap<>();
    private final Handler tick = new Handler(Looper.getMainLooper());
    private BaseAdapter ad;
    private TextView tabAlarm, tabTimer;
    private Button add;
    private boolean timerTab;
    private MediaPlayer prev;

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            boolean overdue = false;
            long now = System.currentTimeMillis();
            for (Alarm a : shown) {
                if (!a.timer || !a.on) continue;
                long left = a.endAt - now;
                if (left <= 0) overdue = true;
                TextView tv = timeViews.get(a.id);
                if (tv != null) tv.setText(Alarm.fmtDur((int) Math.max(0, (left + 999) / 1000)));
            }
            if (overdue) reload();
            tick.postDelayed(this, 1000);
        }
    };

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF6F6F8);

        TextView title = new TextView(this);
        title.setText("Alarm Ting");
        title.setTextSize(26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(0xFF1B1B1F);
        title.setPadding(dp(20), dp(28), dp(20), dp(8));
        root.addView(title);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(16), dp(4), dp(16), dp(8));
        tabAlarm = makeTab("Alarm", false);
        tabTimer = makeTab("Timer", true);
        tabs.addView(tabAlarm);
        tabs.addView(tabTimer);
        root.addView(tabs);

        ListView lv = new ListView(this);
        lv.setDivider(null);
        lv.setSelector(android.R.color.transparent);
        lv.setClipToPadding(false);
        lv.setPadding(dp(12), dp(4), dp(12), dp(4));
        ad = new BaseAdapter() {
            @Override public int getCount() { return shown.size(); }
            @Override public Object getItem(int i) { return shown.get(i); }
            @Override public long getItemId(int i) { return shown.get(i).id; }
            @Override public View getView(int i, View cv, ViewGroup parent) { return row(shown.get(i)); }
        };
        lv.setAdapter(ad);
        root.addView(lv, new LinearLayout.LayoutParams(-1, 0, 1f));

        add = new Button(this);
        add.setAllCaps(false);
        add.setTextSize(16);
        add.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF3F51B5);
        g.setCornerRadius(dp(28));
        add.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(56));
        lp.setMargins(dp(20), dp(8), dp(20), dp(20));
        root.addView(add, lp);
        add.setOnClickListener(v -> { if (timerTab) addTimer(); else addNew(); });

        setContentView(root);
    }

    private TextView makeTab(String text, final boolean isTimer) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(15);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(20), dp(8), dp(20), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.setMargins(0, 0, dp(8), 0);
        t.setLayoutParams(lp);
        t.setOnClickListener(v -> { timerTab = isTimer; refresh(); });
        return t;
    }

    private void styleTab(TextView t, boolean sel) {
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(20));
        bg.setColor(sel ? 0xFF3F51B5 : 0xFFE4E4EA);
        t.setBackground(bg);
        t.setTextColor(sel ? Color.WHITE : 0xFF4A4A55);
    }

    @Override
    protected void onResume() {
        super.onResume();
        reload();
        tick.removeCallbacks(ticker);
        tick.postDelayed(ticker, 1000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        tick.removeCallbacks(ticker);
        stopPreview();
    }

    private void reload() {
        list.clear();
        list.addAll(Alarm.load(this));
        refresh();
    }

    private void refresh() {
        shown.clear();
        for (Alarm a : list) if (a.timer == timerTab) shown.add(a);
        ad.notifyDataSetChanged();
        styleTab(tabAlarm, !timerTab);
        styleTab(tabTimer, timerTab);
        add.setText(timerTab ? "+ Tambah timer" : "+ Tambah alarm");
    }

    private View row(final Alarm a) {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setPadding(0, dp(4), 0, dp(4));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setCornerRadius(dp(16));
        row.setBackground(bg);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);

        TextView time = new TextView(this);
        if (a.timer) {
            int sec = a.on ? (int) Math.max(0, (a.endAt - System.currentTimeMillis() + 999) / 1000) : a.dur;
            time.setText(Alarm.fmtDur(sec));
            timeViews.put(a.id, time);
        } else {
            time.setText(String.format(Locale.US, "%02d:%02d", a.hour, a.min));
        }
        time.setTextSize(34);
        time.setTextColor(a.on ? 0xFF1B1B1F : 0xFF9A9AA5);
        col.addView(time);

        TextView sub = new TextView(this);
        String first = a.timer ? "Timer" : a.daysText();
        sub.setText(first + "  ·  " + (a.say.isEmpty() ? toneName(a) : "Suara: " + a.say)
                + (a.label.isEmpty() ? "" : "  ·  " + a.label));
        sub.setTextSize(13);
        sub.setTextColor(0xFF6B6B76);
        col.addView(sub);

        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));

        Switch sw = new Switch(this);
        sw.setChecked(a.on);
        sw.setOnCheckedChangeListener((b, checked) -> {
            a.on = checked;
            if (checked && a.timer) a.endAt = System.currentTimeMillis() + a.dur * 1000L;
            commit(a);
            if (checked) toast(a);
        });
        row.addView(sw);

        row.setOnClickListener(v -> menu(a));
        wrap.addView(row, new FrameLayout.LayoutParams(-1, -2));
        return wrap;
    }

    private String toneName(Alarm a) {
        if (a.tone.isEmpty()) return "Nada default";
        try {
            Ringtone r = RingtoneManager.getRingtone(this, Uri.parse(a.tone));
            if (r != null) return r.getTitle(this);
        } catch (Exception ignored) { }
        return "Nada pilihan";
    }

    private void commit(Alarm a) {
        Collections.sort(list, (x, y) -> {
            if (x.timer != y.timer) return x.timer ? 1 : -1;
            if (x.timer) return Integer.compare(x.id, y.id);
            return (x.hour * 60 + x.min) - (y.hour * 60 + y.min);
        });
        Alarm.save(this, list);
        a.schedule(this);
        refresh();
    }

    private void toast(Alarm a) {
        if (a.timer) {
            Toast.makeText(this, "Timer dimulai: " + Alarm.fmtDur(a.dur), Toast.LENGTH_SHORT).show();
            return;
        }
        long t = a.nextTrigger();
        if (t < 0) return;
        long mnt = Math.max(1, (t - System.currentTimeMillis()) / 60000);
        String s = "Berbunyi dalam " + (mnt >= 60 ? (mnt / 60) + " jam " : "") + (mnt % 60) + " menit";
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int nextId() {
        int mx = 0;
        for (Alarm x : list) mx = Math.max(mx, x.id);
        return mx + 1;
    }

    private void addNew() {
        Calendar c = Calendar.getInstance();
        new TimePickerDialog(this, (v, h, m) -> {
            Alarm a = new Alarm();
            a.id = nextId();
            a.hour = h;
            a.min = m;
            a.on = true;
            list.add(a);
            commit(a);
            toast(a);
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show();
    }

    private void addTimer() {
        askDuration(300, sec -> {
            Alarm a = new Alarm();
            a.timer = true;
            a.id = nextId();
            a.dur = sec;
            a.on = true;
            a.endAt = System.currentTimeMillis() + sec * 1000L;
            list.add(a);
            commit(a);
            toast(a);
        });
    }

    private void editDur(final Alarm a) {
        askDuration(a.dur > 0 ? a.dur : 300, sec -> {
            a.dur = sec;
            a.on = true;
            a.endAt = System.currentTimeMillis() + sec * 1000L;
            commit(a);
            toast(a);
        });
    }

    private void askDuration(int cur, final IntConsumer cb) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER);
        box.setPadding(dp(8), dp(16), dp(8), dp(8));
        final NumberPicker[] np = new NumberPicker[3];
        int[] max = {23, 59, 59};
        int[] val = {cur / 3600, (cur % 3600) / 60, cur % 60};
        String[] lab = {"jam", "menit", "detik"};
        for (int i = 0; i < 3; i++) {
            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER_HORIZONTAL);
            np[i] = new NumberPicker(this);
            np[i].setMinValue(0);
            np[i].setMaxValue(max[i]);
            np[i].setValue(val[i]);
            TextView tv = new TextView(this);
            tv.setText(lab[i]);
            tv.setTextColor(0xFF6B6B76);
            col.addView(np[i]);
            col.addView(tv);
            box.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        new AlertDialog.Builder(this)
                .setTitle("Durasi timer")
                .setView(box)
                .setPositiveButton("Mulai", (d, w) -> {
                    for (NumberPicker p : np) p.clearFocus();
                    int s = np[0].getValue() * 3600 + np[1].getValue() * 60 + np[2].getValue();
                    if (s <= 0) Toast.makeText(this, "Durasi minimal 1 detik", Toast.LENGTH_SHORT).show();
                    else cb.accept(s);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void menu(final Alarm a) {
        final String[] m;
        final int[] code;
        if (a.timer) {
            m = new String[]{"Ubah durasi", "Pilih nada", "Suara dari tulisan", "Label", "Hapus"};
            code = new int[]{0, 1, 2, 4, 5};
        } else {
            m = new String[]{"Ubah jam", "Pilih nada", "Suara dari tulisan", "Ulangi hari", "Label", "Hapus"};
            code = new int[]{0, 1, 2, 3, 4, 5};
        }
        new AlertDialog.Builder(this).setItems(m, (d, w) -> {
            switch (code[w]) {
                case 0: if (a.timer) editDur(a); else editTime(a); break;
                case 1: pickTone(a); break;
                case 2: editSay(a); break;
                case 3: editDays(a); break;
                case 4: editLabel(a); break;
                case 5:
                    a.cancel(this);
                    list.remove(a);
                    Alarm.save(this, list);
                    refresh();
                    break;
            }
        }).show();
    }

    private void editTime(final Alarm a) {
        new TimePickerDialog(this, (v, h, m) -> {
            a.hour = h;
            a.min = m;
            a.on = true;
            commit(a);
            toast(a);
        }, a.hour, a.min, true).show();
    }

    private void stopPreview() {
        try {
            if (prev != null) { prev.stop(); prev.release(); }
        } catch (Exception ignored) { }
        prev = null;
    }

    private void pickTone(final Alarm a) {
        final List<Tone.Item> items = Tone.list(this);
        String[] names = new String[items.size()];
        int sel = 0;
        for (int i = 0; i < names.length; i++) {
            names[i] = items.get(i).title;
            if (items.get(i).uri.equals(a.tone)) sel = i;
        }
        final int[] chosen = {sel};
        new AlertDialog.Builder(this)
                .setTitle("Pilih nada")
                .setSingleChoiceItems(names, sel, (d, w) -> {
                    chosen[0] = w;
                    stopPreview();
                    prev = Tone.play(this, items.get(w).uri, null);
                })
                .setPositiveButton("Simpan", (d, w) -> {
                    a.tone = items.get(chosen[0]).uri;
                    commit(a);
                })
                .setNegativeButton("Batal", null)
                .setOnDismissListener(d -> stopPreview())
                .show();
    }

    private void editSay(final Alarm a) {
        final EditText et = new EditText(this);
        et.setHint("Contoh: Waktunya minum obat");
        et.setText(a.say);
        et.setMinLines(2);
        et.setMaxLines(4);
        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        final AlertDialog dlg = new AlertDialog.Builder(this)
                .setTitle("Suara dari tulisan")
                .setMessage("Alarm akan membacakan tulisan ini dengan suara Google. Kosongkan untuk pakai nada biasa.")
                .setView(et)
                .setPositiveButton("Simpan", (d, w) -> {
                    a.say = et.getText().toString().trim();
                    commit(a);
                })
                .setNeutralButton("Tes", null)
                .setNegativeButton("Batal", null)
                .create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            String t = et.getText().toString().trim();
            if (!t.isEmpty()) Speak.say(this, t, null);
        }));
        dlg.show();
    }

    private void editDays(final Alarm a) {
        String[] n = {"Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu"};
        final boolean[] chk = new boolean[7];
        for (int i = 0; i < 7; i++) chk[i] = (a.days & (1 << i)) != 0;
        new AlertDialog.Builder(this)
                .setTitle("Ulangi (kosong = sekali)")
                .setMultiChoiceItems(n, chk, (d, w, ck) -> chk[w] = ck)
                .setPositiveButton("OK", (d, w) -> {
                    int mask = 0;
                    for (int i = 0; i < 7; i++) if (chk[i]) mask |= (1 << i);
                    a.days = mask;
                    commit(a);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void editLabel(final Alarm a) {
        final EditText et = new EditText(this);
        et.setText(a.label);
        et.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Label")
                .setView(et)
                .setPositiveButton("OK", (d, w) -> {
                    a.label = et.getText().toString().trim();
                    commit(a);
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
