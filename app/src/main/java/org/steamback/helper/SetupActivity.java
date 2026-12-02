package org.steamback.helper;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public final class SetupActivity extends Activity {
    private TextView serviceStatus;
    private TextView lastResult;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(24);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            var bars = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout());
            content.setPadding(padding + bars.left, padding + bars.top,
                    padding + bars.right, padding + bars.bottom);
            return insets;
        });
        scroll.addView(content);

        addText(content, R.string.app_name, 30, 0);
        addText(content, R.string.setup_intro, 17, 12);
        serviceStatus = addText(content, R.string.service_disabled, 16, 24);

        Button settings = new Button(this);
        settings.setText(R.string.open_accessibility);
        settings.setOnClickListener(view ->
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        content.addView(settings);

        lastResult = addText(content, R.string.result_none, 15, 20);
        setContentView(scroll);
    }

    @Override
    protected void onResume() {
        super.onResume();
        AccessibilityManager manager = getSystemService(AccessibilityManager.class);
        ComponentName service = new ComponentName(this, SteamBackService.class);
        boolean enabled = manager.getEnabledAccessibilityServiceList(
                AccessibilityServiceInfo.FEEDBACK_ALL_MASK).stream()
                .anyMatch(info -> service.equals(ComponentName.unflattenFromString(info.getId())));
        serviceStatus.setText(enabled ? R.string.service_enabled : R.string.service_disabled);
        int result = SteamBackService.lastResult;
        lastResult.setText(result);
        lastResult.setVisibility(enabled && result != R.string.result_none ? View.VISIBLE : View.GONE);
    }

    private TextView addText(LinearLayout content, int text, int size, int topMargin) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        layout.topMargin = dp(topMargin);
        content.addView(view, layout);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
