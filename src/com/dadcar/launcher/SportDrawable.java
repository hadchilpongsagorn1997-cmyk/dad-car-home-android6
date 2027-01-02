package com.dadcar.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;

/**
 * Pure Canvas automotive drawables & views for Sport HUD & CarPlay themes.
 * Zero extra bitmaps, zero allocations inside onDraw(), 100% API 23 compatible.
 */
public final class SportDrawable {

    private SportDrawable() {
    }

    public static final class BevelDrawable extends Drawable {
        private final int topColor;
        private final int botColor;
        private final int strokeColor;
        private final float tl;
        private final float tr;
        private final float br;
        private final float bl;
        private final float strokeW;
        private final boolean drawTopSlashes;
        private final boolean drawBottomSlashes;
        private final int slashColor;

        private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint slashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final Path slashPath = new Path();

        public BevelDrawable(int topColor, int botColor, int strokeColor,
                             float tl, float tr, float br, float bl,
                             float strokeW, boolean drawTopSlashes,
                             boolean drawBottomSlashes, int slashColor) {
            this.topColor = topColor;
            this.botColor = botColor;
            this.strokeColor = strokeColor;
            this.tl = tl;
            this.tr = tr;
            this.br = br;
            this.bl = bl;
            this.strokeW = strokeW;
            this.drawTopSlashes = drawTopSlashes;
            this.drawBottomSlashes = drawBottomSlashes;
            this.slashColor = slashColor;

            fillPaint.setStyle(Paint.Style.FILL);
            strokePaint.setStyle(Paint.Style.STROKE);
            strokePaint.setStrokeWidth(strokeW);
            strokePaint.setColor(strokeColor);
            strokePaint.setStrokeJoin(Paint.Join.MITER);
            slashPaint.setStyle(Paint.Style.FILL);
            slashPaint.setColor(slashColor);
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            super.onBoundsChange(bounds);
            float h = Math.max(1, bounds.height());
            fillPaint.setShader(new LinearGradient(
                    0f, bounds.top, 0f, bounds.top + h,
                    topColor, botColor, Shader.TileMode.CLAMP));
            rebuildPath(bounds);
        }

        private void rebuildPath(Rect b) {
            float half = strokeW * 0.5f + 0.5f;
            float l = b.left + half;
            float t = b.top + half;
            float r = b.right - half;
            float bt = b.bottom - half;

            path.reset();
            path.moveTo(l + tl, t);
            path.lineTo(r - tr, t);
            if (tr > 0f) path.lineTo(r, t + tr);
            path.lineTo(r, bt - br);
            if (br > 0f) path.lineTo(r - br, bt);
            path.lineTo(l + bl, bt);
            if (bl > 0f) path.lineTo(l, bt - bl);
            path.lineTo(l, t + tl);
            path.close();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            canvas.drawPath(path, fillPaint);
            if (strokeW > 0f && (strokeColor >>> 24) != 0) {
                canvas.drawPath(path, strokePaint);
            }
            if (drawTopSlashes && (slashColor >>> 24) != 0) {
                float sx = b.right - 76f;
                float sy = b.top + 3f;
                float sh = 7f;
                float sw = 9f;
                float skew = 6f;
                for (int i = 0; i < 4; i++) {
                    float x = sx + i * 14f;
                    slashPath.reset();
                    slashPath.moveTo(x + skew, sy);
                    slashPath.lineTo(x + sw + skew, sy);
                    slashPath.lineTo(x + sw, sy + sh);
                    slashPath.lineTo(x, sy + sh);
                    slashPath.close();
                    canvas.drawPath(slashPath, slashPaint);
                }
            }
            if (drawBottomSlashes && (slashColor >>> 24) != 0) {
                float sx = b.right - 64f;
                float sy = b.bottom - 9f;
                float sh = 6f;
                float sw = 8f;
                float skew = 5f;
                for (int i = 0; i < 3; i++) {
                    float x = sx + i * 13f;
                    slashPath.reset();
                    slashPath.moveTo(x + skew, sy);
                    slashPath.lineTo(x + sw + skew, sy);
                    slashPath.lineTo(x + sw, sy + sh);
                    slashPath.lineTo(x, sy + sh);
                    slashPath.close();
                    canvas.drawPath(slashPath, slashPaint);
                }
            }
        }

        @Override
        public void setAlpha(int alpha) {
            fillPaint.setAlpha(alpha);
            strokePaint.setAlpha(alpha);
            slashPaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            fillPaint.setColorFilter(colorFilter);
            strokePaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    public static StateListDrawable makeBevelButton(int nTop, int nBot, int pTop, int pBot,
                                                    int nStroke, int pStroke,
                                                    float tl, float tr, float br, float bl,
                                                    float strokeW, boolean slashes, int slashColor) {
        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed},
                new BevelDrawable(pTop, pBot, pStroke, tl, tr, br, bl, strokeW, slashes, false, slashColor));
        sld.addState(new int[]{},
                new BevelDrawable(nTop, nBot, nStroke, tl, tr, br, bl, strokeW, slashes, false, slashColor));
        return sld;
    }

    public static final class SportVisualizerView extends View {
        private static final int BAR_COUNT = 21;
        private static final float[] BASE_HEIGHTS = {
                0.16f, 0.22f, 0.30f, 0.24f, 0.42f, 0.36f, 0.56f, 0.48f,
                0.74f, 0.88f, 1.00f, 0.82f, 0.68f, 0.48f, 0.58f, 0.38f,
                0.44f, 0.28f, 0.30f, 0.20f, 0.16f
        };

        private int accentColor = 0xFFA3E635;
        private boolean active = false;
        private int phase = 0;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        private final Runnable tick = new Runnable() {
            @Override
            public void run() {
                if (!active || !isAttachedToWindow()) return;
                phase = (phase + 1) % 24;
                invalidate();
                postDelayed(this, 160L);
            }
        };

        public SportVisualizerView(Context ctx, int accentColor) {
            super(ctx);
            this.accentColor = accentColor;
            paint.setStyle(Paint.Style.FILL);
        }

        public void setAccentColor(int color) {
            this.accentColor = color;
            invalidate();
        }

        public void setActive(boolean playing) {
            if (this.active == playing) return;
            this.active = playing;
            removeCallbacks(tick);
            if (playing && isAttachedToWindow()) {
                postDelayed(tick, 160L);
            }
            invalidate();
        }

        @Override
        protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if (active) {
                removeCallbacks(tick);
                postDelayed(tick, 160L);
            }
        }

        @Override
        protected void onDetachedFromWindow() {
            removeCallbacks(tick);
            super.onDetachedFromWindow();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return;

            float step = w / (float) BAR_COUNT;
            float barW = Math.max(2f, step * 0.48f);
            float cy = h * 0.5f;
            float maxHalf = Math.max(2f, h * 0.46f);
            float cr = barW * 0.5f;

            for (int i = 0; i < BAR_COUNT; i++) {
                float base = BASE_HEIGHTS[i];
                float mod = 1.0f;
                if (active) {
                    double wave = Math.sin((phase * 0.55) + (i * 0.65));
                    mod = 0.72f + (float) ((wave + 1.0) * 0.24);
                } else {
                    mod = 0.45f;
                }
                float hh = Math.max(2f, maxHalf * Math.min(1f, base * mod));
                float cx = i * step + step * 0.5f;
                float distRatio = Math.abs(i - (BAR_COUNT - 1) * 0.5f) / ((BAR_COUNT - 1) * 0.5f);
                int alpha = active
                        ? Math.round(255f - distRatio * 95f)
                        : Math.round(135f - distRatio * 65f);
                paint.setColor((accentColor & 0x00FFFFFF) | (Math.max(40, Math.min(255, alpha)) << 24));
                rect.set(cx - barW * 0.5f, cy - hh, cx + barW * 0.5f, cy + hh);
                canvas.drawRoundRect(rect, cr, cr, paint);
            }
        }
    }

    public static final class RoundedPhotoView extends View {
        private Bitmap bitmap;
        private float radiusPx;
        private int borderColor;
        private float borderW;

        private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path clipPath = new Path();
        private final RectF bounds = new RectF();
        private final Matrix drawMatrix = new Matrix();

        public RoundedPhotoView(Context ctx, float radiusPx, int borderColor, float borderW) {
            super(ctx);
            this.radiusPx = radiusPx;
            this.borderColor = borderColor;
            this.borderW = borderW;
            borderPaint.setStyle(Paint.Style.STROKE);
            borderPaint.setColor(borderColor);
            borderPaint.setStrokeWidth(borderW);
        }

        public void setBitmap(Bitmap bmp) {
            this.bitmap = bmp;
            updateMatrix();
            invalidate();
        }

        public void setBorderColor(int color) {
            this.borderColor = color;
            borderPaint.setColor(color);
            invalidate();
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            super.onSizeChanged(w, h, oldw, oldh);
            float half = borderW * 0.5f;
            bounds.set(half, half, w - half, h - half);
            clipPath.reset();
            clipPath.addRoundRect(bounds, radiusPx, radiusPx, Path.Direction.CW);
            updateMatrix();
        }

        private void updateMatrix() {
            int vw = getWidth();
            int vh = getHeight();
            if (bitmap == null || bitmap.isRecycled() || vw <= 0 || vh <= 0) return;
            float bw = bitmap.getWidth();
            float bh = bitmap.getHeight();
            if (bw <= 0f || bh <= 0f) return;
            float scale = Math.max(vw / bw, vh / bh);
            float dx = (vw - bw * scale) * 0.5f;
            float dy = (vh - bh * scale) * 0.5f;
            drawMatrix.reset();
            drawMatrix.setScale(scale, scale);
            drawMatrix.postTranslate(dx, dy);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            if (bounds.isEmpty()) return;
            if (bitmap != null && !bitmap.isRecycled()) {
                canvas.save();
                canvas.clipPath(clipPath);
                canvas.drawBitmap(bitmap, drawMatrix, bmpPaint);
                canvas.restore();
            }
            if (borderW > 0f && (borderColor >>> 24) != 0) {
                canvas.drawRoundRect(bounds, radiusPx, radiusPx, borderPaint);
            }
        }
    }
}
