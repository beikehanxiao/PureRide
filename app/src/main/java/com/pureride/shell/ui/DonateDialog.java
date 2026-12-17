package com.pureride.shell.ui;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * MIUIX 风格打赏弹窗：28dp 大圆角卡片 + 两张收款码。
 */
final class DonateDialog {

    private DonateDialog() {
    }

    static void show(final MainActivity host, final Theme t) {
        final Dialog d = new Dialog(host);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        if (d.getWindow() != null) {
            d.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        }

        LinearLayout box = Ui.col(host);
        box.setBackground(Ui.bg(t.surface, Ui.dp(host, 28)));
        int pad = Ui.dp(host, 22);
        box.setPadding(pad, pad, pad, Ui.dp(host, 16));

        TextView title = Ui.text(host, "打赏支持", 20, t.textPrimary);
        title.setTypeface(Ui.MEDIUM);
        title.setGravity(Gravity.CENTER);
        box.addView(title, Ui.lp(Ui.match(), Ui.wrap()));

        TextView desc = Ui.text(host, "PureRide 完全免费、无广告。\n如果它替你省下了时间，欢迎随意打赏。", 13, t.textSecondary);
        desc.setGravity(Gravity.CENTER);
        desc.setLineSpacing(Ui.dp(host, 4), 1f);
        box.addView(desc, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 9), 0, 0));

        LinearLayout qrRow = Ui.row(host);
        qrRow.setGravity(Gravity.CENTER);
        qrRow.addView(qrTile(host, t, "微信", "donate_wechat.jpg"));
        qrRow.addView(qrTile(host, t, "支付宝", "donate_alipay.jpg"));
        box.addView(qrRow, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 18), 0, 0));

        TextView tips = Ui.text(host, "支持微信 / 支付宝扫码", 12, t.textTertiary);
        tips.setGravity(Gravity.CENTER);
        box.addView(tips, Ui.mar(Ui.lp(Ui.match(), Ui.wrap()), 0, Ui.dp(host, 12), 0, Ui.dp(host, 14)));

        TextView close = Ui.text(host, "关闭", 15, t.accent);
        close.setTypeface(Ui.MEDIUM);
        close.setGravity(Gravity.CENTER);
        int bh = Ui.dp(host, 46);
        close.setBackground(Ui.pressable(bh / 2f, t.ripple, Ui.bg(t.accentContainer, bh / 2f)));
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                d.dismiss();
            }
        });
        box.addView(close, Ui.lp(Ui.match(), bh));

        d.setContentView(box);
        d.show();
        if (d.getWindow() != null) {
            d.getWindow().setLayout((int) (host.getResources().getDisplayMetrics().widthPixels * 0.86f),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    private static View qrTile(Context c, Theme t, String label, String asset) {
        LinearLayout tile = Ui.col(c);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);

        final int size = Ui.dp(c, 128);
        FrameLayout holder = new FrameLayout(c);
        holder.setBackground(Ui.bg(t.surfaceVar, Ui.dp(c, 18)));
        holder.setClipToOutline(true);
        holder.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), Ui.dp(c, 18));
            }
        });
        tile.addView(holder, Ui.lp(size, size));

        Bitmap bmp = loadAsset(c, asset);
        if (bmp != null) {
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setImageBitmap(bmp);
            int p = Ui.dp(c, 5);
            iv.setPadding(p, p, p, p);
            holder.addView(iv, new FrameLayout.LayoutParams(Ui.match(), Ui.match()));
        } else {
            TextView hint = Ui.text(c, "待设置", 12, t.textSecondary);
            hint.setGravity(Gravity.CENTER);
            holder.addView(hint, new FrameLayout.LayoutParams(Ui.match(), Ui.match()));
        }

        TextView cap = Ui.text(c, label, 13, t.textPrimary);
        cap.setTypeface(Ui.MEDIUM);
        cap.setGravity(Gravity.CENTER);
        tile.addView(cap, Ui.mar(Ui.lp(Ui.wrap(), Ui.wrap()), 0, Ui.dp(c, 9), 0, 0));

        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.wrap(), 1f);
        lp.leftMargin = Ui.dp(c, 6);
        lp.rightMargin = Ui.dp(c, 6);
        tile.setLayoutParams(lp);
        return tile;
    }

    private static Bitmap loadAsset(Context c, String name) {
        java.io.InputStream in = null;
        try {
            in = c.getAssets().open(name);
            return BitmapFactory.decodeStream(in);
        } catch (Throwable ignored) {
            return null;
        } finally {
            try {
                if (in != null) {
                    in.close();
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
