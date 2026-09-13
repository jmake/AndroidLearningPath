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

    public Concept2Manager() {
        timeBuffer.setAutoScale(true);
        distanceBuffer.setAutoScale(true);
        currentPaceBuffer.setAutoScale(true);
        strokeCaloriesBuffer.setAutoScale(true);
        powerBuffer.setAutoScale(true);
        forceStreamBuffer.setAutoScale(true);
        forceStreamBuffer.setAutoScaleLimits(0f, 300f);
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
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    public void addRawData(long timestamp, double timeElapsed, double distance) {
        timeBuffer.addData((float) timeElapsed, (float) timeElapsed);
        distanceBuffer.addData((float) timeElapsed, (float) distance);
        if (drawListener != null) {
            drawListener.requestDraw();
        }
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

    public synchronized void addForceCurveStream(double timeElapsed, double driveTime, java.util.List<Integer> forcePoints) {
        ForceCurveStreamProcessor.processAndBuffer(forceStreamBuffer, timeElapsed, driveTime, forcePoints);
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

}