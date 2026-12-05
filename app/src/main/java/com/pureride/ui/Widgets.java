package com.pureride.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.widget.LinearLayout;

/**
 * 自绘胶囊开关。
 *
 * 纯 Canvas 实现，不依赖 Material 组件库，也不依赖资源文件，
 * 因此在没有 aapt2 的环境里同样可以构建。
 */
public final class Widgets {

    private Widgets() {
    }

    public static final class Switch extends View {

        private final MonetPalette p;
        private boolean checked;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private float anim = -1f;

        public Switch(Context ctx, MonetPalette palette) {
            super(ctx);
            this.p = palette;
            int w = palette.dp(ctx, 44), h = palette.dp(ctx, 26);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
            lp.leftMargin = palette.dp(ctx, 12);
            setLayoutParams(lp);
            knob.setColor(Color.WHITE);
            knob.setShadowLayer(2f, 0, 1f, 0x33000000);
        }

        public boolean isChecked() {
            return checked;
        }

        public void setChecked(boolean c) {
            checked = c;
            anim = c ? 1f : 0f;
            invalidate();
        }

        public void toggle() {
            checked = !checked;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float r = h / 2f;

            // 轨道：选中为主色，未选为浅灰
            paint.setColor(checked ? p.accent
                    : MonetPalette.blend(p.surfaceHigh, p.textSecondary, 0.86f));
            path.reset();
            path.addRoundRect(new RectF(0, 0, w, h), r, r, Path.Direction.CW);
            canvas.drawPath(path, paint);

            // 滑块
            float kr = r - p.dp(getContext(), 3);
            float cx = checked ? w - r : r;
            canvas.drawCircle(cx, h / 2f, kr, knob);
        }
    }
}
