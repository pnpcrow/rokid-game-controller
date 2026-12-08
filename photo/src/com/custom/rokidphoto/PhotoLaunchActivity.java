package com.custom.rokidphoto;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.TextView;

import com.custom.rokidcam.RokidCaptureBridge;
import com.custom.rokidcam.RokidRecordingState;

/**
 * One-tap launcher activity for Rokid Glasses native photo capture.
 */
public final class PhotoLaunchActivity extends Activity {
    private static final long CONNECT_TIMEOUT_MS = 1200L;
    private static final long PHOTO_SETTLE_DELAY_MS = 180L;
    private static final long CLOSE_DELAY_MS = 550L;
    private static final long ERROR_CLOSE_DELAY_MS = 1500L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private RokidCaptureBridge bridge;
    private TextView statusText;
    private boolean triggered;
    private boolean closing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        statusText = new TextView(this);
        statusText.setBackgroundColor(Color.BLACK);
        statusText.setTextColor(Color.parseColor("#00FF66"));
        statusText.setTextSize(20f);
        statusText.setGravity(Gravity.CENTER);
        statusText.setText("사진 촬영...");
        setContentView(statusText);

        if (!RokidCaptureBridge.isAssistServerInstalled(this)) {
            showAndClose("Rokid 서비스 없음", ERROR_CLOSE_DELAY_MS);
            return;
        }

        bridge = new RokidCaptureBridge(this, handler);

        if (RokidCaptureBridge.isLegacyBroadcastFirmware()) {
            boolean ok = bridge.takePhotoBroadcast();
            showAndClose(ok ? "사진 촬영" : "촬영 요청 실패", ok ? CLOSE_DELAY_MS : ERROR_CLOSE_DELAY_MS);
            return;
        }

        bridge.setStateListener(new RokidCaptureBridge.StateListener() {
            @Override
            public void onConnected() {
                // Wait briefly for initial status sync, or fire immediately after short settle delay.
                handler.postDelayed(() -> firePhotoIfNeeded(), PHOTO_SETTLE_DELAY_MS);
            }

            @Override
            public void onStateUpdated(RokidRecordingState state) {
                firePhotoIfNeeded();
            }

            @Override
            public void onUnavailable() {
                fallbackBroadcastIfNeeded();
            }
        });

        if (!bridge.start()) {
            fallbackBroadcastIfNeeded();
            return;
        }

        handler.postDelayed(this::fallbackBroadcastIfNeeded, CONNECT_TIMEOUT_MS);
    }

    private void firePhotoIfNeeded() {
        if (triggered || closing || bridge == null || !bridge.isConnected()) {
            return;
        }
        triggered = true;
        boolean ok = bridge.takePhotoNative();
        if (!ok) {
            ok = bridge.takePhotoBroadcast();
        }
        showAndClose(ok ? "사진 촬영" : "촬영 요청 실패", ok ? CLOSE_DELAY_MS : ERROR_CLOSE_DELAY_MS);
    }

    private void fallbackBroadcastIfNeeded() {
        if (triggered || closing || bridge == null) {
            return;
        }
        triggered = true;
        boolean ok = bridge.takePhotoBroadcast();
        showAndClose(ok ? "사진 촬영" : "촬영 서비스 연결 실패", ok ? CLOSE_DELAY_MS : ERROR_CLOSE_DELAY_MS);
    }

    private void showAndClose(String msg, long delayMs) {
        if (closing) {
            return;
        }
        closing = true;
        if (statusText != null) {
            statusText.setText(msg);
        }
        handler.postDelayed(() -> {
            if (bridge != null) {
                bridge.stop();
                bridge = null;
            }
            if (!isFinishing()) {
                finishAndRemoveTask();
            }
        }, delayMs);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (bridge != null) {
            bridge.stop();
            bridge = null;
        }
        super.onDestroy();
    }
}
