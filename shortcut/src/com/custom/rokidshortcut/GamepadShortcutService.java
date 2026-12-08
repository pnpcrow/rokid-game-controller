package com.custom.rokidshortcut;

import android.accessibilityservice.AccessibilityService;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import com.custom.rokidcam.RokidCaptureBridge;

/**
 * AccessibilityService that maps Gamepad A/B long-press (and optional X/Y)
 * to Rokid Glasses native photo capture and video recording toggle.
 */
public final class GamepadShortcutService extends AccessibilityService {
    private static final String TAG = "RokidGamepadShortcut";

    public static final String PREFS = "rokid_ab_shortcut_prefs";
    public static final String KEY_A_LONG_PHOTO = "a_long_photo";
    public static final String KEY_B_LONG_VIDEO = "b_long_video";
    public static final String KEY_X_PHOTO = "x_photo";
    public static final String KEY_Y_VIDEO = "y_video";

    private static final long LONG_PRESS_MS = 550L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private RokidCaptureBridge bridge;

    private boolean aDown;
    private boolean aLongFired;
    private boolean bDown;
    private boolean bLongFired;

    private final Runnable aLongTask = () -> {
        if (aDown) {
            aLongFired = true;
            triggerPhoto();
        }
    };

    private final Runnable bLongTask = () -> {
        if (bDown) {
            bLongFired = true;
            triggerVideoToggle();
        }
    };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        bridge = new RokidCaptureBridge(this, handler);
        if (!RokidCaptureBridge.isLegacyBroadcastFirmware()) {
            bridge.start();
        }
        Log.i(TAG, "GamepadShortcutService connected");
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Key-driven only.
    }

    @Override
    public void onInterrupt() {
        cancelPending();
    }

    @Override
    public void onDestroy() {
        cancelPending();
        if (bridge != null) {
            bridge.stop();
            bridge = null;
        }
        super.onDestroy();
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        int keyCode = event.getKeyCode();
        int action = event.getAction();
        SharedPreferences prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        if (keyCode == KeyEvent.KEYCODE_BUTTON_A && prefs.getBoolean(KEY_A_LONG_PHOTO, true)) {
            return handleLongPressKey(action, event.getRepeatCount(), true);
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_B && prefs.getBoolean(KEY_B_LONG_VIDEO, true)) {
            return handleLongPressKey(action, event.getRepeatCount(), false);
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_X && prefs.getBoolean(KEY_X_PHOTO, false)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                triggerPhoto();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BUTTON_Y && prefs.getBoolean(KEY_Y_VIDEO, false)) {
            if (action == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                triggerVideoToggle();
            }
            return true;
        }
        return false;
    }

    private boolean handleLongPressKey(int action, int repeatCount, boolean isA) {
        if (action == KeyEvent.ACTION_DOWN) {
            if (repeatCount == 0) {
                if (isA) {
                    aDown = true;
                    aLongFired = false;
                    handler.removeCallbacks(aLongTask);
                    handler.postDelayed(aLongTask, LONG_PRESS_MS);
                } else {
                    bDown = true;
                    bLongFired = false;
                    handler.removeCallbacks(bLongTask);
                    handler.postDelayed(bLongTask, LONG_PRESS_MS);
                }
            }
            return true;
        }
        if (action == KeyEvent.ACTION_UP) {
            if (isA) {
                handler.removeCallbacks(aLongTask);
                boolean fired = aLongFired;
                aDown = false;
                aLongFired = false;
                if (!fired) {
                    performFocusedClick();
                }
            } else {
                handler.removeCallbacks(bLongTask);
                boolean fired = bLongFired;
                bDown = false;
                bLongFired = false;
                if (!fired) {
                    performGlobalAction(GLOBAL_ACTION_BACK);
                }
            }
            return true;
        }
        return false;
    }

    private void triggerPhoto() {
        if (bridge == null) {
            return;
        }
        if (RokidCaptureBridge.isLegacyBroadcastFirmware()) {
            bridge.takePhotoBroadcast();
            return;
        }
        if (!bridge.isConnected()) {
            bridge.start();
            handler.postDelayed(() -> {
                if (bridge != null && (!bridge.isConnected() || !bridge.takePhotoNative())) {
                    bridge.takePhotoBroadcast();
                }
            }, 350L);
            return;
        }
        if (!bridge.takePhotoNative()) {
            bridge.takePhotoBroadcast();
        }
    }

    private void triggerVideoToggle() {
        if (bridge == null) {
            return;
        }
        if (RokidCaptureBridge.isLegacyBroadcastFirmware()) {
            bridge.toggleVideoBroadcast();
            return;
        }
        if (!bridge.isConnected()) {
            bridge.start();
            handler.postDelayed(() -> {
                if (bridge != null) {
                    int res = bridge.toggleVideoNative();
                    if (res == 0) {
                        bridge.toggleVideoBroadcast();
                    }
                }
            }, 450L);
            return;
        }
        int res = bridge.toggleVideoNative();
        if (res == 0) {
            bridge.toggleVideoBroadcast();
        }
    }

    private void performFocusedClick() {
        AccessibilityNodeInfo target = findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
        if (target == null) {
            target = findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
        }
        if (target == null) {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) {
                target = findFocusedOrSelected(root);
                if (target != root) {
                    root.recycle();
                }
            }
        }
        if (target == null) {
            return;
        }
        AccessibilityNodeInfo cur = target;
        while (cur != null) {
            if (cur.isClickable() && cur.isEnabled()) {
                cur.performAction(AccessibilityNodeInfo.ACTION_CLICK);
                cur.recycle();
                return;
            }
            AccessibilityNodeInfo parent = cur.getParent();
            cur.recycle();
            cur = parent;
        }
    }

    private AccessibilityNodeInfo findFocusedOrSelected(AccessibilityNodeInfo node) {
        if (node.isFocused() && node.isClickable()) {
            return node;
        }
        int count = node.getChildCount();
        for (int i = 0; i < count; i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) {
                continue;
            }
            AccessibilityNodeInfo found = findFocusedOrSelected(child);
            if (found != null) {
                if (found != child) {
                    child.recycle();
                }
                return found;
            }
            child.recycle();
        }
        if (node.isSelected() && node.isClickable()) {
            return node;
        }
        return null;
    }

    private void cancelPending() {
        handler.removeCallbacks(aLongTask);
        handler.removeCallbacks(bLongTask);
        aDown = false;
        aLongFired = false;
        bDown = false;
        bLongFired = false;
    }
}
