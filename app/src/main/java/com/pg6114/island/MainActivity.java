package com.pg6114.island;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    public Vocab vocab;
    public Store store;
    public Speech speech;

    static final String[] TABS = {"今日学习", "闯关", "复习", "奖励", "家长"};
    private int tab = 0;
    private LinearLayout header, content, tabBar;
    private StudyView study;
    private ChallengeView challenge;
    private ReviewView review;
    private RewardsView rewards;
    private ParentView parent;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        vocab = Vocab.get(this);
        store = Store.get(this);
        speech = Speech.get(this);
        study = new StudyView(this);
        challenge = new ChallengeView(this);
        review = new ReviewView(this);
        rewards = new RewardsView(this);
        parent = new ParentView(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);

        header = Ui.row(this);
        header.setBackgroundColor(Ui.CARD);
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 12));

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f);
        content.setLayoutParams(clp);

        tabBar = Ui.row(this);
        tabBar.setBackgroundColor(Ui.CARD);
        tabBar.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 10));

        root.addView(header);
        root.addView(content);
        root.addView(tabBar);
        setContentView(root);
        refresh();
    }

    public void refresh() {
        renderHeader();
        renderTabs();
        content.removeAllViews();
        content.addView(current().render(), new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT));
    }

    private BaseView current() {
        switch (tab) {
            case 1: return challenge;
            case 2: return review;
            case 3: return rewards;
            case 4: return parent;
            default: return study;
        }
    }

    private void renderHeader() {
        header.removeAllViews();
        LinearLayout left = Ui.col(this);
        left.addView(Ui.text(this, "小英语探险岛", 19, Ui.PRIMARY_DARK, true));
        left.addView(Ui.text(this, store.nickname() + " · " + Store.today()
                + (store.checkedIn() ? " · 今日已打卡" : " · 今日未打卡"), 12, Ui.MUTED, false));
        header.addView(left, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        TextView pts = Ui.text(this, "★ " + store.points() + " 分", 17, Ui.ACCENT, true);
        pts.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(pts);
    }

    private void renderTabs() {
        tabBar.removeAllViews();
        for (int i = 0; i < TABS.length; i++) {
            final int k = i;
            TextView t = Ui.button(this, TABS[i], i == tab ? Ui.PRIMARY : Ui.SOFT, vv -> go(k));
            if (i != tab) t.setTextColor(Ui.MUTED);
            t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 13);
            t.setMinHeight(Ui.dp(this, 50));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            tabBar.addView(t, lp);
        }
    }

    public void go(int t) { tab = t; refresh(); }

    public void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (!speech.onActivityResult(req, res, data)) super.onActivityResult(req, res, data);
    }

    @Override protected void onDestroy() {
        speech.shutdown();
        super.onDestroy();
    }
}
