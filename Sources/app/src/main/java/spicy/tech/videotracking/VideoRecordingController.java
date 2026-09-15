package spicy.tech.videotracking;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.FileOutputOptions;
import androidx.camera.video.PendingRecording;
import androidx.camera.video.Recorder;
import androidx.camera.video.Recording;
import androidx.camera.video.VideoCapture;
import androidx.camera.video.VideoRecordEvent;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.Locale;

import spicy.tech.R;
import spicy.tech.polar.PolarUIController;

public class VideoRecordingController {
    private static final String TAG = "VideoRecordingController";
    private final ComponentActivity activity;
    private PolarUIController polarUIController;

    private VideoCapture<Recorder> videoCapture;
    private Recording activeRecording;
    private Button openCameraButton;
    private View previewContainer;
    private PreviewView previewView;
    private TextView cameraHrTextView;
    private TextView cameraTimerTextView;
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
    private File videoFile;
    private File srtFile;
    private long recordingStartMs = 0;
    private long accumulatedPauseMs = 0;
    private long pauseStartMs = 0;
    private int srtCounter = 1;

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

        cameraHrTextView = activity.findViewById(R.id.camera_hr_text_id);
        cameraTimerTextView = activity.findViewById(R.id.camera_timer_text_id);
        cameraRecButton = activity.findViewById(R.id.button_camera_rec);
        cameraStopButton = activity.findViewById(R.id.button_camera_stop);
        cameraCloseButton = activity.findViewById(R.id.button_camera_close);

        if (openCameraButton != null) {
            openCameraButton.setText("Camera");
            openCameraButton.setOnClickListener(v -> launchCameraWorkflow());
        }

        if (cameraRecButton != null) {
            cameraRecButton.setOnClickListener(v -> toggleRecPauseResume());
        }

        if (cameraStopButton != null) {
            cameraStopButton.setOnClickListener(v -> stopRecording());
        }

        if (cameraCloseButton != null) {
            cameraCloseButton.setOnClickListener(v -> closePreview());
        }
    }

    private void launchCameraWorkflow() {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(activity, new String[]{
                    Manifest.permission.CAMERA,
                    Manifest.permission.RECORD_AUDIO
            }, 300);
            return;
        }

        if (!isPreviewActive) {
            openPreview();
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

                Recorder recorder = new Recorder.Builder().build();
                videoCapture = new VideoCapture.Builder<>(recorder).build();

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(activity, CameraSelector.DEFAULT_BACK_CAMERA, preview, videoCapture);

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
        if (activeRecording != null) {
            stopRecording();
        }
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
        isPreviewActive = false;
        isPaused = false;
        if (previewContainer != null) previewContainer.setVisibility(View.GONE);
        updateOverlayUiState();
    }

    private void toggleRecPauseResume() {
        if (activeRecording == null) {
            startRecording();
        } else if (!isPaused) {
            activeRecording.pause();
            isPaused = true;
            pauseStartMs = System.currentTimeMillis();
            updateOverlayUiState();
        } else {
            activeRecording.resume();
            isPaused = false;
            accumulatedPauseMs += (System.currentTimeMillis() - pauseStartMs);
            updateOverlayUiState();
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
            srtFile = new File(dir, "SessionVideo_" + ts + ".srt");

            FileOutputOptions fileOutputOptions = new FileOutputOptions.Builder(videoFile).build();

            PendingRecording pendingRecording = videoCapture.getOutput().prepareRecording(activity, fileOutputOptions);
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                pendingRecording.withAudioEnabled();
            }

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
            cameraRecButton.setText("REC");
            cameraRecButton.setBackgroundTintList(null);
            if (cameraTimerTextView != null) cameraTimerTextView.setText("00:00");
        } else if (!isPaused) {
            cameraRecButton.setText("PAUSE");
            cameraRecButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.RED));
        } else {
            cameraRecButton.setText("RESUME");
            cameraRecButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.YELLOW));
        }
    }

    private void initSrtFile() {
        try {
            if (srtFile != null) {
                srtWriter = new BufferedWriter(new FileWriter(srtFile, false));
                srtCounter = 1;
                Log.d(TAG, "Opened co-located SRT file: " + srtFile.getAbsolutePath());
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to init SRT file", e);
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

                    if (cameraTimerTextView != null) {
                        cameraTimerTextView.setText((isPaused ? "PAUSED " : "REC ") + timeStr);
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

                    if (cameraHrTextView != null) {
                        cameraHrTextView.setText("HR: " + hrText);
                    }

                    try {
                        srtWriter.write(String.valueOf(srtCounter++));
                        srtWriter.newLine();
                        srtWriter.write(startTimeStr + " --> " + endTimeStr);
                        srtWriter.newLine();
                        srtWriter.write("HR: " + hrText);
                        srtWriter.newLine();
                        srtWriter.newLine();
                        srtWriter.flush();
                    } catch (Exception e) {
                        Log.e(TAG, "Failed to write SRT entry", e);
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
        if (srtWriter != null) {
            try {
                srtWriter.flush();
                srtWriter.close();
                srtWriter = null;
                if (srtFile != null) {
                    android.media.MediaScannerConnection.scanFile(activity, new String[]{srtFile.getAbsolutePath()}, null, null);
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to close SRT file", e);
            }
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
}
