package com.pg6114.island;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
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

    public static final class Textbook {
        public final String key, name, desc;
        public final int count;
        public final List<Integer> indices;
        Textbook(JSONObject o) {
            key = o.optString("key");
            name = o.optString("name");
            desc = o.optString("desc");
            count = o.optInt("count");
            indices = new ArrayList<>();
            JSONArray a = o.optJSONArray("indices");
            if (a != null) for (int i = 0; i < a.length(); i++) indices.add(a.optInt(i));
        }
    }

    private static Vocab instance;
    private final List<Word> words = new ArrayList<>();
    private final List<Level> levels = new ArrayList<>();
    private final Map<String, Integer> index = new HashMap<>();
    private final List<Textbook> textbooks = new ArrayList<>();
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
        try {
            JSONArray tb = new JSONArray(readAsset(c, "textbooks.json"));
            for (int i = 0; i < tb.length(); i++) textbooks.add(new Textbook(tb.getJSONObject(i)));
        } catch (Exception ignored) { }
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
    public List<Textbook> textbooks() { return textbooks; }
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

    private int weightedPick(List<Integer> pool, Store store) {
        double[] ws = new double[pool.size()];
        double total = 0;
        for (int i = 0; i < pool.size(); i++) {
            Word w = word(pool.get(i));
            ws[i] = w == null ? 1 : store.reviewWeight(w.en);
            total += ws[i];
        }
        double x = random.nextDouble() * total;
        for (int i = 0; i < pool.size(); i++) {
            x -= ws[i];
            if (x <= 0) return pool.get(i);
        }
        return pool.get(pool.size() - 1);
    }

    /// 固定 20 词：前一天点过「我不会」的词优先出现，其余按 (1+3*不会)/(1+通过) 加权随机
    public List<Integer> reviewPool(Store store, int count) {
        List<Integer> learned = new ArrayList<>();
        for (Map.Entry<String, Integer> e : index.entrySet()) {
            Word w = word(e.getValue());
            if (w != null && store.isMastered(w.en)) learned.add(e.getValue());
        }
        List<Integer> out = new ArrayList<>();
        if (learned.isEmpty()) return out;

        List<Integer> priority = new ArrayList<>();
        org.json.JSONArray y = store.failWordsOn(Store.dayOffset(-1));
        for (int i = 0; i < y.length(); i++) {
            Integer k = indexOf(y.optString(i));
            if (k != null && learned.contains(k) && !priority.contains(k)) priority.add(k);
        }
        Collections.sort(priority, (a, b) -> {
            Word wa = word(a), wb = word(b);
            double va = wa == null ? 1 : store.reviewWeight(wa.en);
            double vb = wb == null ? 1 : store.reviewWeight(wb.en);
            return Double.compare(vb, va);
        });
        for (int k : priority) { if (out.size() >= count) break; out.add(k); }

        int guard = 0;
        while (out.size() < count && guard++ < count * 30) {
            List<Integer> pool = new ArrayList<>();
            for (int k : learned) {
                if (learned.size() >= count) { if (!out.contains(k)) pool.add(k); }
                else if (out.isEmpty() || !out.get(out.size() - 1).equals(k)) pool.add(k);
            }
            if (pool.isEmpty()) pool.add(learned.get(random.nextInt(learned.size())));
            out.add(weightedPick(pool, store));
        }
        return out;
    }
}
