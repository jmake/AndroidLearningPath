package spicy.tech.plotter;

import android.graphics.Color;

public class FunctionView {

    public interface Function {
        float evaluate(float x);
    }

    public interface TimeProvider {
        float getLatestTime();
    }

    public interface BoundsProvider {
        float getYMin();
        float getYMax();
    }

    public static class HorizontalLine {
        public final float y;
        public final int color;
        public final float strokeWidth;
        public HorizontalLine(float y, int color, float strokeWidth) {
            this.y = y;
            this.color = color;
            this.strokeWidth = strokeWidth;
        }
    }

    public static class Signal {
        public final Function function;
        public final int color;
        public Signal(Function function, int color) {
            this.function = function;
            this.color = color;
        }
    }

    private final Function function;
    private TimeProvider timeProvider = null;
    private BoundsProvider boundsProvider = null;
    private final float yMin;
    private final float yMax;
    private final java.util.List<HorizontalLine> horizontalLines = new java.util.ArrayList<>();
    private final java.util.List<Signal> signals = new java.util.ArrayList<>();

    public void addSignal(Function function, int color) {
        signals.add(new Signal(function, color));
    }

    public java.util.List<Signal> getSignals() {
        return signals;
    }

    public void addHorizontalLine(float y, int color, float strokeWidth) {
        horizontalLines.add(new HorizontalLine(y, color, strokeWidth));
    }

    public java.util.List<HorizontalLine> getHorizontalLines() {
        return horizontalLines;
    }
    private final int color;
    private float timeWindow = 10.0f;
    private boolean isContinuous = false;

    public FunctionView(Function function, float yMin, float yMax, int color) {
        this.function = function;
        this.color = color;
        this.yMin = yMin;
        this.yMax = yMax;
        if (function != null) {
            this.signals.add(new Signal(function, color));
        }
    }
/*
    public static FunctionView defaultFunction() {
        return null; //new FunctionView(x -> (float) Math.cos(3*x), -2.5f, 2.5f, Color.BLUE);
    }
*/
    public void setTimeProvider(TimeProvider provider) {
        this.timeProvider = provider;
    }

    public void setBoundsProvider(BoundsProvider provider) {
        this.boundsProvider = provider;
    }

    public float getTimeWindow() {
        return timeWindow;
    }

    public void setTimeWindow(float timeWindow) {
        this.timeWindow = Math.max(1.0f, Math.min(timeWindow, 720.0f));
    }

    public boolean isContinuous() {
        return isContinuous;
    }

    public void setContinuous(boolean continuous) {
        this.isContinuous = continuous;
    }

    public float getLatestTime() {
        if (timeProvider != null) {
            return timeProvider.getLatestTime();
        }
        return -1.0f; // -1 signals the DrawThread to use artificial time
    }

    public float evaluate(float x) {
        if (function != null) return function.evaluate(x);
        return 0f;
    }

    public float getYMin() {
        return boundsProvider != null ? boundsProvider.getYMin() : yMin;
    }

    public float getYMax() {
        return boundsProvider != null ? boundsProvider.getYMax() : yMax;
    }

    public int getColor() {
        return color;
    }
}