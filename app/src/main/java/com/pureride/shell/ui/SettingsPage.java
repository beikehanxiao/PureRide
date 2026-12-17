package com.pureride.shell.ui;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 设置页：外观（深色模式）/ 关于（链接、打赏）/ 版本。
 */
final class SettingsPage {

    static final String GITHUB_URL = "https://github.com/beikehanxiao";
    static final String COOLAPK_URL = "https://www.coolapk.com/u/40130568";
    static final String REPO_URL = "https://github.com/beikehanxiao/PureRide";

    private final MainActivity host;
    private final Theme t;

    SettingsPage(MainActivity h) {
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

        TextView title = Ui.text(host, "设置", 30, t.textPrimary);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        col.addView(title);

        // ------------------------------------------------ 外观
        col.addView(groupLabel("外观"), Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 20), 0, Ui.dp(host, 8)));
        LinearLayout look = Ui.col(host);
        float r = Ui.dp(host, 20);
        look.setBackground(Ui.bg(t.surface, r));

        LinearLayout darkRow = Ui.row(host);
        darkRow.setPadding(Ui.dp(host, 14), Ui.dp(host, 12), Ui.dp(host, 14), Ui.dp(host, 12));
        darkRow.setBackground(Ui.pressable(r, t.ripple, Ui.bg(0x00000000, r)));
        darkRow.addView(iconTile(GlyphView.MOON, t.accent, t.accentContainer), Ui.lp(Ui.dp(host, 36), Ui.dp(host, 36)));

        LinearLayout darkTexts = Ui.col(host);
        TextView dt = Ui.text(host, "深色模式", 15.5f, t.textPrimary);
        dt.setTypeface(Ui.MEDIUM);
        darkTexts.addView(dt);
        TextView dd = Ui.text(host, "使用深色配色，夜间更护眼", 12, t.textTertiary);
        darkTexts.addView(dd, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 3), 0, 0));
        darkRow.addView(darkTexts, Ui.mar(Ui.lp(0, Ui.wrap(), 1f), Ui.dp(host, 12), 0, 0, 0));

        final SwitchView darkSw = new SwitchView(host, t);
        darkSw.setChecked(t.dark);
        darkRow.addView(darkSw);
        darkSw.setOnChangeListener(new SwitchView.OnChangeListener() {
            @Override
            public void onChanged(boolean checked) {
                Theme.setDarkOverride(host, checked);
                host.recreate();
            }
        });
        darkRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                darkSw.toggle();
            }
        });
        look.addView(darkRow);
        col.addView(look);

        // ------------------------------------------------ 关于
        col.addView(groupLabel("关于"), Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 22), 0, Ui.dp(host, 8)));
        LinearLayout about = Ui.col(host);
        about.setBackground(Ui.bg(t.surface, r));

        about.addView(infoRow(GlyphView.CODE, "GitHub", "@beikehanxiao",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        host.openUrl(GITHUB_URL);
                    }
                }));
        about.addView(rowDivider());
        about.addView(infoRow(GlyphView.CHAT, "酷安", "@40130568",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        host.openUrl(COOLAPK_URL);
                    }
                }));
        about.addView(rowDivider());
        about.addView(infoRow(GlyphView.DOC, "开源仓库", "github.com/beikehanxiao/PureRide",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        host.openUrl(REPO_URL);
                    }
                }));
        about.addView(rowDivider());
        final Theme theme = t;
        about.addView(infoRow(GlyphView.HEART, "打赏支持", "请作者喝杯咖啡",
                new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        DonateDialog.show(host, theme);
                    }
                }));
        col.addView(about);

        // ------------------------------------------------ 版本
        col.addView(groupLabel("版本"), Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 22), 0, Ui.dp(host, 8)));
        LinearLayout ver = Ui.col(host);
        ver.setBackground(Ui.bg(t.surface, r));
        LinearLayout verRow = Ui.row(host);
        verRow.setPadding(Ui.dp(host, 14), Ui.dp(host, 13), Ui.dp(host, 14), Ui.dp(host, 13));
        verRow.addView(iconTile(GlyphView.INFO, t.accent, t.accentContainer), Ui.lp(Ui.dp(host, 36), Ui.dp(host, 36)));
        LinearLayout vt = Ui.col(host);
        TextView v1 = Ui.text(host, "PureRide", 15.5f, t.textPrimary);
        v1.setTypeface(Ui.MEDIUM);
        vt.addView(v1);
        TextView v2 = Ui.text(host, "模块版本 " + ShellData.get().moduleVersion
                + " (" + ShellData.get().moduleVersionCode + ") · MIUIX 界面", 12, t.textTertiary);
        vt.addView(v2, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 3), 0, 0));
        verRow.addView(vt, Ui.mar(Ui.lp(0, Ui.wrap(), 1f), Ui.dp(host, 12), 0, 0, 0));
        ver.addView(verRow);
        col.addView(ver);

        TextView foot = Ui.text(host, "MIUIX 风格界面 · 模块功能已接入 · 生效状态由模块自己判定", 12, t.textTertiary);
        foot.setGravity(Gravity.CENTER);
        col.addView(foot, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 24), 0, 0));

        return sv;
    }

    private TextView groupLabel(String s) {
        TextView tv = Ui.text(host, s, 13, t.textSecondary);
        tv.setTypeface(Ui.MEDIUM);
        tv.setPadding(Ui.dp(host, 4), 0, 0, 0);
        return tv;
    }

    /** 36dp 的圆角图标底块，里面居中画一个 19dp 的线性图标。 */
    private FrameLayout iconTile(int glyph, int tint, int bg) {
        FrameLayout box = new FrameLayout(host);
        box.setBackground(Ui.bg(bg, Ui.dp(host, 12)));
        GlyphView g = new GlyphView(host, glyph, tint, 1.85f);
        box.addView(g, new FrameLayout.LayoutParams(Ui.dp(host, 19), Ui.dp(host, 19), Gravity.CENTER));
        return box;
    }

    private View infoRow(int glyph, String title, String sub, View.OnClickListener onClick) {
        float r = Ui.dp(host, 20);
        LinearLayout row = Ui.row(host);
        row.setPadding(Ui.dp(host, 14), Ui.dp(host, 13), Ui.dp(host, 14), Ui.dp(host, 13));
        row.setBackground(Ui.pressable(r, t.ripple, Ui.bg(0x00000000, r)));
        row.setOnClickListener(onClick);
        row.addView(iconTile(glyph, t.accent, t.accentContainer), Ui.lp(Ui.dp(host, 36), Ui.dp(host, 36)));

        LinearLayout texts = Ui.col(host);
        TextView tt = Ui.text(host, title, 15.5f, t.textPrimary);
        tt.setTypeface(Ui.MEDIUM);
        texts.addView(tt);
        TextView st = Ui.text(host, sub, 12, t.textTertiary);
        texts.addView(st, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(host, 3), 0, 0));
        row.addView(texts, Ui.mar(Ui.lp(0, Ui.wrap(), 1f), Ui.dp(host, 12), 0, 0, 0));

        GlyphView chev = new GlyphView(host, GlyphView.CHEVRON_RIGHT, t.textTertiary, 2f);
        row.addView(chev, Ui.lp(Ui.dp(host, 18), Ui.dp(host, 18)));
        return row;
    }

    private View rowDivider() {
        View dv = Ui.divider(host, t);
        dv.setLayoutParams(Ui.mar(Ui.lp(Ui.match(), Math.max(1, Ui.dp(host, 1))),
                Ui.dp(host, 62), 0, Ui.dp(host, 16), 0));
        return dv;
    }
}
