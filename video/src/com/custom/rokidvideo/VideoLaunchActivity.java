package com.custom.rokidvideo;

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
 * One-tap launcher activity for Rokid Glasses native video recording toggle (start / stop).
 */
public final class VideoLaunchActivity extends Activity {
    private static final long STATE_WAIT_TIMEOUT_MS = 1200L;
    private static final long CONNECT_TIMEOUT_MS = 1500L;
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
        statusText.setText("동영상 확인 중...");
        setContentView(statusText);

        if (!RokidCaptureBridge.isAssistServerInstalled(this)) {
            showAndClose("Rokid 서비스 없음", ERROR_CLOSE_DELAY_MS);
            return;
        }

        bridge = new RokidCaptureBridge(this, handler);

        if (RokidCaptureBridge.isLegacyBroadcastFirmware()) {
            int res = bridge.toggleVideoBroadcast();
            showToggleResult(res);
            return;
        }

        bridge.setStateListener(new RokidCaptureBridge.StateListener() {
            @Override
            public void onConnected() {
                // Wait for live recording state callback; fallback after timeout if none arrives.
                handler.postDelayed(() -> fireVideoToggleIfNeeded(true), STATE_WAIT_TIMEOUT_MS);
            }

            @Override
            public void onStateUpdated(RokidRecordingState state) {
                if (state.known) {
                    fireVideoToggleIfNeeded(false);
                }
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

    private void fireVideoToggleIfNeeded(boolean fromTimeout) {
        if (triggered || closing || bridge == null || !bridge.isConnected()) {
            return;
        }
        triggered = true;
        int res;
        if (fromTimeout && !bridge.getState().known) {
            res = bridge.startVideoNative() ? 1 : 0;
        } else {
            res = bridge.toggleVideoNative();
        }
        if (res == 0) {
            res = bridge.toggleVideoBroadcast();
        }
        showToggleResult(res);
    }

    private void fallbackBroadcastIfNeeded() {
        if (triggered || closing || bridge == null) {
            return;
        }
        triggered = true;
        int res = bridge.toggleVideoBroadcast();
        showToggleResult(res);
    }

    private void showToggleResult(int res) {
        if (res > 0) {
            showAndClose("동영상 녹화 시작", CLOSE_DELAY_MS);
        } else if (res < 0) {
            showAndClose("동영상 녹화 정지", CLOSE_DELAY_MS);
        } else {
            showAndClose("동영상 요청 실패", ERROR_CLOSE_DELAY_MS);
        }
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
