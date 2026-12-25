package com.pg6114.island;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.Queue;

public final class Speech {
    public interface Callback {
        void onResult(List<String> alts);
        void onFail();
    }

    private static final int REQ_EN = 1001;
    private static final int REQ_ZH = 1002;

    private static Speech instance;
    private final Activity act;
    private TextToSpeech tts;
    private boolean ready = false;
    private boolean zhOk = true;
    private final Queue<Runnable> pending = new LinkedList<>();
    private Callback cb;
    private final List<Saying> sequence = new ArrayList<>();
    private int seqIndex = -1;
    private Runnable seqDone;

    private static final class Saying {
        final String text, lang, id;
        Saying(String text, String lang, String id) { this.text = text; this.lang = lang; this.id = id; }
    }

    public static synchronized Speech get(Activity a) {
        if (instance == null) instance = new Speech(a);
        return instance;
    }

    private Speech(final Activity a) {
        this.act = a;
        tts = new TextToSpeech(a, status -> {
            if (status == TextToSpeech.SUCCESS) {
                int r = tts.setLanguage(Locale.US);
                zhOk = true;
                int z = tts.setLanguage(Locale.CHINA);
                if (z == TextToSpeech.LANG_MISSING_DATA || z == TextToSpeech.LANG_NOT_SUPPORTED) zhOk = false;
                tts.setLanguage(Locale.US);
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                    @Override public void onStart(String id) { }
                    @Override public void onDone(String id) { a.runOnUiThread(() -> onUtteranceDone(id)); }
                    @Override public void onError(String id) { a.runOnUiThread(() -> onUtteranceDone(id)); }
                });
                ready = (r != TextToSpeech.LANG_MISSING_DATA);
                a.runOnUiThread(this::flush);
            }
        });
    }

    private void flush() {
        while (!pending.isEmpty()) pending.poll().run();
    }

    public boolean chineseVoiceAvailable() { return zhOk; }

    public void speak(String text, String lang) {
        Runnable task = () -> {
            Bundle b = new Bundle();
            String id = "utt" + System.nanoTime();
            b.putInt(TextToSpeech.Engine.KEY_PARAM_STREAM, 3);
            tts.setLanguage(lang.equals("zh") ? Locale.CHINA : Locale.US);
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, b, id);
        };
        if (ready) task.run(); else pending.add(task);
    }

    private void onUtteranceDone(String id) {
        if (seqIndex < 0 || seqIndex >= sequence.size()) return;
        Saying cur = sequence.get(seqIndex);
        if (!cur.id.equals(id)) return;
        seqIndex++;
        if (seqIndex < sequence.size()) playCurrent();
        else {
            seqIndex = -1;
            Runnable d = seqDone; seqDone = null;
            if (d != null) d.run();
        }
    }

    private void playCurrent() {
        Saying s = sequence.get(seqIndex);
        Bundle b = new Bundle();
        tts.setLanguage(s.lang.equals("zh") ? Locale.CHINA : Locale.US);
        tts.speak(s.text, TextToSpeech.QUEUE_FLUSH, b, s.id);
    }

    public void teach(Vocab.Word w, Runnable done) {
        sequence.clear();
        sequence.add(new Saying(w.en, "en", "seq" + System.nanoTime() + "a"));
        sequence.add(new Saying(w.zhMain(), "zh", "seq" + System.nanoTime() + "b"));
        seqDone = done;
        Runnable task = () -> { seqIndex = 0; playCurrent(); };
        if (ready) task.run(); else pending.add(task);
    }

    public void speakEnglish(String text) { speak(text, "en"); }
    public void speakChinese(String text) { speak(text, "zh"); }

    public void listen(String kind, Callback callback) {
        this.cb = callback;
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, kind.equals("en") ? "en-US" : "zh-CN");
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5);
        i.putExtra(RecognizerIntent.EXTRA_PROMPT, kind.equals("en") ? "请读英文单词" : "请读中文意思");
        try {
            act.startActivityForResult(i, kind.equals("en") ? REQ_EN : REQ_ZH);
        } catch (ActivityNotFoundException e) {
            Callback c = cb; cb = null;
            if (c != null) c.onFail();
        }
    }

    public boolean onActivityResult(int req, int res, Intent data) {
        if (req != REQ_EN && req != REQ_ZH) return false;
        Callback c = cb; cb = null;
        if (c == null) return true;
        if (res == Activity.RESULT_OK && data != null) {
            ArrayList<String> a = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (a != null && !a.isEmpty()) { c.onResult(a); return true; }
        }
        c.onFail();
        return true;
    }

    public void shutdown() {
        if (tts != null) { try { tts.stop(); tts.shutdown(); } catch (Exception ignored) { } }
    }
}
