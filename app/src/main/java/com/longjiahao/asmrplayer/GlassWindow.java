package com.longjiahao.asmrplayer;

import android.os.Build;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import java.util.function.Consumer;

/** Enables system blur for floating panels when the device permits it. */
final class GlassWindow {
    static void apply(Window window) {
        if (window == null) return;
        WindowManager manager = window.getContext().getSystemService(WindowManager.class);
        update(window, false);
        if (Build.VERSION.SDK_INT < 31 || manager == null) return;

        Consumer<Boolean> blurListener = enabled -> update(window, enabled);
        View decor = window.getDecorView();
        decor.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View view) {
                manager.addCrossWindowBlurEnabledListener(blurListener);
                update(window, manager.isCrossWindowBlurEnabled());
            }

            @Override public void onViewDetachedFromWindow(View view) {
                manager.removeCrossWindowBlurEnabledListener(blurListener);
                view.removeOnAttachStateChangeListener(this);
            }
        });
        if (decor.isAttachedToWindow()) {
            manager.addCrossWindowBlurEnabledListener(blurListener);
            update(window, manager.isCrossWindowBlurEnabled());
        }
    }

    private static void update(Window window, boolean blur) {
        window.setBackgroundDrawable(GlassStyle.dialog(window.getContext(), blur));
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        window.setDimAmount(blur ? .34f : .62f);
        if (Build.VERSION.SDK_INT >= 31) {
            window.setBackgroundBlurRadius(blur ? LibraryStyle.dp(window.getContext(), 26) : 0);
        }
    }

    private GlassWindow() {}
}
