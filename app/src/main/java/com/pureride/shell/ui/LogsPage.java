package com.pureride.shell.ui;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.pureride.util.HookStatus;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 日志页：真实接入模块回报的运行记录（最近 300 条），可按应用筛选。
 *
 * 记录来源：被 hook 的应用里 HookUtil.report() 命中一次就广播回一条，模块进程的
 * HookReportReceiver 收下存进 HookStatus；激活成功也会记一条「模块已加载」。
 * 全部走模块自己的存储，不依赖 root / logcat。
 */
final class LogsPage {

    private static final int F_ALL = 0;
    private static final int F_NIU = 1;
    private static final int F_NINEBOT = 2;
    private static final int F_TAILG = 3;

    private final MainActivity host;
    private final Theme t;

    private int filter = F_ALL;
    private LinearLayout listBox;

    LogsPage(MainActivity h) {
        host = h;
        t = h.t;
    }

    View build() {
        ScrollView sv = new ScrollView(host);
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        int pad = Ui.dp(host, 18);
        sv.setPadding(pad, Ui.dp(host, 10), pad, Ui.dp(host, 26));

        LinearLayout col = Ui.col(host);
        sv.addView(col, new FrameLayout.LayoutParams(Ui.match(), Ui.wrap()));

        TextView title = Ui.text(host, "日志", 30, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        col.addView(title);
        TextView cap = Ui.text(host, "模块在被精简应用中的运行记录，由模块自己回报。", 13, t.textSecondary);
        col.addView(cap, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 5), 0, 0));

        // ---- 筛选胶囊
        LinearLayout chips = Ui.row(host);
        String[] labels = {"全部", "小牛电动", "九号出行", "台铃智能"};
        final TextView[] chipViews = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            final TextView c = Ui.text(host, labels[i], 13, t.textSecondary);
            c.setTypeface(Ui.MEDIUM);
            c.setGravity(Gravity.CENTER);
            c.setPadding(Ui.dp(host, 13), Ui.dp(host, 8), Ui.dp(host, 13), Ui.dp(host, 8));
            chipViews[i] = c;
            c.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    filter = index;
                    for (int j = 0; j < chipViews.length; j++) {
                        paintChip(chipViews[j], j == filter);
                    }
                    refresh();
                }
            });
            LinearLayout.LayoutParams lp = Ui.lp(Ui.wrap(), Ui.wrap());
            if (i > 0) {
                lp.leftMargin = Ui.dp(host, 6);
            }
            chips.addView(c, lp);
        }
        for (int i = 0; i < chipViews.length; i++) {
            paintChip(chipViews[i], i == filter);
        }
        col.addView(chips, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 16), 0, 0));

        listBox = Ui.col(host);
        col.addView(listBox, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 14), 0, 0));
        refresh();

        TextView tip = Ui.text(host, "只保留最近 " + HookStatus.MAX_LOG + " 条 · 由模块从目标应用回报，不依赖 root 或 logcat",
                12, t.textTertiary);
        tip.setGravity(Gravity.CENTER);
        col.addView(tip, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 18), 0, 0));

        return sv;
    }

    private void refresh() {
        if (listBox == null) {
            return;
        }
        listBox.removeAllViews();
        List<HookStatus.Entry> all = HookStatus.logs(host);
        String wantPkg = filter == F_NIU ? "com.niu.cloud"
                : filter == F_NINEBOT ? "cn.ninebot.ninebot"
                : filter == F_TAILG ? "com.tailg.run.intelligence" : null;
        List<HookStatus.Entry> shown = new ArrayList<>();
        for (HookStatus.Entry e : all) {
            if (wantPkg == null || wantPkg.equals(e.pkg)) {
                shown.add(e);
            }
        }

        if (shown.isEmpty()) {
            listBox.addView(emptyCard(wantPkg == null && all.isEmpty()));
            return;
        }

        LinearLayout card = Ui.col(host);
        card.setBackground(Ui.bg(t.surface, Ui.dp(host, 24)));
        for (int i = 0; i < shown.size(); i++) {
            card.addView(entryRow(shown.get(i)));
            if (i < shown.size() - 1) {
                View dv = Ui.divider(host, t);
                dv.setLayoutParams(Ui.mar(Ui.lp(Ui.match(), Math.max(1, Ui.dp(host, 1))),
                        Ui.dp(host, 16), 0, Ui.dp(host, 16), 0));
                card.addView(dv);
            }
        }
        listBox.addView(card);
    }

    private View entryRow(HookStatus.Entry e) {
        LinearLayout row = Ui.col(host);
        row.setPadding(Ui.dp(host, 16), Ui.dp(host, 13), Ui.dp(host, 16), Ui.dp(host, 13));

        LinearLayout top = Ui.row(host);
        String appName = e.pkg;
        try {
            com.pureride.core.AppDefs.AppDef def = com.pureride.core.AppDefs.byPackage(e.pkg);
            if (def != null) {
                appName = def.name;
            }
        } catch (Throwable ignored) {
        }
        TextView who = Ui.text(host, appName, 13, t.textPrimary);
        who.setTypeface(Ui.MEDIUM);
        top.addView(who);

        int kc = "activate".equals(e.kind) ? t.success : t.accent;
        TextView kind = Ui.text(host, kindLabel(e.kind), 11, kc);
        kind.setTypeface(Ui.MEDIUM);
        kind.setBackground(Ui.bg(Ui.withAlpha(kc, 0.15f), Ui.dp(host, 10)));
        kind.setPadding(Ui.dp(host, 8), Ui.dp(host, 3), Ui.dp(host, 8), Ui.dp(host, 3));
        top.addView(kind, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), Ui.dp(host, 8), 0, 0, 0));

        top.addView(new View(host), Ui.lp(0, 1, 1f));

        TextView time = Ui.text(host, fmtTime(e.at), 11.5f, t.textTertiary);
        top.addView(time);
        row.addView(top);

        TextView desc = Ui.text(host, e.desc == null || e.desc.length() == 0 ? "（无描述）" : e.desc,
                14, t.textPrimary);
        desc.setLineSpacing(Ui.dp(host, 3), 1f);
        row.addView(desc, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 7), 0, 0));
        return row;
    }

    private View emptyCard(boolean noLogsAtAll) {
        LinearLayout empty = Ui.col(host);
        empty.setBackground(Ui.bg(t.surface, Ui.dp(host, 24)));
        empty.setGravity(Gravity.CENTER_HORIZONTAL);
        empty.setPadding(Ui.dp(host, 24), Ui.dp(host, 36), Ui.dp(host, 24), Ui.dp(host, 36));

        FrameLayout circle = new FrameLayout(host);
        circle.setBackground(Ui.circle(t.accentContainer));
        GlyphView doc = new GlyphView(host, GlyphView.DOC, t.accent, 1.7f);
        circle.addView(doc, new FrameLayout.LayoutParams(Ui.dp(host, 32), Ui.dp(host, 32), Gravity.CENTER));
        empty.addView(circle, Ui.lp(Ui.dp(host, 72), Ui.dp(host, 72)));

        TextView et = Ui.text(host, noLogsAtAll ? "暂无日志" : "该应用暂无记录", 17, t.textPrimary);
        et.setTypeface(Ui.MEDIUM);
        et.setGravity(Gravity.CENTER);
        empty.addView(et, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 16), 0, 0));

        TextView ed = Ui.text(host, noLogsAtAll
                        ? "开启模块并重新打开作用域内的应用后，\n激活与精简记录会由模块回报到这里。"
                        : "打开这个应用并触发一次精简后，\n模块回报的记录会出现在这里。",
                12.5f, t.textTertiary);
        ed.setGravity(Gravity.CENTER);
        ed.setLineSpacing(Ui.dp(host, 4), 1f);
        empty.addView(ed, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 7), 0, 0));
        return empty;
    }

    private static String kindLabel(String kind) {
        if (kind == null) {
            return "记录";
        }
        if ("activate".equals(kind)) {
            return "激活";
        }
        if ("tab".equals(kind)) {
            return "栏目";
        }
        if ("detail-tab".equals(kind)) {
            return "详情";
        }
        if ("ad".equals(kind)) {
            return "广告";
        }
        if ("dialog".equals(kind)) {
            return "弹窗";
        }
        if ("popup".equals(kind)) {
            return "浮层";
        }
        if ("guide".equals(kind)) {
            return "引导";
        }
        if ("page".equals(kind)) {
            return "页面";
        }
        return kind.length() > 4 ? kind.substring(0, 4) : kind;
    }

    private static String fmtTime(long at) {
        if (at <= 0L) {
            return "—";
        }
        try {
            return new SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()).format(new Date(at));
        } catch (Throwable e) {
            return "—";
        }
    }

    private void paintChip(TextView c, boolean selected) {
        float r = Ui.dp(host, 16);
        if (selected) {
            c.setTextColor(t.accent);
            c.setBackground(Ui.bg(t.accentContainer, r));
        } else {
            c.setTextColor(t.textSecondary);
            c.setBackground(Ui.pressable(r, t.ripple, Ui.bg(t.surfaceVar, r)));
        }
    }
}
