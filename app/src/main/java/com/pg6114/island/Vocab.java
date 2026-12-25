package com.pg6114.island;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class Vocab {
    public static final class Word {
        public final String en, zh, ph, cat, eg, tip;
        public final String[] alts;
        Word(JSONArray a) {
            en = a.optString(0);
            zh = a.optString(1);
            ph = a.optString(2);
            cat = a.optString(3);
            eg = a.optString(4);
            tip = a.optString(5);
            String s = a.optString(6, "");
            alts = s.isEmpty() ? new String[]{zh} : s.split("\\|");
        }
        public String zhMain() {
            String s = zh.split("；")[0].split("\\|")[0];
            return s.trim().isEmpty() ? zh : s.trim();
        }
    }

    public static final class Level {
        public final String key, name, desc, color;
        public final int count, from, to;
        Level(JSONObject o) {
            key = o.optString("key");
            name = o.optString("name");
            desc = o.optString("desc");
            color = o.optString("color", "#3B6EF6");
            count = o.optInt("count");
            from = o.optInt("from");
            to = o.optInt("to");
        }
    }

    private static Vocab instance;
    private final List<Word> words = new ArrayList<>();
    private final List<Level> levels = new ArrayList<>();
    private final Map<String, Integer> index = new HashMap<>();
    private final Random random = new Random();

    public static synchronized Vocab get(Context c) {
        if (instance == null) instance = new Vocab(c.getApplicationContext());
        return instance;
    }

    private Vocab(Context c) {
        try {
            JSONArray arr = new JSONArray(readAsset(c, "vocabulary.json"));
            for (int i = 0; i < arr.length(); i++) {
                Word w = new Word(arr.getJSONArray(i));
                words.add(w);
                index.put(w.en.toLowerCase(), i);
            }
            JSONArray lv = new JSONArray(readAsset(c, "levels.json"));
            for (int i = 0; i < lv.length(); i++) levels.add(new Level(lv.getJSONObject(i)));
        } catch (Exception e) {
            throw new RuntimeException("词库加载失败: " + e.getMessage(), e);
        }
    }

    static String readAsset(Context c, String name) throws Exception {
        InputStream in = c.getAssets().open(name);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    public int size() { return words.size(); }
    public List<Word> all() { return words; }
    public List<Level> levels() { return levels; }
    public Word word(int i) { return (i >= 0 && i < words.size()) ? words.get(i) : null; }
    public Integer indexOf(String en) { return en == null ? null : index.get(en.toLowerCase()); }
    public boolean has(String en) { return index.containsKey(en == null ? "" : en.toLowerCase()); }

    public Level levelOf(int i) {
        for (Level l : levels) if (i >= l.from && i <= l.to) return l;
        return levels.isEmpty() ? null : levels.get(levels.size() - 1);
    }

    public List<Integer> batch(int start, int count) {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int k = (start + i) % Math.max(1, words.size());
            out.add(k);
        }
        return out;
    }

    public List<String> makeOptions(int idx, boolean englishOptions, int count) {
        List<String> out = new ArrayList<>();
        Word w = word(idx);
        if (w == null) return out;
        out.add(englishOptions ? w.en : w.zhMain());
        int guard = 0;
        while (out.size() < count && guard++ < 500) {
            int r = random.nextInt(words.size());
            if (Math.abs(r - idx) < 12) continue;
            Word c = words.get(r);
            String v = englishOptions ? c.en : c.zhMain();
            if (!out.contains(v) && !v.isEmpty()) out.add(v);
        }
        Collections.shuffle(out, random);
        return out;
    }

    public List<Integer> reviewPool(Store store, int count) {
        List<Integer> learned = new ArrayList<>();
        for (Map.Entry<String, Integer> e : index.entrySet()) {
            if (store.isLearned(e.getKey())) learned.add(e.getValue());
        }
        Collections.shuffle(learned, random);
        List<Integer> out = new ArrayList<>();
        if (learned.isEmpty()) return out;
        int guard = 0;
        while (out.size() < count && guard++ < count * 12) {
            for (int k : learned) {
                if (out.size() >= count) break;
                if (!out.isEmpty() && out.get(out.size() - 1).equals(k)) continue;
                out.add(k);
            }
            if (out.size() < count) Collections.shuffle(learned, random);
        }
        return out;
    }
}
