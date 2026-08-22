package spicy.tech.physiotracking;

import android.content.Context;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

public class RowingTestFit {

    public static void execute(Context context) {
        try {
            FitTelemetryFormatter formatter = new FitTelemetryFormatter();
            formatter.setMultiSport(true);
            long startTimestamp = System.currentTimeMillis();
            formatter.initialize("Rowing", startTimestamp);

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            
            byte[] header = formatter.getFileHeader();
            if (header != null) outputStream.write(header);

            int[][] waypoints = {
                {0, 50}, {30, 60}, {60, 135}, {120, 150}, {180, 100}, {240, 75}
            };
            int[][] powerWaypoints = {
                {0, 100}, {30, 120}, {60, 250}, {120, 280}, {180, 150}, {240, 100}
            };

            for (int i = 0; i < waypoints.length - 1; i++) {
                int t0 = waypoints[i][0];
                int hr0 = waypoints[i][1];
                int p0 = powerWaypoints[i][1];
                int t1 = waypoints[i + 1][0];
                int hr1 = waypoints[i + 1][1];
                int p1 = powerWaypoints[i + 1][1];
                
                for (int t = t0; t < t1; t++) {
                    float frac = (float)(t - t0) / (t1 - t0);
                    int hr = Math.round(hr0 + frac * (hr1 - hr0));
                    int power = Math.round(p0 + frac * (p1 - p0));
                    
                    long currentTimestamp = startTimestamp + (t * 1000L);
                    
                    if (t == 100) {
                        byte[] newLap = formatter.newLap(currentTimestamp);
                        if (newLap != null) outputStream.write(newLap);
                        ((FitTelemetryFormatter)formatter).setCurrentSport(1);
                    } else if (t == 190) {
                        byte[] newLap = formatter.newLap(currentTimestamp);
                        if (newLap != null) outputStream.write(newLap);
                        ((FitTelemetryFormatter)formatter).setCurrentSport(2);
                    }
                    
                    byte[] trackpoint = formatter.format(currentTimestamp, hr, power);
                    if (trackpoint != null) outputStream.write(trackpoint);
                }
            }
            
            // Add the last waypoint explicitly
            int lastT = waypoints[waypoints.length - 1][0];
            int lastHr = waypoints[waypoints.length - 1][1];
            int lastPower = powerWaypoints[powerWaypoints.length - 1][1];
            byte[] lastTrackpoint = formatter.format(startTimestamp + (lastT * 1000L), lastHr, lastPower);
            if (lastTrackpoint != null) outputStream.write(lastTrackpoint);

            byte[] footer = formatter.getFileFooter();
            if (footer != null) outputStream.write(footer);

            byte[] fitPayloadBytes = outputStream.toByteArray();
            
            UploaderManager.uploadActivity(context, fitPayloadBytes, "rowing_test.fit");
            
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}
