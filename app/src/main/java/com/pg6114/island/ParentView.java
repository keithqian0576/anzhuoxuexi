package com.pg6114.island;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import org.json.JSONArray;
import org.json.JSONObject;

final class ParentView extends BaseView {
    private boolean unlocked = false;
    private boolean confirmClear = false;
    private String msg = "";

    ParentView(MainActivity m) { super(m); }

    @Override View render() {
        LinearLayout page = Ui.col(m);
        int p = Ui.dp(m, 12);
        page.setPadding(p, p, p, Ui.dp(m, 24));

        if (!unlocked) {
            LinearLayout c = Ui.card(m);
            c.addView(Ui.text(m, "家长模式", 18, Ui.PRIMARY_DARK, true));
            c.addView(Ui.text(m, "输入 4 位密码（初始 1234）。密码只防误触，不是加密保护。", 13, Ui.MUTED, false));
            final EditText pin = edit("输入 4 位密码", true);
            c.addView(pin);
            c.addView(Ui.button(m, "进入家长模式", Ui.PRIMARY, vv -> {
                if (pin.getText().toString().equals(s.pin())) { unlocked = true; msg = ""; refresh(); }
                else { msg = "密码不对，再试一次"; refresh(); }
            }), full());
            if (!msg.isEmpty()) c.addView(Ui.banner(m, msg, "bad"));
            page.addView(c);
            return Ui.scroll(m, page);
        }

        LinearLayout stat = Ui.card(m);
        stat.addView(Ui.text(m, "学习统计", 17, Ui.PRIMARY_DARK, true));
        stat.addView(Ui.text(m, "总积分 " + s.points() + " · 已学习 " + s.studiedCount()
                + " 词 · 已掌握 " + s.masteredCount() + " 词 · 未学习 " + (v.size() - s.studiedCount())
                + " 词 · 词库共 " + v.size() + " 词", 14, Ui.INK, false));
        stat.addView(Ui.text(m, "今日打卡 " + (s.checkedIn() ? "已完成" : "未完成")
                + " · 复习 " + (s.reviewDone() ? "已完成" : "未完成")
                + " · 待确认兑换 " + s.pendingCount() + " 项", 13, Ui.MUTED, false));
        page.addView(stat);


        LinearList(page, "初始化已掌握单词");
        LinearLayout ini = Ui.card(m);
        ini.addView(Ui.text(m, "按教材顺序把前 N 个词标记为「已掌握」", 13, Ui.MUTED, false));
        final java.util.List<Vocab.Textbook> books = v.textbooks();
        java.util.List<String> names = new java.util.ArrayList<>();
        for (Vocab.Textbook b : books) names.add(b.name + "（" + b.count + " 词）");
        final Spinner spin = new Spinner(m);
        ArrayAdapter<String> ad = new ArrayAdapter<>(m, android.R.layout.simple_spinner_item, names);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spin.setAdapter(ad);
        ini.addView(spin);
        final android.widget.TextView bookDesc = Ui.text(m, "", 12, Ui.MUTED, false);
        ini.addView(bookDesc);
        int def = 0;
        for (int i = 0; i < books.size(); i++) if (books.get(i).key.equals("hujiao_sz2026")) { def = i; break; }
        spin.setSelection(def);
        spin.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < books.size()) bookDesc.setText(books.get(position).desc);
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        ini.addView(Ui.text(m, "宝贝已掌握单词数", 13, Ui.MUTED, false));
        final EditText cnt = edit("100", false);
        cnt.setInputType(InputType.TYPE_CLASS_NUMBER);
        ini.addView(cnt);
        ini.addView(Ui.button(m, "按教材顺序标记已掌握", Ui.PURPLE, vv -> {
            if (books.isEmpty()) { toast("教材词表资源缺失"); return; }
            int pos = spin.getSelectedItemPosition();
            if (pos < 0 || pos >= books.size()) { toast("请选择教材"); return; }
            int num = 0;
            try { num = Integer.parseInt(cnt.getText().toString().trim()); } catch (Exception ignored) { }
            if (num <= 0) { toast("请填写大于 0 的单词数"); return; }
            Vocab.Textbook book = books.get(pos);
            int count = Math.max(0, Math.min(num, book.count));
            int added = s.initMasteredWords(book.key, num, v);
            toast("已把" + book.name + "前 " + count + " 个词标记为已掌握（新增 " + added
                    + " 个），并同步标记已学习；积分与打卡不变");
            refresh();
        }), full());
        ini.addView(Ui.banner(m, "填写 N 并选择教材后，把该教材前 N 个词标记为「已掌握」（同时补上「已学习」），用于初始化已有基础。只追加状态，不改变积分、兑换与打卡；这些词立刻进入复习词池，今日学习与闯关都不会再出现它们。日后复习未通过会自动退回「未掌握」，重新回到闯关。", "info"));
        page.addView(ini);

        LinearList(page, "基本设置");
        LinearLayout set = Ui.card(m);
        final EditText nick = edit(s.nickname(), false);
        set.addView(Ui.text(m, "孩子昵称", 13, Ui.MUTED, false));
        set.addView(nick);
        final EditText count = edit(String.valueOf(s.dailyCount()), false);
        count.setInputType(InputType.TYPE_CLASS_NUMBER);
        set.addView(Ui.text(m, "每日新词数（1-10）", 13, Ui.MUTED, false));
        set.addView(count);
        set.addView(Ui.button(m, "保存设置", Ui.PRIMARY, vv -> {
            s.setNickname(nick.getText().toString().trim().isEmpty() ? "宝宝" : nick.getText().toString().trim());
            try { s.setDailyCount(Integer.parseInt(count.getText().toString().trim())); } catch (Exception ignored) { }
            toast("已保存"); refresh();
        }), full());
        final EditText newPin = edit("", true);
        set.addView(Ui.text(m, "修改密码（留空不改）", 13, Ui.MUTED, false));
        set.addView(newPin);
        set.addView(Ui.button(m, "修改密码", Ui.ACCENT, vv -> {
            String n = newPin.getText().toString().trim();
            if (n.length() == 4) { s.setPin(n); toast("密码已改为 " + n); }
            else toast("请输入 4 位数字");
            refresh();
        }), full());
        page.addView(set);

        LinearList(page, "待确认兑换");
        JSONArray ex = s.exchanges();
        int shown = 0;
        for (int i = 0; i < ex.length(); i++) {
            JSONObject o = ex.optJSONObject(i);
            if (o == null || "done".equals(o.optString("status"))) continue;
            final int k = i;
            LinearLayout c = Ui.card(m);
            c.addView(Ui.text(m, o.optString("name") + " · " + o.optInt("cost") + " 分 · " + o.optString("date"),
                    15, Ui.INK, true));
            c.addView(Ui.button(m, "确认已兑现", Ui.OK, vv -> { s.confirmExchange(k); toast("已确认"); refresh(); }), full());
            page.addView(c);
            shown++;
        }
        if (shown == 0) page.addView(Ui.text(m, "没有待确认的兑换", 13, Ui.MUTED, false));

        LinearList(page, "奖励管理");
        JSONArray rw = s.rewards();
        for (int i = 0; i < rw.length(); i++) {
            JSONObject o = rw.optJSONObject(i);
            if (o == null) continue;
            final int k = i;
            LinearLayout c = Ui.card(m);
            LinearLayout row = Ui.row(m);
            row.addView(Ui.text(m, o.optString("name") + " · " + o.optInt("cost") + " 分", 15, Ui.INK, true),
                    new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Ui.button(m, "删除", Ui.BAD, vv -> { s.removeReward(k); refresh(); }),
                    new LinearLayout.LayoutParams(Ui.dp(m, 80), LinearLayout.LayoutParams.WRAP_CONTENT));
            c.addView(row);
            page.addView(c);
        }
        LinearLayout add = Ui.card(m);
        final EditText name = edit("奖励名称", false);
        final EditText cost = edit("所需积分", false);
        cost.setInputType(InputType.TYPE_CLASS_NUMBER);
        add.addView(name); add.addView(cost);
        add.addView(Ui.button(m, "添加奖励", Ui.PRIMARY, vv -> {
            String n = name.getText().toString().trim();
            try {
                int c = Integer.parseInt(cost.getText().toString().trim());
                if (!n.isEmpty() && c > 0) { s.addReward(n, c); toast("已添加"); }
                else toast("请填名称和积分");
            } catch (Exception e) { toast("积分要填数字"); }
            refresh();
        }), full());
        page.addView(add);

        LinearList(page, "数据备份（与网页版互通）");
        LinearLayout bak = Ui.card(m);
        bak.addView(Ui.text(m, "导出：复制下面的 JSON 保存；导入：粘贴网页版导出的 JSON。", 13, Ui.MUTED, false));
        android.widget.TextView show = Ui.text(m, s.exportJson(), 11, Ui.MUTED, false);
        bak.addView(show);
        bak.addView(Ui.button(m, "复制 JSON 备份", Ui.ACCENT, vv -> {
            ClipboardManager cm = (ClipboardManager) m.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("backup", s.exportJson()));
            toast("已复制到剪贴板");
        }), full());
        final EditText imp = edit("粘贴网页版 JSON 备份", false);
        bak.addView(imp);
        bak.addView(Ui.button(m, "导入并合并", Ui.OK, vv -> {
            boolean ok = s.importJson(imp.getText().toString().trim());
            toast(ok ? "导入成功，已学习/已掌握词与积分已合并" : "格式不对，请检查 JSON");
            refresh();
        }), full());
        page.addView(bak);

        LinearList(page, "危险操作");
        LinearLayout clr = Ui.card(m);
        clr.addView(Ui.button(m, confirmClear ? "再点一次确认清空全部数据" : "清空全部数据", Ui.BAD, vv -> {
            if (confirmClear) { s.clearAll(); confirmClear = false; unlocked = false; toast("已清空"); }
            else { confirmClear = true; toast("再点一次确认"); }
            refresh();
        }), full());
        clr.addView(Ui.button(m, "退出家长模式", Ui.SOFT, vv -> { unlocked = false; confirmClear = false; refresh(); }), full());
        page.addView(clr);

        return Ui.scroll(m, page);
    }

    private EditText edit(String hint, boolean password) {
        EditText e = new EditText(m);
        e.setHint(hint);
        e.setTextSize(16);
        e.setSingleLine(true);
        e.setPadding(Ui.dp(m, 10), Ui.dp(m, 10), Ui.dp(m, 10), Ui.dp(m, 10));
        e.setBackground(Ui.round(0xFFF1F5FD, 12));
        if (password) e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        return e;
    }

    private LinearLayout.LayoutParams full() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(m, 8);
        return lp;
    }

    private void LinearList(LinearLayout page, String title) {
        android.widget.TextView t = Ui.text(m, title, 16, Ui.PRIMARY_DARK, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(m, 10);
        lp.bottomMargin = Ui.dp(m, 4);
        t.setLayoutParams(lp);
        page.addView(t);
    }
}
