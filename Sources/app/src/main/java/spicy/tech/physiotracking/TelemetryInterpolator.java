package spicy.tech.physiotracking;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.util.Map;
import java.util.TreeMap;

public class TelemetryInterpolator {

    private static final String TAG = "TelemetryInterpolator";

    public static class RawSample {
        public double distance = -1;
        public double speed = -1;
        public double power = -1;
        public double hr = -1;
        public int strokeState = -1;
        public double strokeCycleDurationSec = -1;
        public double strokeRate = -1;
    }

    public static File interpolateAndGenerateFit(Context context, File dataFile) {
        return interpolateAndGenerateFit(context, dataFile, null);
    }

    public static File interpolateAndGenerateFit(Context context, File dataFile, File polarHrFile) {
        try {
            if (dataFile == null || !dataFile.exists()) return null;

            File parentDir = dataFile.getParentFile();
            String name = dataFile.getName();
            String statusName = name.replace("concept2data_", "concept2status1_").replace("Concept2Data_", "Concept2Status1_");
            String caloriesName = name.replace("concept2data_", "concept2strokecalories_").replace("Concept2Data_", "Concept2StrokeCalories_");

            File statusFile = new File(parentDir, statusName);
            File caloriesFile = new File(parentDir, caloriesName);

            long concept2StartMs = extractTimestampFromFilename(name);
            if (concept2StartMs <= 0) {
                concept2StartMs = System.currentTimeMillis();
            }

            TreeMap<Long, RawSample> c2Samples = new TreeMap<>();

            if (dataFile.exists()) {
                parseConcept2Data(dataFile, concept2StartMs, c2Samples);
            }
            if (statusFile.exists()) {
                parseConcept2Status(statusFile, concept2StartMs, c2Samples);
            }
            if (caloriesFile.exists()) {
                parseConcept2Calories(caloriesFile, concept2StartMs, c2Samples);
            }

            TreeMap<Long, Double> polarHrSamples = new TreeMap<>();
            findAndParsePolarHr(parentDir, polarHrFile, concept2StartMs, polarHrSamples);

            if (c2Samples.isEmpty() && polarHrSamples.isEmpty()) return null;

            long minMs = Long.MAX_VALUE;
            long maxMs = Long.MIN_VALUE;

            if (!c2Samples.isEmpty()) {
                minMs = Math.min(minMs, c2Samples.firstKey());
                maxMs = Math.max(maxMs, c2Samples.lastKey());
            }
            if (!polarHrSamples.isEmpty()) {
                minMs = Math.min(minMs, polarHrSamples.firstKey());
                maxMs = Math.max(maxMs, polarHrSamples.lastKey());
            }

            if (minMs >= maxMs) return null;

            FitTelemetryFormatter formatter = new FitTelemetryFormatter();
            formatter.setCurrentSport(15); // Indoor Rowing
            formatter.initialize("Indoor Rowing", minMs);

            long stepMs = 1000L;
            double lastLapDistance = 0;
            for (long currentMs = minMs; currentMs <= maxMs; currentMs += stepMs) {
                double dist = interpolateDistance(c2Samples, currentMs);
                double speed = interpolateSpeed(c2Samples, currentMs);
                double power = interpolatePower(c2Samples, currentMs);
                double hr = interpolateHr(polarHrSamples, c2Samples, currentMs);
                int strokeState = interpolateStrokeState(c2Samples, currentMs);
                double spm = interpolateStrokeRate(c2Samples, currentMs);

                if (dist - lastLapDistance >= 250.0 && currentMs > minMs) {
                    formatter.newLap(currentMs);
                    lastLapDistance = dist;
                    Log.i(TAG, "Marked 250m FIT lap at distance: " + dist + "m, time: " + currentMs);
                }

                if (speed == 0) {
                    power = 0;
                    strokeState = 0;
                    spm = 0;
                }

                formatter.format(currentMs, (int) Math.round(hr), (int) Math.round(power), dist, speed, strokeState, (int) Math.round(spm));
            }

            byte[] fitPayload = formatter.getFileFooter();
            String outName = dataFile.getName().replace(".txt", ".fit");
            if (!outName.endsWith(".fit")) outName += ".fit";

            File outFile = new File(parentDir, outName);
            java.io.FileOutputStream fos = new java.io.FileOutputStream(outFile);
            fos.write(fitPayload);
            fos.close();

            Log.i(TAG, "Successfully generated interpolated FIT file: " + outFile.getAbsolutePath());
            android.media.MediaScannerConnection.scanFile(context, new String[]{outFile.getAbsolutePath()}, null, null);

            return outFile;

        } catch (Exception e) {
            Log.e(TAG, "Failed to interpolate and generate FIT", e);
            return null;
        }
    }

    private static long extractTimestampFromFilename(String filename) {
        try {
            String clean = filename.toLowerCase().replace("_hr.txt", "").replace(".txt", "");
            String[] parts = clean.split("_");
            return Long.parseLong(parts[parts.length - 1]);
        } catch (Exception e) {
            return -1;
        }
    }

    private static void parseConcept2Data(File file, long startMs, TreeMap<Long, RawSample> map) {
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 3) {
                    double relSec = Double.parseDouble(parts[0].trim());
                    double dist = Double.parseDouble(parts[2].trim());
                    long ts = startMs + (long) (relSec * 1000.0);
                    RawSample sample = map.computeIfAbsent(ts, k -> new RawSample());
                    sample.distance = dist;
                    if (parts.length >= 4) {
                        try { sample.strokeState = Integer.parseInt(parts[3].trim()); } catch (Exception ignored) {}
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private static void parseConcept2Status(File file, long startMs, TreeMap<Long, RawSample> map) {
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 6) {
                    double relSec = Double.parseDouble(parts[0].trim());
                    double spm = Double.parseDouble(parts[1].trim());
                    double speed = Double.parseDouble(parts[2].trim());
                    double hr = Double.parseDouble(parts[4].trim());
                    double paceSec = Double.parseDouble(parts[5].trim());

                    if (speed <= 0 && paceSec > 0) {
                        speed = 500.0 / paceSec;
                    }

                    long ts = startMs + (long) (relSec * 1000.0);
                    RawSample sample = map.computeIfAbsent(ts, k -> new RawSample());
                    sample.speed = speed;
                    sample.strokeRate = spm;
                    if (parts.length >= 7) {
                        try { sample.strokeState = Integer.parseInt(parts[6].trim()); } catch (Exception ignored) {}
                    }
                    if (hr > 0 && hr < 255) {
                        sample.hr = hr;
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private static void parseConcept2Calories(File file, long startMs, TreeMap<Long, RawSample> map) {
        try (BufferedReader br = new BufferedReader(new FileReader(file))) {
            String line;
            while ((line = br.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 3) {
                    double relSec = Double.parseDouble(parts[0].trim());
                    double power = Double.parseDouble(parts[2].trim());
                    long ts = startMs + (long) (relSec * 1000.0);
                    RawSample sample = map.computeIfAbsent(ts, k -> new RawSample());
                    sample.power = power;
                    if (parts.length >= 5) {
                        try {
                            double driveTime = Double.parseDouble(parts[3].trim());
                            double recoveryTime = Double.parseDouble(parts[4].trim());
                            sample.strokeCycleDurationSec = driveTime + recoveryTime;
                        } catch (Exception ignored) {}
                    }
                }
            }
        } catch (Exception ignored) {}
    }

    private static void findAndParsePolarHr(File dir, File explicitFile, long targetStartMs, TreeMap<Long, Double> map) {
        File bestFile = explicitFile;
        if (bestFile == null || !bestFile.exists()) {
            bestFile = null;
            if (dir != null && dir.exists()) {
                File[] files = dir.listFiles((d, name) -> name.toLowerCase().endsWith("_hr.txt"));
                if (files != null) {
                    long minDiff = Long.MAX_VALUE;
                    for (File f : files) {
                        long fileStartMs = extractTimestampFromFilename(f.getName());
                        if (fileStartMs > 0) {
                            long diff = Math.abs(fileStartMs - targetStartMs);
                            if (diff < minDiff && diff < 300000L) {
                                minDiff = diff;
                                bestFile = f;
                            }
                        }
                    }
                    if (bestFile == null && files.length > 0) {
                        bestFile = files[0];
                    }
                }
            }
        }

        if (bestFile != null && bestFile.exists()) {
            long polarStartMs = extractTimestampFromFilename(bestFile.getName());
            if (polarStartMs <= 0) polarStartMs = targetStartMs;

            try (BufferedReader br = new BufferedReader(new FileReader(bestFile))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String[] parts = line.split(",");
                    if (parts.length >= 2 && !"LAP".equalsIgnoreCase(parts[0].trim())) {
                        double relSec = Double.parseDouble(parts[0].trim());
                        double hr = Double.parseDouble(parts[1].trim());
                        long ts = polarStartMs + (long) (relSec * 1000.0);
                        if (hr > 0 && hr < 255) {
                            map.put(ts, hr);
                        }
                    }
                }
            } catch (Exception ignored) {}
        }
    }

    private static double interpolateDistance(TreeMap<Long, RawSample> map, long targetMs) {
        if (map.isEmpty()) return 0;
        Map.Entry<Long, RawSample> floor = map.floorEntry(targetMs);
        Map.Entry<Long, RawSample> ceiling = map.ceilingEntry(targetMs);

        while (floor != null && floor.getValue().distance < 0) {
            floor = map.lowerEntry(floor.getKey());
        }
        while (ceiling != null && ceiling.getValue().distance < 0) {
            ceiling = map.higherEntry(ceiling.getKey());
        }

        if (floor == null && ceiling == null) return 0;
        if (floor == null) return ceiling.getValue().distance;
        if (ceiling == null) return floor.getValue().distance;
        if (floor.getKey().equals(ceiling.getKey())) return floor.getValue().distance;

        double factor = (double) (targetMs - floor.getKey()) / (ceiling.getKey() - floor.getKey());
        return floor.getValue().distance + factor * (ceiling.getValue().distance - floor.getValue().distance);
    }

    private static double interpolateSpeed(TreeMap<Long, RawSample> map, long targetMs) {
        if (map.isEmpty()) return 0;
        Map.Entry<Long, RawSample> floor = map.floorEntry(targetMs);
        Map.Entry<Long, RawSample> ceiling = map.ceilingEntry(targetMs);

        while (floor != null && floor.getValue().speed < 0) {
            floor = map.lowerEntry(floor.getKey());
        }
        while (ceiling != null && ceiling.getValue().speed < 0) {
            ceiling = map.higherEntry(ceiling.getKey());
        }

        if (floor == null && ceiling == null) return 0;
        if (floor != null && (floor.getValue().speed == 0 || floor.getValue().strokeState == 0)) return 0;
        if (ceiling == null && floor != null) {
            double strokeSec = floor.getValue().strokeCycleDurationSec > 0 ? floor.getValue().strokeCycleDurationSec : 3.0;
            if (targetMs > floor.getKey() + (long) (strokeSec * 1000.0)) return 0;
            return floor.getValue().speed;
        }
        if (floor == null) return ceiling.getValue().speed;
        if (floor.getKey().equals(ceiling.getKey())) return floor.getValue().speed;

        double factor = (double) (targetMs - floor.getKey()) / (ceiling.getKey() - floor.getKey());
        return floor.getValue().speed + factor * (ceiling.getValue().speed - floor.getValue().speed);
    }

    private static double interpolatePower(TreeMap<Long, RawSample> map, long targetMs) {
        if (map.isEmpty()) return 0;
        Map.Entry<Long, RawSample> floor = map.floorEntry(targetMs);
        Map.Entry<Long, RawSample> ceiling = map.ceilingEntry(targetMs);

        while (floor != null && floor.getValue().power < 0) {
            floor = map.lowerEntry(floor.getKey());
        }
        while (ceiling != null && ceiling.getValue().power < 0) {
            ceiling = map.higherEntry(ceiling.getKey());
        }

        if (floor == null && ceiling == null) return 0;
        if (floor != null && (floor.getValue().speed == 0 || floor.getValue().strokeState == 0)) return 0;
        if (floor != null) {
            double strokeSec = floor.getValue().strokeCycleDurationSec > 0 ? floor.getValue().strokeCycleDurationSec : 3.0;
            if (targetMs > floor.getKey() + (long) (strokeSec * 1000.0)) return 0;
        }
        if (ceiling == null && floor != null) return floor.getValue().power;
        if (floor == null) return ceiling.getValue().power;
        if (floor.getKey().equals(ceiling.getKey())) return floor.getValue().power;

        double factor = (double) (targetMs - floor.getKey()) / (ceiling.getKey() - floor.getKey());
        return floor.getValue().power + factor * (ceiling.getValue().power - floor.getValue().power);
    }

    private static double interpolateHr(TreeMap<Long, Double> polarMap, TreeMap<Long, RawSample> c2Map, long targetMs) {
        if (!polarMap.isEmpty()) {
            Map.Entry<Long, Double> floor = polarMap.floorEntry(targetMs);
            Map.Entry<Long, Double> ceiling = polarMap.ceilingEntry(targetMs);

            if (floor != null && ceiling != null) {
                if (floor.getKey().equals(ceiling.getKey())) return floor.getValue();
                double factor = (double) (targetMs - floor.getKey()) / (ceiling.getKey() - floor.getKey());
                return floor.getValue() + factor * (ceiling.getValue() - floor.getValue());
            } else if (floor != null) {
                return floor.getValue();
            } else if (ceiling != null) {
                return ceiling.getValue();
            }
        }

        // Fallback to Concept2 logged HR if Polar is absent
        if (!c2Map.isEmpty()) {
            Map.Entry<Long, RawSample> floor = c2Map.floorEntry(targetMs);
            Map.Entry<Long, RawSample> ceiling = c2Map.ceilingEntry(targetMs);

            while (floor != null && floor.getValue().hr < 0) {
                floor = c2Map.lowerEntry(floor.getKey());
            }
            while (ceiling != null && ceiling.getValue().hr < 0) {
                ceiling = c2Map.higherEntry(ceiling.getKey());
            }

            if (floor != null && ceiling != null) {
                if (floor.getKey().equals(ceiling.getKey())) return floor.getValue().hr;
                double factor = (double) (targetMs - floor.getKey()) / (ceiling.getKey() - floor.getKey());
                return floor.getValue().hr + factor * (ceiling.getValue().hr - floor.getValue().hr);
            } else if (floor != null) {
                return floor.getValue().hr;
            } else if (ceiling != null) {
                return ceiling.getValue().hr;
            }
        }

        return 0;
    }

    private static int interpolateStrokeState(TreeMap<Long, RawSample> map, long targetMs) {
        if (map.isEmpty()) return 0;
        Map.Entry<Long, RawSample> floor = map.floorEntry(targetMs);
        if (floor != null && floor.getValue().strokeState >= 0) {
            return floor.getValue().strokeState;
        }
        return 0;
    }

    private static double interpolateStrokeRate(TreeMap<Long, RawSample> map, long targetMs) {
        if (map.isEmpty()) return 0;
        Map.Entry<Long, RawSample> floor = map.floorEntry(targetMs);
        Map.Entry<Long, RawSample> ceiling = map.ceilingEntry(targetMs);

        while (floor != null && floor.getValue().strokeRate < 0) {
            floor = map.lowerEntry(floor.getKey());
        }
        while (ceiling != null && ceiling.getValue().strokeRate < 0) {
            ceiling = map.higherEntry(ceiling.getKey());
        }

        if (floor == null && ceiling == null) return 0;
        if (floor != null && (floor.getValue().speed == 0 || floor.getValue().strokeState == 0)) return 0;
        if (floor == null) return ceiling.getValue().strokeRate;
        if (ceiling == null) return floor.getValue().strokeRate;
        if (floor.getKey().equals(ceiling.getKey())) return floor.getValue().strokeRate;

        double factor = (double) (targetMs - floor.getKey()) / (ceiling.getKey() - floor.getKey());
        return floor.getValue().strokeRate + factor * (ceiling.getValue().strokeRate - floor.getValue().strokeRate);
    }
}
