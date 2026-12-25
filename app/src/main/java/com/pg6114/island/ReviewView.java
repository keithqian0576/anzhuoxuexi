package com.pg6114.island;

import android.view.View;
import android.widget.LinearLayout;
import java.util.ArrayList;
import java.util.List;

final class ReviewView extends BaseView {
    private static final int COUNT = 20;
    private List<Integer> pool = new ArrayList<>();
    private int qi = 0;
    private boolean enPassed = false;
    private int retries = 0;
    private Scoring.Result rate = null;
    private String explain = "";
    private String explainKind = "info";
    private boolean started = false;
    private int passedCount = 0;
    private final List<String> failedWords = new ArrayList<>();

    ReviewView(MainActivity m) { super(m); }

    private Vocab.Word cur() {
        if (qi < 0 || qi >= pool.size()) return null;
        return v.word(pool.get(qi));
    }

    @Override View render() {
        LinearLayout page = Ui.col(m);
        int p = Ui.dp(m, 12);
        page.setPadding(p, p, p, Ui.dp(m, 24));

        LinearLayout head = Ui.card(m);
        head.addView(Ui.text(m, "每日复习 · 20 个单词", 18, Ui.PRIMARY_DARK, true));
        head.addView(Ui.text(m, "只抽已掌握的词，加权随机：不会次数多的词更容易被抽到，昨天点过「我不会」的词今天优先出现。",
                13, Ui.MUTED, false));
        head.addView(Ui.text(m, "今日状态：" + (s.reviewDone() ? "已完成" : "未完成")
                + " · 已掌握 " + s.masteredCount() + " 词", 12, Ui.MUTED, false));
        page.addView(head);

        if (!started) {
            LinearLayout c = Ui.card(m);
            c.addView(Ui.button(m, s.reviewDone() ? "再复习一遍" : "开始今日复习", Ui.PRIMARY, vv -> start()));
            c.addView(Ui.banner(m, "固定 20 个词：英文、中文各读满 90 分（三星）自动换下一个词；未满 90 分可继续跟读，最多重试 10 次。不会就点「我不会，请提醒我」。", "info"));
            if (s.masteredCount() == 0)
                c.addView(Ui.banner(m, "还没有已掌握的词，先去「闯关」第 3 关拿三星吧。", "info"));
            page.addView(c);
            return Ui.scroll(m, page);
        }

        LinearLayout c = Ui.card(m);
        c.addView(Ui.text(m, "第 " + (qi + 1) + " / " + pool.size() + " 题 · 已通过 " + passedCount, 13, Ui.MUTED, false));
        Vocab.Word w = cur();
        if (w == null) {
            c.addView(Ui.banner(m, "今日复习完成！通过 " + passedCount + " / " + pool.size() + " 题", "ok"));
            for (String en : distinctFailed()) {
                c.addView(Ui.text(m, en + "：累计通过 " + s.reviewPass(en) + " 次 · 不会 " + s.reviewFail(en) + " 次，明天优先复习",
                        12, Ui.MUTED, false));
            }
            c.addView(Ui.button(m, "再复习一遍", Ui.SOFT, vv -> start()));
            page.addView(c);
            return Ui.scroll(m, page);
        }
        android.widget.TextView big = Ui.text(m, w.en, 28, Ui.PRIMARY_DARK, true);
        big.setGravity(android.view.Gravity.CENTER);
        c.addView(big);
        c.addView(Ui.text(m, w.zh, 18, 0xFF0F766E, true));
        c.addView(Ui.text(m, w.en + "：累计通过 " + s.reviewPass(w.en) + " 次 · 不会 " + s.reviewFail(w.en) + " 次"
                + (s.failToday(w.en) ? " · 今天已提醒，不计分" : ""), 12, Ui.MUTED, false));
        c.addView(Ui.text(m, enPassed ? "英文已通过，接着读中文意思" : "先跟读英文单词（满 90 分自动进入中文）",
                13, Ui.MUTED, false));
        LinearLayout row = Ui.row(m);
        row.addView(Ui.button(m, "跟读英文", Ui.PRIMARY, vv -> listen(w, "en")), half());
        row.addView(Ui.button(m, "跟读中文", enPassed ? 0xFF0F766E : 0xFFCBD5E1,
                vv -> { if (enPassed) listen(w, "zh"); else toast("先跟读英文"); }), half());
        c.addView(row);
        c.addView(Ui.button(m, "我不会，请提醒我", Ui.ACCENT,
                vv -> hint(w)), btn());
        c.addView(Ui.text(m, "本步重读 " + retries + " / " + Scoring.MAX_RETRIES, 12, Ui.MUTED, false));
        if (rate != null) c.addView(Ui.rateBox(m, rate, rate.std.equals(w.en) ? "en" : "zh"));
        if (retries >= Scoring.MAX_RETRIES) {
            c.addView(Ui.button(m, "跳过该词，继续下一个", Ui.SOFT, vv -> skip(w)), btn());
        }
        page.addView(c);
        if (!explain.isEmpty()) page.addView(Ui.banner(m, explain, explainKind));
        return Ui.scroll(m, page);
    }

    private List<String> distinctFailed() {
        List<String> out = new ArrayList<>();
        for (String en : failedWords) if (!out.contains(en)) out.add(en);
        return out;
    }

    private LinearLayout.LayoutParams half() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(m, 3), 0, Ui.dp(m, 3), 0);
        return lp;
    }
    private LinearLayout.LayoutParams btn() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(m, 8);
        return lp;
    }

    private void start() {
        pool = v.reviewPool(s, COUNT);
        qi = 0; enPassed = false; retries = 0; rate = null;
        explain = ""; started = true; passedCount = 0; failedWords.clear();
        if (pool.isEmpty()) { started = false; toast("还没有已掌握的词，先去闯关挑战吧"); }
        refresh();
    }

    /// 点「我不会，请提醒我」：先英后中领读，记不会次数，当天该词不计分
    private void hint(Vocab.Word w) {
        s.addReviewFail(w.en);
        sp.teach(w, null);
        explainKind = "info";
        explain = "已提醒：先读英文 " + w.en + "，再读中文意思。今天这个词不计分且退回未掌握，明天复习优先出现。";
        refresh();
    }

    /// 跳过也记为不会，且不计分
    private void skip(Vocab.Word w) {
        s.addReviewFail(w.en);
        if (!failedWords.contains(w.en)) failedWords.add(w.en);
        next();
    }

    private void listen(final Vocab.Word w, String kind) {
        if (retries >= Scoring.MAX_RETRIES) { toast("本步重读次数已用完"); return; }
        if (kind.equals("zh") && !enPassed) { toast("先跟读英文"); return; }
        explain = "";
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
                explainKind = "info";
                explain = "设备暂不支持自动辨识或未获得麦克风/语音识别权限，请检查权限后再点麦克风跟读。";
                refresh();
            }
        });
    }

    private void handle(Vocab.Word w, String kind, Scoring.Result r) {
        retries++; rate = r;
        if (!r.pass) {
            explainKind = "bad";
            int left = Math.max(0, Scoring.MAX_RETRIES - retries);
            if (left <= 0) {
                s.addReviewFail(w.en);
                if (!failedWords.contains(w.en)) failedWords.add(w.en);
                toast(w.en + " 重读次数用完，退回未掌握，去闯关重新掌握它");
                next(); return;
            }
            explain = r.stars + " 星（" + r.score + " 分，未满 90 分），还可重读 " + left + " 次";
            refresh(); return;
        }
        retries = 0; explainKind = "ok";
        if (kind.equals("en")) {
            enPassed = true; explain = "英文读对了！接着读中文意思"; refresh(); return;
        }
        enPassed = false; rate = null;
        if (s.failToday(w.en)) {
            if (!failedWords.contains(w.en)) failedWords.add(w.en);
            explain = "今天点过「我不会，请提醒我」，" + w.en + " 本轮不计分且退回未掌握";
        } else {
            passedCount++;
            s.addReviewPass(w.en);
            s.addPoints(1, "复习通过 " + w.en);
            if (!s.awarded("review_done")) {
                s.setAwarded("review_done");
                s.addPoints(5, "每日复习通过奖励");
            }
            explain = w.en + " 中英各读对一次，通过！";
        }
        next();
    }

    private void next() {
        qi++;
        if (qi >= pool.size()) s.setReviewDone();
        refresh();
    }
}
