package spicy.tech.concept2;

import java.util.List;
import spicy.tech.plotter.DataBuffer;

public class ForceCurveStreamProcessor {

    public static void processAndBuffer(DataBuffer forceBuffer, double timeElapsed, double driveTime, List<Integer> forcePoints) {
        if (forceBuffer == null || forcePoints == null || forcePoints.isEmpty()) return;

        double effectiveDriveTime = (driveTime > 0) ? driveTime : 0.8;
        double startTime = Math.max(0, timeElapsed - effectiveDriveTime);
        int n = forcePoints.size();

        for (int i = 0; i < n; i++) {
            float t = (float) (startTime + (i * effectiveDriveTime / Math.max(1, n - 1)));
            float force = forcePoints.get(i).floatValue();
            forceBuffer.addData(t, force);
        }

        // Explicit zero-force point at end of drive phase / start of recovery
        forceBuffer.addData((float) timeElapsed, 0f);
    }
}
