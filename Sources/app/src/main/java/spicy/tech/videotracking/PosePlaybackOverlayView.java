package spicy.tech.videotracking;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;

public class PosePlaybackOverlayView extends View {

    private static final String TAG = "PosePlaybackOverlayView";

    public static class FrameLandmarks {
        public final long timestampMs;
        public final List<Point3D> points;

        public FrameLandmarks(long timestampMs, List<Point3D> points) {
            this.timestampMs = timestampMs;
            this.points = points;
        }
    }

    public static class Point3D {
        public final float x;
        public final float y;
        public final float z;

        public Point3D(float x, float y, float z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private final Paint pointPaint;
    private final Paint linePaint;
    private final List<FrameLandmarks> timeline = new ArrayList<>();
    private FrameLandmarks currentFrame;

    public PosePlaybackOverlayView(Context context, AttributeSet attrs) {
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

    public void loadJsonData(File jsonFile) {
        timeline.clear();
        currentFrame = null;
        if (jsonFile == null || !jsonFile.exists()) return;

        try {
            BufferedReader reader = new BufferedReader(new FileReader(jsonFile));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line);
            }
            reader.close();

            JSONObject rootObj = new JSONObject(sb.toString());
            JSONArray framesArray = rootObj.optJSONArray("frames");
            if (framesArray != null) {
                for (int i = 0; i < framesArray.length(); i++) {
                    JSONObject fObj = framesArray.getJSONObject(i);
                    long ts = fObj.optLong("timestampMs", 0);
                    JSONArray lmArray = fObj.optJSONArray("landmarks");
                    List<Point3D> points = new ArrayList<>();
                    if (lmArray != null) {
                        for (int j = 0; j < lmArray.length(); j++) {
                            JSONObject pObj = lmArray.getJSONObject(j);
                            float x = (float) pObj.optDouble("x", 0.0);
                            float y = (float) pObj.optDouble("y", 0.0);
                            float z = (float) pObj.optDouble("z", 0.0);
                            points.add(new Point3D(x, y, z));
                        }
                    }
                    timeline.add(new FrameLandmarks(ts, points));
                }
            }
            invalidate();
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse pose JSON file", e);
        }
    }

    public void seekToTimestamp(long timestampMs) {
        if (timeline.isEmpty()) return;

        FrameLandmarks closest = timeline.get(0);
        long minDiff = Math.abs(closest.timestampMs - timestampMs);

        for (FrameLandmarks f : timeline) {
            long diff = Math.abs(f.timestampMs - timestampMs);
            if (diff < minDiff) {
                minDiff = diff;
                closest = f;
            }
        }

        this.currentFrame = closest;
        invalidate();
    }

    public void clear() {
        this.timeline.clear();
        this.currentFrame = null;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (currentFrame == null || currentFrame.points.isEmpty()) return;

        List<Point3D> points = currentFrame.points;
        int viewWidth = getWidth();
        int viewHeight = getHeight();

        int[][] connections = {
                {11, 12}, {11, 13}, {13, 15}, {12, 14}, {14, 16},
                {11, 23}, {12, 24}, {23, 24},
                {23, 25}, {25, 27}, {27, 29}, {29, 31},
                {24, 26}, {26, 28}, {28, 30}, {30, 32}
        };

        for (int[] conn : connections) {
            if (conn[0] < points.size() && conn[1] < points.size()) {
                Point3D start = points.get(conn[0]);
                Point3D end = points.get(conn[1]);

                float startX = start.x * viewWidth;
                float startY = start.y * viewHeight;
                float endX = end.x * viewWidth;
                float endY = end.y * viewHeight;

                canvas.drawLine(startX, startY, endX, endY, linePaint);
            }
        }

        for (Point3D p : points) {
            float x = p.x * viewWidth;
            float y = p.y * viewHeight;
            canvas.drawCircle(x, y, 8f, pointPaint);
        }
    }
}
