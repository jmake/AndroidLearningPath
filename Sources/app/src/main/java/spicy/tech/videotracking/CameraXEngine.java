package spicy.tech.videotracking;

import android.util.Log;
import android.view.View;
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
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.util.concurrent.Executors;

public class CameraXEngine {

    private static final String TAG = "CameraXEngine";

    public interface CameraEventListener {
        void onRecordingStarted();
        void onRecordingPaused();
        void onRecordingResumed();
        void onRecordingFinalized(String dateFolder, File videoFile);
    }

    private final ComponentActivity activity;
    private ProcessCameraProvider cameraProvider;
    private VideoCapture<Recorder> videoCapture;
    private ImageAnalysis imageAnalysis;
    private Recording activeRecording;

    private boolean isPreviewActive = false;
    private boolean isFrontCamera = true;
    private Quality selectedQuality = Quality.HD;

    public CameraXEngine(ComponentActivity activity) {
        this.activity = activity;
    }

    public boolean isPreviewActive() {
        return isPreviewActive;
    }

    public boolean isFrontCamera() {
        return isFrontCamera;
    }

    public void setFrontCamera(boolean frontCamera) {
        isFrontCamera = frontCamera;
    }

    public Quality getSelectedQuality() {
        return selectedQuality;
    }

    public void setSelectedQuality(Quality quality) {
        this.selectedQuality = quality;
    }

    public boolean isRecording() {
        return activeRecording != null;
    }

    public void openPreview(PreviewView previewView, View previewContainer, PoseLandmarkerHelper poseLandmarkerHelper, Runnable onOpened) {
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
                    if (poseLandmarkerHelper != null && !isRecording()) {
                        poseLandmarkerHelper.detectLiveStreamFrame(imageProxy, isFrontCamera);
                    } else {
                        imageProxy.close();
                    }
                });

                CameraSelector cameraSelector = isFrontCamera ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;
                cameraProvider.unbindAll();
                cameraProvider.bindToLifecycle(activity, cameraSelector, preview, videoCapture, imageAnalysis);

                isPreviewActive = true;
                if (previewContainer != null) previewContainer.setVisibility(View.VISIBLE);
                if (onOpened != null) onOpened.run();

            } catch (Exception e) {
                Log.e(TAG, "Failed to open camera preview", e);
                Toast.makeText(activity, "Camera Preview Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(activity));
    }

    public void rebindCamera(PreviewView previewView, View previewContainer, PoseLandmarkerHelper poseLandmarkerHelper, Runnable onOpened) {
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
            isPreviewActive = false;
            openPreview(previewView, previewContainer, poseLandmarkerHelper, onOpened);
        }
    }

    public void closePreview(View previewContainer) {
        if (previewContainer != null) {
            previewContainer.setVisibility(View.GONE);
        }
        if (activeRecording == null) {
            if (cameraProvider != null) {
                cameraProvider.unbindAll();
            }
            isPreviewActive = false;
        }
    }

    public void startRecording(File videoFile, String dateFolder, CameraEventListener listener) {
        if (videoCapture == null) return;

        try {
            FileOutputOptions fileOutputOptions = new FileOutputOptions.Builder(videoFile).build();
            PendingRecording pendingRecording = videoCapture.getOutput().prepareRecording(activity, fileOutputOptions);

            activeRecording = pendingRecording.start(ContextCompat.getMainExecutor(activity), event -> {
                if (event instanceof VideoRecordEvent.Start) {
                    if (listener != null) listener.onRecordingStarted();
                } else if (event instanceof VideoRecordEvent.Pause) {
                    if (listener != null) listener.onRecordingPaused();
                } else if (event instanceof VideoRecordEvent.Resume) {
                    if (listener != null) listener.onRecordingResumed();
                } else if (event instanceof VideoRecordEvent.Finalize) {
                    VideoRecordEvent.Finalize finalizeEvent = (VideoRecordEvent.Finalize) event;
                    activeRecording = null;
                    if (!finalizeEvent.hasError()) {
                        Toast.makeText(activity, "Video & Subtitles saved to " + dateFolder, Toast.LENGTH_LONG).show();
                        if (videoFile != null) {
                            android.media.MediaScannerConnection.scanFile(activity, new String[]{videoFile.getAbsolutePath()}, null, null);
                        }
                        if (listener != null) listener.onRecordingFinalized(dateFolder, videoFile);
                    } else {
                        Log.e(TAG, "Video recording finalize error: " + finalizeEvent.getError());
                    }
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

    public void onDestroy() {
        if (cameraProvider != null) {
            cameraProvider.unbindAll();
        }
    }
}
