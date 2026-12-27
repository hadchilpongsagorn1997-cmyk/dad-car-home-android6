package com.dadcar.launcher;

import android.content.Context;
import android.graphics.Typeface;
import android.widget.TextView;

/**
 * Lazy cached loader for bundled Google Font "Prompt" (Thai + Latin).
 * Falls back gracefully to system sans-serif if assets are ever unavailable.
 * NOTE: Do NOT disable includeFontPadding on Thai text so tone marks never clip.
 */
public final class FontCache {

    private static volatile Typeface sMedium;
    private static volatile Typeface sBold;

    private FontCache() {
    }

    public static Typeface medium(Context ctx) {
        Typeface tf = sMedium;
        if (tf != null) return tf;
        synchronized (FontCache.class) {
            if (sMedium == null) {
                try {
                    sMedium = Typeface.createFromAsset(
                            ctx.getApplicationContext().getAssets(), "fonts/Prompt-Medium.ttf");
                } catch (Throwable ignored) {
                    sMedium = Typeface.DEFAULT;
                }
            }
            return sMedium;
        }
    }

    public static Typeface bold(Context ctx) {
        Typeface tf = sBold;
        if (tf != null) return tf;
        synchronized (FontCache.class) {
            if (sBold == null) {
                try {
                    sBold = Typeface.createFromAsset(
                            ctx.getApplicationContext().getAssets(), "fonts/Prompt-Bold.ttf");
                } catch (Throwable ignored) {
                    sBold = Typeface.DEFAULT_BOLD;
                }
            }
            return sBold;
        }
    }

    public static void applyMedium(TextView tv) {
        if (tv == null) return;
        tv.setTypeface(medium(tv.getContext()));
    }

    public static void applyBold(TextView tv) {
        if (tv == null) return;
        tv.setTypeface(bold(tv.getContext()));
    }
}
