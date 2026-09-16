package spicy.tech.videotracking;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMetadataRetriever;
import android.media.MediaMuxer;
import android.media.MediaScannerConnection;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.Surface;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.core.Delegate;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class OfflineVideoPoseProcessor {

    private static final String TAG = "OfflinePoseProcessor";
    private static final String MODEL_NAME = "pose_landmarker_full.task";

    public interface ProcessProgressListener {
        void onProgress(int percent);
        void onError(String error);
        void onCompleted(File skeletonVideoFile);
    }

    private static class SrtEntry {
        long startMs;
        long endMs;
        String text;

        SrtEntry(long startMs, long endMs, String text) {
            this.startMs = startMs;
            this.endMs = endMs;
            this.text = text;
        }
    }

    private final Context context;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public OfflineVideoPoseProcessor(Context context) {
        this.context = context;
    }

    public void processVideoFileAsync(File videoFile, ProcessProgressListener listener) {
        executor.submit(() -> {
            MediaMetadataRetriever retriever = new MediaMetadataRetriever();
            PoseLandmarker poseLandmarker = null;
            MediaCodec encoder = null;
            MediaMuxer muxer = null;
            Surface inputSurface = null;

            File skeletonVideoFile = new File(videoFile.getParentFile(), videoFile.getName().replace(".mp4", "_SKELETON.mp4"));
            File srtFile = new File(videoFile.getParentFile(), videoFile.getName().replace(".mp4", ".srt"));
            List<SrtEntry> srtEntries = parseSrtFile(srtFile);

            try {
                retriever.setDataSource(videoFile.getAbsolutePath());
                String durationStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
                String widthStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
                String heightStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);

                long durationMs = durationStr != null ? Long.parseLong(durationStr) : 0;
                int videoWidth = widthStr != null ? Integer.parseInt(widthStr) : 720;
                int videoHeight = heightStr != null ? Integer.parseInt(heightStr) : 1280;

                if (videoWidth % 2 != 0) videoWidth--;
                if (videoHeight % 2 != 0) videoHeight--;

                if (durationMs <= 0) {
                    notifyError(listener, "Invalid video duration");
                    return;
                }

                BaseOptions.Builder baseOptionsBuilder = BaseOptions.builder()
                        .setModelAssetPath(MODEL_NAME);

                try {
                    baseOptionsBuilder.setDelegate(Delegate.GPU);
                } catch (Exception e) {
                    baseOptionsBuilder.setDelegate(Delegate.CPU);
                }

                PoseLandmarker.PoseLandmarkerOptions options = PoseLandmarker.PoseLandmarkerOptions.builder()
                        .setBaseOptions(baseOptionsBuilder.build())
                        .setMinPoseDetectionConfidence(0.5f)
                        .setMinTrackingConfidence(0.5f)
                        .setMinPosePresenceConfidence(0.5f)
                        .setRunningMode(RunningMode.VIDEO)
                        .build();

                poseLandmarker = PoseLandmarker.createFromOptions(context, options);

                MediaFormat format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, videoWidth, videoHeight);
                format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
                format.setInteger(MediaFormat.KEY_BIT_RATE, 4000000); // 4 Mbps
                format.setInteger(MediaFormat.KEY_FRAME_RATE, 30);
                format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);

                encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC);
                encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
                inputSurface = encoder.createInputSurface();
                encoder.start();

                muxer = new MediaMuxer(skeletonVideoFile.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);

                Paint pointPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                pointPaint.setColor(Color.YELLOW);
                pointPaint.setStyle(Paint.Style.FILL);

                Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                linePaint.setColor(Color.GREEN);
                linePaint.setStyle(Paint.Style.STROKE);
                linePaint.setStrokeWidth(6f);

                Paint bannerPaint = new Paint();
                bannerPaint.setColor(Color.argb(160, 0, 0, 0));

                Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
                textPaint.setColor(Color.WHITE);
                textPaint.setTextAlign(Paint.Align.CENTER);

                int[][] connections = {
                        {11, 12}, {11, 13}, {13, 15}, {12, 14}, {14, 16},
                        {11, 23}, {12, 24}, {23, 24},
                        {23, 25}, {25, 27}, {27, 29}, {29, 31},
                        {24, 26}, {26, 28}, {28, 30}, {30, 32}
                };

                MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();
                int trackIndex = -1;
                boolean muxerStarted = false;
                long frameIndex = 0;

                MediaExtractor extractor = new MediaExtractor();
                extractor.setDataSource(videoFile.getAbsolutePath());
                int videoTrackIndex = -1;
                for (int i = 0; i < extractor.getTrackCount(); i++) {
                    MediaFormat f = extractor.getTrackFormat(i);
                    String mimeStr = f.getString(MediaFormat.KEY_MIME);
                    if (mimeStr != null && mimeStr.startsWith("video/")) {
                        videoTrackIndex = i;
                        break;
                    }
                }
                if (videoTrackIndex >= 0) {
                    extractor.selectTrack(videoTrackIndex);
                }

                while (extractor.getSampleTime() >= 0) {
                    long sampleTimeUs = extractor.getSampleTime();
                    long sampleTimeMs = sampleTimeUs / 1000;

                    Bitmap frameBitmap = retriever.getFrameAtTime(sampleTimeUs, MediaMetadataRetriever.OPTION_CLOSEST);
                    if (frameBitmap != null) {
                        if (frameBitmap.getConfig() != Bitmap.Config.ARGB_8888) {
                            Bitmap argbBitmap = frameBitmap.copy(Bitmap.Config.ARGB_8888, true);
                            frameBitmap.recycle();
                            frameBitmap = argbBitmap;
                        }

                        MPImage mpImage = new BitmapImageBuilder(frameBitmap).build();
                        PoseLandmarkerResult result = poseLandmarker.detectForVideo(mpImage, sampleTimeMs);

                        Canvas canvas = inputSurface.lockCanvas(null);
                        if (canvas != null) {
                            float w = canvas.getWidth();
                            float h = canvas.getHeight();
                            canvas.drawBitmap(frameBitmap, 0, 0, null);

                            // Draw Pose Skeleton
                            if (result != null && !result.landmarks().isEmpty()) {
                                List<NormalizedLandmark> landmarks = result.landmarks().get(0);
                                if (landmarks != null && !landmarks.isEmpty()) {
                                    for (int[] conn : connections) {
                                        if (conn[0] < landmarks.size() && conn[1] < landmarks.size()) {
                                            NormalizedLandmark start = landmarks.get(conn[0]);
                                            NormalizedLandmark end = landmarks.get(conn[1]);
                                            canvas.drawLine(start.x() * w, start.y() * h, end.x() * w, end.y() * h, linePaint);
                                        }
                                    }

                                    for (NormalizedLandmark lm : landmarks) {
                                        canvas.drawCircle(lm.x() * w, lm.y() * h, 8f, pointPaint);
                                    }
                                }
                            }

                            // Burn HR Subtitle Text
                            String srtText = getSrtTextForTimestamp(srtEntries, sampleTimeMs);
                            if (srtText != null && !srtText.isEmpty()) {
                                float bannerHeight = h * 0.06f;
                                canvas.drawRect(0, 0, w, bannerHeight, bannerPaint);
                                textPaint.setTextSize(bannerHeight * 0.45f);
                                canvas.drawText(srtText, w / 2.0f, bannerHeight * 0.65f, textPaint);
                            }

                            inputSurface.unlockCanvasAndPost(canvas);
                        }

                        long ptsUs = (frameIndex * 1_000_000L) / 30L;
                        frameIndex++;

                        trackIndex = drainEncoder(encoder, muxer, bufferInfo, trackIndex, muxerStarted, false, ptsUs);
                        if (trackIndex >= 0) muxerStarted = true;

                        frameBitmap.recycle();
                    }

                    int progress = (int) ((sampleTimeMs * 100) / durationMs);
                    notifyProgress(listener, Math.min(100, progress));

                    extractor.advance();
                }
                try { extractor.release(); } catch (Exception ignored) {}

                encoder.signalEndOfInputStream();
                drainEncoder(encoder, muxer, bufferInfo, trackIndex, muxerStarted, true, (frameIndex * 1_000_000L) / 30L);

                if (context != null) {
                    MediaScannerConnection.scanFile(context, new String[]{skeletonVideoFile.getAbsolutePath()}, null, null);
                }

                notifyCompleted(listener, skeletonVideoFile);

            } catch (Exception e) {
                Log.e(TAG, "Offline video pose encoding failed", e);
                notifyError(listener, e.getMessage());
            } finally {
                try { retriever.release(); } catch (Exception ignored) {}
                if (poseLandmarker != null) { try { poseLandmarker.close(); } catch (Exception ignored) {} }
                if (encoder != null) { try { encoder.stop(); encoder.release(); } catch (Exception ignored) {} }
                if (muxer != null) { try { muxer.stop(); muxer.release(); } catch (Exception ignored) {} }
                if (inputSurface != null) { try { inputSurface.release(); } catch (Exception ignored) {} }
            }
        });
    }

    private int drainEncoder(MediaCodec encoder, MediaMuxer muxer, MediaCodec.BufferInfo bufferInfo, int trackIndex, boolean muxerStarted, boolean endOfStream, long ptsUs) {
        final int TIMEOUT_USEC = 10000;
        while (true) {
            int outputBufferIndex = encoder.dequeueOutputBuffer(bufferInfo, TIMEOUT_USEC);
            if (outputBufferIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) break;
            } else if (outputBufferIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (muxerStarted) {
                    throw new RuntimeException("Format changed twice");
                }
                MediaFormat newFormat = encoder.getOutputFormat();
                trackIndex = muxer.addTrack(newFormat);
                muxer.start();
                muxerStarted = true;
            } else if (outputBufferIndex >= 0) {
                ByteBuffer outputBuffer = encoder.getOutputBuffer(outputBufferIndex);
                if (outputBuffer == null) {
                    throw new RuntimeException("encoderOutputBuffer " + outputBufferIndex + " was null");
                }

                if ((bufferInfo.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                    bufferInfo.size = 0;
                }

                if (bufferInfo.size != 0 && muxerStarted) {
                    outputBuffer.position(bufferInfo.offset);
                    outputBuffer.limit(bufferInfo.offset + bufferInfo.size);
                    bufferInfo.presentationTimeUs = ptsUs; // Lock frame presentation timestamp to 30 FPS
                    muxer.writeSampleData(trackIndex, outputBuffer, bufferInfo);
                }

                encoder.releaseOutputBuffer(outputBufferIndex, false);

                if ((bufferInfo.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                    break;
                }
            }
        }
        return trackIndex;
    }

    private List<SrtEntry> parseSrtFile(File srtFile) {
        List<SrtEntry> list = new ArrayList<>();
        if (srtFile == null || !srtFile.exists()) return list;

        try (BufferedReader reader = new BufferedReader(new FileReader(srtFile))) {
            String line;
            String timeRange = null;
            StringBuilder textBuf = new StringBuilder();

            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) {
                    if (timeRange != null && textBuf.length() > 0) {
                        SrtEntry entry = parseSrtBlock(timeRange, textBuf.toString());
                        if (entry != null) list.add(entry);
                        timeRange = null;
                        textBuf.setLength(0);
                    }
                } else if (line.contains("-->")) {
                    timeRange = line;
                } else if (timeRange != null) {
                    String cleanText = line.replaceAll("<[^>]*>", "").trim();
                    if (!cleanText.isEmpty()) {
                        if (textBuf.length() > 0) textBuf.append(" ");
                        textBuf.append(cleanText);
                    }
                }
            }
            if (timeRange != null && textBuf.length() > 0) {
                SrtEntry entry = parseSrtBlock(timeRange, textBuf.toString());
                if (entry != null) list.add(entry);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to parse SRT file", e);
        }
        return list;
    }

    private SrtEntry parseSrtBlock(String timeRange, String text) {
        try {
            String[] parts = timeRange.split("-->");
            if (parts.length == 2) {
                long startMs = parseSrtTimestamp(parts[0].trim());
                long endMs = parseSrtTimestamp(parts[1].trim());
                return new SrtEntry(startMs, endMs, text);
            }
        } catch (Exception ignored) {}
        return null;
    }

    private long parseSrtTimestamp(String ts) {
        try {
            String[] mainStr = ts.split(",");
            String[] hms = mainStr[0].split(":");
            long hours = Long.parseLong(hms[0]);
            long minutes = Long.parseLong(hms[1]);
            long seconds = Long.parseLong(hms[2]);
            long millis = Long.parseLong(mainStr[1]);
            return (hours * 3600 + minutes * 60 + seconds) * 1000 + millis;
        } catch (Exception e) {
            return 0;
        }
    }

    private String getSrtTextForTimestamp(List<SrtEntry> entries, long currentMs) {
        for (SrtEntry entry : entries) {
            if (currentMs >= entry.startMs && currentMs <= entry.endMs) {
                return entry.text;
            }
        }
        return null;
    }

    private void notifyProgress(ProcessProgressListener listener, int percent) {
        if (listener != null) {
            mainHandler.post(() -> listener.onProgress(percent));
        }
    }

    private void notifyError(ProcessProgressListener listener, String error) {
        if (listener != null) {
            mainHandler.post(() -> listener.onError(error));
        }
    }

    private void notifyCompleted(ProcessProgressListener listener, File skeletonFile) {
        if (listener != null) {
            mainHandler.post(() -> listener.onCompleted(skeletonFile));
        }
    }

    public void shutdown() {
        if (!executor.isShutdown()) {
            executor.shutdown();
        }
    }
}
