package spicy.tech.videotracking;

import android.content.Context;
import android.media.MediaScannerConnection;
import android.util.Log;

import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class PoseTelemetrySrtLogger {

    private static final String TAG = "PoseTelemetrySrtLogger";

    private File srtFile;
    private File poseSrtFile;
    private BufferedWriter srtWriter;
    private BufferedWriter poseSrtWriter;
    private ExecutorService srtExecutor;
    private int hrCounter = 1;
    private int poseCounter = 1;

    public void startSession(File srtFile, File poseSrtFile) {
        this.srtFile = srtFile;
        this.poseSrtFile = poseSrtFile;
        this.hrCounter = 1;
        this.poseCounter = 1;

        try {
            srtExecutor = Executors.newSingleThreadExecutor();
            if (srtFile != null) {
                srtWriter = new BufferedWriter(new FileWriter(srtFile, false));
            }
            if (poseSrtFile != null) {
                poseSrtWriter = new BufferedWriter(new FileWriter(poseSrtFile, false));
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize SRT loggers", e);
        }
    }

    public void writeHrEntry(long recordingStartMs, long accumulatedPauseMs, String hrLine) {
        if (srtWriter == null || srtExecutor == null || srtExecutor.isShutdown()) return;

        long currentMs = System.currentTimeMillis();
        long durationMs = (currentMs - recordingStartMs) - accumulatedPauseMs;
        long startSec = durationMs / 1000;
        long endSec = startSec + 1;

        String startTimeStr = formatSrtTime(startSec * 1000);
        String endTimeStr = formatSrtTime(endSec * 1000);
        final int currentCounter = hrCounter++;
        final String timeRangeStr = startTimeStr + " --> " + endTimeStr;
        final BufferedWriter writerRef = srtWriter;

        srtExecutor.submit(() -> {
            try {
                if (writerRef != null) {
                    writerRef.write(String.valueOf(currentCounter));
                    writerRef.newLine();
                    writerRef.write(timeRangeStr);
                    writerRef.newLine();
                    writerRef.write("<font size=\"1\">" + hrLine + "</font>");
                    writerRef.newLine();
                    writerRef.newLine();
                    writerRef.flush();
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to write HR SRT entry", e);
            }
        });
    }

    public void writePoseEntry(long recordingStartMs, long accumulatedPauseMs, PoseLandmarkerHelper.ResultBundle bundle) {
        if (poseSrtWriter == null || srtExecutor == null || srtExecutor.isShutdown() || bundle == null || bundle.results == null) return;
        List<List<NormalizedLandmark>> allLandmarks = bundle.results.landmarks();
        if (allLandmarks == null || allLandmarks.isEmpty()) return;

        List<NormalizedLandmark> landmarks = allLandmarks.get(0);
        if (landmarks == null || landmarks.size() < 33) return;

        long currentMs = System.currentTimeMillis();
        long durationMs = (currentMs - recordingStartMs) - accumulatedPauseMs;
        long startSec = durationMs / 1000;
        long endSec = startSec + 1;

        String startTimeStr = formatSrtTime(startSec * 1000);
        String endTimeStr = formatSrtTime(endSec * 1000);

        NormalizedLandmark lHip = landmarks.get(23);
        NormalizedLandmark rHip = landmarks.get(24);
        NormalizedLandmark lKnee = landmarks.get(25);
        NormalizedLandmark rKnee = landmarks.get(26);

        String poseStr = String.format(Locale.US, "POSE: L_HIP(%.2f,%.2f) R_HIP(%.2f,%.2f) L_KNEE(%.2f,%.2f) R_KNEE(%.2f,%.2f) | TS: %d",
                lHip.x(), lHip.y(), rHip.x(), rHip.y(), lKnee.x(), lKnee.y(), rKnee.x(), rKnee.y(), currentMs);

        final int counter = poseCounter++;
        final String timeRange = startTimeStr + " --> " + endTimeStr;
        final BufferedWriter writer = poseSrtWriter;

        srtExecutor.submit(() -> {
            try {
                if (writer != null) {
                    writer.write(String.valueOf(counter));
                    writer.newLine();
                    writer.write(timeRange);
                    writer.newLine();
                    writer.write("<font size=\"1\">" + poseStr + "</font>");
                    writer.newLine();
                    writer.newLine();
                    writer.flush();
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to write Pose SRT entry", e);
            }
        });
    }

    public void stopAndClose(Context context) {
        if (srtExecutor != null && !srtExecutor.isShutdown()) {
            final BufferedWriter writerRef = srtWriter;
            final BufferedWriter poseWriterRef = poseSrtWriter;
            final File fileRef = srtFile;
            final File poseFileRef = poseSrtFile;
            srtExecutor.submit(() -> {
                try {
                    if (writerRef != null) {
                        writerRef.flush();
                        writerRef.close();
                    }
                    if (poseWriterRef != null) {
                        poseWriterRef.flush();
                        poseWriterRef.close();
                    }
                    if (context != null) {
                        if (fileRef != null) {
                            MediaScannerConnection.scanFile(context, new String[]{fileRef.getAbsolutePath()}, null, null);
                        }
                        if (poseFileRef != null) {
                            MediaScannerConnection.scanFile(context, new String[]{poseFileRef.getAbsolutePath()}, null, null);
                        }
                    }
                } catch (Exception e) {
                    Log.e(TAG, "Failed to close SRT writers", e);
                }
            });
            srtExecutor.shutdown();
            srtExecutor = null;
            srtWriter = null;
            poseSrtWriter = null;
        }
    }

    private String formatSrtTime(long ms) {
        long seconds = ms / 1000;
        long millis = ms % 1000;
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hours, minutes, secs, millis);
    }
}
