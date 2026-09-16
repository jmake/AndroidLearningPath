package spicy.tech.videotracking;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FallbackStrategy;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.PendingRecording;
import androidx.camera.video.Quality;
import androidx.camera.video.QualitySelector;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import spicy.tech.R;
import spicy.tech.polar.PolarUIController;

public class VideoRecordingController {

    private static final String TAG = "VideoRecordingCtrl";
    private static final ThreadLocal<SimpleDateFormat> SRT_DATE_FORMAT = ThreadLocal.withInitial(
            () -> new SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    );

    private final ComponentActivity activity;
    private PolarUIController polarUIController;

    private Quality selectedQuality = Quality.FHD;
    private VideoCapture<Recorder> videoCapture;
    private ImageAnalysis imageAnalysis;
    private PoseOverlayView poseOverlayView;
    private PoseLandmarkerHelper poseLandmarkerHelper;
    private Recording activeRecording;
    private Button openCameraButton;
    private View previewContainer;
    private PreviewView previewView;
    private TextView cameraHrTextView;
    private TextView cameraTimerTextView;
    private TextView cameraQualityTextView;
    private Button cameraRecButton;
    private Button cameraStopButton;
    private Button cameraCloseButton;
    private ProcessCameraProvider cameraProvider;

    private boolean isPreviewActive = false;
    private boolean isPaused = false;

    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable srtRunnable;
    private Runnable timerRunnable;
    private BufferedWriter srtWriter;
    private ExecutorService srtExecutor;
    private File videoFile;
    private File srtFile;
    private long recordingStartMs = 0;
    private long accumulatedPauseMs = 0;
    private long pauseStartMs = 0;
    private int srtCounter = 1;

    private BufferedWriter poseSrtWriter;
    private File poseSrtFile;
    private int poseSrtCounter = 1;

    public VideoRecordingController(ComponentActivity activity) {
        this.activity = activity;
    }

    public void setPolarUIController(PolarUIController polarUIController) {
        this.polarUIController = polarUIController;
    }

    public void onCreate() {
        openCameraButton = activity.findViewById(R.id.button_polar_2);
        previewContainer = activity.findViewById(R.id.camera_preview_container_id);
        previewView = activity.findViewById(R.id.camera_preview_id);
        poseOverlayView = activity.findViewById(R.id.pose_overlay_view_id);

        cameraHrTextView = activity.findViewById(R.id.camera_hr_text_id);
        cameraTimerTextView = activity.findViewById(R.id.camera_timer_text_id);
        cameraQualityTextView = activity.findViewById(R.id.camera_quality_text_id);
        cameraRecButton = activity.findViewById(R.id.button_camera_rec);
        cameraCloseButton = activity.findViewById(R.id.button_camera_close);

        if (openCameraButton != null) {
            openCameraButton.setText("Camera");
            openCameraButton.setOnClickListener(v -> launchCameraWorkflow());
        }

        if (cameraTimerTextView != null) {
            cameraTimerTextView.setOnClickListener(v -> showQualityMenu(v));
        }

        if (cameraQualityTextView != null) {
            cameraQualityTextView.setText("FHD");
            cameraQualityTextView.setOnClickListener(v -> showQualityMenu(v));
        }

        if (cameraRecButton != null) {
            cameraRecButton.setOnClickListener(v -> toggleStartStopRecording());
        }

        if (cameraCloseButton != null) {
            cameraCloseButton.setOnClickListener(v -> closePreview());
        }

        spicy.tech.physiotracking.LapManager.getInstance().bindButton(activity, R.id.button_camera_lap);

        poseLandmarkerHelper = new PoseLandmarkerHelper(activity, new PoseLandmarkerHelper.LandmarkerListener() {
            @Override
            public void onError(String error) {
                Log.e(TAG, "MediaPipe Error: " + error);
            }

            @Override
            public void onResults(PoseLandmarkerHelper.ResultBundle resultBundle) {
                activity.runOnUiThread(() -> {
                    if (poseOverlayView != null) {
                        poseOverlayView.setResults(resultBundle.results, resultBundle.inputImageWidth, resultBundle.inputImageHeight);
                    }
                });
                formatAndWritePoseSrtEntry(resultBundle);
            }
        });
    }

    private void showQualityMenu(View anchor) {
        if (activeRecording != null) {
            Toast.makeText(activity, "Cannot change quality during active recording", Toast.LENGTH_SHORT).show();
            return;
        }
        PopupMenu popup = new PopupMenu(activity, anchor);
        popup.getMenu().add(0, 1, 0, "SD (480p)");
        popup.getMenu().add(0, 2, 1, "HD (720p)");
        popup.getMenu().add(0, 3, 2, "FHD (1080p)");
        popup.getMenu().add(0, 4, 3, "Highest");

        popup.setOnMenuItemClickListener(item -> {
            String label = "FHD";
            switch (item.getItemId()) {
                case 1: selectedQuality = Quality.SD; label = "SD"; break;
                case 2: selectedQuality = Quality.HD; label = "HD"; break;
                case 3: selectedQuality = Quality.FHD; label = "FHD"; break;
                case 4: selectedQuality = Quality.HIGHEST; label = "Highest"; break;
            }
            if (cameraQualityTextView != null) {
                cameraQualityTextView.setText(label);
            }
            Toast.makeText(activity, "Video Quality: " + item.getTitle(), Toast.LENGTH_SHORT).show();
            if (cameraProvider != null) {
                cameraProvider.unbindAll();
                isPreviewActive = false;
                openPreview();
            }
            return true;
        });
        popup.show();
    }

    private void launchCameraWorkflow() {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(activity, new String[]{
                    Manifest.permission.CAMERA
            }, 300);
            return;
        }

        if (previewContainer != null && previewContainer.getVisibility() == View.GONE) {
            if (!isPreviewActive) {
                openPreview();
            } else {
                previewContainer.setVisibility(View.VISIBLE);
                updateOverlayUiState();
            }
        } else {
            closePreview();
        }
    }

    public void openPreview() {
        if (isPreviewActive) return;
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(activity);
        cameraProviderFuture.addListener(() -> {
            try {
                cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                if (previewView != null) {
                    preview.setSurfaceProvider(previewView.getSurfaceProvider());
                }

                QualitySelector qualitySelector = QualitySelector.from(
                        selectedQuality,
                        FallbackStrategy.lowerQualityOrHigherThan(selectedQuality)
                );
                Recorder recorder = new Recorder.Builder()
                        .setQualitySelector(qualitySelector)
                        .build();
                videoCapture = new VideoCapture.Builder<>(recorder).build();

                imageAnalysis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
                        .build();

                imageAnalysis.setAnalyzer(Executors.newSingleThreadExecutor(), imageProxy -> {
                    if (poseLandmarkerHelper != null) {
                        poseLandmarkerHelper.detectLiveStreamFrame(imageProxy, false);
                    } else {
                        imageProxy.close();
                    }
                });

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(activity, CameraSelector.DEFAULT_BACK_CAMERA, preview, videoCapture, imageAnalysis);

                isPreviewActive = true;
                if (previewContainer != null) previewContainer.setVisibility(View.VISIBLE);
                updateOverlayUiState();

            } catch (Exception e) {
                Log.e(TAG, "Failed to open camera preview", e);
                Toast.makeText(activity, "Camera Preview Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(activity));
    }

    public void closePreview() {
        if (previewContainer != null) {
            previewContainer.setVisibility(View.GONE);
        }
        if (activeRecording == null) {
            if (cameraProvider != null) {
                cameraProvider.unbindAll();
            }
            isPreviewActive = false;
            isPaused = false;
        }
        updateOverlayUiState();
    }

    private void toggleStartStopRecording() {
        if (activeRecording == null) {
            startRecording();
        } else {
            stopRecording();
        }
    }

    public void startRecording() {
        if (!isPreviewActive) {
            openPreview();
        }
        if (videoCapture == null) return;

        try {
            long ts = System.currentTimeMillis();
            File rootDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS);
            String dateFolder = new java.text.SimpleDateFormat("yyyyMMMdd-HHmm", Locale.US).format(new java.util.Date(ts));
            File dir = new File(rootDir, dateFolder);
            if (!dir.exists()) dir.mkdirs();

            videoFile = new File(dir, "SessionVideo_" + ts + ".mp4");
            srtFile = new File(dir, "SessionVideo_" + ts + "_HR.srt");
            poseSrtFile = new File(dir, "SessionVideo_" + ts + "_POSE.srt");

            FileOutputOptions fileOutputOptions = new FileOutputOptions.Builder(videoFile).build();

            PendingRecording pendingRecording = videoCapture.getOutput().prepareRecording(activity, fileOutputOptions);

            initSrtFile();

            activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(activity), event -> {
                if (event instanceof VideoRecordEvent.Start) {
                    recordingStartMs = System.currentTimeMillis();
                    accumulatedPauseMs = 0;
                    isPaused = false;
                    startSrtWriterLoop();
                    startTimerLoop();
                    updateOverlayUiState();
                    Toast.makeText(activity, "Recording Started", Toast.LENGTH_SHORT).show();
                } else if (event instanceof VideoRecordEvent.Finalize) {
                    VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) event;
                    stopSrtWriterLoop();
                    stopTimerLoop();
                    if (!finalizeEvent.hasError()) {
                        Toast.makeText(activity, "Video & Subtitles saved to " + dateFolder, Toast.LENGTH_LONG).show();
                        if (videoFile != null) {
                            android.media.MediaScannerConnection.scanFile(activity, new String[]{videoFile.getAbsolutePath()}, null, null);
                        }
                    } else {
                        Log.e(TAG, "Video recording finalize error: " + finalizeEvent.getError());
                    }
                    resetRecordingState();
                }
            });

        } catch (Exception e) {
            Log.e(TAG, "Failed to start recording", e);
            Toast.makeText(activity, "Start Recording Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    public void stopRecording() {
        if (activeRecording != null) {
            activeRecording.stop();
            activeRecording = null;
        }
    }

    private void resetRecordingState() {
        activeRecording = null;
        isPaused = false;
        updateOverlayUiState();
    }

    private void updateOverlayUiState() {
        if (cameraRecButton == null) return;

        if (activeRecording == null) {
            cameraRecButton.setText("Record");
            cameraRecButton.setBackgroundTintList(null);
            if (cameraTimerTextView != null) cameraTimerTextView.setText("00:00");
            if (openCameraButton != null) openCameraButton.setText("Camera");
        } else {
            cameraRecButton.setText("STOP");
            cameraRecButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.RED));
        }
    }

    private void initSrtFile() {
        try {
            srtExecutor = Executors.newSingleThreadExecutor();
            if (srtFile != null) {
                srtWriter = new BufferedWriter(new FileWriter(srtFile, false));
                srtCounter = 1;
            }
            if (poseSrtFile != null) {
                poseSrtWriter = new BufferedWriter(new FileWriter(poseSrtFile, false));
                poseSrtCounter = 1;
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to init SRT files", e);
        }
    }

    private void formatAndWritePoseSrtEntry(PoseLandmarkerHelper.ResultBundle bundle) {
        if (activeRecording == null || poseSrtWriter == null || isPaused || bundle == null || bundle.results == null) return;
        List<List<NormalizedLandmark>> allLandmarks = bundle.results.landmarks();
        if (allLandmarks == null || allLandmarks.isEmpty()) return;

        List<NormalizedLandmark> landmarks = allLandmarks.get(0);
        if (landmarks == null || landmarks.size() < 33) return;

        long currentMs = System.currentTimeMillis();
        long durationMs = (currentMs - recordingStartMs) - accumulatedPauseMs;
        long startSec = durationMs / 1000;
        long endSec = startSec + 1;

        String startTimeStr = formatSrtTime(startSec * 1000);
        String endTimeStr = formatSrtTime(endSec * 1000);

        NormalizedLandmark lHip = landmarks.get(23);
        NormalizedLandmark rHip = landmarks.get(24);
        NormalizedLandmark lKnee = landmarks.get(25);
        NormalizedLandmark rKnee = landmarks.get(26);

        String poseStr = String.format(Locale.US, "POSE: L_HIP(%.2f,%.2f) R_HIP(%.2f,%.2f) L_KNEE(%.2f,%.2f) R_KNEE(%.2f,%.2f) | TS: %d",
                lHip.x(), lHip.y(), rHip.x(), rHip.y(), lKnee.x(), lKnee.y(), rKnee.x(), rKnee.y(), currentMs);

        final int counter = poseSrtCounter++;
        final String timeRange = startTimeStr + " --> " + endTimeStr;
        final BufferedWriter writer = poseSrtWriter;

        if (srtExecutor != null && !srtExecutor.isShutdown()) {
            srtExecutor.submit(() -> {
                try {
                    if (writer != null) {
                        writer.write(String.valueOf(counter));
                        writer.newLine();
                        writer.write(timeRange);
                        writer.newLine();
                        writer.write("<font size=\"1\">" + poseStr + "</font>");
                        writer.newLine();
                        writer.newLine();
                        writer.flush();
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to write Pose SRT entry", e);
                }
            });
        }
    }

    private void startTimerLoop() {
        timerRunnable = new Runnable() {
            @Override
            public void run() {
                if (activeRecording != null) {
                    long currentMs = System.currentTimeMillis();
                    long durationMs;
                    if (isPaused) {
                        durationMs = (pauseStartMs - recordingStartMs) - accumulatedPauseMs;
                    } else {
                        durationMs = (currentMs - recordingStartMs) - accumulatedPauseMs;
                    }
                    long sec = Math.max(0, durationMs / 1000);
                    long min = sec / 60;
                    long remSec = sec % 60;
                    String timeStr = String.format(Locale.US, "%02d:%02d", min, remSec);

                    String timerText = (isPaused ? "PAUSED " : "REC ") + timeStr;
                    if (cameraTimerTextView != null) {
                        cameraTimerTextView.setText(timerText);
                    }
                    if (openCameraButton != null) {
                        openCameraButton.setText(timerText);
                    }
                    handler.postDelayed(this, 1000);
                }
            }
        };
        handler.post(timerRunnable);
    }

    private void stopTimerLoop() {
        if (handler != null && timerRunnable != null) {
            handler.removeCallbacks(timerRunnable);
        }
    }

    private void startSrtWriterLoop() {
        srtRunnable = new Runnable() {
            @Override
            public void run() {
                if (activeRecording != null && srtWriter != null && !isPaused) {
                    long currentMs = System.currentTimeMillis();
                    long durationMs = (currentMs - recordingStartMs) - accumulatedPauseMs;
                    long startSec = durationMs / 1000;
                    long endSec = startSec + 1;

                    String startTimeStr = formatSrtTime(startSec * 1000);
                    String endTimeStr = formatSrtTime(endSec * 1000);

                    String hrText = "-- BPM";
                    if (polarUIController != null && polarUIController.getConnection() != null) {
                        spicy.tech.polar.PolarManager pm = polarUIController.getConnection().getPolarManager();
                        if (pm != null && pm.dataRouter != null && pm.dataRouter.hrBuffer != null) {
                            float latestTime = pm.dataRouter.hrBuffer.getLatestTime();
                            if (latestTime > 0f) {
                                float lastHr = pm.dataRouter.hrBuffer.getValueAtTime(latestTime);
                                if (lastHr > 0) {
                                    hrText = String.format(Locale.US, "%d BPM", (int) lastHr);
                                }
                            }
                        }
                    }

                    SimpleDateFormat sdf = SRT_DATE_FORMAT.get();
                    String formattedTime = (sdf != null) ? sdf.format(new Date(currentMs)) : "";
                    String srtLineText = String.format(Locale.US, "HR: %s | TS: %d (%s)", hrText, currentMs, formattedTime);

                    if (cameraHrTextView != null) {
                        cameraHrTextView.setText(srtLineText);
                    }

                    final int currentCounter = srtCounter++;
                    final String timeRangeStr = startTimeStr + " --> " + endTimeStr;
                    final String lineToWrite = srtLineText;
                    final BufferedWriter writerRef = srtWriter;

                    if (srtExecutor != null && !srtExecutor.isShutdown()) {
                        srtExecutor.submit(() -> {
                            try {
                                if (writerRef != null) {
                                    writerRef.write(String.valueOf(currentCounter));
                                    writerRef.newLine();
                                    writerRef.write(timeRangeStr);
                                    writerRef.newLine();
                                    writerRef.write("<font size=\"1\">" + lineToWrite + "</font>");
                                    writerRef.newLine();
                                    writerRef.newLine();
                                    writerRef.flush();
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Failed to write SRT entry", e);
                            }
                        });
                    }
                }
                if (activeRecording != null) {
                    handler.postDelayed(this, 1000);
                }
            }
        };
        handler.post(srtRunnable);
    }

    private void stopSrtWriterLoop() {
        if (handler != null && srtRunnable != null) {
            handler.removeCallbacks(srtRunnable);
        }
        if (srtExecutor != null && !srtExecutor.isShutdown()) {
            final BufferedWriter writerRef = srtWriter;
            final BufferedWriter poseWriterRef = poseSrtWriter;
            final File fileRef = srtFile;
            final File poseFileRef = poseSrtFile;
            srtExecutor.submit(() -> {
                try {
                    if (writerRef != null) {
                        writerRef.flush();
                        writerRef.close();
                    }
                    if (poseWriterRef != null) {
                        poseWriterRef.flush();
                        poseWriterRef.close();
                    }
                    if (fileRef != null) {
                        android.media.MediaScannerConnection.scanFile(activity, new String[]{fileRef.getAbsolutePath()}, null, null);
                    }
                    if (poseFileRef != null) {
                        android.media.MediaScannerConnection.scanFile(activity, new String[]{poseFileRef.getAbsolutePath()}, null, null);
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to close SRT writers", e);
                }
            });
            srtExecutor.shutdown();
            srtExecutor = null;
            srtWriter = null;
            poseSrtWriter = null;
        }
    }

    private String formatSrtTime(long ms) {
        long seconds = ms / 1000;
        long millis = ms % 1000;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, secs, millis);
    }

    public void onDestroy() {
        stopSrtWriterLoop();
        if (poseLandmarkerHelper != null) {
            poseLandmarkerHelper.close();
            poseLandmarkerHelper = null;
        }
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
    }
}
