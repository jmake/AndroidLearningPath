package spicy.tech.videotracking;

import android.graphics.Color;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.ComponentActivity;

import java.util.Locale;

import spicy.tech.R;

public class CameraOverlayUiManager {

    public interface UiActionListener {
        void onOpenCameraClicked();
        void onTimerClicked(View anchor);
        void onQualityClicked(View anchor);
        void onRecordToggleClicked();
        void onCloseClicked();
    }

    private Button openCameraButton;
    private View previewContainer;
    private TextView cameraHrTextView;
    private TextView cameraTimerTextView;
    private TextView cameraQualityTextView;
    private Button cameraRecButton;
    private Button cameraCloseButton;

    private Handler handler = new Handler(Looper.getMainLooper());
    private Runnable timerRunnable;

    public void bindViews(ComponentActivity activity, UiActionListener listener) {
        openCameraButton = activity.findViewById(R.id.button_polar_2);
        previewContainer = activity.findViewById(R.id.camera_preview_container_id);

        cameraHrTextView = activity.findViewById(R.id.camera_hr_text_id);
        cameraTimerTextView = activity.findViewById(R.id.camera_timer_text_id);
        cameraQualityTextView = activity.findViewById(R.id.camera_quality_text_id);
        cameraRecButton = activity.findViewById(R.id.button_camera_rec);
        cameraCloseButton = activity.findViewById(R.id.button_camera_close);

        if (openCameraButton != null) {
            openCameraButton.setText("Camera");
            openCameraButton.setOnClickListener(v -> {
                if (listener != null) listener.onOpenCameraClicked();
            });
        }

        if (cameraTimerTextView != null) {
            cameraTimerTextView.setOnClickListener(v -> {
                if (listener != null) listener.onTimerClicked(v);
            });
        }

        if (cameraQualityTextView != null) {
            cameraQualityTextView.setText("HD");
            cameraQualityTextView.setOnClickListener(v -> {
                if (listener != null) listener.onQualityClicked(v);
            });
        }

        if (cameraRecButton != null) {
            cameraRecButton.setOnClickListener(v -> {
                if (listener != null) listener.onRecordToggleClicked();
            });
        }

        if (cameraCloseButton != null) {
            cameraCloseButton.setOnClickListener(v -> {
                if (listener != null) listener.onCloseClicked();
            });
        }

        spicy.tech.physiotracking.LapManager.getInstance().bindButton(activity, R.id.button_camera_lap);
    }

    public void updateUiState(boolean isRecording) {
        if (cameraRecButton == null) return;

        if (!isRecording) {
            cameraRecButton.setText("Record");
            cameraRecButton.setBackgroundTintList(null);
            if (cameraTimerTextView != null) cameraTimerTextView.setText("00:00");
            if (openCameraButton != null) openCameraButton.setText("Camera");
        } else {
            cameraRecButton.setText("STOP");
            cameraRecButton.setBackgroundTintList(ColorStateList.valueOf(Color.RED));
        }
    }

    public void startTimerLoop(
            RunnableCheck isRecordingCheck,
            RunnableCheck isPausedCheck,
            TimeSupplier getRecordingStartMs,
            TimeSupplier getAccumulatedPauseMs,
            TimeSupplier getPauseStartMs) {

        timerRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRecordingCheck.check()) {
                    long currentMs = System.currentTimeMillis();
                    long durationMs;
                    boolean isPaused = isPausedCheck.check();
                    if (isPaused) {
                        durationMs = (getPauseStartMs.get() - getRecordingStartMs.get()) - getAccumulatedPauseMs.get();
                    } else {
                        durationMs = (currentMs - getRecordingStartMs.get()) - getAccumulatedPauseMs.get();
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

    public void stopTimerLoop() {
        if (handler != null && timerRunnable != null) {
            handler.removeCallbacks(timerRunnable);
        }
    }

    public void setHrText(String text) {
        if (cameraHrTextView != null) {
            cameraHrTextView.setText(text);
        }
    }

    public void setQualityLabel(String label) {
        if (cameraQualityTextView != null) {
            cameraQualityTextView.setText(label);
        }
    }

    public interface RunnableCheck {
        boolean check();
    }

    public interface TimeSupplier {
        long get();
    }
}
