package com.longjiahao.asmrplayer;

import android.app.Activity;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.Window;
import android.view.WindowManager;

final class AdaptiveDialogLayout {
    static void apply(Activity activity, Window window, int maxHeightDp) {
        if (window == null) return;
        Configuration windowConfig = activity.getResources().getConfiguration();
        boolean centered = PlayerWindowLayout.mode(windowConfig.screenWidthDp,
                windowConfig.screenHeightDp) != PlayerWindowLayout.Mode.COMPACT;
        int width = centered ? LibraryStyle.dp(activity, PlayerWindowLayout.DIALOG_MAX_WIDTH)
                : WindowManager.LayoutParams.MATCH_PARENT;
        int height = WindowManager.LayoutParams.WRAP_CONTENT;
        if (maxHeightDp > 0) {
            int limit = centered ? LibraryStyle.dp(activity, windowConfig.screenHeightDp - 24)
                    : activity.getResources().getDisplayMetrics().heightPixels - LibraryStyle.dp(activity, 80);
            height = Math.max(1, Math.min(LibraryStyle.dp(activity, maxHeightDp), limit));
        }
        window.setGravity(centered ? Gravity.CENTER : Gravity.BOTTOM);
        window.setLayout(width, height);
    }

    private AdaptiveDialogLayout() {}
}
