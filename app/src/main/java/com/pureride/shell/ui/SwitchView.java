package com.pureride.shell.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * MIUIX / HyperOS 风格胶囊开关：50×30dp 轨道 + 白色圆形滑块，切换时轨道变色、滑块滑动。
 * 纯 Canvas 自绘，不依赖 Material 组件。
 */
public final class SwitchView extends View {

    public interface OnChangeListener {
        void onChanged(boolean checked);
    }

    private final float density;
    private final int widthPx;
    private final int heightPx;
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int offColor;
    private final int onColor;

    private boolean checked;
    private float frac;
    private ValueAnimator anim;
    private OnChangeListener listener;

    public SwitchView(Context c, Theme t) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        widthPx = Ui.dp(c, 50);
        heightPx = Ui.dp(c, 30);
        offColor = t.switchOff;
        onColor = t.accent;
        setLayoutParams(new android.widget.LinearLayout.LayoutParams(widthPx, heightPx));
        setClickable(true);
        setFocusable(true);
        setContentDescription("开关");
        setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                toggle();
            }
        });
    }

    public void setOnChangeListener(OnChangeListener l) {
        this.listener = l;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean c) {
        setChecked(c, false);
    }

    public void setChecked(boolean c, boolean animate) {
        if (anim != null) {
            anim.cancel();
            anim = null;
        }
        if (!animate) {
            checked = c;
            frac = c ? 1f : 0f;
            invalidate();
            return;
        }
        checked = c;
        anim = ValueAnimator.ofFloat(frac, c ? 1f : 0f);
        anim.setDuration(210);
        anim.setInterpolator(new DecelerateInterpolator(1.8f));
        anim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override
            public void onAnimationUpdate(ValueAnimator a) {
                frac = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        anim.start();
    }

    public void toggle() {
        setChecked(!checked, true);
        if (listener != null) {
            listener.onChanged(checked);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        setMeasuredDimension(widthPx, heightPx);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float r = h / 2f;

        trackPaint.setColor(Ui.blend(offColor, onColor, frac));
        canvas.drawRoundRect(0, 0, w, h, r, r, trackPaint);

        float pad = 3f * density;
        float tr = r - pad;
        float cx = pad + tr + (w - 2f * pad - 2f * tr) * frac;
        float cy = h / 2f;

        // 轻微的投影，让白色滑块从轨道上浮起来
        thumbPaint.setColor(0x33000000);
        canvas.drawCircle(cx, cy + 0.9f * density, tr, thumbPaint);
        thumbPaint.setColor(0xFFFFFFFF);
        canvas.drawCircle(cx, cy, tr, thumbPaint);
    }
}
