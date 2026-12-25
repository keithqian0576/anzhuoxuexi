package com.pg6114.island;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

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
        obj("reviewDone"); obj("dailyAwards"); obj("checkins"); obj("extraLevels");
        arr("exchanges"); arr("pointLog"); arr("extraWords");
        if (!s.has("parentPin")) put("parentPin", "1234");
        if (!s.has("nickname")) put("nickname", "宝宝");
        if (!s.has("dailyCount")) put("dailyCount", 5);
        if (!s.has("planCursor")) put("planCursor", 0);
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

    public boolean isLearned(String en) { return obj("learned").has(en); }

    public boolean markLearned(String en) {
        if (isLearned(en)) return false;
        try { obj("learned").put(en, today()); } catch (Exception ignored) { }
        addPoints(2, "闯关三星学会 " + en);
        return true;
    }

    public int learnedCount() { return obj("learned").length(); }

    public int readRounds(String en) { return obj("readRounds").optInt(en, 0); }

    public int addRound(String en) {
        int n = Math.min(Scoring.LEARN_ROUNDS, readRounds(en) + 1);
        try { obj("readRounds").put(en, n); } catch (Exception ignored) { }
        save();
        return n;
    }

    public List<String> todayWords(Vocab v) {
        String t = today();
        JSONArray a = obj("dayPlans").optJSONArray(t);
        int n = Math.max(1, Math.min(10, s.optInt("dailyCount", 5)));
        if (a == null || a.length() == 0) {
            int cursor = s.optInt("planCursor", 0);
            List<Integer> idx = v.batch(cursor, n);
            a = new JSONArray();
            for (int i : idx) a.put(v.word(i).en);
            try { obj("dayPlans").put(t, a); } catch (Exception ignored) { }
            put("planCursor", cursor + n);
            save();
        }
        List<String> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            String w = a.optString(i);
            if (v.has(w)) out.add(w);
        }
        return out;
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

    public List<String> challengeWords(Vocab v) {
        List<String> ex = extraWords();
        if (!ex.isEmpty() && !extraAllDone()) return ex;
        return todayWords(v);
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
