package com.custom.rokidshortcut;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.custom.rokidcam.RokidCaptureBridge;
import com.custom.rokidcam.RokidRecordingState;

/**
 * Simple Rokid HUD (480x640 monochrome-friendly) settings activity for GamepadShortcutService.
 */
public final class ShortcutConfigActivity extends Activity {
    private static final int GREEN = Color.parseColor("#00FF66");
    private static final int DIM_GREEN = Color.parseColor("#008833");
    private static final int DARK_FILL = Color.parseColor("#002211");

    private final Handler handler = new Handler(Looper.getMainLooper());
    private RokidCaptureBridge testBridge;

    private TextView statusView;
    private Button btnALong;
    private Button btnBLong;
    private Button btnX;
    private Button btnY;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.BLACK);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(24, 24, 24, 24);
        root.setBackgroundColor(Color.BLACK);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("로키드 게임패드 촬영 단축키");
        title.setTextColor(GREEN);
        title.setTextSize(20f);
        root.addView(title);

        statusView = new TextView(this);
        statusView.setTextColor(GREEN);
        statusView.setTextSize(14f);
        statusView.setPadding(0, 8, 0, 16);
        root.addView(statusView);

        Button btnA11y = makeHudButton("접근성 설정 열기");
        btnA11y.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (Exception e) {
                statusView.setText("접근성 설정을 열 수 없습니다");
            }
        });
        root.addView(btnA11y);

        btnALong = makeHudButton("");
        btnALong.setOnClickListener(v -> togglePref(GamepadShortcutService.KEY_A_LONG_PHOTO, true));
        root.addView(btnALong);

        btnBLong = makeHudButton("");
        btnBLong.setOnClickListener(v -> togglePref(GamepadShortcutService.KEY_B_LONG_VIDEO, true));
        root.addView(btnBLong);

        btnX = makeHudButton("");
        btnX.setOnClickListener(v -> togglePref(GamepadShortcutService.KEY_X_PHOTO, false));
        root.addView(btnX);

        btnY = makeHudButton("");
        btnY.setOnClickListener(v -> togglePref(GamepadShortcutService.KEY_Y_VIDEO, false));
        root.addView(btnY);

        Button btnTestPhoto = makeHudButton("사진 촬영 테스트");
        btnTestPhoto.setOnClickListener(v -> runTest(false));
        root.addView(btnTestPhoto);

        Button btnTestVideo = makeHudButton("동영상 시작/정지 테스트");
        btnTestVideo.setOnClickListener(v -> runTest(true));
        root.addView(btnTestVideo);

        setContentView(scroll);

        testBridge = new RokidCaptureBridge(this, handler);
        testBridge.setStateListener(new RokidCaptureBridge.StateListener() {
            @Override
            public void onConnected() {
                refreshStatus();
            }

            @Override
            public void onStateUpdated(RokidRecordingState state) {
                refreshStatus();
            }

            @Override
            public void onUnavailable() {
                refreshStatus();
            }
        });
        if (!RokidCaptureBridge.isLegacyBroadcastFirmware()) {
            testBridge.start();
        }
        refreshUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (testBridge != null) {
            testBridge.stop();
            testBridge = null;
        }
        super.onDestroy();
    }

    private void togglePref(String key, boolean defVal) {
        SharedPreferences prefs = getSharedPreferences(GamepadShortcutService.PREFS, Context.MODE_PRIVATE);
        boolean next = !prefs.getBoolean(key, defVal);
        prefs.edit().putBoolean(key, next).apply();
        refreshUi();
    }

    private void runTest(boolean video) {
        if (!RokidCaptureBridge.isAssistServerInstalled(this)) {
            statusView.setText("Rokid 서비스 없음 (로키드 글래스에서 실행하세요)");
            return;
        }
        if (video) {
            int res = (!RokidCaptureBridge.isLegacyBroadcastFirmware() && testBridge.isConnected())
                    ? testBridge.toggleVideoNative()
                    : testBridge.toggleVideoBroadcast();
            statusView.setText(res > 0 ? "동영상 시작 요청됨" : (res < 0 ? "동영상 정지 요청됨" : "요청 실패"));
        } else {
            boolean ok = (!RokidCaptureBridge.isLegacyBroadcastFirmware() && testBridge.isConnected())
                    ? testBridge.takePhotoNative()
                    : testBridge.takePhotoBroadcast();
            statusView.setText(ok ? "사진 촬영 요청됨" : "요청 실패");
        }
    }

    private void refreshUi() {
        SharedPreferences prefs = getSharedPreferences(GamepadShortcutService.PREFS, Context.MODE_PRIVATE);
        boolean aOn = prefs.getBoolean(GamepadShortcutService.KEY_A_LONG_PHOTO, true);
        boolean bOn = prefs.getBoolean(GamepadShortcutService.KEY_B_LONG_VIDEO, true);
        boolean xOn = prefs.getBoolean(GamepadShortcutService.KEY_X_PHOTO, false);
        boolean yOn = prefs.getBoolean(GamepadShortcutService.KEY_Y_VIDEO, false);

        btnALong.setText("A 길게(0.6초) → 사진 : " + (aOn ? "ON" : "OFF"));
        btnBLong.setText("B 길게(0.6초) → 동영상 : " + (bOn ? "ON" : "OFF"));
        btnX.setText("X 버튼 → 사진 : " + (xOn ? "ON" : "OFF"));
        btnY.setText("Y 버튼 → 동영상 : " + (yOn ? "ON" : "OFF"));
        refreshStatus();
    }

    private void refreshStatus() {
        boolean a11yOn = isAccessibilityEnabled();
        boolean rokidInstalled = RokidCaptureBridge.isAssistServerInstalled(this);
        String rokidState;
        if (!rokidInstalled) {
            rokidState = "없음";
        } else if (RokidCaptureBridge.isLegacyBroadcastFirmware()) {
            rokidState = "Broadcast(<1.28)";
        } else if (testBridge != null && testBridge.isConnected()) {
            rokidState = testBridge.getState().video ? "연결됨 (녹화중)" : "연결됨";
        } else {
            rokidState = "대기중";
        }
        statusView.setText("접근성: " + (a11yOn ? "켜짐" : "꺼짐") + "  |  Rokid: " + rokidState);
    }

    private boolean isAccessibilityEnabled() {
        String enabled = Settings.Secure.getString(
                getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) {
            return false;
        }
        String target = new ComponentName(this, GamepadShortcutService.class).flattenToString();
        String targetShort = new ComponentName(this, GamepadShortcutService.class).flattenToShortString();
        return enabled.contains(target) || enabled.contains(targetShort);
    }

    private Button makeHudButton(String text) {
        Button btn = new Button(this);
        btn.setText(text);
        btn.setAllCaps(false);
        btn.setTextColor(GREEN);
        btn.setTextSize(15f);
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setPadding(20, 16, 20, 16);

        GradientDrawable focused = new GradientDrawable();
        focused.setColor(DARK_FILL);
        focused.setStroke(4, GREEN);
        focused.setCornerRadius(10f);

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.BLACK);
        normal.setStroke(2, DIM_GREEN);
        normal.setCornerRadius(10f);

        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused}, focused);
        bg.addState(new int[]{android.R.attr.state_pressed}, focused);
        bg.addState(new int[]{}, normal);
        btn.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, 12);
        btn.setLayoutParams(lp);
        return btn;
    }
}
