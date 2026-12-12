package com.longjiahao.asmrplayer;
import android.content.Context;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.widget.FrameLayout;
/** Gesture video surface retains an accessibility click action. */
public final class GestureVideoLayout extends FrameLayout {
    private GestureDetector tapDetector;
    private boolean tapAccepted;

    public GestureVideoLayout(Context context) {
        super(context);
    }

    void acceptTapsOnly() {
        tapDetector = new GestureDetector(getContext(), new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent event) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent event) {
                tapAccepted = true;
                return true;
            }
        });
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (tapDetector == null) return super.onTouchEvent(event);
        tapAccepted = false;
        tapDetector.onTouchEvent(event);
        if (tapAccepted) performClick();
        return true;
    }

    @Override public boolean performClick() {
        return super.performClick();
    }
}
