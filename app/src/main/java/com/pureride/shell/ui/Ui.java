package com.pureride.shell.ui;

import android.content.ContentResolver;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 纯代码构建界面用的小工具：dp、TextView、圆角背景、水波纹。
 * 不依赖任何 AndroidX / Material 库，也不依赖 layout xml。
 */
public final class Ui {

    /** 中等字重（中文会落到系统的 MiSans / Noto Sans CJK Medium）。 */
    public static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    private Ui() {
    }

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()));
    }

    public static TextView text(Context c, String s, float sp, int color) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        tv.setIncludeFontPadding(false);
        tv.setLineSpacing(dp(c, 2), 1f);
        return tv;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static LinearLayout.LayoutParams mar(LinearLayout.LayoutParams p, int l, int t, int r, int b) {
        p.leftMargin = l;
        p.topMargin = t;
        p.rightMargin = r;
        p.bottomMargin = b;
        return p;
    }

    public static GradientDrawable bg(int color, float radiusPx) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(color);
        d.setCornerRadius(radiusPx);
        return d;
    }

    public static GradientDrawable strokeBg(int fill, float radiusPx, int strokeColor, float strokePx) {
        GradientDrawable d = bg(fill, radiusPx);
        d.setStroke(Math.max(1, Math.round(strokePx)), strokeColor);
        return d;
    }

    public static GradientDrawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    /** 给 content 背景加上限定在圆角内的水波纹。 */
    public static Drawable pressable(float radiusPx, int rippleColor, Drawable content) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(radiusPx);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    /** 把整行做成可点击的 MIUIX 卡片行：圆角背景 + 水波纹。 */
    public static void makePressable(View v, float radiusPx, int fill, int rippleColor) {
        v.setBackground(pressable(radiusPx, rippleColor, bg(fill, radiusPx)));
        v.setClickable(true);
    }

    public static int blend(int c1, int c2, float f) {
        if (f <= 0f) {
            return c1;
        }
        if (f >= 1f) {
            return c2;
        }
        int a = (int) (Color.alpha(c1) * (1 - f) + Color.alpha(c2) * f);
        int r = (int) (Color.red(c1) * (1 - f) + Color.red(c2) * f);
        int g = (int) (Color.green(c1) * (1 - f) + Color.green(c2) * f);
        int b = (int) (Color.blue(c1) * (1 - f) + Color.blue(c2) * f);
        return Color.argb(a, r, g, b);
    }

    public static int withAlpha(int color, float alpha) {
        return (color & 0x00FFFFFF) | (((int) (255 * alpha)) << 24);
    }

    public static View divider(Context c, Theme t) {
        View v = new View(c);
        v.setBackgroundColor(t.divider);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, dp(c, 1))));
        return v;
    }

    public static int match() {
        return ViewGroup.LayoutParams.MATCH_PARENT;
    }

    public static int wrap() {
        return ViewGroup.LayoutParams.WRAP_CONTENT;
    }
}
