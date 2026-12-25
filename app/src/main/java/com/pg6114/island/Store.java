package com.pg6114.island;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class Store {
    private static final String KEY = "wb_xiaoyingyu_state_v1";
    private static Store instance;
    private final SharedPreferences prefs;
    private JSONObject s;

    public static synchronized Store get(Context c) {
        if (instance == null) instance = new Store(c.getApplicationContext());
        return instance;
    }

    private Store(Context c) {
        prefs = c.getSharedPreferences("wb_xiaoyingyu", Context.MODE_PRIVATE);
        String raw = prefs.getString(KEY, "");
        s = new JSONObject();
        if (raw != null && !raw.isEmpty()) {
            try { s = new JSONObject(raw); } catch (Exception ignored) { }
        }
        normalize();
    }

    private JSONObject obj(String k) {
        JSONObject o = s.optJSONObject(k);
        if (o == null) { o = new JSONObject(); put(k, o); }
        return o;
    }
    private JSONArray arr(String k) {
        JSONArray a = s.optJSONArray(k);
        if (a == null) { a = new JSONArray(); put(k, a); }
        return a;
    }
    private void put(String k, Object v) { try { s.put(k, v); } catch (Exception ignored) { } }

    private void normalize() {
        obj("learned"); obj("readRounds"); obj("dayPlans"); obj("challenges");
        obj("learnedWords");
        obj("reviewDone"); obj("dailyAwards"); obj("checkins"); obj("extraLevels");
        obj("reviewStats"); obj("reviewFailDaily");
        arr("exchanges"); arr("pointLog"); arr("extraWords");
        if (!s.has("parentPin")) put("parentPin", "1234");
        if (!s.has("nickname")) put("nickname", "宝宝");
        if (!s.has("dailyCount")) put("dailyCount", 5);
        if (!s.has("planCursor")) put("planCursor", 0);
        // 旧数据迁移：旧 learned（闯关三星通过）= 新「已掌握」；已学习词由旧 learned 与 10 遍跟读记录补齐
        JSONObject lw = obj("learnedWords");
        if (lw.length() == 0) {
            Iterator<String> a = obj("learned").keys();
            while (a.hasNext()) { try { lw.put(a.next(), today()); } catch (Exception ignored) { } }
            Iterator<String> b = obj("readRounds").keys();
            while (b.hasNext()) {
                String w = b.next();
                if (obj("readRounds").optInt(w, 0) >= Scoring.LEARN_ROUNDS && !lw.has(w)) {
                    try { lw.put(w, today()); } catch (Exception ignored) { }
                }
            }
        }
        Iterator<String> c = obj("learned").keys();
        while (c.hasNext()) { String w = c.next(); if (!lw.has(w)) { try { lw.put(w, today()); } catch (Exception ignored) { } } }
        if (!s.has("challengeCursor")) put("challengeCursor", 0);
        if (arr("rewards").length() == 0) {
            String[][] def = {{"贴纸一张", "10"}, {"看动画片 20 分钟", "30"},
                              {"去公园玩", "60"}, {"一个冰淇淋", "80"}, {"挑一个小玩具", "150"}};
            JSONArray r = new JSONArray();
            for (String[] d : def) {
                JSONObject o = new JSONObject();
                try { o.put("name", d[0]); o.put("cost", Integer.parseInt(d[1])); } catch (Exception ignored) { }
                r.put(o);
            }
            put("rewards", r);
        }
        save();
    }

    public void save() { prefs.edit().putString(KEY, s.toString()).apply(); }

    public static String today() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date());
    }

    public static String dayOffset(int n) {
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.add(java.util.Calendar.DATE, n);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(c.getTime());
    }

    public int points() { return s.optInt("points", 0); }

    public void addPoints(int n, String reason) {
        put("points", Math.max(0, points() + n));
        JSONObject log = new JSONObject();
        try {
            log.put("date", today()); log.put("delta", n); log.put("reason", reason);
        } catch (Exception ignored) { }
        arr("pointLog").put(log);
        save();
    }

    /// 已掌握：闯关第 3 关英中三星
    public boolean isMastered(String en) { return obj("learned").has(en); }
    /// 已学习：跟读满 10 遍（家长模式初始化「已掌握」时同步补齐）
    public boolean isStudied(String en) { return obj("learnedWords").has(en); }

    public boolean markStudied(String en) {
        if (isStudied(en)) return false;
        try { obj("learnedWords").put(en, today()); } catch (Exception ignored) { }
        save();
        return true;
    }
    public boolean markMastered(String en) {
        if (isMastered(en)) return false;
        markStudied(en);
        try { obj("learned").put(en, today()); } catch (Exception ignored) { }
        addPoints(2, "闯关三星掌握 " + en);
        return true;
    }
    /// 复习未通过：退回未掌握，仍保留已学习
    public boolean unmasterWord(String en) {
        if (!isMastered(en)) return false;
        obj("learned").remove(en);
        save();
        return true;
    }
    public int masteredCount() { return obj("learned").length(); }
    public int studiedCount() { return obj("learnedWords").length(); }

    /// 闯关池：已学习但未掌握，按词库顺序
    public List<String> studiedNotMastered(Vocab v) {
        List<Integer> idx = new ArrayList<>();
        Iterator<String> it = obj("learnedWords").keys();
        while (it.hasNext()) {
            Integer k = v.indexOf(it.next());
            if (k != null) { Vocab.Word w = v.word(k); if (w != null && !isMastered(w.en)) idx.add(k); }
        }
        Collections.sort(idx);
        List<String> out = new ArrayList<>();
        for (int k : idx) { Vocab.Word w = v.word(k); if (w != null) out.add(w.en); }
        return out;
    }

    /// 家长模式初始化：按教材顺序把前 n 个词标记为「已掌握」（同时补「已学习」，只追加、不计分）
    /// 与网页 initMasteredWords 口径一致：不写积分流水、不改兑换与打卡
    public int initMasteredWords(String key, int n, Vocab v) {
        Vocab.Textbook tb = null;
        for (Vocab.Textbook b : v.textbooks()) if (b.key.equals(key)) { tb = b; break; }
        if (tb == null) return 0;
        int count = Math.max(0, Math.min(n, tb.indices.size()));
        if (count == 0) return 0;
        int added = 0;
        for (int i = 0; i < count; i++) {
            Vocab.Word w = v.word(tb.indices.get(i));
            if (w == null) continue;
            markStudied(w.en);                       // 已掌握属于已学习，两级状态同时补齐
            if (!isMastered(w.en)) {
                try { obj("learned").put(w.en, today()); } catch (Exception ignored) { }
                added++;
            }
        }
        rebuildTodayPlan(v);
        save();
        return added;
    }

    public int readRounds(String en) { return obj("readRounds").optInt(en, 0); }

    public int addRound(String en) {
        int n = Math.min(Scoring.LEARN_ROUNDS, readRounds(en) + 1);
        try { obj("readRounds").put(en, n); } catch (Exception ignored) { }
        save();
        return n;
    }

    /// 今日学习专学「未学习」的词
    public List<String> todayWords(Vocab v) {
        JSONArray a = obj("dayPlans").optJSONArray(today());
        if (a == null || a.length() == 0) { rebuildTodayPlan(v); a = obj("dayPlans").optJSONArray(today()); }
        List<String> out = new ArrayList<>();
        if (a != null) for (int i = 0; i < a.length(); i++) {
            String w = a.optString(i);
            if (v.has(w)) out.add(w);
        }
        return out;
    }

    public void rebuildTodayPlan(Vocab v) {
        String t = today();
        JSONObject plans = obj("dayPlans");
        JSONArray old = plans.optJSONArray(t);
        List<String> cur = new ArrayList<>();
        if (old != null) for (int i = 0; i < old.length(); i++) {
            String w = old.optString(i);
            if (v.has(w) && !isStudied(w) && !cur.contains(w)) cur.add(w);
        }
        Set<String> used = new HashSet<>();
        Iterator<String> dates = plans.keys();
        while (dates.hasNext()) {
            JSONArray x = plans.optJSONArray(dates.next());
            if (x != null) for (int i = 0; i < x.length(); i++) used.add(x.optString(i));
        }
        Iterator<String> lw = obj("learnedWords").keys();
        while (lw.hasNext()) used.add(lw.next());
        Iterator<String> rr = obj("readRounds").keys();
        while (rr.hasNext()) used.add(rr.next());
        int n = Math.max(1, Math.min(10, s.optInt("dailyCount", 5)));
        for (int i = 0; i < v.size() && cur.size() < n; i++) {
            Vocab.Word w = v.word(i);
            if (w != null && !used.contains(w.en) && !cur.contains(w.en)) { cur.add(w.en); used.add(w.en); }
        }
        JSONArray na = new JSONArray();
        for (String w : cur) na.put(w);
        try { plans.put(t, na); } catch (Exception ignored) { }
        save();
    }

    public boolean awarded(String key) { return obj("dailyAwards").optJSONObject(today()) != null
            && obj("dailyAwards").optJSONObject(today()).optBoolean(key, false); }

    public void setAwarded(String key) {
        JSONObject d = obj("dailyAwards").optJSONObject(today());
        if (d == null) { d = new JSONObject(); try { obj("dailyAwards").put(today(), d); } catch (Exception ignored) { } }
        try { d.put(key, true); } catch (Exception ignored) { }
        save();
    }

    public boolean challengeDone(String level) { return obj("challenges").optJSONObject(today()) != null
            && obj("challenges").optJSONObject(today()).optBoolean(level, false); }

    public void setChallengeDone(String level) {
        JSONObject d = obj("challenges").optJSONObject(today());
        if (d == null) { d = new JSONObject(); try { obj("challenges").put(today(), d); } catch (Exception ignored) { } }
        try { d.put(level, true); } catch (Exception ignored) { }
        save();
    }

    public boolean allThreeDone() {
        return challengeDone("l1") && challengeDone("l2") && challengeDone("l3");
    }

    public boolean reviewDone() { return obj("reviewDone").optBoolean(today(), false); }
    public void setReviewDone() { try { obj("reviewDone").put(today(), true); } catch (Exception ignored) { } save(); }

    // 复习统计（三端统一口径）：每词累计通过 / 不会次数，加权抽词
    private JSONObject stat(String en) {
        JSONObject o = obj("reviewStats").optJSONObject(en);
        if (o == null) { o = new JSONObject(); try { obj("reviewStats").put(en, o); } catch (Exception ignored) { } }
        return o;
    }
    public int reviewPass(String en) { return stat(en).optInt("pass", 0); }
    public int reviewFail(String en) { return stat(en).optInt("fail", 0); }
    public double reviewWeight(String en) { return (1 + 3.0 * reviewFail(en)) / (1 + reviewPass(en)); }

    public void addReviewPass(String en) {
        try { stat(en).put("pass", reviewPass(en) + 1); } catch (Exception ignored) { }
        save();
    }
    /// 点「我不会，请提醒我」：不会次数 +1，并记入当天不会词名单（当天不计分、次日优先）
    public void addReviewFail(String en) {
        try { stat(en).put("fail", reviewFail(en) + 1); } catch (Exception ignored) { }
        JSONArray a = obj("reviewFailDaily").optJSONArray(today());
        if (a == null) { a = new JSONArray(); try { obj("reviewFailDaily").put(today(), a); } catch (Exception ignored) { } }
        for (int i = 0; i < a.length(); i++) if (en.equals(a.optString(i))) { unmasterWord(en); return; }
        a.put(en);
        unmasterWord(en);   // 复习未通过：退回未掌握，保留已学习
    }
    public JSONArray failWordsOn(String date) {
        JSONArray a = obj("reviewFailDaily").optJSONArray(date);
        return a == null ? new JSONArray() : a;
    }
    public boolean failToday(String en) {
        JSONArray a = failWordsOn(today());
        for (int i = 0; i < a.length(); i++) if (en.equals(a.optString(i))) return true;
        return false;
    }

    public boolean checkedIn() { return obj("checkins").optBoolean(today(), false); }
    public void checkIn() { try { obj("checkins").put(today(), true); } catch (Exception ignored) { } save(); }

    public List<String> extraWords() {
        List<String> out = new ArrayList<>();
        JSONArray a = arr("extraWords");
        for (int i = 0; i < a.length(); i++) out.add(a.optString(i));
        return out;
    }
    public void setExtraWords(List<String> ws) {
        JSONArray a = new JSONArray();
        for (String w : ws) a.put(w);
        put("extraWords", a);
        put("extraLevels", new JSONObject());
        save();
    }
    public boolean extraLevel(String lv) { return obj("extraLevels").optBoolean(lv, false); }
    public void setExtraLevel(String lv) { try { obj("extraLevels").put(lv, true); } catch (Exception ignored) { } save(); }
    public boolean extraAllDone() { return extraLevel("l1") && extraLevel("l2") && extraLevel("l3"); }

    public int challengeCursor() { return s.optInt("challengeCursor", 0); }
    public void setChallengeCursor(int n) { put("challengeCursor", n); save(); }

    /// 闯关只挑战「已学习但未掌握」的词，今日已学习的 5 词优先
    public List<String> challengeWords(Vocab v) {
        List<String> ex = extraWords();
        if (!ex.isEmpty() && !extraAllDone()) return ex;
        List<String> pick = new ArrayList<>();
        for (String w : todayWords(v)) if (isStudied(w) && !isMastered(w)) pick.add(w);
        if (!pick.isEmpty()) return pick.size() > 5 ? new ArrayList<>(pick.subList(0, 5)) : pick;
        List<String> all = studiedNotMastered(v);
        return all.size() > 5 ? new ArrayList<>(all.subList(0, 5)) : all;
    }

    public JSONArray rewards() { return arr("rewards"); }
    public JSONArray exchanges() { return arr("exchanges"); }

    public void addReward(String name, int cost) {
        JSONObject o = new JSONObject();
        try { o.put("name", name); o.put("cost", cost); } catch (Exception ignored) { }
        rewards().put(o); save();
    }
    public void removeReward(int i) { if (i >= 0 && i < rewards().length()) { rewards().remove(i); save(); } }

    public boolean exchange(String name, int cost) {
        if (points() < cost) return false;
        addPoints(-cost, "兑换 " + name);
        JSONObject o = new JSONObject();
        try { o.put("name", name); o.put("cost", cost); o.put("date", today()); o.put("status", "pending"); }
        catch (Exception ignored) { }
        exchanges().put(o); save();
        return true;
    }
    public void confirmExchange(int i) {
        if (i >= 0 && i < exchanges().length()) {
            JSONObject o = exchanges().optJSONObject(i);
            if (o != null) { try { o.put("status", "done"); } catch (Exception ignored) { } save(); }
        }
    }
    public int pendingCount() {
        int n = 0;
        for (int i = 0; i < exchanges().length(); i++) {
            JSONObject o = exchanges().optJSONObject(i);
            if (o != null && "pending".equals(o.optString("status"))) n++;
        }
        return n;
    }

    public String pin() { return s.optString("parentPin", "1234"); }
    public void setPin(String p) { put("parentPin", p); save(); }
    public String nickname() { return s.optString("nickname", "宝宝"); }
    public void setNickname(String n) { put("nickname", n); save(); }
    public int dailyCount() { return s.optInt("dailyCount", 5); }
    public void setDailyCount(int n) { put("dailyCount", Math.max(1, Math.min(10, n))); save(); }

    public String exportJson() { return s.toString(); }

    public boolean importJson(String raw) {
        try {
            JSONObject n = new JSONObject(raw);
            if (!n.has("learned") && !n.has("points")) return false;
            s = n;
            normalize();
            return true;
        } catch (Exception e) { return false; }
    }

    public void clearAll() {
        s = new JSONObject();
        normalize();
    }

    public JSONObject raw() { return s; }
}
