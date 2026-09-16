package spicy.tech.videotracking;

import android.view.View;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.camera.video.Quality;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import spicy.tech.R;

public class CameraSettingsDialogHelper {

    public interface Listener {
        void onCameraToggled(boolean isFrontCamera);
        void onQualityChanged(Quality quality, String label);
    }

    public static void showSettingsDialog(
            ComponentActivity activity,
            boolean currentIsFront,
            Quality currentQuality,
            TextView cameraQualityTextView,
            Listener listener) {

        BottomSheetDialog dialog = new BottomSheetDialog(activity);
        View sheetView = activity.getLayoutInflater().inflate(R.layout.camera_settings_bottom_sheet, null);
        dialog.setContentView(sheetView);

        Button btnBack = sheetView.findViewById(R.id.btn_cam_back);
        Button btnFront = sheetView.findViewById(R.id.btn_cam_front);
        Button btnSd = sheetView.findViewById(R.id.btn_quality_sd);
        Button btnHd = sheetView.findViewById(R.id.btn_quality_hd);
        Button btnFhd = sheetView.findViewById(R.id.btn_quality_fhd);
        Button btnHighest = sheetView.findViewById(R.id.btn_quality_highest);

        final boolean[] isFrontHolder = new boolean[]{currentIsFront};
        final Quality[] qualityHolder = new Quality[]{currentQuality};

        Runnable updateButtonStates = () -> {
            if (btnBack != null && btnFront != null) {
                btnBack.setAlpha(isFrontHolder[0] ? 0.5f : 1.0f);
                btnFront.setAlpha(isFrontHolder[0] ? 1.0f : 0.5f);
            }
            if (btnSd != null) btnSd.setAlpha(qualityHolder[0] == Quality.SD ? 1.0f : 0.5f);
            if (btnHd != null) btnHd.setAlpha(qualityHolder[0] == Quality.HD ? 1.0f : 0.5f);
            if (btnFhd != null) btnFhd.setAlpha(qualityHolder[0] == Quality.FHD ? 1.0f : 0.5f);
            if (btnHighest != null) btnHighest.setAlpha(qualityHolder[0] == Quality.HIGHEST ? 1.0f : 0.5f);
        };
        updateButtonStates.run();

        if (btnBack != null) {
            btnBack.setOnClickListener(v -> {
                if (isFrontHolder[0]) {
                    isFrontHolder[0] = false;
                    updateButtonStates.run();
                    if (listener != null) listener.onCameraToggled(false);
                }
            });
        }

        if (btnFront != null) {
            btnFront.setOnClickListener(v -> {
                if (!isFrontHolder[0]) {
                    isFrontHolder[0] = true;
                    updateButtonStates.run();
                    if (listener != null) listener.onCameraToggled(true);
                }
            });
        }

        View.OnClickListener qualityClickListener = v -> {
            String label = "FHD";
            Quality selected = Quality.FHD;
            int id = v.getId();
            if (id == R.id.btn_quality_sd) { selected = Quality.SD; label = "SD"; }
            else if (id == R.id.btn_quality_hd) { selected = Quality.HD; label = "HD"; }
            else if (id == R.id.btn_quality_fhd) { selected = Quality.FHD; label = "FHD"; }
            else if (id == R.id.btn_quality_highest) { selected = Quality.HIGHEST; label = "MAX"; }

            qualityHolder[0] = selected;
            if (cameraQualityTextView != null) {
                cameraQualityTextView.setText(label);
            }
            updateButtonStates.run();
            if (listener != null) listener.onQualityChanged(selected, label);
        };

        if (btnSd != null) btnSd.setOnClickListener(qualityClickListener);
        if (btnHd != null) btnHd.setOnClickListener(qualityClickListener);
        if (btnFhd != null) btnFhd.setOnClickListener(qualityClickListener);
        if (btnHighest != null) btnHighest.setOnClickListener(qualityClickListener);

        dialog.show();
    }
}
