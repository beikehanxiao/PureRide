package com.pureride.shell.ui;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 应用页：类似 LSPosed 的模块列表，每个应用一张卡片，右侧是总开关，点卡片进详情。
 * 开关改动立即写入模块 Prefs 并广播推送到目标应用。
 */
final class AppsPage {

    private final MainActivity host;
    private final Theme t;
    private final ShellData d;

    AppsPage(MainActivity h) {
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

        TextView title = Ui.text(host, "应用", 30, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        col.addView(title);
        TextView cap = Ui.text(host, "选择需要精简的应用，点进卡片可细调栏目与功能。", 13, t.textSecondary);
        col.addView(cap, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 5), 0, 0));

        // 提示条
        LinearLayout banner = Ui.row(host);
        banner.setBackground(Ui.bg(t.accentContainer, Ui.dp(host, 18)));
        banner.setPadding(Ui.dp(host, 14), Ui.dp(host, 12), Ui.dp(host, 14), Ui.dp(host, 12));
        GlyphView sh = new GlyphView(host, GlyphView.SHIELD, t.accent, 1.8f);
        banner.addView(sh, Ui.lp(Ui.dp(host, 20), Ui.dp(host, 20)));
        TextView bt = Ui.text(host, "开关改动即时保存并推送到目标应用；是否生效以模块回报的激活标记为准。",
                12.5f, t.onAccentContainer);
        banner.addView(bt, Ui.mar(Ui.lp(0, Ui.wrap(), 1f), Ui.dp(host, 10), 0, 0, 0));
        col.addView(banner, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 16), 0, 0));

        for (int i = 0; i < d.apps.size(); i++) {
            col.addView(appCard(i), Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 12), 0, 0));
        }

        TextView tip = Ui.text(host, "生效判定由模块自己完成，不申请 root；长时间「待激活」可在 LSPosed 中重新优化作用域应用。",
                12, t.textTertiary);
        tip.setGravity(Gravity.CENTER);
        col.addView(tip, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), Ui.dp(host, 6), Ui.dp(host, 22), Ui.dp(host, 6), 0));
        return sv;
    }

    private View appCard(final int idx) {
        final ShellData.App app = d.apps.get(idx);
        LinearLayout card = Ui.col(host);
        float r = Ui.dp(host, 22);
        card.setBackground(Ui.pressable(r, t.ripple, Ui.bg(t.surface, r)));
        card.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.openApp(idx);
            }
        });

        // ---- 头部
        LinearLayout header = Ui.row(host);
        header.setPadding(Ui.dp(host, 15), Ui.dp(host, 15), Ui.dp(host, 14), Ui.dp(host, 13));

        TextView badge = Ui.text(host, app.badge, 20, 0xFFFFFFFF);
        badge.setTypeface(Ui.MEDIUM);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.bg(app.color, Ui.dp(host, 15)));
        header.addView(badge, Ui.lp(Ui.dp(host, 50), Ui.dp(host, 50)));

        LinearLayout texts = Ui.col(host);
        final TextView name = Ui.text(host, app.name, 17, app.enabled ? t.textPrimary : t.textSecondary);
        name.setTypeface(Ui.MEDIUM);
        texts.addView(name);
        TextView pkg = Ui.text(host, app.pkg, 12, t.textTertiary);
        texts.addView(pkg, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 3), 0, 0));
        header.addView(texts, Ui.mar(Ui.lp(0, Ui.wrap(), 1f), Ui.dp(host, 13), 0, 0, 0));

        final SwitchView sw = new SwitchView(host, t);
        sw.setChecked(app.enabled);
        header.addView(sw);

        GlyphView chev = new GlyphView(host, GlyphView.CHEVRON_RIGHT, t.textTertiary, 2f);
        header.addView(chev, Ui.mar(Ui.lp(Ui.dp(host, 18), Ui.dp(host, 18)), Ui.dp(host, 8), 0, 0, 0));
        card.addView(header);

        View dv = Ui.divider(host, t);
        dv.setLayoutParams(Ui.mar(Ui.lp(Ui.match(), Math.max(1, Ui.dp(host, 1))),
                Ui.dp(host, 78), 0, Ui.dp(host, 16), 0));
        card.addView(dv);

        // ---- 摘要行
        final TextView foot = Ui.text(host, summary(app), 12.5f, t.textTertiary);
        foot.setPadding(Ui.dp(host, 78), Ui.dp(host, 11), Ui.dp(host, 16), Ui.dp(host, 13));
        card.addView(foot);

        sw.setOnChangeListener(new SwitchView.OnChangeListener() {
            @Override
            public void onChanged(boolean checked) {
                boolean ok = d.setAppEnabled(host, app, checked);
                if (!ok) {
                    sw.setChecked(app.enabled, true);
                    host.toast("保存失败，请重试");
                    return;
                }
                name.setTextColor(app.enabled ? t.textPrimary : t.textSecondary);
                foot.setText(summary(app));
                host.toast(app.name + (checked ? "：精简已开启" : "：精简已关闭"));
            }
        });
        return card;
    }

    private String summary(ShellData.App app) {
        if (!app.enabled) {
            return "已停用 · 不会注入任何改动";
        }
        String st = app.active ? "已生效" : (app.stale ? "需重新激活" : "待激活");
        return st + "  ·  保留栏目 " + app.keptCount() + "/" + app.tabs.size()
                + "  ·  精简项 " + app.featureOnCount() + "/" + app.features.size();
    }
}
