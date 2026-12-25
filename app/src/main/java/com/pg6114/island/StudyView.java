package com.pg6114.island;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class StudyView extends BaseView {
    static final class CardState {
        String step = "en";
        boolean enPassed = false;
        int retries = 0;
        Scoring.Result rate = null;
        String explain = "";
        String explainKind = "info";
        boolean selfCheck = false;
        boolean teaching = false;
    }

    private final Map<String, CardState> states = new HashMap<>();

    StudyView(MainActivity m) { super(m); }

    private CardState st(String en) {
        CardState c = states.get(en);
        if (c == null) { c = new CardState(); states.put(en, c); }
        return c;
    }

    @Override View render() {
        LinearLayout page = Ui.col(m);
        int pad = Ui.dp(m, 12);
        page.setPadding(pad, pad, pad, Ui.dp(m, 24));

        LinearLayout rule = Ui.card(m);
        rule.addView(Ui.text(m, "今天要处理", 16, Ui.PRIMARY_DARK, true));
        rule.addView(Ui.text(m, "每天 5 个新词：喇叭教读（先英文后中文）；跟读英文满 90 分后解锁跟读中文，两项都三星算 1 遍，每词 10 遍。闯关第 3 关三星才算「已学会」。",
                13, Ui.MUTED, false));
        page.addView(rule);

        List<String> today = s.todayWords(v);
        List<String> overdue = overdueWords();
        List<String> all = new ArrayList<>(today);
        for (String w : overdue) if (!all.contains(w)) all.add(w);
        for (String en : all) page.addView(wordCard(en, overdue.contains(en)));
        return Ui.scroll(m, page);
    }

    private List<String> overdueWords() {
        List<String> out = new ArrayList<>();
        org.json.JSONObject plans = s.raw().optJSONObject("dayPlans");
        if (plans == null) return out;
        java.util.Iterator<String> it = plans.keys();
        String t = Store.today();
        while (it.hasNext()) {
            String d = it.next();
            if (d.compareTo(t) >= 0) continue;
            org.json.JSONArray a = plans.optJSONArray(d);
            if (a == null) continue;
            for (int i = 0; i < a.length(); i++) {
                String w = a.optString(i);
                if (v.has(w) && s.readRounds(w) < Scoring.LEARN_ROUNDS && !s.isLearned(w) && !out.contains(w))
                    out.add(w);
            }
        }
        return out;
    }

    private View wordCard(String en, boolean overdue) {
        Integer ii = v.indexOf(en);
        Vocab.Word w = v.word(ii == null ? 0 : ii);
        if (w == null) return Ui.space(m, 0);
        CardState c = st(en);
        int rounds = s.readRounds(en);
        boolean done = rounds >= Scoring.LEARN_ROUNDS;
        boolean learned = s.isLearned(en);
        Vocab.Level lv = v.levelOf(ii == null ? 0 : ii);

        LinearLayout card = Ui.card(m);
        LinearLayout top = Ui.row(m);
        top.addView(Ui.tag(m, overdue ? "逾期补学" : learned ? "已学会" : done ? "待闯关三星" : (lv == null ? "新词" : lv.key),
                overdue ? Ui.BAD : learned ? Ui.OK : done ? Ui.ACCENT : Ui.PRIMARY));
        TextView right = Ui.text(m, "跟读 " + rounds + " / " + Scoring.LEARN_ROUNDS + " 遍", 12, Ui.MUTED, false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        right.setGravity(android.view.Gravity.END);
        top.addView(right, rlp);
        card.addView(top);
        card.addView(Ui.space(m, 8));

        TextView big = Ui.text(m, w.en, 30, Ui.PRIMARY_DARK, true);
        big.setGravity(android.view.Gravity.CENTER);
        card.addView(big);
        if (!w.ph.isEmpty()) {
            TextView ph = Ui.text(m, w.ph, 13, Ui.MUTED, false);
            ph.setGravity(android.view.Gravity.CENTER);
            card.addView(ph);
        }
        TextView zh = Ui.text(m, w.zh, 20, 0xFF0F766E, true);
        zh.setGravity(android.view.Gravity.CENTER);
        card.addView(zh);
        if (!w.eg.isEmpty()) {
            TextView eg = Ui.text(m, w.eg, 12, Ui.MUTED, false);
            eg.setGravity(android.view.Gravity.CENTER);
            card.addView(eg);
        }
        if (!w.tip.isEmpty()) card.addView(Ui.banner(m, w.tip, "info"));
        card.addView(Ui.space(m, 8));
        LinearLayout dl = Ui.row(m);
        dl.addView(Ui.dots(m, rounds, Scoring.LEARN_ROUNDS));
        card.addView(dl);
        card.addView(Ui.space(m, 10));

        LinearLayout btns = Ui.row(m);
        btns.addView(Ui.button(m, c.teaching ? "教读中…" : "教读", Ui.ACCENT,
                c.teaching ? null : vv -> teach(en, w)), buttonLp());
        btns.addView(Ui.button(m, "跟读英文", Ui.PRIMARY, vv -> listen(en, w, "en")), buttonLp());
        TextView zhBtn = Ui.button(m, "跟读中文", c.enPassed ? 0xFF0F766E : 0xFFCBD5E1,
                vv -> { if (c.enPassed) listen(en, w, "zh"); else toast("先跟读英文拿三星"); });
        btns.addView(zhBtn, buttonLp());
        card.addView(btns);

        card.addView(Ui.text(m, c.step.equals("en") ? "当前：先读英文" : "当前：再读中文", 12, Ui.MUTED, false));
        if (c.rate != null) card.addView(Ui.rateBox(m, c.rate, c.rate == null ? "en" : (c.rate.std.equals(w.en) ? "en" : "zh")));
        if (!c.explain.isEmpty()) card.addView(Ui.banner(m, c.explain, c.explainKind));
        if (c.selfCheck) {
            LinearLayout sc = Ui.row(m);
            sc.addView(Ui.button(m, "我读对了（自评90分）", Ui.OK, vv -> selfPass(en, w, c.step)), buttonLp());
            sc.addView(Ui.button(m, "再练一次", Ui.SOFT, vv -> { c.selfCheck = false; c.explain = ""; c.rate = null; refresh(); }), buttonLp());
            card.addView(sc);
        }
        if (c.retries >= Scoring.MAX_RETRIES && !c.selfCheck) {
            card.addView(Ui.banner(m, "本步已重读 10 次，可点「再练一次」重来这一遍", "info"));
        }
        return card;
    }

    private LinearLayout.LayoutParams buttonLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(m, 3), 0, Ui.dp(m, 3), 0);
        return lp;
    }

    private void teach(String en, Vocab.Word w) {
        CardState c = st(en);
        if (c.teaching) return;
        c.teaching = true;
        refresh();
        sp.teach(w, () -> { c.teaching = false; refresh(); });
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (c.teaching) { c.teaching = false; refresh(); }
        }, 6000);
    }

    private void listen(String en, Vocab.Word w, String kind) {
        CardState c = st(en);
        if (c.retries >= Scoring.MAX_RETRIES) { toast("本步重读次数已用完"); return; }
        if (kind.equals("zh") && !c.enPassed) { toast("先跟读英文拿三星"); return; }
        c.explain = ""; c.selfCheck = false;
        sp.listen(kind, new Speech.Callback() {
            @Override public void onResult(List<String> alts) {
                Scoring.Result best = null;
                for (String a : alts) {
                    Scoring.Result r = Scoring.rate(a, w, kind);
                    if (best == null || r.score > best.score) best = r;
                }
                if (best != null) handle(en, w, kind, best);
            }
            @Override public void onFail() {
                c.selfCheck = true;
                c.explainKind = "info";
                c.explain = "这台设备暂不支持自动辨识，可跟读后自评 90 分。";
                refresh();
            }
        });
    }

    private void selfPass(String en, Vocab.Word w, String kind) {
        String std = kind.equals("en") ? w.en : w.zhMain();
        handle(en, w, kind, new Scoring.Result(90, 3, true, std, std));
    }

    private void handle(String en, Vocab.Word w, String kind, Scoring.Result r) {
        CardState c = st(en);
        c.retries++;
        c.rate = r;
        c.selfCheck = false;
        if (!r.pass) {
            c.explainKind = "bad";
            c.explain = r.stars + " 星（" + r.score + " 分，未满 90 分），还可重读 "
                    + Math.max(0, Scoring.MAX_RETRIES - c.retries) + " 次";
            refresh();
            return;
        }
        c.explainKind = "ok";
        c.retries = 0;
        if (kind.equals("en")) {
            c.enPassed = true;
            c.step = "zh";
            c.explain = "英文三星通过！接着读中文意思";
            refresh();
            return;
        }
        int n = s.addRound(en);
        c.enPassed = false;
        c.step = "en";
        c.explain = "完成第 " + n + " / " + Scoring.LEARN_ROUNDS + " 遍！";
        if (n >= Scoring.LEARN_ROUNDS && !s.awarded("read_" + en)) {
            s.setAwarded("read_" + en);
            s.addPoints(5, "完成 10 遍跟读 " + en);
            checkAllDone();
        }
        refresh();
    }

    private void checkAllDone() {
        boolean all = true;
        for (String en : s.todayWords(v)) if (s.readRounds(en) < Scoring.LEARN_ROUNDS) all = false;
        if (all && !s.awarded("all_read")) {
            s.setAwarded("all_read");
            s.addPoints(10, "今日 5 词全部完成跟读");
            s.checkIn();
            toast("今日学习完成！+10 分并打卡");
        }
    }
}
