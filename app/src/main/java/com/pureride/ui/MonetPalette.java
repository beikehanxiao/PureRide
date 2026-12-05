package com.pureride.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.util.TypedValue;

/**
 * 莫奈取色（Material You 动态取色）。
 *
 * 优先向系统要 android.R.color.system_accent1_* 系列（Android 12+ 的 Monet 色板）；
 * 拿不到时（低版本或非支持 ROM）退回一套按亮/暗模式切换的静态配色，
 * 保证界面在任意机型上都有完整观感。
 */
public final class MonetPalette {

    public final boolean dynamic;
    public final boolean dark;

    public final int accent;        // 主强调色
    public final int accentDim;     // 强调色柔和版
    public final int onAccent;
    public final int background;
    public final int surface;
    public final int surfaceHigh;
    public final int outline;
    public final int textPrimary;
    public final int textSecondary;
    public final int danger;

    private MonetPalette(Context ctx) {
        int night = ctx.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        dark = night == Configuration.UI_MODE_NIGHT_YES;

        // 固定品牌绿：系统莫奈色板常为橙/紫，会与牛的绿色基调冲突。
        // dynamic 仅用于设置页展示"是否跟随系统"，配色本身保持品牌一致。
        dynamic = false;
        int a = dark ? 0xFF4ED694 : 0xFF16B364;
        accent = a;
        accentDim = blend(a, dark ? 0xFF000000 : 0xFFFFFFFF, dark ? 0.55f : 0.72f);
        onAccent = luminance(a) > 0.55 ? 0xFF1B1B1F : 0xFFFFFFFF;

        if (dark) {
            background = 0xFF0F1113;
            surface = 0xFF191B1E;
            surfaceHigh = 0xFF24272B;
            outline = 0xFF2E3238;
            textPrimary = 0xFFE6E6EA;
            textSecondary = 0xFF9E9EA7;
        } else {
            background = 0xFFF3F5F4;
            surface = 0xFFFFFFFF;
            surfaceHigh = 0xFFEDF0EE;
            outline = 0xFFE2E7E4;
            textPrimary = 0xFF1B1B1F;
            textSecondary = 0xFF6E6E78;
        }
        danger = dark ? 0xFFFF897D : 0xFFD93025;
    }

    public static MonetPalette of(Context ctx) {
        return new MonetPalette(ctx);
    }

    /** 向系统取色，取不到返回 null。 */
    private static Integer sysColor(Context ctx, String... names) {
        if (Build.VERSION.SDK_INT < 31) {
            return null;
        }
        for (String n : names) {
            try {
                int id = ctx.getResources().getIdentifier(n, "color", "android");
                if (id != 0) {
                    return ctx.getResources().getColor(id);
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** 圆角直径（dp 转 px）。 */
    public int dp(Context ctx, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                ctx.getResources().getDisplayMetrics());
    }

    public static int blend(int c1, int c2, float ratio) {
        float r = Color.red(c1) * ratio + Color.red(c2) * (1 - ratio);
        float g = Color.green(c1) * ratio + Color.green(c2) * (1 - ratio);
        float b = Color.blue(c1) * ratio + Color.blue(c2) * (1 - ratio);
        return Color.rgb((int) r, (int) g, (int) b);
    }

    private static double luminance(int c) {
        return (0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)) / 255.0;
    }
}
