package com.pureride.shell.ui;

import android.content.Context;
import android.content.res.Configuration;

/**
 * MIUIX / HyperOS 风格配色 token。
 *
 * 亮色 / 暗色两套，全部是纯色值，不读系统动态色（Monet），
 * 保证在任意机型上都是同一套「MIUIX 蓝」。
 *
 * 深色开关的覆盖值存在 shell_ui / dark（-1 = 跟随系统，0 = 浅色，1 = 深色）。
 */
public final class Theme {

    public final boolean dark;

    public final int bg;               // 页面底色
    public final int surface;          // 卡片
    public final int surfaceVar;       // 卡片内的浅色块 / 未选中态
    public final int accent;           // MIUIX 蓝
    public final int accentContainer;  // 主色的浅底
    public final int onAccentContainer;// 浅底上的文字 / 图标
    public final int textPrimary;
    public final int textSecondary;
    public final int textTertiary;
    public final int divider;
    public final int ripple;
    public final int switchOff;        // 开关关闭时的轨道
    public final int accentSoft;
    public final int success;
    public final int danger;
    public final int heroStart;
    public final int heroEnd;
    public final int heroMutedStart;
    public final int heroMutedEnd;

    private Theme(boolean dark) {
        this.dark = dark;
        if (dark) {
            bg = 0xFF000000;
            surface = 0xFF1C1C1E;
            surfaceVar = 0xFF2C2C2E;
            accent = 0xFF4C92FF;
            accentContainer = 0xFF1B2C47;
            onAccentContainer = 0xFF9AC0FF;
            textPrimary = 0xFFFFFFFF;
            textSecondary = 0x99FFFFFF;
            textTertiary = 0x66FFFFFF;
            divider = 0x1FFFFFFF;
            ripple = 0x33FFFFFF;
            switchOff = 0xFF3A3A3C;
            accentSoft = 0x264C92FF;
            success = 0xFF30D158;
            danger = 0xFFFF453A;
            heroStart = 0xFF3A84F7;
            heroEnd = 0xFF1C55C9;
            heroMutedStart = 0xFF3A3A3C;
            heroMutedEnd = 0xFF2A2A2C;
        } else {
            bg = 0xFFF7F7F9;
            surface = 0xFFFFFFFF;
            surfaceVar = 0xFFF0F1F5;
            accent = 0xFF3482FF;
            accentContainer = 0xFFE7F0FF;
            onAccentContainer = 0xFF1D6BEF;
            textPrimary = 0xFF14171C;
            textSecondary = 0x9914171C;
            textTertiary = 0x6614171C;
            divider = 0x1214171C;
            ripple = 0x1F3482FF;
            switchOff = 0xFFE2E4E9;
            accentSoft = 0x1A3482FF;
            success = 0xFF2BB45A;
            danger = 0xFFE5484D;
            heroStart = 0xFF4A97FF;
            heroEnd = 0xFF2263E6;
            heroMutedStart = 0xFF8E9196;
            heroMutedEnd = 0xFF6B6E74;
        }
    }

    public static Theme get(Context ctx) {
        return new Theme(isDark(ctx));
    }

    public static boolean isDark(Context ctx) {
        int v = ctx.getSharedPreferences("shell_ui", Context.MODE_PRIVATE).getInt("dark", -1);
        if (v >= 0) {
            return v == 1;
        }
        int night = ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return night == Configuration.UI_MODE_NIGHT_YES;
    }

    /** 用户手动切换深色模式（写入覆盖值，随后 recreate 生效）。 */
    public static void setDarkOverride(Context ctx, boolean dark) {
        ctx.getSharedPreferences("shell_ui", Context.MODE_PRIVATE)
                .edit().putInt("dark", dark ? 1 : 0).commit();
    }
}
