package com.pureride.shell.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * MIUIX 风格悬浮胶囊底栏：圆角 32dp 的浮条，选中项是主色浅底的胶囊。
 */
public final class BottomBar extends FrameLayout {

    public interface OnSelect {
        void onSelect(int index);
    }

    public static final int[] ICONS = {
            GlyphView.HOME, GlyphView.APPS, GlyphView.LOGS, GlyphView.SETTINGS
    };
    public static final String[] LABELS = {"主页", "应用", "日志", "设置"};

    private final Context ctx;
    private final Theme t;
    private final LinearLayout[] items = new LinearLayout[ICONS.length];
    private final LinearLayout[] inners = new LinearLayout[ICONS.length];
    private final GlyphView[] icons = new GlyphView[ICONS.length];
    private final TextView[] texts = new TextView[ICONS.length];
    private int selected = 0;

    public BottomBar(Context c, Theme t, final OnSelect l) {
        super(c);
        this.ctx = c;
        this.t = t;

        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = Ui.strokeBg(t.surface, Ui.dp(c, 32),
                t.dark ? 0x1FFFFFFF : 0x0D000000, Ui.dp(c, 1));
        bar.setBackground(bg);
        int p = Ui.dp(c, 8);
        bar.setPadding(p, p, p, p);
        bar.setElevation(Ui.dp(c, 10));
        addView(bar, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 66)));

        for (int i = 0; i < ICONS.length; i++) {
            final int index = i;
            LinearLayout item = new LinearLayout(c);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));

            LinearLayout inner = new LinearLayout(c);
            inner.setOrientation(LinearLayout.VERTICAL);
            inner.setGravity(Gravity.CENTER_HORIZONTAL);
            int hp = Ui.dp(c, 15);
            inner.setPadding(hp, Ui.dp(c, 5), hp, Ui.dp(c, 6));

            GlyphView icon = new GlyphView(c, ICONS[i], t.textSecondary, 1.75f);
            inner.addView(icon, new LinearLayout.LayoutParams(Ui.dp(c, 23), Ui.dp(c, 23)));

            TextView tv = Ui.text(c, LABELS[i], 10.5f, t.textSecondary);
            tv.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams tlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = Ui.dp(c, 2);
            inner.addView(tv, tlp);

            item.addView(inner, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            item.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (selected != index && l != null) {
                        l.onSelect(index);
                    }
                }
            });
            bar.addView(item);

            items[i] = item;
            inners[i] = inner;
            icons[i] = icon;
            texts[i] = tv;
        }
        apply(false);
    }

    public void setSelected(int index) {
        if (index == selected) {
            apply(false);
            return;
        }
        selected = index;
        apply(true);
    }

    public int getSelected() {
        return selected;
    }

    private void apply(boolean animate) {
        float r = Ui.dp(ctx, 24);
        for (int i = 0; i < items.length; i++) {
            boolean sel = i == selected;
            GradientDrawable content = Ui.bg(sel ? t.accentContainer : 0x00000000, r);
            items[i].setBackground(Ui.pressable(r, t.ripple, content));
            icons[i].setColor(sel ? t.accent : t.textSecondary);
            texts[i].setTextColor(sel ? t.accent : t.textSecondary);
            texts[i].setTypeface(sel ? Ui.MEDIUM : Typeface.DEFAULT);
            if (sel && animate) {
                inners[i].setScaleX(0.86f);
                inners[i].setScaleY(0.86f);
                inners[i].animate().scaleX(1f).scaleY(1f)
                        .setDuration(260).setInterpolator(new OvershootInterpolator(2.4f)).start();
            } else if (sel) {
                inners[i].setScaleX(1f);
                inners[i].setScaleY(1f);
            }
        }
    }
}
