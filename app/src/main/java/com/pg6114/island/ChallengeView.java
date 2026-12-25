package com.pg6114.island;

import android.view.View;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;

final class ChallengeView extends BaseView {
    private int level = 1;
    private int q = 0;
    private boolean enPassed = false;
    private int retries = 0;
    private Scoring.Result rate = null;
    private String explain = "";
    private String explainKind = "info";
    private boolean selfCheck = false;
    private String picked = "";
    private boolean finished = false;
    private List<String> options = new ArrayList<>();

    ChallengeView(MainActivity m) { super(m); }

    private boolean extraMode() {
        List<String> ex = s.extraWords();
        return !ex.isEmpty() && !s.extraAllDone();
    }

    private List<String> words() { return s.challengeWords(v); }

    private Vocab.Word cur() {
        List<String> ws = words();
        if (q < 0 || q >= ws.size()) return null;
        Integer i = v.indexOf(ws.get(q));
        return i == null ? null : v.word(i);
    }

    private int curIdx() {
        List<String> ws = words();
        if (q < 0 || q >= ws.size()) return 0;
        Integer i = v.indexOf(ws.get(q));
        return i == null ? 0 : i;
    }

    private void makeOptions() {
        options = v.makeOptions(curIdx(), level == 2, 4);
    }

    @Override View render() {
        LinearLayout page = Ui.col(m);
        int p = Ui.dp(m, 12);
        page.setPadding(p, p, p, Ui.dp(m, 24));

        LinearLayout head = Ui.card(m);
        head.addView(Ui.text(m, "闯关挑战 · 第 " + level + " 关", 18, Ui.PRIMARY_DARK, true));
        head.addView(Ui.text(m, level == 1 ? "听英文，选中文意思" : level == 2 ? "听中文，找出英文单词"
                : "只看英文，先读英文再读中文，两项三星才算学会", 13, Ui.MUTED, false));
        head.addView(Ui.text(m, (extraMode() ? "加练组" : "今日 5 词") + " · 第 " + Math.min(q + 1, words().size())
                + " / " + words().size() + " 题", 12, Ui.MUTED, false));
        page.addView(head);

        LinearLayout levels = Ui.row(m);
        for (int i = 1; i <= 3; i++) {
            boolean done = extraMode() ? s.extraLevel("l" + i) : s.challengeDone("l" + i);
            levels.addView(Ui.tag(m, "第 " + i + " 关" + (done ? " ✓" : ""), done ? Ui.OK : (i == level ? Ui.PRIMARY : Ui.MUTED)),
                    tagLp());
        }
        page.addView(levels);

        if (finished) {
            LinearLayout f = Ui.card(m);
            f.addView(Ui.banner(m, "三关全部通关！可以继续挑战下一组 5 词，累积已学会的单词。", "ok"));
            f.addView(Ui.button(m, "继续挑战下一组 5 词", Ui.ACCENT, vv -> startExtra()));
            f.addView(Ui.text(m, "已学会 " + s.learnedCount() + " 词", 13, Ui.MUTED, false));
            page.addView(f);
            return Ui.scroll(m, page);
        }

        Vocab.Word w = cur();
        if (w == null) {
            page.addView(Ui.banner(m, "今日词表尚未准备好，先去「今日学习」看看。", "info"));
            return Ui.scroll(m, page);
        }

        if (level == 3) page.addView(thirdCard(w)); else page.addView(choiceCard(w));
        if (!explain.isEmpty()) page.addView(Ui.banner(m, explain, explainKind));
        return Ui.scroll(m, page);
    }

    private LinearLayout.LayoutParams tagLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(m, 3), 0, Ui.dp(m, 3), 0);
        return lp;
    }
    private LinearLayout.LayoutParams btnLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(m, 8);
        return lp;
    }
    private LinearLayout.LayoutParams halfLp() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(m, 3), 0, Ui.dp(m, 3), 0);
        return lp;
    }

    private View choiceCard(final Vocab.Word w) {
        LinearLayout c = Ui.card(m);
        LinearLayout qrow = Ui.row(m);
        qrow.addView(Ui.text(m, "第 " + (q + 1) + " 题", 13, Ui.MUTED, false));
        c.addView(qrow);
        if (level == 1) {
            TextViewBig(c, w.en);
            c.addView(Ui.button(m, "听英文发音", Ui.ACCENT, vv -> sp.speakEnglish(w.en)), btnLp());
        } else {
            TextViewBig(c, w.zhMain());
            c.addView(Ui.button(m, "听中文意思", Ui.ACCENT, vv -> sp.speakChinese(w.zhMain())), btnLp());
        }
        c.addView(Ui.text(m, level == 1 ? "选出正确的中文意思" : "选出正确的英文单词", 13, Ui.MUTED, false));
        if (options.isEmpty()) makeOptions();
        for (final String opt : options) {
            int color = opt.equals(picked) ? (isCorrect(w, opt) ? Ui.OK : Ui.BAD) : Ui.PRIMARY;
            c.addView(Ui.button(m, opt, color, vv -> choose(w, opt)), btnLp());
        }
        return c;
    }

    private void TextViewBig(LinearLayout c, String s) {
        android.widget.TextView t = Ui.text(m, s, 28, Ui.PRIMARY_DARK, true);
        t.setGravity(android.view.Gravity.CENTER);
        t.setPadding(0, Ui.dp(m, 8), 0, Ui.dp(m, 8));
        c.addView(t);
    }

    private boolean isCorrect(Vocab.Word w, String opt) {
        return level == 1 ? opt.equals(w.zhMain()) : opt.equals(w.en);
    }

    private void choose(final Vocab.Word w, String opt) {
        picked = opt;
        if (!isCorrect(w, opt)) {
            explainKind = "bad"; explain = "再想想～点别的选项试试"; refresh(); return;
        }
        explain = ""; picked = ""; q++;
        if (q >= words().size()) completeLevel(level);
        else { options = new ArrayList<>(); refresh(); }
    }

    private View thirdCard(final Vocab.Word w) {
        LinearLayout c = Ui.card(m);
        TextViewBig(c, w.en);
        c.addView(Ui.text(m, "中文：" + w.zh, 16, 0xFF0F766E, true));
        c.addView(Ui.text(m, enPassed ? "英文已三星，接着读中文意思" : "先跟读英文单词", 13, Ui.MUTED, false));
        LinearLayout row = Ui.row(m);
        row.addView(Ui.button(m, "跟读英文", Ui.PRIMARY, vv -> listen(w, "en")), halfLp());
        row.addView(Ui.button(m, "跟读中文", enPassed ? 0xFF0F766E : 0xFFCBD5E1,
                vv -> { if (enPassed) listen(w, "zh"); else toast("先跟读英文拿三星"); }), halfLp());
        c.addView(row);
        c.addView(Ui.text(m, "本步重读 " + retries + " / " + Scoring.MAX_RETRIES, 12, Ui.MUTED, false));
        if (rate != null) c.addView(Ui.rateBox(m, rate, rate.std.equals(w.en) ? "en" : "zh"));
        if (selfCheck) {
            LinearLayout sc = Ui.row(m);
            sc.addView(Ui.button(m, "我读对了（自评90分）", Ui.OK,
                    vv -> selfPass(w, enPassed ? "zh" : "en")), halfLp());
            sc.addView(Ui.button(m, "再练一次", Ui.SOFT,
                    vv -> { selfCheck = false; explain = ""; rate = null; refresh(); }), halfLp());
            c.addView(sc);
        }
        return c;
    }

    private void listen(final Vocab.Word w, String kind) {
        if (retries >= Scoring.MAX_RETRIES) { toast("本步重读次数已用完"); return; }
        if (kind.equals("zh") && !enPassed) { toast("先跟读英文拿三星"); return; }
        explain = ""; selfCheck = false;
        sp.listen(kind, new Speech.Callback() {
            @Override public void onResult(List<String> alts) {
                Scoring.Result best = null;
                for (String a : alts) {
                    Scoring.Result r = Scoring.rate(a, w, kind);
                    if (best == null || r.score > best.score) best = r;
                }
                if (best != null) handle(w, kind, best);
            }
            @Override public void onFail() {
                selfCheck = true; explainKind = "info";
                explain = "设备暂不支持自动辨识，可跟读后自评 90 分。"; refresh();
            }
        });
    }

    private void selfPass(Vocab.Word w, String kind) {
        String std = kind.equals("en") ? w.en : w.zhMain();
        handle(w, kind, new Scoring.Result(90, 3, true, std, std));
    }

    private void handle(Vocab.Word w, String kind, Scoring.Result r) {
        retries++; rate = r; selfCheck = false;
        if (!r.pass) {
            explainKind = "bad";
            explain = r.stars + " 星（" + r.score + " 分，未满 90 分），还可重读 "
                    + Math.max(0, Scoring.MAX_RETRIES - retries) + " 次";
            refresh(); return;
        }
        retries = 0; explainKind = "ok";
        if (kind.equals("en")) {
            enPassed = true; explain = "英文三星通过！接着读中文意思"; refresh(); return;
        }
        boolean fresh = s.markLearned(w.en);
        enPassed = false; rate = null;
        explain = fresh ? w.en + " 中英双三星，标记为已学会！+2 分" : w.en + " 本题通过！";
        q++;
        if (q >= words().size()) completeLevel(3);
        else refresh();
    }

    private void completeLevel(int n) {
        boolean wasExtra = extraMode();
        if (wasExtra) s.setExtraLevel("l" + n); else s.setChallengeDone("l" + n);
        int reward = n == 1 ? 5 : 8;
        s.addPoints(reward, "第 " + n + " 关通关");
        q = 0; enPassed = false; rate = null; picked = ""; options = new ArrayList<>();
        if (n >= 3) {
            if (!wasExtra && s.allThreeDone() && !s.awarded("all_challenge")) {
                s.setAwarded("all_challenge");
                s.addPoints(5, "今日三关全通");
            }
            finished = true;
            explainKind = "ok"; explain = "三关通关！+" + reward + " 分，可继续挑战下一组。";
        } else {
            level = n + 1;
            explainKind = "ok"; explain = "第 " + n + " 关通关！+" + reward + " 分，下一关已解锁。";
        }
        refresh();
    }

    private void startExtra() {
        int cursor = s.challengeCursor();
        List<Integer> idx = v.batch(cursor, 5);
        List<String> ws = new ArrayList<>();
        for (int i : idx) ws.add(v.word(i).en);
        s.setChallengeCursor(cursor + 5);
        s.setExtraWords(ws);
        level = 1; q = 0; finished = false; enPassed = false;
        retries = 0; rate = null; explain = "新的一组 5 词，开始加练！"; explainKind = "info";
        options = new ArrayList<>();
        refresh();
    }
}
