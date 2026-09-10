// Candidate to be refactored
package spicy.tech.plotter;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.SurfaceHolder;

class DrawThread extends Thread {

    private final SurfaceHolder holder;
    private FunctionView functionView;

    private final Paint signalPaint;
    private final Paint axisPaint;
    private final Paint gridPaint;
    private final Paint markerPaint;
    private final Paint startPaint;
    private final Paint textPaint;
    private final Paint timePaint;
    private final Path signalPath;

    private float elapsedTime = 0;
    private float initialTimeWindow = -1f;
    boolean running = true;
    
    private final Object drawLock = new Object();
    private boolean drawRequested = true;

    public void requestDraw() {
        synchronized (drawLock) {
            drawRequested = true;
            drawLock.notifyAll();
        }
    }

    public void stopThread() {
        running = false;
        synchronized (drawLock) {
            drawLock.notifyAll();
        }
    }

    private static final int X_TICKS = 10;

    DrawThread(SurfaceHolder holder, FunctionView functionView) {
        this.holder = holder;
        this.functionView = functionView;
        signalPaint = createPaint(functionView.getColor(), 4, Paint.Style.STROKE);
        axisPaint = createPaint(Color.BLACK, 2, Paint.Style.STROKE);
        gridPaint = createPaint(Color.GRAY, 1, Paint.Style.STROKE);
        gridPaint.setPathEffect(new DashPathEffect(new float[]{10, 10}, 0));
        markerPaint = createPaint(Color.RED, 2, Paint.Style.STROKE);
        startPaint = createPaint(Color.GREEN, 2, Paint.Style.STROKE);
        textPaint = createPaint(Color.MAGENTA, 24, Paint.Style.FILL);
        timePaint = createPaint(Color.MAGENTA, 48, Paint.Style.FILL);
        signalPath = new Path();
    }

    public synchronized void setFunctionView(FunctionView functionView) {
        this.functionView = functionView;
        this.initialTimeWindow = -1f;
        if (signalPaint != null) {
            signalPaint.setColor(functionView.getColor());
        }
    }

    public synchronized void updateTimeWindow(float value) {
        if (functionView != null) {
            functionView.setTimeWindow(value);
        }
    }

    public synchronized float getTimeWindow() {
        return functionView != null ? functionView.getTimeWindow() : 10.0f;
    }

    public synchronized void resetTime() {
        elapsedTime = 0;
    }

    @Override
    public void run() {
        while (running) {
            boolean continuous = functionView != null && functionView.isContinuous();
            
            synchronized (drawLock) {
                while (!drawRequested && !continuous && running) {
                    try { drawLock.wait(); } catch (InterruptedException ignored) {}
                }
                drawRequested = false;
            }
            if (!running) break;

            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas != null) {
                    float latest = functionView.getLatestTime();
                    if (latest >= 0f) {
                        elapsedTime = latest;
                    } else {
                        elapsedTime += 0.016f;
                    }
                    drawFrame(canvas);
                }
            } finally {
                if (canvas != null) {
                    holder.unlockCanvasAndPost(canvas);
                }
            }
            if (continuous) {
                try {
                    sleep(16);
                } catch (InterruptedException ignored) {
                }
            }
        }
    }

    private void drawFrame(Canvas canvas) {
        canvas.drawColor(Color.WHITE);
        float width = canvas.getWidth();
        float height = canvas.getHeight();
        float xMin;
        float xMax;
        float currentWindow = functionView != null ? functionView.getTimeWindow() : 10.0f;
        synchronized (this) {
            if (initialTimeWindow < 0) initialTimeWindow = currentWindow;
            xMin = elapsedTime - currentWindow;
            xMax = elapsedTime;
        }
        drawGrid(canvas, width, height);
        drawAxis(canvas, width, height);
        drawHorizontalLines(canvas, width, height);
        drawSignal(canvas, width, height, xMin, xMax);
        drawStartLine(canvas, width, height, xMin, xMax);
        drawCurrentMarker(canvas, width, height, xMax);
        spicy.tech.physiotracking.LapManager.getInstance().drawLapMarkers(canvas, width, height, xMin, xMax);
        drawXLabels(canvas, width, height, xMin, xMax);
        drawElapsedTime(canvas, elapsedTime);
        drawZoomFactor(canvas, width, currentWindow, initialTimeWindow);
    }

    private void drawElapsedTime(Canvas canvas, float time) {
        float currentValue = functionView.evaluate(time);
        @SuppressLint("DefaultLocale")
        String msg = String.format("%.1f s / % .2f", time, currentValue);
        canvas.drawText(msg, 40, 60, timePaint);
    }

    private void drawZoomFactor(Canvas canvas, float width, float currentWindow, float initialWindow) {
        if (initialWindow <= 0) return;
        float zoom = initialWindow / currentWindow;
        @SuppressLint("DefaultLocale")
        String msg = String.format("x%.1f", zoom);
        Paint zoomPaint = new Paint(timePaint);
        zoomPaint.setColor(Color.GREEN);
        float textWidth = zoomPaint.measureText(msg);
        canvas.drawText(msg, width - textWidth - 40, 60, zoomPaint);
    }

    private void drawGrid(Canvas canvas, float width, float height) {
        float yRange = functionView.getYMax() - functionView.getYMin();
        float yStep = yRange / 10.0f;
        if (yStep <= 0) yStep = 1.0f;

        for (float y = functionView.getYMin(); y <= functionView.getYMax(); y += yStep) {
            float screenY = mapY(y, height);
            canvas.drawLine(0, screenY, width, screenY, gridPaint);
        }
        for (int i = 0; i <= X_TICKS; i++) {
            float x = i * width / X_TICKS;
            canvas.drawLine(x, 0, x, height, gridPaint);
        }
    }

    private void drawAxis(Canvas canvas, float width, float height) {
        canvas.drawLine(0, 0, 0, height, axisPaint);
    }

    private void drawHorizontalLines(Canvas canvas, float width, float height) {
        if (functionView == null) return;
        Paint linePaint = new Paint(axisPaint);
        linePaint.setPathEffect(new android.graphics.DashPathEffect(new float[]{10f, 15f}, 0f));
        for (FunctionView.HorizontalLine hl : functionView.getHorizontalLines()) {
            linePaint.setColor(hl.color);
            linePaint.setStrokeWidth(hl.strokeWidth);
            float screenY = mapY(hl.y, height);
            canvas.drawLine(0, screenY, width, screenY, linePaint);
        }
    }

    private void drawSignal(Canvas canvas, float width, float height, float xMin, float xMax) {
        if (functionView == null) return;
        for (FunctionView.Signal signal : functionView.getSignals()) {
            signalPath.reset();
            boolean started = false;
            signalPaint.setColor(signal.color);
            for (int pixel = 0; pixel < width; pixel++) {
                float time = xMin + pixel / width * (xMax - xMin);
                if (time < 0) continue;
                float y = signal.function.evaluate(time);
                float screenY = mapY(y, height);
                if (!started) {
                    signalPath.moveTo(pixel, screenY);
                    started = true;
                } else {
                    signalPath.lineTo(pixel, screenY);
                }
            }
            canvas.drawPath(signalPath, signalPaint);
        }
    }

    private void drawStartLine(Canvas canvas, float width, float height, float xMin, float xMax) {
        if (0 < xMin || 0 > xMax) return;
        float screenX = (0 - xMin) / (xMax - xMin) * width;
        canvas.drawLine(screenX, 0, screenX, height, startPaint);
    }

    private void drawCurrentMarker(Canvas canvas, float width, float height, float currentTime) {
        if (functionView == null) return;
        Paint tempMarkerPaint = new Paint(markerPaint);
        tempMarkerPaint.setColor(Color.BLACK);
        canvas.drawLine(width - 1, 0, width - 1, height, tempMarkerPaint);
        for (FunctionView.Signal signal : functionView.getSignals()) {
            float y = signal.function.evaluate(currentTime);
            float screenY = mapY(y, height);
            tempMarkerPaint.setColor(signal.color);
            canvas.drawCircle(width - 1, screenY, 6, tempMarkerPaint);
        }
    }

    private void drawXLabels(Canvas canvas, float width, float height, float xMin, float xMax) {
        for (int i = 0; i <= X_TICKS; i++) {
            float x = i * width / X_TICKS;
            float value = xMin + i * (xMax - xMin) / X_TICKS;
            canvas.drawText(String.format("%.1f", value), x - 36, height - 10, textPaint);
        }
    }

    private float mapY(float value, float height) {
        return height - ((value - functionView.getYMin()) / (functionView.getYMax() - functionView.getYMin())) * height;
    }

    private Paint createPaint(int color, float size, Paint.Style style) {
        Paint paint = new Paint();
        paint.setAntiAlias(true);
        paint.setColor(color);
        paint.setStrokeWidth(size);
        paint.setTextSize(size);
        paint.setStyle(style);
        return paint;
    }
}