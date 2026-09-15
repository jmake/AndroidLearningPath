package spicy.tech.videotracking;

import android.Manifest;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.video.MediaStoreOutputOptions;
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
    private Button recordButton;
    private PreviewView previewView;

    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable srtRunnable;
    private BufferedWriter srtWriter;
    private File srtFile;
    private long recordingStartMs = 0;
    private int srtCounter = 1;

    public VideoRecordingController(ComponentActivity activity) {
        this.activity = activity;
    }

    public void setPolarUIController(PolarUIController polarUIController) {
        this.polarUIController = polarUIController;
    }

    public void onCreate() {
        recordButton = activity.findViewById(R.id.button_polar_2);
        previewView = activity.findViewById(R.id.camera_preview_id);

        if (recordButton != null) {
            recordButton.setText("REC Video");
            recordButton.setOnClickListener(v -> toggleRecording());
        }
    }

    private void toggleRecording() {
        if (activeRecording != null) {
            stopRecording();
        } else {
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(activity, new String[]{
                        Manifest.permission.CAMERA,
                        Manifest.permission.RECORD_AUDIO
                }, 300);
            } else {
                startRecording();
            }
        }
    }

    public void startRecording() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = ProcessCameraProvider.getInstance(activity);
        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();

                Preview preview = new Preview.Builder().build();
                if (previewView != null) {
                    preview.setSurfaceProvider(previewView.getSurfaceProvider());
                }

                Recorder recorder = new Recorder.Builder().build();
                videoCapture = new VideoCapture.Builder<>(recorder).build();

                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(activity, CameraSelector.DEFAULT_BACK_CAMERA, preview, videoCapture);

                long ts = System.currentTimeMillis();
                String videoName = "SessionVideo_" + ts;

                ContentValues contentValues = new ContentValues();
                contentValues.put(MediaStore.MediaColumns.DISPLAY_NAME, videoName);
                contentValues.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
                contentValues.put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/SpicyFit");

                MediaStoreOutputOptions options = new MediaStoreOutputOptions.Builder(
                        activity.getContentResolver(),
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
                        .setContentValues(contentValues)
                        .build();

                PendingRecording pendingRecording = videoCapture.getOutput().prepareRecording(activity, options);
                if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                    pendingRecording.withAudioEnabled();
                }

                initSrtFile(ts);

                activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(activity), event -> {
                    if (event instanceof VideoRecordEvent.Start) {
                        recordingStartMs = System.currentTimeMillis();
                        if (recordButton != null) {
                            recordButton.setText("STOP REC");
                            recordButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.RED));
                        }
                        startSrtWriterLoop();
                        Toast.makeText(activity, "Recording Started", Toast.LENGTH_SHORT).show();
                    } else if (event instanceof VideoRecordEvent.Finalize) {
                        VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) event;
                        stopSrtWriterLoop();
                        if (!finalizeEvent.hasError()) {
                            Toast.makeText(activity, "Video & HR subtitle saved", Toast.LENGTH_SHORT).show();
                        } else {
                            Log.e(TAG, "Video recording error: " + finalizeEvent.getError());
                        }
                        resetUiState();
                    }
                });

            } catch (Exception e) {
                Log.e(TAG, "Failed to start camera recording", e);
                Toast.makeText(activity, "Camera error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(activity));
    }

    public void stopRecording() {
        if (activeRecording != null) {
            activeRecording.stop();
            activeRecording = null;
        }
    }

    private void resetUiState() {
        activeRecording = null;
        if (recordButton != null) {
            recordButton.setText("REC Video");
            recordButton.setBackgroundTintList(null);
        }
    }

    private void initSrtFile(long ts) {
        try {
            File rootDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS);
            String dateFolder = new java.text.SimpleDateFormat("yyyyMMMdd-HHmm", Locale.US).format(new java.util.Date());
            File dir = new File(rootDir, dateFolder);
            if (!dir.exists()) dir.mkdirs();

            srtFile = new File(dir, "SessionVideo_" + ts + ".srt");
            srtWriter = new BufferedWriter(new FileWriter(srtFile, false));
            srtCounter = 1;
            Log.d(TAG, "Opened SRT file: " + srtFile.getAbsolutePath());
        } catch (Exception e) {
            Log.e(TAG, "Failed to init SRT file", e);
        }
    }

    private void startSrtWriterLoop() {
        srtRunnable = new Runnable() {
            @Override
            public void run() {
                if (activeRecording != null && srtWriter != null) {
                    long elapsedMs = System.currentTimeMillis() - recordingStartMs;
                    long startSec = elapsedMs / 1000;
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
