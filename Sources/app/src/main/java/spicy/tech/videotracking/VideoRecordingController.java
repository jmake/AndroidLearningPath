package spicy.tech.videotracking;

import android.Manifest;
import android.content.pm.PackageManager;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.ComponentActivity;

import androidx.camera.video.Quality;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.util.Locale;

import spicy.tech.R;
import spicy.tech.polar.PolarUIController;

public class VideoRecordingController {

    private static final String TAG = "VideoRecordingCtrl";

    private final ComponentActivity activity;
    private PolarUIController polarUIController;

    private final CameraXEngine cameraEngine;
    private final CameraOverlayUiManager uiManager = new CameraOverlayUiManager();
    private final PoseTelemetrySrtLogger telemetryLogger = new PoseTelemetrySrtLogger();
    private final HeartRateSrtPoller hrPoller = new HeartRateSrtPoller();

    private PoseLandmarkerHelper poseLandmarkerHelper;
    private PoseOverlayView poseOverlayView;
    private PreviewView previewView;
    private View previewContainer;

    private boolean isPaused = false;
    private long recordingStartMs = 0;
    private long accumulatedPauseMs = 0;
    private long pauseStartMs = 0;

    public VideoRecordingController(ComponentActivity activity) {
        this.activity = activity;
        this.cameraEngine = new CameraXEngine(activity);
    }

    public void setPolarUIController(PolarUIController polarUIController) {
        this.polarUIController = polarUIController;
    }

    public void onCreate() {
        previewContainer = activity.findViewById(R.id.camera_preview_container_id);
        previewView = activity.findViewById(R.id.camera_preview_id);
        poseOverlayView = activity.findViewById(R.id.pose_overlay_view_id);

        uiManager.bindViews(activity, new CameraOverlayUiManager.UiActionListener() {
            @Override public void onOpenCameraClicked() { launchCameraWorkflow(); }
            @Override public void onTimerClicked(View anchor) { showSettingsDialog(anchor); }
            @Override public void onQualityClicked(View anchor) { showSettingsDialog(anchor); }
            @Override public void onRecordToggleClicked() { toggleStartStopRecording(); }
            @Override public void onCloseClicked() { closePreview(); }
        });

        poseLandmarkerHelper = new PoseLandmarkerHelper(activity, new PoseLandmarkerHelper.LandmarkerListener() {
            @Override
            public void onError(String error) {
                Log.e(TAG, "MediaPipe Error: " + error);
            }

            @Override
            public void onResults(PoseLandmarkerHelper.ResultBundle resultBundle) {
                activity.runOnUiThread(() -> {
                    if (poseOverlayView != null) {
                        if (cameraEngine.isRecording()) {
                            poseOverlayView.clear();
                        } else {
                            poseOverlayView.setResults(resultBundle.results, resultBundle.inputImageWidth, resultBundle.inputImageHeight);
                        }
                    }
                });
                if (cameraEngine.isRecording() && !isPaused) {
                    telemetryLogger.writePoseEntry(recordingStartMs, accumulatedPauseMs, resultBundle);
                }
            }
        });
    }

    private void showSettingsDialog(View anchor) {
        if (cameraEngine.isRecording()) {
            Toast.makeText(activity, "Cannot change settings during active recording", Toast.LENGTH_SHORT).show();
            return;
        }

        CameraSettingsDialogHelper.showSettingsDialog(
                activity,
                cameraEngine.isFrontCamera(),
                cameraEngine.getSelectedQuality(),
                null,
                new CameraSettingsDialogHelper.Listener() {
                    @Override
                    public void onCameraToggled(boolean newIsFront) {
                        cameraEngine.setFrontCamera(newIsFront);
                        cameraEngine.rebindCamera(previewView, previewContainer, poseLandmarkerHelper, null);
                    }

                    @Override
                    public void onQualityChanged(Quality newQuality, String label) {
                        cameraEngine.setSelectedQuality(newQuality);
                        uiManager.setQualityLabel(label);
                        cameraEngine.rebindCamera(previewView, previewContainer, poseLandmarkerHelper, null);
                    }
                }
        );
    }

    private void launchCameraWorkflow() {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(activity, new String[]{Manifest.permission.CAMERA}, 300);
            return;
        }

        if (previewContainer != null && previewContainer.getVisibility() == View.GONE) {
            if (!cameraEngine.isPreviewActive()) {
                cameraEngine.openPreview(previewView, previewContainer, poseLandmarkerHelper, () -> uiManager.updateUiState(false));
            } else {
                previewContainer.setVisibility(View.VISIBLE);
                uiManager.updateUiState(cameraEngine.isRecording());
            }
        } else {
            closePreview();
        }
    }

    public void closePreview() {
        cameraEngine.closePreview(previewContainer);
        if (!cameraEngine.isRecording()) {
            isPaused = false;
        }
        uiManager.updateUiState(cameraEngine.isRecording());
    }

    private void toggleStartStopRecording() {
        if (!cameraEngine.isRecording()) {
            startRecording();
        } else {
            cameraEngine.stopRecording();
        }
    }

    public void startRecording() {
        if (!cameraEngine.isPreviewActive()) {
            cameraEngine.openPreview(previewView, previewContainer, poseLandmarkerHelper, null);
        }

        try {
            long ts = System.currentTimeMillis();
            File rootDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS);
            String dateFolder = new java.text.SimpleDateFormat("yyyyMMMdd-HHmm", Locale.US).format(new java.util.Date(ts));
            File dir = new File(rootDir, dateFolder);
            if (!dir.exists()) dir.mkdirs();

            File videoFile = new File(dir, "SessionVideo_" + ts + ".mp4");
            File srtFile = new File(dir, "SessionVideo_" + ts + ".srt");
            File poseSrtFile = new File(dir, "SessionVideo_" + ts + "_POSE.srt");

            telemetryLogger.startSession(srtFile, poseSrtFile);
            recordingStartMs = System.currentTimeMillis();
            accumulatedPauseMs = 0;
            pauseStartMs = 0;

            cameraEngine.startRecording(videoFile, dateFolder, new CameraXEngine.CameraEventListener() {
                @Override
                public void onRecordingStarted() {
                    activity.runOnUiThread(() -> {
                        if (poseOverlayView != null) {
                            poseOverlayView.clear();
                        }
                    });
                    uiManager.startTimerLoop(() -> cameraEngine.isRecording(), () -> isPaused, () -> recordingStartMs, () -> accumulatedPauseMs, () -> pauseStartMs);
                    hrPoller.startPolling(polarUIController, uiManager, telemetryLogger, () -> cameraEngine.isRecording(), () -> isPaused, () -> recordingStartMs, () -> accumulatedPauseMs);
                    uiManager.updateUiState(true);
                }

                @Override
                public void onRecordingPaused() {
                    isPaused = true;
                    pauseStartMs = System.currentTimeMillis();
                    uiManager.updateUiState(true);
                }

                @Override
                public void onRecordingResumed() {
                    if (isPaused) {
                        accumulatedPauseMs += (System.currentTimeMillis() - pauseStartMs);
                        isPaused = false;
                    }
                    uiManager.updateUiState(true);
                }

                @Override
                public void onRecordingFinalized(String dateFolder, File videoFile) {
                    hrPoller.stopPolling();
                    telemetryLogger.stopAndClose(activity);
                    uiManager.stopTimerLoop();
                    isPaused = false;
                    uiManager.updateUiState(false);

                    if (videoFile != null && videoFile.exists()) {
                        activity.runOnUiThread(() -> {
                            new androidx.appcompat.app.AlertDialog.Builder(activity)
                                .setTitle("Render Skeleton Video")
                                .setMessage("Do you want to process and generate the skeleton video?")
                                .setPositiveButton("Yes", (dialog, which) -> {
                                    OfflineVideoPoseProcessor processor = new OfflineVideoPoseProcessor(activity);
                                    showTopToast("Rendering skeleton video in background...", Toast.LENGTH_SHORT);
                                    processor.processVideoFileAsync(videoFile, new OfflineVideoPoseProcessor.ProcessProgressListener() {
                                        @Override
                                        public void onProgress(int percent) {
                                            if (percent % 25 == 0 && percent > 0) {
                                                showTopToast("Skeleton Video Progress: " + percent + "%", Toast.LENGTH_SHORT);
                                            }
                                        }

                                        @Override
                                        public void onError(String error) {
                                            showTopToast("Skeleton Encoding Error: " + error, Toast.LENGTH_LONG);
                                        }

                                        @Override
                                        public void onCompleted(File skeletonVideoFile) {
                                            showTopToast("Skeleton Video Saved: " + skeletonVideoFile.getName(), Toast.LENGTH_LONG);
                                        }
                                    });
                                })
                                .setNegativeButton("No", (dialog, which) -> dialog.dismiss())
                                .setCancelable(false)
                                .show();
                        });
                    }
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Failed to start recording", e);
            showTopToast("Start Recording Error: " + e.getMessage(), Toast.LENGTH_SHORT);
        }
    }

    private void showTopToast(String msg, int duration) {
        Toast toast = Toast.makeText(activity, msg, duration);
        toast.setGravity(android.view.Gravity.TOP, 0, 150);
        toast.show();
    }

    public void onDestroy() {
        hrPoller.stopPolling();
        telemetryLogger.stopAndClose(activity);
        uiManager.stopTimerLoop();
        if (poseLandmarkerHelper != null) {
            poseLandmarkerHelper.close();
            poseLandmarkerHelper = null;
        }
        cameraEngine.onDestroy();
    }
}
