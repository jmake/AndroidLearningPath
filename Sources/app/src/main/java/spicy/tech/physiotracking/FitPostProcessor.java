package spicy.tech.physiotracking;

import android.content.Context;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

public class FitPostProcessor {

    public static void processAndUpload(Context context, String txtFilePath) {
        try {
            File txtFile = new File(txtFilePath);
            if (!txtFile.exists()) return;
            
            FitTelemetryFormatter formatter = new FitTelemetryFormatter();
            formatter.setCurrentSport(15);
            
            long absoluteStartTimeMs = System.currentTimeMillis();
            long startTime = -1;
            try {
                String[] nParts = txtFile.getName().replace("_HR.txt", "").replace(".txt", "").split("_");
                absoluteStartTimeMs = Long.parseLong(nParts[nParts.length - 1]);
                android.util.Log.i("FitPostProcessor", "Extracted base timestamp from filename: " + absoluteStartTimeMs);
            } catch (Exception e) { 
                android.util.Log.w("FitPostProcessor", "Failed to extract timestamp, using current system time.");
            }
            
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                android.widget.Toast.makeText(context, "Upload started...", android.widget.Toast.LENGTH_SHORT).show();
            });
            
            BufferedReader reader = new BufferedReader(new FileReader(txtFile));
            String line;
            int count = 0;
            long lastTrackpointTimestampMs = -1;
            
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 2) {
                    if ("LAP".equalsIgnoreCase(parts[0].trim())) {
                        try {
                            if (startTime == -1) {
                                startTime = absoluteStartTimeMs;
                                formatter.initialize("Running", startTime);
                                android.util.Log.i("FitPostProcessor", "Initialized FIT formatting at absolute MS: " + startTime);
                            }
                            long lapTimestampMs = (lastTrackpointTimestampMs != -1) ? lastTrackpointTimestampMs : startTime;
                            formatter.newLap(lapTimestampMs);
                            android.util.Log.i("FitPostProcessor", "Marked lap aligned to trackpoint MS: " + lapTimestampMs);
                        } catch (Exception e) {}
                        continue;
                    }
                    try {
                        double relativeTimeSec = Double.parseDouble(parts[0].trim());
                        int hr = (int) Double.parseDouble(parts[1].trim());
                        
                        long timestampMs = absoluteStartTimeMs + (long)(relativeTimeSec * 1000.0);
                        lastTrackpointTimestampMs = timestampMs;
                        
                        if (startTime == -1) {
                            startTime = timestampMs;
                            formatter.initialize("Running", startTime);
                            android.util.Log.i("FitPostProcessor", "Initialized FIT formatting at absolute MS: " + startTime);
                        }
                        
                        formatter.format(timestampMs, hr, 0); // Ignore power for now
                        count++;
                    } catch (NumberFormatException e) {
                        // Ignore malformed rows or headers
                    }
                }
            }
            android.util.Log.i("FitPostProcessor", "Parsed " + count + " HR trackpoints.");
            reader.close();
            
            if (startTime != -1) {
                byte[] fitPayload = formatter.getFileFooter();
                String outName = txtFile.getName().replace(".txt", ".fit");
                if (!outName.endsWith(".fit")) outName += ".fit";
                
                try {
                    File outFile = new File(txtFile.getParentFile(), outName);
                    java.io.FileOutputStream fos = new java.io.FileOutputStream(outFile);
                    fos.write(fitPayload);
                    fos.close();
                    android.util.Log.i("FitPostProcessor", "Saved local FIT file: " + outFile.getAbsolutePath());
                    android.media.MediaScannerConnection.scanFile(context, new String[]{outFile.getAbsolutePath()}, null, null);
                } catch (Exception ex) {
                    android.util.Log.e("FitPostProcessor", "Failed to save local FIT file", ex);
                }
                
                final String finalFileName = outName;
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    new android.app.AlertDialog.Builder(context)
                        .setTitle("Upload FIT Activity")
                        .setMessage("Upload " + finalFileName + " to intervals.icu?")
                        .setPositiveButton("Yes", (dialog, which) -> {
                            UploaderManager.uploadActivity(context, fitPayload, finalFileName);
                        })
                        .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
                        .setCancelable(false)
                        .show();
                });
            }
            
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void processAndUploadConcept2(Context context, String dataFilePath, Runnable onComplete) {
        processAndUploadConcept2(context, dataFilePath, null, onComplete);
    }

    public static void processAndUploadConcept2(Context context, String dataFilePath, String polarHrFilePath, Runnable onComplete) {
        new Thread(() -> {
            boolean dialogShown = false;
            try {
                if (dataFilePath != null) {
                    File dataFile = new File(dataFilePath);
                    File polarHrFile = (polarHrFilePath != null) ? new File(polarHrFilePath) : null;
                    if (dataFile.exists()) {
                        File outFile = TelemetryInterpolator.interpolateAndGenerateFit(context, dataFile, polarHrFile);
                        if (outFile != null && outFile.exists()) {
                            final String finalFileName = outFile.getName();
                            final byte[] fitPayload = java.nio.file.Files.readAllBytes(outFile.toPath());
                            dialogShown = true;

                            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                                new android.app.AlertDialog.Builder(context)
                                    .setTitle("Upload Concept2 FIT Activity")
                                    .setMessage("Upload " + finalFileName + " to intervals.icu?")
                                    .setPositiveButton("Yes", (dialog, which) -> {
                                        UploaderManager.uploadActivity(context, fitPayload, finalFileName);
                                        if (onComplete != null) onComplete.run();
                                    })
                                    .setNegativeButton("Cancel", (dialog, which) -> {
                                        dialog.dismiss();
                                        if (onComplete != null) onComplete.run();
                                    })
                                    .setCancelable(false)
                                    .show();
                            });
                        }
                    }
                }
            } catch (Exception e) {
                android.util.Log.e("FitPostProcessor", "Failed processAndUploadConcept2", e);
            }
            if (!dialogShown && onComplete != null) {
                new android.os.Handler(android.os.Looper.getMainLooper()).post(onComplete);
            }
        }).start();
    }
}
