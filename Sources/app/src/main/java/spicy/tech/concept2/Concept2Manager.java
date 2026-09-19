package spicy.tech.concept2;

/*
SEE : app\concept2_manager.md
*/

public class Concept2Manager {
    public final spicy.tech.plotter.DataBuffer timeBuffer = new spicy.tech.plotter.DataBuffer("TIME", 5f, 1800, 0f,
            1000f, android.graphics.Color.BLACK);
    public final spicy.tech.plotter.DataBuffer distanceBuffer = new spicy.tech.plotter.DataBuffer("DIST", 5f, 1800, 0f,
            2000f, android.graphics.Color.BLACK);
    public final spicy.tech.plotter.DataBuffer currentPaceBuffer = new spicy.tech.plotter.DataBuffer("PACE", 5f, 1800,
            0f, 10f, android.graphics.Color.BLUE);
    public final spicy.tech.plotter.DataBuffer strokeCaloriesBuffer = new spicy.tech.plotter.DataBuffer("CALS", 5f,
            1800, 0f, 2000f, android.graphics.Color.RED);
    public final spicy.tech.plotter.DataBuffer powerBuffer = new spicy.tech.plotter.DataBuffer("POWER", 5f,
            1800, 0f, 1000f, android.graphics.Color.rgb(255, 165, 0));
    public final spicy.tech.plotter.DataBuffer forceStreamBuffer = new spicy.tech.plotter.DataBuffer("FORCE", 50f,
            1800, 0f, 300f, android.graphics.Color.MAGENTA);
    public final spicy.tech.plotter.DataBuffer concept2HrBuffer = new spicy.tech.plotter.DataBuffer("C2_HR", 5f,
            1800, 40f, 200f, android.graphics.Color.RED);
    public final spicy.tech.plotter.DataBuffer strokeRateBuffer = new spicy.tech.plotter.DataBuffer("SPM", 5f,
            1800, 0f, 60f, android.graphics.Color.CYAN);
    public final spicy.tech.plotter.DataBuffer strokeStateBuffer = new spicy.tech.plotter.DataBuffer("STATE", 5f,
            1800, 0f, 5f, android.graphics.Color.DKGRAY);

    public Concept2Manager() {
        // NOTE: Telemetry buffers currently auto-scale without explicit min/max limits (setAutoScaleLimits).
        // Without min/max limits, minor data noise or 1-second pace shifts can cause the chart to over-zoom across full screen height.
        timeBuffer.setAutoScale(true);
        distanceBuffer.setAutoScale(true);
        currentPaceBuffer.setAutoScale(true);
        strokeCaloriesBuffer.setAutoScale(true);
        powerBuffer.setAutoScale(true);
        forceStreamBuffer.setAutoScale(true);
        forceStreamBuffer.setAutoScaleLimits(0f, 300f);
        concept2HrBuffer.setAutoScale(true);
        concept2HrBuffer.setAutoScaleLimits(40f, 200f);
        strokeRateBuffer.setAutoScale(true);
        strokeRateBuffer.setAutoScaleLimits(0f, 60f);
        strokeStateBuffer.setAutoScale(true);
        strokeStateBuffer.setAutoScaleLimits(0f, 4f);
    }

    public interface DrawListener {
        void requestDraw();
    }

    private DrawListener drawListener;

    public void setDrawListener(DrawListener listener) {
        this.drawListener = listener;
    }

    public void clearBuffers() {
        timeBuffer.clear();
        distanceBuffer.clear();
        currentPaceBuffer.clear();
        strokeCaloriesBuffer.clear();
        powerBuffer.clear();
        forceStreamBuffer.clear();
        concept2HrBuffer.clear();
        strokeRateBuffer.clear();
        strokeStateBuffer.clear();
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    public enum ActivityState { IDLE, START, ROWING, PAUSE, RESUME }
    private ActivityState currentState = ActivityState.IDLE;
    private double lastDistance = 0;
    private android.content.Context context;

    public void setContext(android.content.Context context) {
        this.context = context;
    }

    public synchronized void addRawData(long timestamp, double timeElapsed, double distance) {
        timeBuffer.addData((float) timeElapsed, (float) timeElapsed);
        distanceBuffer.addData((float) timeElapsed, (float) distance);
        
        checkStateTransition(distance);
        
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    private void checkStateTransition(double currentDistance) {
        double delta = currentDistance - lastDistance;
        lastDistance = currentDistance;

        ActivityState newState = currentState;
        String reason = "";

        if (currentState == ActivityState.IDLE) {
            if (currentDistance > 0 && delta > 0) {
                newState = ActivityState.START;
                reason = "Distance accumulation initiated";
            }
        } else if (currentState == ActivityState.START || currentState == ActivityState.RESUME || currentState == ActivityState.ROWING) {
            if (delta == 0 && currentDistance > 0) {
                newState = ActivityState.PAUSE;
                reason = "Distance stationary";
            } else if (delta > 0) {
                newState = ActivityState.ROWING;
            }
        } else if (currentState == ActivityState.PAUSE) {
            if (delta > 0) {
                newState = ActivityState.RESUME;
                reason = "Distance accumulation resumed";
            }
        }

        if (newState != currentState && newState != ActivityState.ROWING) {
            currentState = newState;
            showPopupNotification(currentState.name(), reason);
        } else {
            currentState = newState;
        }
    }

    private void showPopupNotification(String stateName, String conditionReason) {
        if (context == null) return;
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            android.widget.Toast.makeText(context, "Concept2 State: " + stateName + " (" + conditionReason + ")", android.widget.Toast.LENGTH_SHORT).show();
        });
    }

    public synchronized void addPaceData(double timeElapsed, double pace) {
        double minutes = Math.floor(pace / 60.0);
        double seconds = pace % 60.0;
        double visualPace = minutes + (seconds / 100.0);
        currentPaceBuffer.addData((float) timeElapsed, (float) visualPace);
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    public synchronized void addCaloriesData(double timeElapsed, double calories) {
        strokeCaloriesBuffer.addData((float) timeElapsed, (float) calories);
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    public synchronized void addPowerData(double timeElapsed, double power) {
        powerBuffer.addData((float) timeElapsed, (float) power);
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    public synchronized void addHeartRateData(double timeElapsed, double hr) {
        if (hr > 0 && hr < 255) {
            concept2HrBuffer.addData((float) timeElapsed, (float) hr);
            if (drawListener != null) {
                drawListener.requestDraw();
            }
        }
    }

    public synchronized void addStrokeRateData(double timeElapsed, double spm) {
        strokeRateBuffer.addData((float) timeElapsed, (float) spm);
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    public synchronized void addStrokeStateData(double timeElapsed, int strokeState) {
        strokeStateBuffer.addData((float) timeElapsed, (float) strokeState);
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    public synchronized void addForceCurveStream(double timeElapsed, double driveTime, java.util.List<Integer> forcePoints) {
        ForceCurveStreamProcessor.processAndBuffer(forceStreamBuffer, timeElapsed, driveTime, forcePoints);
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

}