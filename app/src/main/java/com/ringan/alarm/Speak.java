package com.ringan.alarm;

import android.content.Context;
import android.media.AudioAttributes;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;

final class Speak {

    // Ucapkan teks 1x lewat Google TTS (fallback: mesin TTS bawaan HP), volume alarm.
    static void say(Context c, String text, Runnable done) {
        start(c.getApplicationContext(), text, done, true);
    }

    private static void start(final Context c, final String text, final Runnable done, final boolean google) {
        final TextToSpeech[] h = new TextToSpeech[1];
        TextToSpeech.OnInitListener l = status -> {
            final TextToSpeech t = h[0];
            if (status != TextToSpeech.SUCCESS || t == null) {
                if (t != null) t.shutdown();
                if (google) start(c, text, done, false);
                else if (done != null) done.run();
                return;
            }
            t.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build());
            int r = t.setLanguage(Locale.forLanguageTag("id-ID"));
            if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                t.setLanguage(Locale.getDefault());
            }
            t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) { }
                @Override public void onDone(String id) {
                    t.shutdown();
                    if (done != null) done.run();
                }
                @Override public void onError(String id) {
                    t.shutdown();
                    if (done != null) done.run();
                }
            });
            if (t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "alarm") != TextToSpeech.SUCCESS) {
                t.shutdown();
                if (done != null) done.run();
            }
        };
        h[0] = google ? new TextToSpeech(c, l, "com.google.android.tts") : new TextToSpeech(c, l);
    }
}
