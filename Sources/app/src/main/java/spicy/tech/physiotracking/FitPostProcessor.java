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

    public static void processAndUploadConcept2(Context context, String dataFilePath) {
        try {
            if (dataFilePath == null) return;
            File dataFile = new File(dataFilePath);
            if (!dataFile.exists()) return;

            File parentDir = dataFile.getParentFile();
            String name = dataFile.getName();
            String statusName = name.replace("concept2data_", "concept2status1_").replace("Concept2Data_", "Concept2Status1_");
            String caloriesName = name.replace("concept2data_", "concept2strokecalories_").replace("Concept2Data_", "Concept2StrokeCalories_");

            File statusFile = new File(parentDir, statusName);
            File caloriesFile = new File(parentDir, caloriesName);

            FitTelemetryFormatter formatter = new FitTelemetryFormatter();
            formatter.setCurrentSport(15);

            long absoluteStartTimeMs = System.currentTimeMillis();
            long startTime = -1;

            java.util.Map<Long, double[]> samples = new java.util.TreeMap<>();

            if (dataFile.exists()) {
                BufferedReader br = new BufferedReader(new FileReader(dataFile));
                String line;
                while ((line = br.readLine()) != null) {
                    String[] parts = line.split(",");
                    if (parts.length >= 3) {
                        try {
                            double relSec = Double.parseDouble(parts[0].trim());
                            double dist = Double.parseDouble(parts[2].trim());
                            long keySec = Math.round(relSec);
                            double[] s = samples.computeIfAbsent(keySec, k -> new double[4]);
                            s[0] = dist;
                        } catch (Exception ignored) {}
                    }
                }
                br.close();
            }

            if (statusFile.exists()) {
                BufferedReader br = new BufferedReader(new FileReader(statusFile));
                String line;
                while ((line = br.readLine()) != null) {
                    String[] parts = line.split(",");
                    if (parts.length >= 6) {
                        try {
                            double relSec = Double.parseDouble(parts[0].trim());
                            double speed = Double.parseDouble(parts[2].trim());
                            double hr = Double.parseDouble(parts[4].trim());
                            double paceSec = Double.parseDouble(parts[5].trim());

                            if (speed <= 0 && paceSec > 0) {
                                speed = 500.0 / paceSec;
                            }
                            long keySec = Math.round(relSec);
                            double[] s = samples.computeIfAbsent(keySec, k -> new double[4]);
                            s[1] = speed;
                            if (hr > 0 && hr < 255) s[3] = hr;
                        } catch (Exception ignored) {}
                    }
                }
                br.close();
            }

            if (caloriesFile.exists()) {
                BufferedReader br = new BufferedReader(new FileReader(caloriesFile));
                String line;
                while ((line = br.readLine()) != null) {
                    String[] parts = line.split(",");
                    if (parts.length >= 3) {
                        try {
                            double relSec = Double.parseDouble(parts[0].trim());
                            double power = Double.parseDouble(parts[2].trim());
                            long keySec = Math.round(relSec);
                            double[] s = samples.computeIfAbsent(keySec, k -> new double[4]);
                            s[2] = power;
                        } catch (Exception ignored) {}
                    }
                }
                br.close();
            }

            if (samples.isEmpty()) return;

            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                android.widget.Toast.makeText(context, "Processing Concept2 FIT activity...", android.widget.Toast.LENGTH_SHORT).show();
            });

            for (java.util.Map.Entry<Long, double[]> entry : samples.entrySet()) {
                long relSec = entry.getKey();
                double[] values = entry.getValue();
                double distance = values[0];
                double speed = values[1];
                double power = values[2];
                double hr = values[3];

                long timestampMs = absoluteStartTimeMs + (relSec * 1000L);

                if (startTime == -1) {
                    startTime = timestampMs;
                    formatter.initialize("Indoor Rowing", startTime);
                }

                formatter.format(timestampMs, (int) hr, (int) power, distance, speed);
            }

            if (startTime != -1) {
                byte[] fitPayload = formatter.getFileFooter();
                String outName = dataFile.getName().replace(".txt", ".fit");
                if (!outName.endsWith(".fit")) outName += ".fit";

                File outFile = new File(parentDir, outName);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(outFile);
                fos.write(fitPayload);
                fos.close();

                android.media.MediaScannerConnection.scanFile(context, new String[]{outFile.getAbsolutePath()}, null, null);

                final String finalFileName = outName;
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
                    new android.app.AlertDialog.Builder(context)
                        .setTitle("Upload Concept2 FIT Activity")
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
            android.util.Log.e("FitPostProcessor", "Failed processAndUploadConcept2", e);
        }
    }
}
