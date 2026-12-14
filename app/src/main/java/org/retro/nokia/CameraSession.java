package org.retro.nokia;

import android.content.Context;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.Camera;
import android.media.CamcorderProfile;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Handler;
import java.io.File;
import java.io.IOException;
import java.util.List;

/** A single camera owner. All hardware and file operations, including callbacks,
 * run on the camera looper. A released owner never acquires the camera again. */
@SuppressWarnings("deprecation")
final class CameraSession {
    enum State { OPENING, STANDBY, READY, BUSY, RECORDING, PAUSED }
    interface Listener {
        void changed(CameraSession owner, State state, String message);
    }

    private final Context context;
    private final CameraFiles files;
    private final Handler worker;
    private final Listener listener;
    private final boolean video;
    private Camera camera;
    private CamcorderProfile profile;
    private MediaRecorder recorder;
    private File pending;
    private boolean started, paused, shooting;
    private volatile boolean closed;
    private int rotation;
    int width, height, maxZoom;
    private final Runnable timeout = () -> fail("Image not saved");

    CameraSession(Context context, Handler worker, boolean video, Listener listener) {
        this.context = context;
        this.worker = worker;
        this.video = video;
        this.listener = listener;
        files = new CameraFiles(context.getFilesDir());
    }

    void open(SurfaceTexture surface, int display) {
        if (closed) return;
        try {
            Camera.CameraInfo info = new Camera.CameraInfo();
            int count = Camera.getNumberOfCameras();
            if (count < 1) { fail("No camera available"); return; }
            int id = 0;
            for (int i = 0; i < count; i++) {
                Camera.getCameraInfo(i, info);
                if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { id = i; break; }
            }
            Camera.getCameraInfo(id, info);
            boolean front = info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT;
            rotation = CameraGeometry.rotation(info.orientation, display, front);
            camera = Camera.open(id);
            camera.setErrorCallback((error, source) -> {
                if (source == camera) fail("Camera unavailable");
            });
            camera.setDisplayOrientation(front ? (360 - rotation) % 360 : rotation);

            Camera.Parameters params = camera.getParameters();
            int w, h;
            long limit = 1920 * 1080;
            if (video) {
                profile = profile(id);
                if (profile == null) { fail("Video unavailable"); return; }
                w = profile.videoFrameWidth;
                h = profile.videoFrameHeight;
                Camera.Size preferred = params.getPreferredPreviewSizeForVideo();
                if (preferred != null) limit = (long) preferred.width * preferred.height;
                params.setRecordingHint(true);
            } else {
                Camera.Size size = bestSize(params.getSupportedPictureSizes(), 1280, 960, 8_000_000);
                params.setPictureFormat(ImageFormat.JPEG);
                params.setPictureSize(size.width, size.height);
                params.setRotation(rotation);
                w = size.width;
                h = size.height;
            }
            Camera.Size preview = bestSize(params.getSupportedPreviewSizes(), w, h, limit);
            params.setPreviewSize(preview.width, preview.height);
            String focus = video ? Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO
                                 : Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE;
            List<String> modes = params.getSupportedFocusModes();
            if (modes != null && modes.contains(focus)) params.setFocusMode(focus);
            camera.setParameters(params);
            maxZoom = params.isZoomSupported() ? params.getMaxZoom() : 0;
            width = rotation % 180 == 0 ? preview.width : preview.height;
            height = rotation % 180 == 0 ? preview.height : preview.width;
            camera.setPreviewTexture(surface);
            camera.startPreview();
            listener.changed(this, State.READY, "");
        } catch (IOException | RuntimeException error) {
            fail("Camera unavailable");
        }
    }

    private static CamcorderProfile profile(int id) {
        for (int quality : new int[]{CamcorderProfile.QUALITY_480P, CamcorderProfile.QUALITY_720P,
                CamcorderProfile.QUALITY_CIF, CamcorderProfile.QUALITY_LOW, CamcorderProfile.QUALITY_HIGH}) {
            if (CamcorderProfile.hasProfile(id, quality)) return CamcorderProfile.get(id, quality);
        }
        return null;
    }

    private static Camera.Size bestSize(List<Camera.Size> sizes, int w, int h, long limit) {
        Camera.Size best = null;
        double score = Double.MAX_VALUE;
        for (Camera.Size s : sizes) {
            double candidate = CameraGeometry.score(s.width, s.height, w, h, limit);
            if (candidate < score) { best = s; score = candidate; }
        }
        if (best == null) throw new IllegalStateException("No supported sizes");
        return best;
    }

    void zoom(int value) {
        if (closed || camera == null || recorder != null || shooting) return;
        try {
            Camera.Parameters p = camera.getParameters();
            p.setZoom(value);
            camera.setParameters(p);
        } catch (RuntimeException error) {
            listener.changed(this, State.READY, "Zoom unavailable");
        }
    }

    void photo(int quality) {
        if (closed || camera == null || shooting) return;
        try {
            Camera.Parameters p = camera.getParameters();
            p.setJpegQuality(new int[]{65, 85, 95}[quality]);
            camera.setParameters(p);
            shooting = true;
            camera.takePicture(null, null, (data, source) -> {
                if (camera != source || !shooting) return;
                shooting = false;
                worker.removeCallbacks(timeout);
                String message;
                try {
                    files.photo(data);
                    message = "Image saved";
                } catch (IOException | RuntimeException error) {
                    message = "Image not saved";
                }
                try {
                    camera.startPreview();
                    listener.changed(this, State.READY, message);
                } catch (RuntimeException error) { fail(message); }
            });
            worker.postDelayed(timeout, 12000);
        } catch (RuntimeException error) { fail("Image not saved"); }
    }

    void record(boolean sound, int quality) {
        if (closed || camera == null || recorder != null) return;
        try {
            pending = files.stage();
            recorder = Build.VERSION.SDK_INT >= 31 ? new MediaRecorder(context) : new MediaRecorder();
            camera.unlock();
            recorder.setCamera(camera);
            if (sound) recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setVideoSource(MediaRecorder.VideoSource.CAMERA);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setVideoSize(profile.videoFrameWidth, profile.videoFrameHeight);
            recorder.setVideoFrameRate(profile.videoFrameRate);
            recorder.setVideoEncodingBitRate(profile.videoBitRate * (quality + 2) / 4);
            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
            if (sound) {
                recorder.setAudioChannels(1);
                recorder.setAudioSamplingRate(44100);
                recorder.setAudioEncodingBitRate(96000);
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            }
            recorder.setOrientationHint(rotation);
            recorder.setOutputFile(pending);
            recorder.setOnErrorListener((r, what, extra) -> {
                if (r == recorder) fail("Clip not saved");
            });
            recorder.setOnInfoListener((r, what, extra) -> {
                if (r == recorder && (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_FILESIZE_REACHED
                        || what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED)) stop();
            });
            recorder.prepare();
            if (closed) { release(false); return; }
            recorder.start();
            started = true;
            listener.changed(this, State.RECORDING, "");
        } catch (IOException | RuntimeException error) { fail("Cannot record video"); }
    }

    void pauseOrResume() {
        if (!started) return;
        try {
            if (paused) recorder.resume();
            else recorder.pause();
            paused = !paused;
            listener.changed(this, paused ? State.PAUSED : State.RECORDING, "");
        } catch (RuntimeException error) { stop(); }
    }

    void stop() {
        if (!started) return;
        boolean saved = release(true);
        // Recreate the preview after handing the unlocked camera back from MediaRecorder.
        listener.changed(this, State.OPENING, saved ? "Video saved" : "Clip not saved");
    }

    private void fail(String message) {
        release(false);
        listener.changed(this, State.STANDBY, message);
    }

    void close() {
        closed = true;
        worker.post(() -> release(true));
    }

    private static boolean hasVideo(File file) throws IOException {
        MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(file.getAbsolutePath());
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                String type = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME);
                if (type != null && type.startsWith("video/")) {
                    extractor.selectTrack(i);
                    return extractor.getSampleTime() >= 0;
                }
            }
            return false;
        } finally {
            extractor.release();
        }
    }

    private boolean release(boolean save) {
        worker.removeCallbacks(timeout);
        shooting = false;
        boolean complete = false;
        if (recorder != null) {
            if (started) {
                try { recorder.stop(); complete = true; }
                catch (RuntimeException ignored) { /* No encoded frames, e.g. immediate Stop. */ }
            }
            try { recorder.release(); } catch (RuntimeException ignored) { }
            recorder = null;
            started = false;
        }
        if (camera != null) {
            try { camera.stopPreview(); } catch (RuntimeException ignored) { }
            try { camera.release(); } catch (RuntimeException ignored) { }
            camera = null;
        }
        if (pending == null) return false;
        try {
            if (save && complete && hasVideo(pending)) {
                files.publish(pending, true);
                return true;
            }
        } catch (IOException | RuntimeException ignored) {
            // An uncommitted file must never be shown in Gallery.
        } finally {
            pending.delete();
            pending = null;
        }
        return false;
    }
}
