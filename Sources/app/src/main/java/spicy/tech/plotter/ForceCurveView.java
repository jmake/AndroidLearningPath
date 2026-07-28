package spicy.tech.plotter;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.util.AttributeSet;
import android.view.View;
import java.util.ArrayList;
import java.util.List;

public class ForceCurveView extends View {
    private List<Integer> forceData = new ArrayList<>();
    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path curvePath = new Path();
    private String metricsLabel = "Stroke: 0 | Drive: 0.0s | Rec: 0.0s";

    public ForceCurveView(Context context) {
        super(context);
        init();
    }

    public ForceCurveView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        linePaint.setColor(Color.RED);
        linePaint.setStrokeWidth(6f);
        linePaint.setStyle(Paint.Style.STROKE);

        axisPaint.setColor(Color.BLACK);
        axisPaint.setStrokeWidth(2f);
        axisPaint.setStyle(Paint.Style.STROKE);

        textPaint.setColor(Color.MAGENTA);
        textPaint.setTextSize(32f);
        textPaint.setStyle(Paint.Style.FILL);
    }

    public void setStrokeMetrics(int count, double drive, double recovery) {
        this.metricsLabel = String.format(java.util.Locale.US, "Stroke: %d | Drive: %.2fs | Rec: %.2fs", count, drive, recovery);
        postInvalidate();
    }

    public void setForceData(List<Integer> newData) {
        if (newData != null) {
            this.forceData = new ArrayList<>(newData); // Deep copy
            postInvalidate(); // Safely triggers onDraw() from the background thread
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = getWidth();
        float height = getHeight();

        // Draw axes
        canvas.drawLine(0, height, width, height, axisPaint); // Bottom X-axis
        canvas.drawLine(0, 0, 0, height, axisPaint); // Left Y-axis

        if (forceData == null || forceData.isEmpty()) return;

        curvePath.reset();
        
        // Find max Y for dynamic normalization
        double maxY = 1.0;
        for (int val : forceData) {
            if (val > maxY) maxY = val;
        }

        float xStep = width / Math.max(1, forceData.size() - 1);

        for (int i = 0; i < forceData.size(); i++) {
            float x = i * xStep;
            float y = (float) (height - (forceData.get(i) / maxY) * height);
            
            if (i == 0) {
                curvePath.moveTo(x, y);
            } else {
                curvePath.lineTo(x, y);
            }
        }
        
        canvas.drawPath(curvePath, linePaint);
        canvas.drawText(metricsLabel, 40, 60, textPaint);
    }
}
