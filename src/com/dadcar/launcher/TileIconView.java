package com.dadcar.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Ultra-lightweight Canvas vector icon view (zero emoji, zero bitmap decode, zero allocations in onDraw).
 * Works crisply on Android 6.0.1 (API 23) at any resolution/DPI.
 */
public class TileIconView extends View {

    public static final int ICON_MAP = 1;
    public static final int ICON_YOUTUBE = 2;
    public static final int ICON_BLUETOOTH = 3;
    public static final int ICON_AUX = 4;
    public static final int ICON_MUSIC = 5;
    public static final int ICON_RADIO = 6;
    public static final int ICON_WIFI = 7;
    public static final int ICON_VOL_UP = 8;
    public static final int ICON_VOL_DOWN = 9;
    public static final int ICON_APPS = 10;
    public static final int ICON_SLEEP = 11;
    public static final int ICON_SETTINGS = 12;
    public static final int ICON_PREV = 13;
    public static final int ICON_PLAY_PAUSE = 14;
    public static final int ICON_NEXT = 15;
    public static final int ICON_MUTE = 16;

    private int iconType;
    private int iconColor = Color.WHITE;
    private boolean wifiConnected = false;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    public TileIconView(Context context, int iconType, int color) {
        super(context);
        this.iconType = iconType;
        this.iconColor = color;
        fillPaint.setStyle(Paint.Style.FILL);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
    }

    public void setIconType(int iconType) {
        if (this.iconType != iconType) {
            this.iconType = iconType;
            invalidate();
        }
    }

    public void setIconColor(int color) {
        if (this.iconColor != color) {
            this.iconColor = color;
            invalidate();
        }
    }

    public void setWifiConnected(boolean connected) {
        if (this.wifiConnected != connected) {
            this.wifiConnected = connected;
            invalidate();
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float s = Math.min(w, h);
        float cx = w * 0.5f;
        float cy = h * 0.5f;
        float r = s * 0.42f;
        float sw = Math.max(2f, s * 0.085f);

        fillPaint.setColor(iconColor);
        strokePaint.setColor(iconColor);
        strokePaint.setStrokeWidth(sw);
        path.reset();

        switch (iconType) {
            case ICON_MAP:
                drawMapPin(canvas, cx, cy, r, sw);
                break;
            case ICON_YOUTUBE:
                drawPlayBadge(canvas, cx, cy, r);
                break;
            case ICON_BLUETOOTH:
                drawBluetooth(canvas, cx, cy, r, sw);
                break;
            case ICON_AUX:
                drawAuxPlug(canvas, cx, cy, r, sw);
                break;
            case ICON_MUSIC:
                drawMusicNote(canvas, cx, cy, r, sw);
                break;
            case ICON_RADIO:
                drawRadio(canvas, cx, cy, r, sw);
                break;
            case ICON_WIFI:
                drawWifi(canvas, cx, cy, r, sw);
                break;
            case ICON_VOL_UP:
                drawVolume(canvas, cx, cy, r, sw, true);
                break;
            case ICON_VOL_DOWN:
                drawVolume(canvas, cx, cy, r, sw, false);
                break;
            case ICON_APPS:
                drawAppsGrid(canvas, cx, cy, r);
                break;
            case ICON_SLEEP:
                drawPower(canvas, cx, cy, r, sw);
                break;
            case ICON_SETTINGS:
                drawGear(canvas, cx, cy, r, sw);
                break;
            case ICON_PREV:
                drawPrevTrack(canvas, cx, cy, r);
                break;
            case ICON_PLAY_PAUSE:
                drawPlayPause(canvas, cx, cy, r);
                break;
            case ICON_NEXT:
                drawNextTrack(canvas, cx, cy, r);
                break;
            case ICON_MUTE:
                drawMute(canvas, cx, cy, r, sw);
                break;
            default:
                break;
        }
    }

    private void drawMapPin(Canvas c, float cx, float cy, float r, float sw) {
        float topY = cy - r * 0.18f;
        float pinR = r * 0.62f;
        path.moveTo(cx, cy + r * 0.96f);
        path.cubicTo(cx - pinR * 1.15f, cy + r * 0.15f,
                cx - pinR * 1.12f, topY - pinR * 0.95f,
                cx, topY - pinR * 0.95f);
        path.cubicTo(cx + pinR * 1.12f, topY - pinR * 0.95f,
                cx + pinR * 1.15f, cy + r * 0.15f,
                cx, cy + r * 0.96f);
        path.close();
        c.drawPath(path, fillPaint);

        fillPaint.setColor(0xFF181D26);
        c.drawCircle(cx, topY - pinR * 0.12f, pinR * 0.36f, fillPaint);
        fillPaint.setColor(iconColor);
    }

    private void drawPlayBadge(Canvas c, float cx, float cy, float r) {
        rect.set(cx - r * 0.96f, cy - r * 0.68f, cx + r * 0.96f, cy + r * 0.68f);
        c.drawRoundRect(rect, r * 0.28f, r * 0.28f, fillPaint);

        fillPaint.setColor(Color.WHITE);
        float triW = r * 0.50f;
        float triH = r * 0.36f;
        path.moveTo(cx - triW * 0.38f, cy - triH);
        path.lineTo(cx + triW * 0.68f, cy);
        path.lineTo(cx - triW * 0.38f, cy + triH);
        path.close();
        c.drawPath(path, fillPaint);
        fillPaint.setColor(iconColor);
    }

    private void drawBluetooth(Canvas c, float cx, float cy, float r, float sw) {
        strokePaint.setStrokeWidth(sw * 1.1f);
        float x0 = cx - r * 0.04f;
        float xR = cx + r * 0.52f;
        float xL = cx - r * 0.50f;
        float yT = cy - r * 0.88f;
        float yB = cy + r * 0.88f;
        float yMidT = cy - r * 0.44f;
        float yMidB = cy + r * 0.44f;

        path.moveTo(xL, yMidT);
        path.lineTo(xR, yMidB);
        path.lineTo(x0, yB);
        path.lineTo(x0, yT);
        path.lineTo(xR, yMidT);
        path.lineTo(xL, yMidB);
        c.drawPath(path, strokePaint);
    }

    private void drawAuxPlug(Canvas c, float cx, float cy, float r, float sw) {
        strokePaint.setStrokeWidth(sw * 0.95f);
        c.drawLine(cx - r * 0.92f, cy, cx - r * 0.50f, cy, strokePaint);

        rect.set(cx - r * 0.52f, cy - r * 0.34f, cx + r * 0.16f, cy + r * 0.34f);
        c.drawRoundRect(rect, r * 0.12f, r * 0.12f, fillPaint);

        rect.set(cx + r * 0.16f, cy - r * 0.14f, cx + r * 0.72f, cy + r * 0.14f);
        c.drawRect(rect, fillPaint);

        path.moveTo(cx + r * 0.72f, cy - r * 0.18f);
        path.lineTo(cx + r * 0.96f, cy);
        path.lineTo(cx + r * 0.72f, cy + r * 0.18f);
        path.close();
        c.drawPath(path, fillPaint);

        fillPaint.setColor(0xFF181D26);
        c.drawRect(cx + r * 0.32f, cy - r * 0.15f, cx + r * 0.40f, cy + r * 0.15f, fillPaint);
        c.drawRect(cx + r * 0.52f, cy - r * 0.15f, cx + r * 0.60f, cy + r * 0.15f, fillPaint);
        fillPaint.setColor(iconColor);
    }

    private void drawMusicNote(Canvas c, float cx, float cy, float r, float sw) {
        strokePaint.setStrokeWidth(sw * 1.05f);
        float lx = cx - r * 0.30f;
        float rx = cx + r * 0.50f;
        float botL = cy + r * 0.56f;
        float botR = cy + r * 0.42f;
        float topL = cy - r * 0.66f;
        float topR = cy - r * 0.80f;

        c.drawLine(lx, botL, lx, topL, strokePaint);
        c.drawLine(rx, botR, rx, topR, strokePaint);

        path.moveTo(lx, topL);
        path.lineTo(rx, topR);
        path.lineTo(rx, topR + r * 0.28f);
        path.lineTo(lx, topL + r * 0.28f);
        path.close();
        c.drawPath(path, fillPaint);

        c.drawCircle(lx - r * 0.14f, botL, r * 0.28f, fillPaint);
        c.drawCircle(rx - r * 0.14f, botR, r * 0.28f, fillPaint);
    }

    private void drawRadio(Canvas c, float cx, float cy, float r, float sw) {
        strokePaint.setStrokeWidth(sw * 0.9f);
        c.drawLine(cx - r * 0.52f, cy - r * 0.32f, cx + r * 0.60f, cy - r * 0.82f, strokePaint);

        rect.set(cx - r * 0.88f, cy - r * 0.32f, cx + r * 0.88f, cy + r * 0.72f);
        c.drawRoundRect(rect, r * 0.18f, r * 0.18f, strokePaint);

        c.drawCircle(cx - r * 0.32f, cy + r * 0.22f, r * 0.28f, strokePaint);

        c.drawLine(cx + r * 0.16f, cy + r * 0.04f, cx + r * 0.62f, cy + r * 0.04f, strokePaint);
        c.drawLine(cx + r * 0.16f, cy + r * 0.38f, cx + r * 0.62f, cy + r * 0.38f, strokePaint);
    }

    private void drawWifi(Canvas c, float cx, float cy, float r, float sw) {
        float baseY = cy + r * 0.62f;
        strokePaint.setStrokeWidth(sw * 1.05f);
        strokePaint.setColor(wifiConnected ? iconColor : 0xFF6B7280);
        fillPaint.setColor(wifiConnected ? iconColor : 0xFF6B7280);

        float[] radii = {r * 0.52f, r * 0.92f, r * 1.32f};
        for (int i = 0; i < radii.length; i++) {
            float rad = radii[i];
            rect.set(cx - rad, baseY - rad, cx + rad, baseY + rad);
            c.drawArc(rect, 225f, 90f, false, strokePaint);
        }
        c.drawCircle(cx, baseY - r * 0.04f, r * 0.16f, fillPaint);

        if (!wifiConnected) {
            strokePaint.setColor(0xFFEF4444);
            strokePaint.setStrokeWidth(sw * 0.95f);
            c.drawLine(cx - r * 0.72f, cy - r * 0.72f, cx + r * 0.72f, cy + r * 0.72f, strokePaint);
        }
    }

    private void drawVolume(Canvas c, float cx, float cy, float r, float sw, boolean isUp) {
        path.moveTo(cx - r * 0.88f, cy - r * 0.28f);
        path.lineTo(cx - r * 0.48f, cy - r * 0.28f);
        path.lineTo(cx - r * 0.04f, cy - r * 0.70f);
        path.lineTo(cx - r * 0.04f, cy + r * 0.70f);
        path.lineTo(cx - r * 0.48f, cy + r * 0.28f);
        path.lineTo(cx - r * 0.88f, cy + r * 0.28f);
        path.close();
        c.drawPath(path, fillPaint);

        strokePaint.setStrokeWidth(sw * 1.25f);
        float px = cx + r * 0.52f;
        float arm = r * 0.36f;
        c.drawLine(px - arm, cy, px + arm, cy, strokePaint);
        if (isUp) {
            c.drawLine(px, cy - arm, px, cy + arm, strokePaint);
        }
    }

    private void drawAppsGrid(Canvas c, float cx, float cy, float r) {
        float cell = r * 0.48f;
        float gap = r * 0.16f;
        float cr = r * 0.10f;
        float startX = cx - cell - gap * 0.5f;
        float startY = cy - cell - gap * 0.5f;
        for (int row = 0; row < 2; row++) {
            for (int col = 0; col < 2; col++) {
                float x = startX + col * (cell + gap);
                float y = startY + row * (cell + gap);
                rect.set(x, y, x + cell, y + cell);
                c.drawRoundRect(rect, cr, cr, fillPaint);
            }
        }
    }

    private void drawPower(Canvas c, float cx, float cy, float r, float sw) {
        strokePaint.setStrokeWidth(sw * 1.15f);
        float arcR = r * 0.76f;
        rect.set(cx - arcR, cy - arcR + r * 0.08f, cx + arcR, cy + arcR + r * 0.08f);
        c.drawArc(rect, -55f, 290f, false, strokePaint);
        c.drawLine(cx, cy - r * 0.88f, cx, cy - r * 0.08f, strokePaint);
    }

    private void drawGear(Canvas c, float cx, float cy, float r, float sw) {
        strokePaint.setStrokeWidth(sw * 1.0f);
        float innerR = r * 0.56f;
        c.drawCircle(cx, cy, innerR, strokePaint);
        for (int i = 0; i < 8; i++) {
            double ang = i * Math.PI / 4.0;
            float cos = (float) Math.cos(ang);
            float sin = (float) Math.sin(ang);
            c.drawLine(cx + cos * (innerR * 0.92f), cy + sin * (innerR * 0.92f),
                    cx + cos * (r * 0.86f), cy + sin * (r * 0.86f), strokePaint);
        }
    }

    private void drawPrevTrack(Canvas c, float cx, float cy, float r) {
        float barW = r * 0.24f;
        float h = r * 0.68f;
        rect.set(cx - r * 0.70f, cy - h, cx - r * 0.70f + barW, cy + h);
        c.drawRoundRect(rect, r * 0.08f, r * 0.08f, fillPaint);

        path.moveTo(cx - r * 0.36f, cy);
        path.lineTo(cx + r * 0.66f, cy - h);
        path.lineTo(cx + r * 0.66f, cy + h);
        path.close();
        c.drawPath(path, fillPaint);
    }

    private void drawNextTrack(Canvas c, float cx, float cy, float r) {
        float barW = r * 0.24f;
        float h = r * 0.68f;
        rect.set(cx + r * 0.70f - barW, cy - h, cx + r * 0.70f, cy + h);
        c.drawRoundRect(rect, r * 0.08f, r * 0.08f, fillPaint);

        path.moveTo(cx + r * 0.36f, cy);
        path.lineTo(cx - r * 0.66f, cy - h);
        path.lineTo(cx - r * 0.66f, cy + h);
        path.close();
        c.drawPath(path, fillPaint);
    }

    private void drawPlayPause(Canvas c, float cx, float cy, float r) {
        float h = r * 0.66f;
        // Left play triangle
        path.moveTo(cx - r * 0.82f, cy - h);
        path.lineTo(cx + r * 0.06f, cy);
        path.lineTo(cx - r * 0.82f, cy + h);
        path.close();
        c.drawPath(path, fillPaint);

        // Right double pause bars
        float bw = r * 0.20f;
        float cr = r * 0.06f;
        rect.set(cx + r * 0.24f, cy - h * 0.92f, cx + r * 0.24f + bw, cy + h * 0.92f);
        c.drawRoundRect(rect, cr, cr, fillPaint);
        rect.set(cx + r * 0.58f, cy - h * 0.92f, cx + r * 0.58f + bw, cy + h * 0.92f);
        c.drawRoundRect(rect, cr, cr, fillPaint);
    }

    private void drawMute(Canvas c, float cx, float cy, float r, float sw) {
        // Speaker cone on left
        path.moveTo(cx - r * 0.88f, cy - r * 0.28f);
        path.lineTo(cx - r * 0.48f, cy - r * 0.28f);
        path.lineTo(cx - r * 0.04f, cy - r * 0.70f);
        path.lineTo(cx - r * 0.04f, cy + r * 0.70f);
        path.lineTo(cx - r * 0.48f, cy + r * 0.28f);
        path.lineTo(cx - r * 0.88f, cy + r * 0.28f);
        path.close();
        c.drawPath(path, fillPaint);

        // X cross on right
        strokePaint.setStrokeWidth(sw * 1.15f);
        float mx = cx + r * 0.48f;
        float arm = r * 0.30f;
        c.drawLine(mx - arm, cy - arm, mx + arm, cy + arm, strokePaint);
        c.drawLine(mx + arm, cy - arm, mx - arm, cy + arm, strokePaint);
    }
}
