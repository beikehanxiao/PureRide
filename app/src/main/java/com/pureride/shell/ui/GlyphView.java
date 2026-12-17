package com.pureride.shell.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * 纯 Canvas 自绘的线性图标（24 单位网格），不依赖矢量图 / 资源文件。
 * 线条统一圆头圆角，风格接近 MIUIX 的图标。
 */
public final class GlyphView extends View {

    public static final int HOME = 0;
    public static final int APPS = 1;
    public static final int LOGS = 2;
    public static final int SETTINGS = 3;
    public static final int CHEVRON_RIGHT = 4;
    public static final int CHEVRON_LEFT = 5;
    public static final int CHECK = 6;
    public static final int MOON = 7;
    public static final int SUN = 8;
    public static final int EXTERNAL = 9;
    public static final int HEART = 10;
    public static final int INFO = 11;
    public static final int DOC = 12;
    public static final int SHIELD = 13;
    public static final int SEARCH = 14;
    public static final int CODE = 15;
    public static final int CHAT = 16;

    private final int type;
    private final float strokeDp;
    private int color;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path cut = new Path();
    private final RectF rect = new RectF();

    public GlyphView(Context c, int type, int color, float strokeDp) {
        super(c);
        this.type = type;
        this.color = color;
        this.strokeDp = strokeDp;
        paint.setDither(true);
    }

    public void setColor(int c) {
        if (color != c) {
            color = c;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float s = Math.min(w, h);
        if (s <= 0) {
            return;
        }
        float density = getResources().getDisplayMetrics().density;
        float k = s / 24f;
        float sw = strokeDp * density / k;   // strokeDp 以 24dp 视口为基准

        canvas.save();
        canvas.translate((w - s) / 2f, (h - s) / 2f);
        canvas.scale(k, k);

        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(sw);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        path.reset();

        switch (type) {
            case HOME: {
                path.moveTo(3.8f, 10.6f);
                path.lineTo(12f, 3.9f);
                path.lineTo(20.2f, 10.6f);
                path.lineTo(20.2f, 19f);
                path.quadTo(20.2f, 20.2f, 19f, 20.2f);
                path.lineTo(5f, 20.2f);
                path.quadTo(3.8f, 20.2f, 3.8f, 19f);
                path.close();
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(9.6f, 20.2f);
                path.lineTo(9.6f, 14f);
                path.lineTo(14.4f, 14f);
                path.lineTo(14.4f, 20.2f);
                canvas.drawPath(path, paint);
                break;
            }
            case APPS: {
                float r = 2.6f;
                rect.set(3.6f, 3.6f, 10.4f, 10.4f);
                canvas.drawRoundRect(rect, r, r, paint);
                rect.set(13.6f, 3.6f, 20.4f, 10.4f);
                canvas.drawRoundRect(rect, r, r, paint);
                rect.set(3.6f, 13.6f, 10.4f, 20.4f);
                canvas.drawRoundRect(rect, r, r, paint);
                rect.set(13.6f, 13.6f, 20.4f, 20.4f);
                canvas.drawRoundRect(rect, r, r, paint);
                break;
            }
            case LOGS: {
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(5.2f, 7f, 1.15f, paint);
                canvas.drawCircle(5.2f, 12f, 1.15f, paint);
                canvas.drawCircle(5.2f, 17f, 1.15f, paint);
                paint.setStyle(Paint.Style.STROKE);
                path.moveTo(9.2f, 7f);
                path.lineTo(19.4f, 7f);
                path.moveTo(9.2f, 12f);
                path.lineTo(16.4f, 12f);
                path.moveTo(9.2f, 17f);
                path.lineTo(18.2f, 17f);
                canvas.drawPath(path, paint);
                break;
            }
            case SETTINGS: {
                // 8 齿齿轮：每齿由 根-顶-顶-根 四个点构成
                double[] ang = {-13, -7.5, 7.5, 13};
                double[] rad = {6.8, 9.4, 9.4, 6.8};
                for (int i = 0; i < 8; i++) {
                    for (int j = 0; j < 4; j++) {
                        double a = Math.toRadians(i * 45 - 90 + ang[j]);
                        float x = 12f + (float) (Math.cos(a) * rad[j]);
                        float y = 12f + (float) (Math.sin(a) * rad[j]);
                        if (i == 0 && j == 0) {
                            path.moveTo(x, y);
                        } else {
                            path.lineTo(x, y);
                        }
                    }
                }
                path.close();
                canvas.drawPath(path, paint);
                canvas.drawCircle(12f, 12f, 2.7f, paint);
                break;
            }
            case CHEVRON_RIGHT: {
                path.moveTo(9.2f, 5.2f);
                path.lineTo(16f, 12f);
                path.lineTo(9.2f, 18.8f);
                canvas.drawPath(path, paint);
                break;
            }
            case CHEVRON_LEFT: {
                path.moveTo(14.8f, 5.2f);
                path.lineTo(8f, 12f);
                path.lineTo(14.8f, 18.8f);
                canvas.drawPath(path, paint);
                break;
            }
            case CHECK: {
                paint.setStrokeWidth(sw * 1.35f);
                path.moveTo(5f, 12.4f);
                path.lineTo(10f, 17.4f);
                path.lineTo(19.4f, 6.8f);
                canvas.drawPath(path, paint);
                break;
            }
            case MOON: {
                paint.setStyle(Paint.Style.FILL);
                path.addCircle(11.4f, 12.2f, 8.4f, Path.Direction.CW);
                cut.reset();
                cut.addCircle(15.8f, 8.4f, 7.2f, Path.Direction.CW);
                path.op(cut, Path.Op.DIFFERENCE);
                canvas.drawPath(path, paint);
                break;
            }
            case SUN: {
                canvas.drawCircle(12f, 12f, 4.1f, paint);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45);
                    path.reset();
                    path.moveTo(12f + (float) (Math.cos(a) * 6.7), 12f + (float) (Math.sin(a) * 6.7));
                    path.lineTo(12f + (float) (Math.cos(a) * 9.3), 12f + (float) (Math.sin(a) * 9.3));
                    canvas.drawPath(path, paint);
                }
                break;
            }
            case EXTERNAL: {
                path.moveTo(13.6f, 4.2f);
                path.lineTo(19.8f, 4.2f);
                path.lineTo(19.8f, 10.4f);
                path.moveTo(19.8f, 4.2f);
                path.lineTo(11f, 13f);
                path.moveTo(10.2f, 6.6f);
                path.lineTo(6.4f, 6.6f);
                path.quadTo(4.2f, 6.6f, 4.2f, 8.8f);
                path.lineTo(4.2f, 17.6f);
                path.quadTo(4.2f, 19.8f, 6.4f, 19.8f);
                path.lineTo(15.2f, 19.8f);
                path.quadTo(17.4f, 19.8f, 17.4f, 17.6f);
                path.lineTo(17.4f, 13.8f);
                canvas.drawPath(path, paint);
                break;
            }
            case HEART: {
                path.moveTo(12f, 20f);
                path.cubicTo(12f, 20f, 3.6f, 14.9f, 3.6f, 8.9f);
                path.cubicTo(3.6f, 6f, 5.9f, 3.8f, 8.6f, 3.8f);
                path.cubicTo(10.2f, 3.8f, 11.3f, 4.6f, 12f, 5.7f);
                path.cubicTo(12.7f, 4.6f, 13.8f, 3.8f, 15.4f, 3.8f);
                path.cubicTo(18.1f, 3.8f, 20.4f, 6f, 20.4f, 8.9f);
                path.cubicTo(20.4f, 14.9f, 12f, 20f, 12f, 20f);
                path.close();
                canvas.drawPath(path, paint);
                break;
            }
            case INFO: {
                canvas.drawCircle(12f, 12f, 8.6f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12f, 7.8f, 1.15f, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(sw * 1.15f);
                canvas.drawLine(12f, 11.2f, 12f, 16.4f, paint);
                break;
            }
            case DOC: {
                rect.set(5.6f, 3.6f, 18.4f, 20.4f);
                canvas.drawRoundRect(rect, 3f, 3f, paint);
                path.moveTo(9.2f, 8.6f);
                path.lineTo(14.8f, 8.6f);
                path.moveTo(9.2f, 12f);
                path.lineTo(14.8f, 12f);
                path.moveTo(9.2f, 15.4f);
                path.lineTo(12.6f, 15.4f);
                canvas.drawPath(path, paint);
                break;
            }
            case SHIELD: {
                path.moveTo(12f, 3.3f);
                path.lineTo(19f, 6.1f);
                path.lineTo(19f, 11.5f);
                path.cubicTo(19f, 15.7f, 16.2f, 18.7f, 12f, 20.7f);
                path.cubicTo(7.8f, 18.7f, 5f, 15.7f, 5f, 11.5f);
                path.lineTo(5f, 6.1f);
                path.close();
                canvas.drawPath(path, paint);
                path.reset();
                path.moveTo(8.8f, 11.9f);
                path.lineTo(11.1f, 14.2f);
                path.lineTo(15.4f, 9.6f);
                canvas.drawPath(path, paint);
                break;
            }
            case SEARCH: {
                canvas.drawCircle(10.8f, 10.8f, 6.4f, paint);
                canvas.drawLine(15.6f, 15.6f, 20f, 20f, paint);
                break;
            }
            case CODE: {
                path.moveTo(8.4f, 7f);
                path.lineTo(3.4f, 12f);
                path.lineTo(8.4f, 17f);
                path.moveTo(15.6f, 7f);
                path.lineTo(20.6f, 12f);
                path.lineTo(15.6f, 17f);
                canvas.drawPath(path, paint);
                break;
            }
            case CHAT: {
                canvas.drawCircle(12f, 12f, 8.6f, paint);
                paint.setStyle(Paint.Style.FILL);
                canvas.drawCircle(8.4f, 12f, 1.05f, paint);
                canvas.drawCircle(12f, 12f, 1.05f, paint);
                canvas.drawCircle(15.6f, 12f, 1.05f, paint);
                break;
            }
            default:
                break;
        }
        canvas.restore();
    }
}
