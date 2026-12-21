package com.longjiahao.asmrplayer;

import android.app.Activity;
import android.app.Dialog;
import android.text.InputType;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.Locale;
import java.util.function.DoubleConsumer;

final class SleepTimerSheet extends Dialog {
    private final TextView countdown;
    private final Button cancelTimer;
    private final Button[] choices = new Button[3];
    private final EditText customMinutes;
    private final LinearLayout customField;
    private final Activity activity;
    private int selected;

    SleepTimerSheet(Activity activity, DoubleConsumer start, Runnable cancel) {
        super(activity, R.style.GlassDialog);
        this.activity = activity;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll = new ScrollView(activity);
        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(20), dp(16), dp(20), dp(20));
        scroll.addView(panel);
        setContentView(scroll);

        TextView title = LibraryStyle.text(activity, "定时停止", 22, true);
        LibraryStyle.sectionHeading(title);
        panel.addView(title);
        android.widget.Switch auto=new android.widget.Switch(getContext());
        var pref=getContext().getSharedPreferences("sleep",0);
        auto.setText("开始播放时自动计时 30 分钟");
        auto.setTextColor(GlassStyle.TEXT);auto.setMinHeight(dp(48));
        auto.setChecked(pref.getBoolean("auto",true));
        auto.setOnCheckedChangeListener((b,on)->pref.edit().putBoolean("auto",on).apply());
        panel.addView(auto);
        add(panel, LibraryStyle.text(activity, "仅累计实际播放时间，暂停和缓冲时停止计时。", 14, false), 8);
        countdown = LibraryStyle.text(activity, "", 18, true);
        countdown.setTextColor(LibraryStyle.ACCENT);
        add(panel, countdown, 12);

        LinearLayout durations = new LinearLayout(activity);
        String[] labels = {"30分钟", "60分钟", "自定义"};
        for (int i = 0; i < labels.length; i++) {
            int choice = i;
            Button option = button(labels[i], false);
            choices[i] = option;
            LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(0, -2, 1);
            if (i > 0) slot.setMarginStart(dp(8));
            durations.addView(option, slot);
            option.setOnClickListener(v -> select(choice));
        }
        add(panel, durations, 16);

        customField = new LinearLayout(activity);
        customField.setOrientation(LinearLayout.VERTICAL);
        TextView customLabel = LibraryStyle.text(activity, "输入分钟数", 14, false);
        customField.addView(customLabel);
        customMinutes = new EditText(activity);
        customMinutes.setId(View.generateViewId());
        customLabel.setLabelFor(customMinutes.getId());
        customMinutes.setSingleLine();
        customMinutes.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        customMinutes.setHint("例如 45 或 0.5");
        customMinutes.setMinHeight(dp(48));
        customMinutes.setPadding(dp(12), 0, dp(12), 0);
        customMinutes.setBackground(GlassStyle.material(activity, GlassStyle.Material.PANEL, 12));
        add(customField, customMinutes, 8);
        add(panel, customField, 12);

        LinearLayout actions = new LinearLayout(activity);
        Button close = button("关闭", false);
        close.setOnClickListener(v -> dismiss());
        LinearLayout.LayoutParams closeSlot = new LinearLayout.LayoutParams(0, -2, 1);
        closeSlot.setMarginEnd(dp(8));
        actions.addView(close, closeSlot);
        Button apply = button("开始计时", true);
        apply.setOnClickListener(v -> {
            double minutes = selected == 0 ? 30 : 60;
            if (selected == 2) {
                try {
                    minutes = Double.parseDouble(customMinutes.getText().toString().trim().replace(',', '.'));
                    if (!Double.isFinite(minutes) || minutes <= 0 || minutes > 1440) throw new NumberFormatException();
                } catch (NumberFormatException error) {
                    customMinutes.setError("请输入大于0、且不超过1440的分钟数");
                    customMinutes.requestFocus();
                    return;
                }
            }
            start.accept(minutes);
            dismiss();
        });
        actions.addView(apply, new LinearLayout.LayoutParams(0, -2, 2));
        add(panel, actions, 16);

        cancelTimer = button("取消定时", false);
        cancelTimer.setOnClickListener(v -> {
            cancel.run();
            dismiss();
        });
        add(panel, cancelTimer, 8);
        select(0);
    }

    @Override protected void onStart() {
        super.onStart();
        Window window = getWindow();
        if (window == null) return;
        GlassWindow.apply(window);
        updateWindowLayout();
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
    }

    void updateWindowLayout() {
        AdaptiveDialogLayout.apply(activity, getWindow(), 0);
    }

    void update(boolean active, boolean finished, long remainingMillis) {
        String label = active ? "剩余 " + remaining(remainingMillis) : finished ? "倒计时已结束" : "";
        if (!label.contentEquals(countdown.getText())) countdown.setText(label);
        countdown.setVisibility(active || finished ? View.VISIBLE : View.GONE);
        cancelTimer.setVisibility(active ? View.VISIBLE : View.GONE);
    }

    private void select(int index) {
        selected = index;
        for (int i = 0; i < choices.length; i++) {
            boolean active = i == index;
            choices[i].setSelected(active);
            choices[i].setTextColor(active ? LibraryStyle.ACCENT : GlassStyle.TEXT);
            choices[i].setBackground(GlassStyle.control(getContext(), active ? GlassStyle.Material.SELECTED : GlassStyle.Material.PANEL, 12));
        }
        customField.setVisibility(index == 2 ? View.VISIBLE : View.GONE);
        if (index != 2) {
            var keyboard = getContext().getSystemService(android.view.inputmethod.InputMethodManager.class);
            if (keyboard != null && customMinutes.getWindowToken() != null) {
                keyboard.hideSoftInputFromWindow(customMinutes.getWindowToken(), 0);
            }
            customMinutes.clearFocus();
        }
    }

    static String remaining(long millis) {
        long seconds = (Math.max(0, millis) + 999) / 1000;
        return seconds >= 3600
                ? String.format(Locale.CHINA, "%d小时%02d分%02d秒", seconds / 3600, seconds / 60 % 60, seconds % 60)
                : String.format(Locale.CHINA, "%d分%02d秒", seconds / 60, seconds % 60);
    }

    private Button button(String label, boolean primary) {
        Button button = new Button(getContext());
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTextColor(primary ? GlassStyle.ON_ACCENT : GlassStyle.TEXT);
        button.setMinimumHeight(dp(48));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(4), dp(8), dp(4), dp(8));
        button.setElevation(0);
        button.setStateListAnimator(null);
        button.setBackground(GlassStyle.control(getContext(), primary ? GlassStyle.Material.PRIMARY : GlassStyle.Material.PANEL, 12));
        return button;
    }

    private void add(LinearLayout parent, View view, int gap) {
        LinearLayout.LayoutParams slot = new LinearLayout.LayoutParams(-1, -2);
        slot.topMargin = dp(gap);
        parent.addView(view, slot);
    }

    private int dp(int amount) {
        return LibraryStyle.dp(getContext(), amount);
    }
}
