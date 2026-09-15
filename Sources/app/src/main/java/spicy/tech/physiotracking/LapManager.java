package spicy.tech.physiotracking;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.widget.Button;
import java.util.ArrayList;
import java.util.List;
import spicy.tech.polar.PolarLogger;

public class LapManager {
    private static LapManager instance;
    private final List<Long> lapTimestamps = new ArrayList<>();
    private PolarLogger activeLogger;
    private final List<Button> lapButtons = new ArrayList<>();
    private int lapCounter = 0;
    private boolean isConnected = false;
    private final Paint lapPaint;

    private LapManager() {
        lapPaint = new Paint();
        lapPaint.setColor(Color.RED);
        lapPaint.setStrokeWidth(4);
        lapPaint.setStyle(Paint.Style.STROKE);
    }

    public static synchronized LapManager getInstance() {
        if (instance == null) {
            instance = new LapManager();
        }
        return instance;
    }

    public synchronized void setConnected(boolean connected) {
        this.isConnected = connected;
        if (!connected) {
            reset();
        }
        for (Button btn : lapButtons) {
            if (btn != null) {
                btn.post(() -> btn.setEnabled(connected));
            }
        }
    }

    public void setActiveLogger(PolarLogger logger) {
        this.activeLogger = logger;
    }

    public synchronized void reset() {
        lapTimestamps.clear();
        lapCounter = 0;
        for (Button btn : lapButtons) {
            if (btn != null) {
                btn.post(() -> {
                    btn.setText("Mark Lap");
                    btn.setEnabled(isConnected);
                });
            }
        }
    }

    public synchronized void bindButton(Activity activity, int buttonResId) {
        Button btn = activity.findViewById(buttonResId);
        if (btn != null && !lapButtons.contains(btn)) {
            lapButtons.add(btn);
            btn.setText(lapCounter > 0 ? "Lap " + lapCounter : "Mark Lap");
            btn.setEnabled(isConnected);
            btn.setOnClickListener(v -> markLap());
        }
    }

    public synchronized void markLap() {
        if (!isConnected) return;
        
        long currentTimestamp = System.currentTimeMillis();
        lapTimestamps.add(currentTimestamp);
        lapCounter++;
        
        if (activeLogger != null) {
            activeLogger.log("LAP," + currentTimestamp);
        }
        
        for (Button btn : lapButtons) {
            if (btn != null) {
                btn.post(() -> btn.setText("Lap " + lapCounter));
            }
        }
    }

    public synchronized List<Long> getLapTimestamps() {
        return new ArrayList<>(lapTimestamps);
    }

    public synchronized void drawLapMarkers(Canvas canvas, float width, float height, float xMinSec, float xMaxSec) {
        if (lapTimestamps.isEmpty() || canvas == null || width <= 0 || (xMaxSec - xMinSec) <= 0) return;
        
        long now = System.currentTimeMillis();
        float currentSessionElapsedSec = xMaxSec;
        long sessionStartTimeMs = now - (long)(currentSessionElapsedSec * 1000.0f);

        for (Long lapMs : lapTimestamps) {
            float lapSec = (lapMs - sessionStartTimeMs) / 1000.0f;
            if (lapSec >= xMinSec && lapSec <= xMaxSec) {
                float screenX = ((lapSec - xMinSec) / (xMaxSec - xMinSec)) * width;
                canvas.drawLine(screenX, 0, screenX, height, lapPaint);
            }
        }
    }
}
