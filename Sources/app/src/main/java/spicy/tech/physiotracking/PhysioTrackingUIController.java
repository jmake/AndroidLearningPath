package spicy.tech.physiotracking;

import android.app.Activity;
import android.app.AlertDialog;

public class PhysioTrackingUIController {
    private final Activity activity;

    public PhysioTrackingUIController(Activity activity) {
        this.activity = activity;
    }

    public void onCreate() {
        new AlertDialog.Builder(activity)
            .setTitle("Test Upload")
            .setMessage("Upload file?")
            .setPositiveButton("Yes", (dialog, which) -> {
                UploaderManager.testUpload(activity);
            })
            .setNegativeButton("Cancel", (dialog, which) -> dialog.dismiss())
            .setCancelable(false)
            .show();
    }
}
