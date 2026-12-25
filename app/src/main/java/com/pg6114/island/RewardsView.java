package com.pg6114.island;

import android.view.View;
import android.widget.LinearLayout;
import org.json.JSONArray;
import org.json.JSONObject;

final class RewardsView extends BaseView {
    RewardsView(MainActivity m) { super(m); }

    @Override View render() {
        LinearLayout page = Ui.col(m);
        int p = Ui.dp(m, 12);
        page.setPadding(p, p, p, Ui.dp(m, 24));

        LinearLayout head = Ui.card(m);
        head.addView(Ui.text(m, "奖励商城", 18, Ui.PRIMARY_DARK, true));
        head.addView(Ui.text(m, "当前积分：" + s.points() + " 分 · 兑换后由家长确认", 15, Ui.ACCENT, true));
        page.addView(head);

        LinearList(page, "可兑换的奖励", null);
        JSONArray rewards = s.rewards();
        for (int i = 0; i < rewards.length(); i++) {
            JSONObject o = rewards.optJSONObject(i);
            if (o == null) continue;
            final String name = o.optString("name");
            final int cost = o.optInt("cost", 10);
            LinearLayout c = Ui.card(m);
            LinearLayout row = Ui.row(m);
            LinearLayout left = Ui.col(m);
            left.addView(Ui.text(m, name, 16, Ui.INK, true));
            left.addView(Ui.text(m, cost + " 分", 13, Ui.MUTED, false));
            row.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.button(m, s.points() >= cost ? "兑换" : "积分不够",
                    s.points() >= cost ? Ui.OK : 0xFFCBD5E1,
                    vv -> { if (s.exchange(name, cost)) toast("兑换成功，等家长确认"); else toast("积分不够"); refresh(); }),
                    new LinearLayout.LayoutParams(Ui.dp(m, 90), LinearLayout.LayoutParams.WRAP_CONTENT));
            c.addView(row);
            page.addView(c);
        }

        LinearList(page, "兑换记录", null);
        JSONArray ex = s.exchanges();
        if (ex.length() == 0) page.addView(Ui.text(m, "还没有兑换记录", 13, Ui.MUTED, false));
        for (int i = ex.length() - 1; i >= Math.max(0, ex.length() - 10); i--) {
            JSONObject o = ex.optJSONObject(i);
            if (o == null) continue;
            String status = "done".equals(o.optString("status")) ? "家长已确认" : "待家长确认";
            LinearLayout c = Ui.card(m);
            c.addView(Ui.text(m, o.optString("name") + " · " + o.optInt("cost") + " 分", 15, Ui.INK, true));
            c.addView(Ui.text(m, o.optString("date") + " · " + status, 12,
                    "done".equals(o.optString("status")) ? Ui.OK : Ui.ACCENT, false));
            page.addView(c);
        }

        LinearList(page, "积分流水（最近 10 条）", null);
        JSONArray log = s.raw().optJSONArray("pointLog");
        if (log == null || log.length() == 0) page.addView(Ui.text(m, "还没有积分记录", 13, Ui.MUTED, false));
        else {
            for (int i = log.length() - 1; i >= Math.max(0, log.length() - 10); i--) {
                JSONObject o = log.optJSONObject(i);
                if (o == null) continue;
                int d = o.optInt("delta");
                LinearLayout c = Ui.card(m);
                c.addView(Ui.text(m, (d >= 0 ? "+" : "") + d + " 分  " + o.optString("reason"),
                        14, d >= 0 ? Ui.OK : Ui.BAD, true));
                c.addView(Ui.text(m, o.optString("date"), 12, Ui.MUTED, false));
                page.addView(c);
            }
        }
        return Ui.scroll(m, page);
    }

    private void LinearList(LinearLayout page, String title, String unused) {
        android.widget.TextView t = Ui.text(m, title, 16, Ui.PRIMARY_DARK, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(m, 8);
        lp.bottomMargin = Ui.dp(m, 4);
        t.setLayoutParams(lp);
        page.addView(t);
    }
}
