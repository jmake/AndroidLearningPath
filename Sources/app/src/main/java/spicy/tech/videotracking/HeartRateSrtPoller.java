package spicy.tech.videotracking;

import android.os.Handler;
import android.os.Looper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import spicy.tech.polar.PolarUIController;

public class HeartRateSrtPoller {

    private static final ThreadLocal<SimpleDateFormat> SRT_DATE_FORMAT = ThreadLocal.withInitial(
            () -> new SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
    );

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable srtRunnable;

    public void startPolling(
            PolarUIController polarUIController,
            CameraOverlayUiManager uiManager,
            PoseTelemetrySrtLogger telemetryLogger,
            RunnableCheck isRecordingCheck,
            RunnableCheck isPausedCheck,
            TimeSupplier getRecordingStartMs,
            TimeSupplier getAccumulatedPauseMs) {

        srtRunnable = new Runnable() {
            @Override
            public void run() {
                if (isRecordingCheck.check() && !isPausedCheck.check()) {
                    long currentMs = System.currentTimeMillis();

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

                    if (uiManager != null) {
                        uiManager.setHrText(srtLineText);
                    }

                    if (telemetryLogger != null) {
                        telemetryLogger.writeHrEntry(getRecordingStartMs.get(), getAccumulatedPauseMs.get(), srtLineText);
                    }
                }
                if (isRecordingCheck.check()) {
                    handler.postDelayed(this, 1000);
                }
            }
        };
        handler.post(srtRunnable);
    }

    public void stopPolling() {
        if (handler != null && srtRunnable != null) {
            handler.removeCallbacks(srtRunnable);
        }
    }

    public interface RunnableCheck {
        boolean check();
    }

    public interface TimeSupplier {
        long get();
    }
}
