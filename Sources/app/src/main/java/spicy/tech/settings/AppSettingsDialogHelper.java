package spicy.tech.settings;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import com.google.android.material.bottomsheet.BottomSheetDialog;

import spicy.tech.R;

public class AppSettingsDialogHelper {

    public static void showSettingsDialog(Context context, AppSettingsManager settingsManager) {
        BottomSheetDialog dialog = new BottomSheetDialog(context);
        View sheetView = LayoutInflater.from(context).inflate(R.layout.app_settings_bottom_sheet, null);
        dialog.setContentView(sheetView);

        TextView titleTextView = sheetView.findViewById(R.id.txt_settings_title);
        if (titleTextView != null && settingsManager != null) {
            titleTextView.setText(settingsManager.getAppHeaderTitle());
        }

        dialog.show();
    }
}
