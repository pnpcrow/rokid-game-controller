package com.custom.rokidcam;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Triggers Rokid Glasses native photo capture and video recording toggle.
 * Supports both:
 *  - Firmware >= 1.28: exported MasterAssistService Binder (IAssistServer)
 *  - Firmware < 1.28: assistserver control_scene broadcast (automatic fallback)
 */
public final class RokidCaptureBridge {
    private static final String TAG = "RokidCaptureBridge";

    private static final String ASSIST_PACKAGE = "com.rokid.os.sprite.assistserver";
    private static final String ASSIST_SERVICE = "com.rokid.os.sprite.assist.MasterAssistService";
    private static final String SERVER_INTERFACE = "com.rokid.os.sprite.assist.server.IAssistServer";
    private static final String CLIENT_INTERFACE = "com.rokid.os.sprite.assist.client.IAssistClient";

    private static final String ASSIST_CMD_ACTION = "com.rokid.os.master.assist.server.cmd";
    private static final String EXTRA_CMD_TYPE = "cmd_type";
    private static final String EXTRA_SCENE = "scene";
    private static final String EXTRA_OPEN = "open";
    private static final String CMD_CONTROL_SCENE = "control_scene";
    private static final String SCENE_TAKE_PICTURE = "take_picture";
    private static final String SCENE_VIDEO_RECORD = "video_record";

    private static final String PREFS_NAME = "rokid_capture_fallback";
    private static final String KEY_LEGACY_VIDEO_ON = "legacy_video_on";
    private static final String KEY_LEGACY_VIDEO_TS = "legacy_video_ts";
    private static final long LEGACY_VIDEO_TIMEOUT_MS = 15L * 60L * 1000L;

    private static final Pattern FIRMWARE_VERSION = Pattern.compile("^(\\d+)\\.(\\d+)\\.");

    public interface StateListener {
        void onConnected();
        void onStateUpdated(RokidRecordingState state);
        void onUnavailable();
    }

    private final Context context;
    private final Handler handler;
    private final RokidRecordingState state = new RokidRecordingState();
    private StateListener listener;

    private IBinder server;
    private boolean bound;
    private boolean started;
    private int serverUid = -1;
    private long pendingUntil;

    public RokidCaptureBridge(Context context) {
        this(context, new Handler(Looper.getMainLooper()));
    }

    public RokidCaptureBridge(Context context, Handler handler) {
        this.context = context.getApplicationContext();
        this.handler = handler;
    }

    public void setStateListener(StateListener listener) {
        this.listener = listener;
    }

    public RokidRecordingState getState() {
        return state;
    }

    public boolean isConnected() {
        return server != null;
    }

    public boolean isReady() {
        return server != null && state.known;
    }

    public static boolean isAssistServerInstalled(Context context) {
        try {
            context.getPackageManager().getApplicationInfo(ASSIST_PACKAGE, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /** True on Rokid firmware < 1.28 where broadcast scene commands are accepted. */
    public static boolean isLegacyBroadcastFirmware() {
        String fw = Build.VERSION.INCREMENTAL;
        if (fw == null) {
            return false;
        }
        Matcher m = FIRMWARE_VERSION.matcher(fw);
        if (!m.find()) {
            return false;
        }
        try {
            int major = Integer.parseInt(m.group(1));
            int minor = Integer.parseInt(m.group(2));
            return major < 1 || (major == 1 && minor < 28);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private final Binder callback = new Binder() {
        @Override
        protected boolean onTransact(int code, Parcel data, Parcel reply, int flags)
                throws RemoteException {
            if (code == INTERFACE_TRANSACTION) {
                reply.writeString(CLIENT_INTERFACE);
                return true;
            }
            if (serverUid >= 0 && Binder.getCallingUid() != serverUid) {
                return false;
            }
            data.enforceInterface(CLIENT_INTERFACE);
            if (code == 1) {
                data.readInt();
                reply.writeNoException();
                return true;
            }
            if (code == 2) {
                if (data.readInt() != 0) {
                    data.readLong();   // messageId
                    data.readString(); // packageName
                    data.readString(); // infoType
                    data.readLong();   // time
                    String message = data.readString();
                    if (message != null && message.length() <= 65536) {
                        final IBinder expectedServer = server;
                        handler.post(() -> {
                            if (expectedServer == server) {
                                handleCallbackMessage(message);
                            }
                        });
                    }
                }
                reply.writeNoException();
                reply.writeInt(1);
                return true;
            }
            if (code == 3) {
                data.readString();
                data.readString();
                byte[] bytes = data.createByteArray();
                reply.writeNoException();
                reply.writeByteArray(bytes);
                return true;
            }
            return super.onTransact(code, data, reply, flags);
        }
    };

    private final ServiceConnection connection = new ServiceConnection() {
        @Override
        public void onServiceConnected(ComponentName name, IBinder binder) {
            if (!started) {
                return;
            }
            try {
                if (!SERVER_INTERFACE.equals(binder.getInterfaceDescriptor())) {
                    Log.w(TAG, "Unexpected binder descriptor: " + binder.getInterfaceDescriptor());
                    server = null;
                    notifyUnavailable();
                    return;
                }
                server = binder;
                transact(1, null);
                Log.i(TAG, "Connected to MasterAssistService");
                if (listener != null) {
                    listener.onConnected();
                }
            } catch (RemoteException | RuntimeException e) {
                Log.w(TAG, "Failed to register with MasterAssistService", e);
                server = null;
                notifyUnavailable();
            }
        }

        @Override
        public void onServiceDisconnected(ComponentName name) {
            server = null;
            state.reset();
            pendingUntil = 0L;
        }

        @Override
        public void onBindingDied(ComponentName name) {
            if (started) {
                stop();
                start();
            }
        }

        @Override
        public void onNullBinding(ComponentName name) {
            server = null;
            notifyUnavailable();
        }
    };

    public boolean start() {
        if (bound) {
            return true;
        }
        started = true;
        try {
            serverUid = context.getPackageManager().getApplicationInfo(ASSIST_PACKAGE, 0).uid;
            Intent intent = new Intent().setComponent(new ComponentName(ASSIST_PACKAGE, ASSIST_SERVICE));
            bound = context.bindService(intent, connection, Context.BIND_AUTO_CREATE);
            if (!bound) {
                Log.w(TAG, "bindService returned false for MasterAssistService");
                notifyUnavailable();
            }
            return bound;
        } catch (Exception e) {
            Log.w(TAG, "MasterAssistService unavailable: " + e.getMessage());
            bound = false;
            notifyUnavailable();
            return false;
        }
    }

    public void stop() {
        started = false;
        if (server != null) {
            try {
                transact(2, null);
            } catch (RemoteException | RuntimeException ignored) {
            }
        }
        server = null;
        state.reset();
        pendingUntil = 0L;
        if (bound) {
            try {
                context.unbindService(connection);
            } catch (IllegalArgumentException ignored) {
            }
            bound = false;
        }
    }

    public boolean takePhotoNative() {
        return sendJson("cmd_take_picture", "cameraOpenType", "picture_with_ui");
    }

    public boolean startVideoNative() {
        return sendVideoCommand(true);
    }

    public boolean stopVideoNative() {
        return sendVideoCommand(false);
    }

    /**
     * Toggles video recording using live firmware state.
     * Returns +1 if started, -1 if stopped, 0 if failed or throttled.
     */
    public int toggleVideoNative() {
        if (server == null) {
            return 0;
        }
        if (SystemClock.uptimeMillis() < pendingUntil) {
            return 0;
        }
        boolean start = !state.video;
        if (sendVideoCommand(start)) {
            return start ? 1 : -1;
        }
        return 0;
    }

    public boolean takePhotoBroadcast() {
        return sendLegacyBroadcast(SCENE_TAKE_PICTURE, true);
    }

    /**
     * Toggles video recording via broadcast on firmware < 1.28.
     * Returns +1 if started, -1 if stopped, 0 if failed.
     */
    public int toggleVideoBroadcast() {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        boolean wasRunning = prefs.getBoolean(KEY_LEGACY_VIDEO_ON, false);
        long ts = prefs.getLong(KEY_LEGACY_VIDEO_TS, 0L);
        if (wasRunning && (System.currentTimeMillis() - ts > LEGACY_VIDEO_TIMEOUT_MS)) {
            wasRunning = false;
        }
        boolean start = !wasRunning;
        if (sendLegacyBroadcast(SCENE_VIDEO_RECORD, start)) {
            prefs.edit()
                    .putBoolean(KEY_LEGACY_VIDEO_ON, start)
                    .putLong(KEY_LEGACY_VIDEO_TS, System.currentTimeMillis())
                    .apply();
            return start ? 1 : -1;
        }
        return 0;
    }

    private boolean sendVideoCommand(boolean start) {
        String type = start ? "cmd_start_video_record" : "cmd_stop_video_record";
        if (sendJson(type, "cameraOpenType", "video_with_ui")) {
            pendingUntil = SystemClock.uptimeMillis() + 2500L;
            return true;
        }
        return false;
    }

    private boolean sendJson(String type, String key, String value) {
        if (server == null) {
            return false;
        }
        try {
            JSONObject data = new JSONObject().put(key, value);
            JSONObject payload = new JSONObject().put("type", type).put("data", data);
            transact(3, payload.toString());
            Log.i(TAG, "Sent native command: " + type);
            return true;
        } catch (RemoteException | JSONException | RuntimeException e) {
            Log.w(TAG, "Failed native command: " + type, e);
            return false;
        }
    }

    private boolean sendLegacyBroadcast(String scene, boolean open) {
        Intent intent = new Intent(ASSIST_CMD_ACTION);
        intent.setPackage(ASSIST_PACKAGE);
        intent.putExtra(EXTRA_CMD_TYPE, CMD_CONTROL_SCENE);
        intent.putExtra(EXTRA_SCENE, scene);
        intent.putExtra(EXTRA_OPEN, open ? "true" : "false");
        try {
            context.sendBroadcast(intent);
            Log.i(TAG, "Sent legacy broadcast scene=" + scene + " open=" + open);
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "Failed legacy broadcast scene=" + scene, e);
            return false;
        }
    }

    private void transact(int code, String json) throws RemoteException {
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(SERVER_INTERFACE);
            data.writeString(context.getPackageName());
            if (code == 1) {
                data.writeStrongBinder(callback);
            } else if (code == 3) {
                data.writeString(json);
            }
            if (!server.transact(code, data, reply, 0)) {
                throw new RemoteException("MasterAssistService transaction failed: code=" + code);
            }
            reply.readException();
        } finally {
            data.recycle();
            reply.recycle();
        }
    }

    private void handleCallbackMessage(String message) {
        if (server == null) {
            return;
        }
        try {
            if (state.update(new JSONObject(message))) {
                pendingUntil = 0L;
                Log.i(TAG, "State updated: known=" + state.known
                        + " video=" + state.video + " audio=" + state.audio);
                if (listener != null) {
                    listener.onStateUpdated(state);
                }
            }
        } catch (JSONException ignored) {
        }
    }

    private void notifyUnavailable() {
        if (listener != null) {
            handler.post(() -> {
                if (listener != null) {
                    listener.onUnavailable();
                }
            });
        }
    }
}
