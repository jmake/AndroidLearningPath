package spicy.tech.videotracking;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.os.SystemClock;
import android.util.Log;

import androidx.camera.core.ImageProxy;

import com.google.mediapipe.framework.image.BitmapImageBuilder;
import com.google.mediapipe.framework.image.MPImage;
import com.google.mediapipe.tasks.core.BaseOptions;
import com.google.mediapipe.tasks.core.Delegate;
import com.google.mediapipe.tasks.vision.core.RunningMode;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker;
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult;

public class PoseLandmarkerHelper {

    private static final String TAG = "PoseLandmarkerHelper";
    private static final String MODEL_NAME = "pose_landmarker_full.task";

    public interface LandmarkerListener {
        void onError(String error);
        void onResults(ResultBundle resultBundle);
    }

    public static class ResultBundle {
        public final PoseLandmarkerResult results;
        public final int inputImageWidth;
        public final int inputImageHeight;
        public final long inferenceTimeMs;

        public ResultBundle(PoseLandmarkerResult results, int inputImageWidth, int inputImageHeight, long inferenceTimeMs) {
            this.results = results;
            this.inputImageWidth = inputImageWidth;
            this.inputImageHeight = inputImageHeight;
            this.inferenceTimeMs = inferenceTimeMs;
        }
    }

    private final Context context;
    private final LandmarkerListener listener;
    private PoseLandmarker poseLandmarker;

    public PoseLandmarkerHelper(Context context, LandmarkerListener listener) {
        this.context = context;
        this.listener = listener;
        setupPoseLandmarker();
    }

    public void setupPoseLandmarker() {
        try {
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
                    .setRunningMode(RunningMode.LIVE_STREAM)
                    .setResultListener(this::returnLivestreamResult)
                    .setErrorListener(this::returnLivestreamError)
                    .build();

            poseLandmarker = PoseLandmarker.createFromOptions(context, options);
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize PoseLandmarker", e);
            if (listener != null) {
                listener.onError("PoseLandmarker init error: " + e.getMessage());
            }
        }
    }

    public void detectLiveStreamFrame(ImageProxy imageProxy, boolean isFrontCamera) {
        if (poseLandmarker == null) {
            imageProxy.close();
            return;
        }

        long frameTime = SystemClock.uptimeMillis();
        Bitmap bitmap = imageProxyToBitmap(imageProxy, isFrontCamera);
        imageProxy.close();

        if (bitmap != null) {
            MPImage mpImage = new BitmapImageBuilder(bitmap).build();
            poseLandmarker.detectAsync(mpImage, frameTime);
        }
    }

    private Bitmap imageProxyToBitmap(ImageProxy imageProxy, boolean isFrontCamera) {
        try {
            Bitmap bitmap = imageProxy.toBitmap();
            int rotationDegrees = imageProxy.getImageInfo().getRotationDegrees();
            Matrix matrix = new Matrix();
            matrix.postRotate(rotationDegrees);
            if (isFrontCamera) {
                matrix.postScale(-1.0f, 1.0f, bitmap.getWidth() / 2.0f, bitmap.getHeight() / 2.0f);
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.getWidth(), bitmap.getHeight(), matrix, true);
        } catch (Exception e) {
            Log.e(TAG, "Failed to convert ImageProxy to Bitmap", e);
            return null;
        }
    }

    private void returnLivestreamResult(PoseLandmarkerResult result, MPImage input) {
        long finishTimeMs = SystemClock.uptimeMillis();
        long inferenceTime = finishTimeMs - result.timestampMs();
        if (listener != null) {
            listener.onResults(new ResultBundle(result, input.getWidth(), input.getHeight(), inferenceTime));
        }
    }

    private void returnLivestreamError(RuntimeException error) {
        Log.e(TAG, "PoseLandmarker livestream error", error);
        if (listener != null) {
            listener.onError(error.getMessage());
        }
    }

    public void close() {
        if (poseLandmarker != null) {
            poseLandmarker.close();
            poseLandmarker = null;
        }
    }
}
