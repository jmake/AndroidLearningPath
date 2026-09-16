package spicy.tech.videotracking;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult;

import java.util.List;

public class PoseOverlayView extends View {

    private PoseLandmarkerResult results;
    private final Paint pointPaint;
    private final Paint linePaint;
    private int imageWidth = 1;
    private int imageHeight = 1;
    private float scaleFactor = 1.0f;
    private int postImgWidth = 1;
    private int postImgHeight = 1;

    public PoseOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);

        pointPaint = new Paint();
        pointPaint.setColor(Color.YELLOW);
        pointPaint.setStrokeWidth(12f);
        pointPaint.setStyle(Paint.Style.FILL);

        linePaint = new Paint();
        linePaint.setColor(Color.GREEN);
        linePaint.setStrokeWidth(6f);
        linePaint.setStyle(Paint.Style.STROKE);
    }

    public synchronized void setResults(PoseLandmarkerResult poseLandmarkerResult, int imageWidth, int imageHeight) {
        this.results = poseLandmarkerResult;
        this.imageWidth = imageWidth;
        this.imageHeight = imageHeight;

        this.scaleFactor = Math.max((float) getWidth() / imageWidth, (float) getHeight() / imageHeight);
        this.postImgWidth = (int) (imageWidth * scaleFactor);
        this.postImgHeight = (int) (imageHeight * scaleFactor);

        invalidate();
    }

    public synchronized void clear() {
        this.results = null;
        invalidate();
    }

    @Override
    protected synchronized void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (results == null || results.landmarks().isEmpty()) return;

        List<NormalizedLandmark> landmarks = results.landmarks().get(0);
        if (landmarks == null || landmarks.isEmpty()) return;

        float offsetX = (getWidth() - postImgWidth) / 2.0f;
        float offsetY = (getHeight() - postImgHeight) / 2.0f;

        // Draw connections
        int[][] connections = {
                {11, 12}, {11, 13}, {13, 15}, {12, 14}, {14, 16}, // Arms & Shoulders
                {11, 23}, {12, 24}, {23, 24},                     // Torso
                {23, 25}, {25, 27}, {27, 29}, {29, 31},           // Left Leg
                {24, 26}, {26, 28}, {28, 30}, {30, 32}            // Right Leg
        };

        for (int[] conn : connections) {
            if (conn[0] < landmarks.size() && conn[1] < landmarks.size()) {
                NormalizedLandmark start = landmarks.get(conn[0]);
                NormalizedLandmark end = landmarks.get(conn[1]);

                float startX = start.x() * postImgWidth + offsetX;
                float startY = start.y() * postImgHeight + offsetY;
                float endX = end.x() * postImgWidth + offsetX;
                float endY = end.y() * postImgHeight + offsetY;

                canvas.drawLine(startX, startY, endX, endY, linePaint);
            }
        }

        // Draw joint points
        for (NormalizedLandmark landmark : landmarks) {
            float x = landmark.x() * postImgWidth + offsetX;
            float y = landmark.y() * postImgHeight + offsetY;
            canvas.drawCircle(x, y, 8f, pointPaint);
        }
    }
}
