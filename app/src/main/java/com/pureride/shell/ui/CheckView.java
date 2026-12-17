package com.pureride.shell.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * MIUIX 风格圆角方形勾选框（26dp）：未选为描边圆角框，选中为主色填充 + 白色对勾。
 */
public final class CheckView extends View {

    public interface OnChangeListener {
        void onChanged(boolean checked);
    }

    private final Theme t;
    private final int sizePx;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private boolean checked;
    private float frac;
    private ValueAnimator anim;
    private OnChangeListener listener;

    public CheckView(Context c, Theme t) {
        super(c);
        this.t = t;
        sizePx = Ui.dp(c, 26);
        setLayoutParams(new android.widget.LinearLayout.LayoutParams(sizePx, sizePx));
        setClickable(true);
        setFocusable(true);
        setContentDescription("勾选框");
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
        anim.setDuration(180);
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
        setMeasuredDimension(sizePx, sizePx);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float s = Math.min(getWidth(), getHeight());
        float k = s / 24f;
        float radius = 7f * k;
        float inset = (s - 24f * k) / 2f;

        canvas.save();
        canvas.translate(inset, inset);
        canvas.scale(k, k);

        // 底：未选描边 → 选中填充
        if (frac < 1f) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.7f);
            paint.setColor(Ui.blend(Ui.withAlpha(t.textTertiary, 1f), t.accent, frac));
            canvas.drawRoundRect(0.9f, 0.9f, 23.1f, 23.1f, radius, radius, paint);
        }
        if (frac > 0f) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.withAlpha(t.accent, frac));
            canvas.drawRoundRect(0f, 0f, 24f, 24f, radius, radius, paint);

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
            paint.setStrokeWidth(2.5f);
            paint.setColor(Ui.withAlpha(0xFFFFFFFF, Math.min(1f, frac * 1.4f)));
            float sc = 0.55f + 0.45f * frac;
            canvas.save();
            canvas.scale(sc, sc, 12f, 12f);
            path.reset();
            path.moveTo(6.4f, 12.6f);
            path.lineTo(10.2f, 16.4f);
            path.lineTo(17.8f, 7.8f);
            canvas.drawPath(path, paint);
            canvas.restore();
        }
        canvas.restore();
    }
}
