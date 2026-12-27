package com.dadcar.launcher;

import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;

/**
 * Frosted-Obsidian Automotive Cockpit drawable factories.
 * Pure GradientDrawable / StateListDrawable (zero blur passes, zero bitmap overhead)
 * tuned for crisp legibility on 800x480 TFT car displays with 1 GB RAM.
 */
public final class UiStyle {

    public static final int COLOR_BG = 0xFF070A10;
    public static final int COLOR_OVERLAY_BG = 0xFF090D16;
    public static final int COLOR_RAIL_BG = 0xFF0B0F18;
    public static final int COLOR_TEXT_MAIN = 0xFFF8FAFC;
    public static final int COLOR_TEXT_SUB = 0xFFCBD5E1;
    public static final int COLOR_TEXT_MUTED = 0xFF94A3B8;
    public static final int COLOR_HAIRLINE = 0x36FFFFFF;
    public static final int COLOR_BORDER_SOLID = 0xFF283344;

    private UiStyle() {
    }

    public static int withAlpha(int rgbColor, int alpha) {
        return (rgbColor & 0x00FFFFFF) | ((alpha & 0xFF) << 24);
    }

    public static GradientDrawable makeGradientCard(int topColor, int bottomColor,
                                                    int strokeColor, int radiusPx, int strokePx) {
        GradientDrawable d = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{topColor, bottomColor});
        d.setCornerRadius(radiusPx);
        if (strokePx > 0) {
            d.setStroke(strokePx, strokeColor);
        }
        return d;
    }

    public static GradientDrawable makeFlatCard(int bgColor, int strokeColor, int radiusPx, int strokePx) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(bgColor);
        d.setCornerRadius(radiusPx);
        if (strokePx > 0) {
            d.setStroke(strokePx, strokeColor);
        }
        return d;
    }

    public static GradientDrawable makeGlassBar(int radiusPx, boolean hasPhoto) {
        int top = hasPhoto ? 0xD00D1320 : 0xFF101622;
        int bot = hasPhoto ? 0xE0090D16 : 0xFF0B0F18;
        int stroke = hasPhoto ? 0x38FFFFFF : COLOR_BORDER_SOLID;
        return makeGradientCard(top, bot, stroke, radiusPx, 1);
    }

    public static GradientDrawable makeMediaBarBg(int radiusPx, boolean hasPhoto) {
        int top = hasPhoto ? 0xDE0E1525 : 0xFF111827;
        int bot = hasPhoto ? 0xEB0A0F1B : 0xFF0B101B;
        int stroke = hasPhoto ? 0x3EFFFFFF : COLOR_BORDER_SOLID;
        return makeGradientCard(top, bot, stroke, radiusPx, 1);
    }

    public static StateListDrawable makeDockTileBg(boolean hasPhoto, boolean active,
                                                   int accentColor, int radiusPx) {
        int nTop = hasPhoto ? 0xD8141B29 : 0xFF151C2A;
        int nBot = hasPhoto ? 0xEB0B101A : 0xFF0E131F;
        int pTop = hasPhoto ? 0xF21E293B : 0xFF1F2A3E;
        int pBot = hasPhoto ? 0xF5141C2B : 0xFF141C2B;

        if (active) {
            nTop = blendColor(nTop, accentColor, 0.22f);
            pTop = blendColor(pTop, accentColor, 0.28f);
        }

        int normalStroke = active ? withAlpha(accentColor, 0xB8) : (hasPhoto ? 0x36FFFFFF : COLOR_BORDER_SOLID);
        int pressedStroke = withAlpha(accentColor, 0xE6);
        int strokeW = active ? 2 : 1;

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed},
                makeGradientCard(pTop, pBot, pressedStroke, radiusPx, 2));
        sld.addState(new int[]{},
                makeGradientCard(nTop, nBot, normalStroke, radiusPx, strokeW));
        return sld;
    }

    public static GradientDrawable makeIconBadge(int accentColor, int radiusPx) {
        return makeFlatCard(withAlpha(accentColor, 0x26), withAlpha(accentColor, 0x55), radiusPx, 1);
    }

    public static StateListDrawable makeMediaCircleBtn(boolean primary, boolean danger, int radiusPx) {
        int nColor;
        int pColor;
        int stroke;
        if (danger) {
            nColor = 0xFF991B1B;
            pColor = 0xFFB91C1C;
            stroke = 0xFFFCA5A5;
        } else if (primary) {
            nColor = 0xFF0284C7;
            pColor = 0xFF0369A1;
            stroke = 0xFF7DD3FC;
        } else {
            nColor = 0xFF1A2334;
            pColor = 0xFF283548;
            stroke = 0x38FFFFFF;
        }
        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed},
                makeFlatCard(pColor, stroke, radiusPx, 1));
        sld.addState(new int[]{},
                makeFlatCard(nColor, stroke, radiusPx, 1));
        return sld;
    }

    public static StateListDrawable makeRailBtnBg(boolean highlighted, int accentColor, int radiusPx) {
        int nTop = 0xFF161E2C;
        int nBot = 0xFF101622;
        int pTop = 0xFF253248;
        int pBot = 0xFF1A2436;
        int stroke = highlighted ? withAlpha(accentColor, 0x99) : 0x28FFFFFF;
        int pStroke = highlighted ? withAlpha(accentColor, 0xE6) : 0x55FFFFFF;

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed},
                makeGradientCard(pTop, pBot, pStroke, radiusPx, 1));
        sld.addState(new int[]{},
                makeGradientCard(nTop, nBot, stroke, radiusPx, 1));
        return sld;
    }

    public static GradientDrawable makeStatusPillBg(int tintColor, int radiusPx) {
        return makeFlatCard(withAlpha(tintColor, 0x29), withAlpha(tintColor, 0x6E), radiusPx, 1);
    }

    public static StateListDrawable makeActionBtn(int bgNormal, int bgPressed, int strokeColor, int radiusPx) {
        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed},
                makeFlatCard(bgPressed, strokeColor, radiusPx, 1));
        sld.addState(new int[]{},
                makeFlatCard(bgNormal, strokeColor, radiusPx, 1));
        return sld;
    }

    public static StateListDrawable makeOverlayCard(boolean active, int accentColor, int radiusPx) {
        int nTop = active ? blendColor(0xFF141D2E, accentColor, 0.24f) : 0xFF141B29;
        int nBot = active ? blendColor(0xFF0E1522, accentColor, 0.14f) : 0xFF0F1520;
        int pTop = blendColor(0xFF1F2C42, accentColor, 0.26f);
        int pBot = blendColor(0xFF162032, accentColor, 0.16f);
        int stroke = active ? withAlpha(accentColor, 0xC8) : 0xFF283344;
        int pStroke = withAlpha(accentColor, 0xE6);
        int strokeW = active ? 2 : 1;

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[]{android.R.attr.state_pressed},
                makeGradientCard(pTop, pBot, pStroke, radiusPx, 2));
        sld.addState(new int[]{},
                makeGradientCard(nTop, nBot, stroke, radiusPx, strokeW));
        return sld;
    }

    private static int blendColor(int base, int tint, float ratio) {
        int a = (base >>> 24) & 0xFF;
        int br = (base >>> 16) & 0xFF;
        int bg = (base >>> 8) & 0xFF;
        int bb = base & 0xFF;
        int tr = (tint >>> 16) & 0xFF;
        int tg = (tint >>> 8) & 0xFF;
        int tb = tint & 0xFF;
        int r = Math.round(br * (1f - ratio) + tr * ratio);
        int g = Math.round(bg * (1f - ratio) + tg * ratio);
        int b = Math.round(bb * (1f - ratio) + tb * ratio);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
