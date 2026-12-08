package com.custom.rokidcam;

import org.json.JSONObject;

/**
 * Tracks Rokid Glasses native recording state from MasterAssistService callbacks.
 */
public final class RokidRecordingState {
    public boolean video;
    public boolean audio;
    public boolean known;

    public boolean update(JSONObject message) {
        if (message == null) {
            return false;
        }
        String type = message.optString("type");
        JSONObject data = message.optJSONObject("data");
        if (data == null) {
            return false;
        }
        if ("cmd_notify_scene_status".equals(type)) {
            if (!data.has("videoRecordRunning") || !data.has("audioRecordRunning")) {
                return false;
            }
            video = data.optBoolean("videoRecordRunning");
            audio = data.optBoolean("audioRecordRunning");
            known = true;
            return true;
        }
        boolean isVideo = "result_video_record".equals(type);
        if (!isVideo && !"result_audio_record".equals(type)) {
            return false;
        }
        String status = data.optString("status");
        boolean running;
        if ("start".equals(status)) {
            running = true;
        } else if ("success".equals(status) || "error".equals(status)) {
            running = false;
        } else {
            return false;
        }
        if (isVideo) {
            video = running;
        } else {
            audio = running;
        }
        known = true;
        return true;
    }

    public void reset() {
        video = false;
        audio = false;
        known = false;
    }
}
