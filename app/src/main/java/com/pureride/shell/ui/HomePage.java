package com.pureride.shell.ui;

import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 主页（概览）：大标题 → 状态 Hero 卡 → 数据速览 → 使用说明。
 *
 * 状态分两层：
 *   framework  LSPosed 是否已把模块注入 PureRide 自身进程（作用域勾选 PureRide 自身，打开本界面即可判定）
 *   active     小牛电动 / 九号出行 / 台铃智能 启动并注入成功后广播回来的激活标记（模块侧回报）
 */
final class HomePage {

    private final MainActivity host;
    private final Theme t;
    private final ShellData d;

    HomePage(MainActivity h) {
        host = h;
        t = h.t;
        d = ShellData.get();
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

        // ------------------------------------------------ 大标题 + 刷新
        LinearLayout head = Ui.row(host);
        LinearLayout titles = Ui.col(host);
        TextView title = Ui.text(host, "PureRide", 30, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        titles.addView(title);
        TextView tag = Ui.text(host, "路远心净，风起即骋。", 13, t.textSecondary);
        titles.addView(tag, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 4), 0, 0));
        head.addView(titles, Ui.lp(0, Ui.wrap(), 1f));

        TextView refresh = Ui.text(host, "刷新", 13, t.onAccentContainer);
        refresh.setTypeface(Ui.MEDIUM);
        refresh.setGravity(Gravity.CENTER);
        int rh = Ui.dp(host, 36);
        refresh.setBackground(Ui.pressable(rh / 2f, t.ripple, Ui.bg(t.accentContainer, rh / 2f)));
        refresh.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.reload(host);
                host.toast(d.framework ? "已刷新 · LSPosed 已接入"
                        : (d.active ? "已刷新 · 模块已生效" : "已刷新 · 尚未检测到接入"));
                host.reloadTab();
            }
        });
        head.addView(refresh, Ui.lp(Ui.dp(host, 66), rh));
        col.addView(head);

        // ------------------------------------------------ 状态 Hero 卡
        boolean ok = d.framework || d.active;
        String stateLine;
        if (d.framework && d.active) {
            stateLine = "LSPosed 已接入 · " + d.nameOf(d.lastPkg) + " 已生效";
        } else if (d.framework) {
            stateLine = "LSPosed 已接入 · 目标应用尚未回报";
        } else if (d.active) {
            stateLine = "模块已生效 · 最近 " + d.nameOf(d.lastPkg);
        } else if (d.staleApps > 0) {
            stateLine = "模块已更新 · 重新打开被精简应用";
        } else {
            stateLine = "未接入 LSPosed · 作用域勾选自身";
        }

        LinearLayout hero = Ui.col(host);
        GradientDrawable hbg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                ok ? new int[]{t.heroStart, t.heroEnd}
                        : new int[]{t.heroMutedStart, t.heroMutedEnd});
        hbg.setCornerRadius(Ui.dp(host, 26));
        hero.setBackground(hbg);
        hero.setPadding(Ui.dp(host, 20), Ui.dp(host, 19), Ui.dp(host, 20), Ui.dp(host, 19));
        hero.setElevation(Ui.dp(host, 2));
        col.addView(hero, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 18), 0, 0));

        LinearLayout hr = Ui.row(host);
        ImageView logo = new ImageView(host);
        int iconId = host.getResources().getIdentifier("ic_launcher", "mipmap", host.getPackageName());
        if (iconId != 0) {
            logo.setImageResource(iconId);
        }
        logo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        logo.setClipToOutline(true);
        logo.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Ui.dp(host, 15));
            }
        });
        hr.addView(logo, Ui.lp(Ui.dp(host, 54), Ui.dp(host, 54)));

        LinearLayout hc = Ui.col(host);
        TextView appName = Ui.text(host, "PureRide", 21, 0xFFFFFFFF);
        appName.setTypeface(Ui.MEDIUM);
        hc.addView(appName);
        TextView st = Ui.text(host, stateLine, 12.5f, 0xCCFFFFFF);
        hc.addView(st, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 3), 0, 0));
        hr.addView(hc, Ui.mar(Ui.lp(0, Ui.wrap(), 1f), Ui.dp(host, 13), 0, 0, 0));

        LinearLayout pill = Ui.row(host);
        pill.setBackground(Ui.bg(0x33FFFFFF, Ui.dp(host, 15)));
        pill.setPadding(Ui.dp(host, 10), Ui.dp(host, 5), Ui.dp(host, 11), Ui.dp(host, 5));
        View dot = new View(host);
        dot.setBackground(Ui.circle(0xFFFFFFFF));
        pill.addView(dot, Ui.lp(Ui.dp(host, 6), Ui.dp(host, 6)));
        String pillText = d.framework ? "已接入" : (d.active ? "已生效" : "待激活");
        TextView pt = Ui.text(host, pillText, 11.5f, 0xFFFFFFFF);
        pt.setTypeface(Ui.MEDIUM);
        pill.addView(pt, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), Ui.dp(host, 5), 0, 0, 0));
        hr.addView(pill);
        hero.addView(hr);

        // ------------------------------------------------ 速览
        LinearLayout sec1 = section("速览", null, null);
        col.addView(sec1, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 22), 0, Ui.dp(host, 10)));
        LinearLayout tiles = Ui.row(host);
        addTile(tiles, String.valueOf(d.enabledAppCount()), "已启用应用");
        addTile(tiles, String.valueOf(d.keptTabCount()), "保留栏目");
        addTile(tiles, String.valueOf(d.activeFeatureCount()), "开启精简项");
        col.addView(tiles);

        // ------------------------------------------------ 使用说明
        LinearLayout sec3 = section("使用说明", null, null);
        col.addView(sec3, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 24), 0, Ui.dp(host, 10)));
        LinearLayout card = Ui.col(host);
        card.setBackground(Ui.bg(t.surface, Ui.dp(host, 20)));
        String[] steps = {
                "在 LSPosed 中启用 PureRide：作用域勾选小牛电动、九号出行、台铃智能，并把 PureRide 自身也勾上。",
                "打开 PureRide 即可判定「LSPosed 已接入」：LSPosed 已把模块注入界面进程，界面直接读到了 Xposed 接口。",
                "被精简的应用启动并成功注入后会把激活标记报回；应用页的「已生效」只认这个回报，不用 root。",
                "若一直「待激活」或更新后不生效：在 LSPosed 里对作用域应用重新优化，再重新打开它。"
        };
        for (int i = 0; i < steps.length; i++) {
            LinearLayout r = Ui.row(host);
            r.setPadding(Ui.dp(host, 16), Ui.dp(host, 12), Ui.dp(host, 16), Ui.dp(host, 12));
            int ns = Ui.dp(host, 22);
            TextView num = Ui.text(host, String.valueOf(i + 1), 12, t.onAccentContainer);
            num.setTypeface(Ui.MEDIUM);
            num.setGravity(Gravity.CENTER);
            num.setBackground(Ui.circle(t.accentContainer));
            r.addView(num, Ui.lp(ns, ns));
            TextView tx = Ui.text(host, steps[i], 13.0f, t.textSecondary);
            r.addView(tx, Ui.mar(Ui.lp(0, Ui.wrap(), 1f), Ui.dp(host, 11), 0, 0, 0));
            card.addView(r);
            if (i < steps.length - 1) {
                View dv = Ui.divider(host, t);
                dv.setLayoutParams(Ui.mar(Ui.lp(Ui.match(), Math.max(1, Ui.dp(host, 1))),
                        Ui.dp(host, 49), 0, Ui.dp(host, 16), 0));
                card.addView(dv);
            }
        }
        col.addView(card);

        return sv;
    }

    private void addTile(LinearLayout parent, String value, String label) {
        LinearLayout box = Ui.col(host);
        box.setBackground(Ui.bg(t.surface, Ui.dp(host, 20)));
        box.setPadding(Ui.dp(host, 16), Ui.dp(host, 14), Ui.dp(host, 12), Ui.dp(host, 14));
        TextView v = Ui.text(host, value, 24, t.textPrimary);
        v.setTypeface(Ui.MEDIUM);
        box.addView(v);
        TextView l = Ui.text(host, label, 12, t.textSecondary);
        box.addView(l, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 2), 0, 0));
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.wrap(), 1f);
        if (parent.getChildCount() > 0) {
            lp.leftMargin = Ui.dp(host, 9);
        }
        parent.addView(box, lp);
    }

    LinearLayout section(String title, String action, View.OnClickListener onAction) {
        LinearLayout r = Ui.row(host);
        TextView tt = Ui.text(host, title, 17, t.textPrimary);
        tt.setTypeface(Ui.MEDIUM);
        r.addView(tt, Ui.lp(0, Ui.wrap(), 1f));
        if (action != null) {
            TextView a = Ui.text(host, action, 13, t.accent);
            a.setTypeface(Ui.MEDIUM);
            a.setPadding(Ui.dp(host, 10), Ui.dp(host, 4), 0, Ui.dp(host, 4));
            a.setOnClickListener(onAction);
            r.addView(a);
        }
        return r;
    }
}
