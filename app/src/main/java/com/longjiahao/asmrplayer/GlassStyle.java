package com.longjiahao.asmrplayer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.widget.Button;

/** Shared dark materials for native Android controls. */
final class GlassStyle {
    static final int BASE = 0xFF101318;
    static final int TEXT = 0xFFF1F5F5;
    static final int MUTED = 0xFFABB8BF;
    static final int ACCENT = 0xFFA3E5D1;
    static final int ON_ACCENT = 0xFF132922;
    static final int DESTRUCTIVE = 0xFFF4A5AC;

    enum Material { PANEL, SELECTED, PRIMARY, QUIET, OVER_VIDEO }

    static GradientDrawable backdrop() {
        return new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF192229, 0xFF14191F, BASE});
    }

    static GradientDrawable material(Context context, Material material, int radius) {
        return material(context, material, radius, false);
    }

    private static GradientDrawable material(Context context, Material material, int radius, boolean focused) {
        int[] palette = switch (material) {
            case PANEL -> new int[]{0xC42F3840, 0xD01F262E, 0x347F9EAA};
            case SELECTED -> new int[]{0xED38584F, 0xEC274139, 0xFF79BAA8};
            case PRIMARY -> new int[]{0xFFC4F5E6, 0xFF8ED5BF, 0xFFA4E5D1};
            case QUIET -> new int[]{Color.TRANSPARENT, Color.TRANSPARENT, Color.TRANSPARENT};
            case OVER_VIDEO -> new int[]{0xE3374449, 0xF1162229, 0x6697ACA9};
        };
        return gradient(context, palette[0], palette[1], focused ? ACCENT : palette[2], radius, focused ? 2 : 1);
    }

    static GradientDrawable dialog(Context context, boolean translucent) {
        return gradient(context, translucent ? 0xEC283038 : 0xFF2B343C,
                translucent ? 0xEA1B2129 : 0xFF1D242B, 0x6C859B9D, 24, 1);
    }

    static RippleDrawable control(Context context, Material material, int radius) {
        StateListDrawable content = new StateListDrawable();
        content.addState(new int[]{android.R.attr.state_focused}, material(context, material, radius, true));
        content.addState(new int[0], material(context, material, radius));
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(LibraryStyle.dp(context, radius));
        int ink = material == Material.PRIMARY ? 0x30223F37 : 0x32D4FFF4;
        return new RippleDrawable(ColorStateList.valueOf(ink), content, mask);
    }

    static Button button(Context context, String label, int size, Material material) {
        Button button = new Button(context);
        button.setText(label);
        button.setTextSize(size);
        button.setAllCaps(false);
        button.setTextColor(material == Material.PRIMARY ? ON_ACCENT : TEXT);
        button.setMinHeight(LibraryStyle.dp(context, 48));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(LibraryStyle.dp(context, 10), LibraryStyle.dp(context, 4),
                LibraryStyle.dp(context, 10), LibraryStyle.dp(context, 4));
        button.setElevation(0);
        button.setStateListAnimator(null);
        button.setBackground(control(context, material, 14));
        return button;
    }

    private static GradientDrawable gradient(Context context, int top, int bottom, int border, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{top, bottom});
        drawable.setCornerRadius(LibraryStyle.dp(context, radius));
        drawable.setStroke(Math.max(1, LibraryStyle.dp(context, stroke)), border);
        return drawable;
    }

    private GlassStyle() {}
}
