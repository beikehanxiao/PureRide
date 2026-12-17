package com.pureride.shell.ui;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 应用详情页：顶部返回栏 + 应用头图 + 生效状态 + 总开关 + 「底部栏目」勾选 + 「精简项」开关。
 * 所有控件都在原视图上改状态，不整页重建，避免滚动位置跳回顶部。
 * 每次改动都会写入模块 Prefs 并广播推送到目标应用。
 */
final class AppDetailPage {

    private final MainActivity host;
    private final Theme t;
    private final ShellData d;
    private final ShellData.App app;

    AppDetailPage(MainActivity h, ShellData.App app) {
        this.host = h;
        this.t = h.t;
        this.d = ShellData.get();
        this.app = app;
    }

    View build() {
        LinearLayout page = Ui.col(host);
        page.setBackgroundColor(t.bg);

        // ---------------------------------------------------- 顶部栏
        LinearLayout bar = Ui.row(host);
        bar.setPadding(Ui.dp(host, 14), Ui.dp(host, 8), Ui.dp(host, 14), Ui.dp(host, 4));

        FrameLayout back = new FrameLayout(host);
        int bs = Ui.dp(host, 40);
        back.setBackground(Ui.pressable(bs / 2f, t.ripple, Ui.bg(t.surface, bs / 2f)));
        back.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                host.closeDetail();
            }
        });
        GlyphView backIcon = new GlyphView(host, GlyphView.CHEVRON_LEFT, t.textPrimary, 2.1f);
        back.addView(backIcon, new FrameLayout.LayoutParams(Ui.dp(host, 22), Ui.dp(host, 22), Gravity.CENTER));
        bar.addView(back, Ui.lp(bs, bs));

        TextView barTitle = Ui.text(host, "应用详情", 17, t.textPrimary);
        barTitle.setTypeface(Ui.MEDIUM);
        barTitle.setGravity(Gravity.CENTER);
        bar.addView(barTitle, Ui.lp(0, Ui.wrap(), 1f));
        bar.addView(new View(host), Ui.lp(bs, bs));
        page.addView(bar);

        // ---------------------------------------------------- 滚动内容
        ScrollView sv = new ScrollView(host);
        sv.setFillViewport(true);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        sv.setClipToPadding(false);
        int pad = Ui.dp(host, 18);
        sv.setPadding(pad, Ui.dp(host, 6), pad, Ui.dp(host, 30));

        LinearLayout col = Ui.col(host);
        sv.addView(col, new FrameLayout.LayoutParams(Ui.match(), Ui.wrap()));

        // ---- 应用头图
        TextView badge = Ui.text(host, app.badge, 30, 0xFFFFFFFF);
        badge.setTypeface(Ui.MEDIUM);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(Ui.bg(app.color, Ui.dp(host, 23)));
        LinearLayout.LayoutParams blp = Ui.lp(Ui.dp(host, 78), Ui.dp(host, 78));
        blp.gravity = Gravity.CENTER_HORIZONTAL;
        col.addView(badge, blp);

        TextView name = Ui.text(host, app.name, 26, t.textPrimary);
        name.setTypeface(Ui.MEDIUM);
        name.setGravity(Gravity.CENTER);
        col.addView(name, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 14), 0, 0));

        TextView pkg = Ui.text(host, app.pkg, 12.5f, t.textTertiary);
        pkg.setGravity(Gravity.CENTER);
        col.addView(pkg, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 5), 0, 0));

        // ---- 生效状态胶囊（模块侧回报的真实状态）
        LinearLayout chipWrap = Ui.row(host);
        chipWrap.setGravity(Gravity.CENTER);
        TextView chip = Ui.text(host, "", 11.5f, t.textSecondary);
        chip.setTypeface(Ui.MEDIUM);
        chip.setPadding(Ui.dp(host, 12), Ui.dp(host, 5), Ui.dp(host, 12), Ui.dp(host, 5));
        paintStatusChip(chip);
        chipWrap.addView(chip);
        col.addView(chipWrap, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 12), 0, 0));

        // ---- 总开关
        LinearLayout master = Ui.row(host);
        master.setBackground(Ui.bg(t.surface, Ui.dp(host, 20)));
        master.setPadding(Ui.dp(host, 16), Ui.dp(host, 14), Ui.dp(host, 14), Ui.dp(host, 14));
        LinearLayout mc = Ui.col(host);
        TextView mTitle = Ui.text(host, "启用精简", 15.5f, t.textPrimary);
        mTitle.setTypeface(Ui.MEDIUM);
        mc.addView(mTitle);
        TextView mDesc = Ui.text(host, "关闭后此应用保持原样，不注入任何改动", 12, t.textTertiary);
        mc.addView(mDesc, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 3), 0, 0));
        master.addView(mc, Ui.lp(0, Ui.wrap(), 1f));
        final SwitchView masterSw = new SwitchView(host, t);
        masterSw.setChecked(app.enabled);
        master.addView(masterSw);
        col.addView(master, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 20), 0, 0));

        // ---- 子项容器（总开关关闭时隐藏）
        final LinearLayout sub = Ui.col(host);
        col.addView(sub, Ui.lp(Ui.match(), Ui.wrap()));
        sub.setVisibility(app.enabled ? View.VISIBLE : View.GONE);

        // 保留的底部栏目
        sub.addView(sectionTitle("保留的底部栏目"),
                Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 24), 0, 0));
        TextView tabCap = Ui.text(host, "关闭的栏目会从底部导航中移除，至少保留一个。", 12.5f, t.textTertiary);
        sub.addView(tabCap, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), Ui.dp(host, 2), Ui.dp(host, 5), 0, Ui.dp(host, 10)));

        LinearLayout tabsCard = Ui.col(host);
        tabsCard.setBackground(Ui.bg(t.surface, Ui.dp(host, 20)));
        for (int i = 0; i < app.tabs.size(); i++) {
            final ShellData.Tab tab = app.tabs.get(i);
            LinearLayout row = Ui.row(host);
            row.setPadding(Ui.dp(host, 16), Ui.dp(host, 12), Ui.dp(host, 14), Ui.dp(host, 12));
            row.setBackground(Ui.pressable(Ui.dp(host, 14), t.ripple, Ui.bg(0x00000000, Ui.dp(host, 14))));

            TextView label = Ui.text(host, tab.label, 15, t.textPrimary);
            row.addView(label, Ui.lp(0, Ui.wrap(), 1f));

            final CheckView cv = new CheckView(host, t);
            cv.setChecked(tab.keep);
            row.addView(cv);
            cv.setOnChangeListener(new CheckView.OnChangeListener() {
                @Override
                public void onChanged(boolean want) {
                    if (!want && tab.keep && app.keptCount() <= 1) {
                        cv.setChecked(true, true);
                        host.toast("至少保留一个栏目");
                        return;
                    }
                    boolean ok = d.setTabKeep(host, app, tab, want);
                    if (!ok) {
                        cv.setChecked(tab.keep, true);
                        host.toast("保存失败，请重试");
                    }
                }
            });
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cv.toggle();
                }
            });
            tabsCard.addView(row);
            if (i < app.tabs.size() - 1) {
                View dv = Ui.divider(host, t);
                dv.setLayoutParams(Ui.mar(Ui.lp(Ui.match(), Math.max(1, Ui.dp(host, 1))),
                        Ui.dp(host, 16), 0, Ui.dp(host, 16), 0));
                tabsCard.addView(dv);
            }
        }
        sub.addView(tabsCard);

        // 精简项
        sub.addView(sectionTitle("精简项"),
                Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 24), 0, 0));
        TextView featCap = Ui.text(host, "按需开启或关闭各项功能。", 12.5f, t.textTertiary);
        sub.addView(featCap, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), Ui.dp(host, 2), Ui.dp(host, 5), 0, Ui.dp(host, 10)));

        LinearLayout featCard = Ui.col(host);
        featCard.setBackground(Ui.bg(t.surface, Ui.dp(host, 20)));
        for (int i = 0; i < app.features.size(); i++) {
            final ShellData.Feature f = app.features.get(i);
            LinearLayout row = Ui.row(host);
            row.setPadding(Ui.dp(host, 16), Ui.dp(host, 12), Ui.dp(host, 14), Ui.dp(host, 12));

            LinearLayout texts = Ui.col(host);
            TextView ft = Ui.text(host, f.title, 15, t.textPrimary);
            texts.addView(ft);
            TextView fs = Ui.text(host, f.summary, 12, t.textTertiary);
            texts.addView(fs, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 3), 0, 0));
            row.addView(texts, Ui.lp(0, Ui.wrap(), 1f));

            final SwitchView sw = new SwitchView(host, t);
            sw.setChecked(f.on);
            sw.setOnChangeListener(new SwitchView.OnChangeListener() {
                @Override
                public void onChanged(boolean checked) {
                    boolean ok = d.setFeatureOn(host, app, f, checked);
                    if (!ok) {
                        sw.setChecked(f.on, true);
                        host.toast("保存失败，请重试");
                    }
                }
            });
            row.addView(sw);
            featCard.addView(row);
            if (i < app.features.size() - 1) {
                View dv = Ui.divider(host, t);
                dv.setLayoutParams(Ui.mar(Ui.lp(Ui.match(), Math.max(1, Ui.dp(host, 1))),
                        Ui.dp(host, 16), 0, Ui.dp(host, 16), 0));
                featCard.addView(dv);
            }
        }
        sub.addView(featCard);

        masterSw.setOnChangeListener(new SwitchView.OnChangeListener() {
            @Override
            public void onChanged(boolean checked) {
                boolean ok = d.setAppEnabled(host, app, checked);
                if (!ok) {
                    masterSw.setChecked(app.enabled, true);
                    host.toast("保存失败，请重试");
                    return;
                }
                sub.setVisibility(app.enabled ? View.VISIBLE : View.GONE);
                host.toast(app.name + (checked ? "：精简已开启" : "：精简已关闭"));
            }
        });

        TextView foot = Ui.text(host, "修改即时保存并推送到目标应用 · 是否生效以上方状态为准", 12, t.textTertiary);
        foot.setGravity(Gravity.CENTER);
        col.addView(foot, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 22), 0, 0));

        page.addView(sv, Ui.lp(Ui.match(), 0, 1f));
        return page;
    }

    private void paintStatusChip(TextView chip) {
        String text;
        int fg;
        int bg;
        if (app.active) {
            text = "已生效 · " + when(app.activeAt);
            fg = t.success;
            bg = Ui.withAlpha(t.success, 0.16f);
        } else if (app.stale) {
            text = "模块已更新 · 重新打开应用后生效";
            fg = t.onAccentContainer;
            bg = t.accentContainer;
        } else {
            text = "尚未生效 · 打开应用后自动回报";
            fg = t.textSecondary;
            bg = t.surfaceVar;
        }
        chip.setText(text);
        chip.setTextColor(fg);
        chip.setBackground(Ui.bg(bg, Ui.dp(host, 13)));
    }

    private static String when(long at) {
        if (at <= 0L) {
            return "—";
        }
        try {
            Date d = new Date(at);
            Date now = new Date();
            String day = new SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(d);
            String today = new SimpleDateFormat("yyyyMMdd", Locale.getDefault()).format(now);
            if (day.equals(today)) {
                return "今天 " + new SimpleDateFormat("HH:mm", Locale.getDefault()).format(d);
            }
            return new SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(d);
        } catch (Throwable e) {
            return "—";
        }
    }

    private TextView sectionTitle(String s) {
        TextView tv = Ui.text(host, s, 17, t.textPrimary);
        tv.setTypeface(Ui.MEDIUM);
        return tv;
    }
}
