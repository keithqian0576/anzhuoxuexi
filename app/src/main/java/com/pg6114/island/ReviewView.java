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
    private boolean selfCheck = false;
    private boolean started = false;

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
        head.addView(Ui.text(m, "只抽闯关三星已学会的词，每个词英文和中文各读对一次即通过。",
                13, Ui.MUTED, false));
        head.addView(Ui.text(m, "今日状态：" + (s.reviewDone() ? "已完成" : "未完成")
                + " · 已学会 " + s.learnedCount() + " 词", 12, Ui.MUTED, false));
        page.addView(head);

        if (!started) {
            LinearLayout c = Ui.card(m);
            c.addView(Ui.button(m, s.reviewDone() ? "再复习一遍" : "开始今日复习", Ui.PRIMARY, vv -> start()));
            if (s.learnedCount() == 0)
                c.addView(Ui.banner(m, "还没有已学会的词，先去「闯关」第 3 关拿三星吧。", "info"));
            page.addView(c);
            return Ui.scroll(m, page);
        }

        LinearLayout c = Ui.card(m);
        c.addView(Ui.text(m, "第 " + (qi + 1) + " / " + pool.size() + " 题", 13, Ui.MUTED, false));
        Vocab.Word w = cur();
        if (w == null) {
            c.addView(Ui.banner(m, "今日复习完成！+10 分", "ok"));
            c.addView(Ui.button(m, "再复习一遍", Ui.SOFT, vv -> start()));
            page.addView(c);
            return Ui.scroll(m, page);
        }
        android.widget.TextView big = Ui.text(m, w.en, 28, Ui.PRIMARY_DARK, true);
        big.setGravity(android.view.Gravity.CENTER);
        c.addView(big);
        c.addView(Ui.text(m, w.zh, 18, 0xFF0F766E, true));
        c.addView(Ui.text(m, enPassed ? "英文已通过，接着读中文意思" : "先跟读英文单词（读对一次即可）",
                13, Ui.MUTED, false));
        LinearLayout row = Ui.row(m);
        row.addView(Ui.button(m, "跟读英文", Ui.PRIMARY, vv -> listen(w, "en")), half());
        row.addView(Ui.button(m, "跟读中文", enPassed ? 0xFF0F766E : 0xFFCBD5E1,
                vv -> { if (enPassed) listen(w, "zh"); else toast("先跟读英文"); }), half());
        c.addView(row);
        c.addView(Ui.button(m, "听标准发音（先英后中）", Ui.ACCENT,
                vv -> sp.teach(w, null)), btn());
        c.addView(Ui.text(m, "本步重读 " + retries + " / " + Scoring.MAX_RETRIES, 12, Ui.MUTED, false));
        if (rate != null) c.addView(Ui.rateBox(m, rate, rate.std.equals(w.en) ? "en" : "zh"));
        if (selfCheck) {
            LinearLayout sc = Ui.row(m);
            sc.addView(Ui.button(m, "我读对了（自评90分）", Ui.OK,
                    vv -> selfPass(w, enPassed ? "zh" : "en")), half());
            sc.addView(Ui.button(m, "再练一次", Ui.SOFT,
                    vv -> { selfCheck = false; explain = ""; rate = null; refresh(); }), half());
            c.addView(sc);
        }
        page.addView(c);
        if (!explain.isEmpty()) page.addView(Ui.banner(m, explain, explainKind));
        return Ui.scroll(m, page);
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
        qi = 0; enPassed = false; retries = 0; rate = null; selfCheck = false;
        explain = ""; started = true;
        if (pool.isEmpty()) { started = false; toast("先去闯关攒够已学会的词"); }
        refresh();
    }

    private void listen(final Vocab.Word w, String kind) {
        if (retries >= Scoring.MAX_RETRIES) { toast("本步重读次数已用完"); return; }
        if (kind.equals("zh") && !enPassed) { toast("先跟读英文"); return; }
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
            enPassed = true; explain = "英文读对了！接着读中文意思"; refresh(); return;
        }
        enPassed = false; rate = null;
        qi++;
        explain = w.en + " 中英各读对一次，通过！";
        if (qi >= pool.size()) {
            s.setReviewDone();
            if (!s.awarded("review_done")) {
                s.setAwarded("review_done");
                s.addPoints(10, "完成每日 20 词复习");
            }
        }
        refresh();
    }
}
