package spicy.tech;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.polar.sdk.api.errors.PolarInvalidArgument;

import androidx.activity.ComponentActivity;

import spicy.tech.polar.PolarUIController;
import spicy.tech.concept2.Concept2UIController;
import spicy.tech.tools.FileLogger;
import spicy.tech.videotracking.VideoRecordingController;

public class MainActivity extends ComponentActivity {
    private static final String TAG = "MainActivity";

    private TextView textViewFooter = null;
    private spicy.tech.tools.FileLoggerController fileLoggerController;
    
    private PolarUIController polarUIController;
    private Concept2UIController concept2UIController;
    private spicy.tech.aispeech.AISpeechUIController aiSpeechUIController;
    private spicy.tech.physiotracking.PhysioTrackingUIController physioTrackingUIController;
    private VideoRecordingController videoRecordingController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LayoutOnCreate();
        ResetButtonOnCreate();
        LayoutSetText("onCreate");
        
        polarUIController = new PolarUIController(this);
        polarUIController.onCreate();
        
        concept2UIController = new Concept2UIController(this);
        concept2UIController.setPolarUIController(polarUIController);
        concept2UIController.onCreate();
        
        aiSpeechUIController = new spicy.tech.aispeech.AISpeechUIController(this);
        aiSpeechUIController.onCreate();
        
        physioTrackingUIController = new spicy.tech.physiotracking.PhysioTrackingUIController(this);
        physioTrackingUIController.onCreate();

        videoRecordingController = new VideoRecordingController(this);
        videoRecordingController.setPolarUIController(polarUIController);
        videoRecordingController.onCreate();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == spicy.tech.tools.FileLoggerController.CREATE_FILE_REQUEST && resultCode == RESULT_OK && data != null) {
            if (fileLoggerController != null) {
                fileLoggerController.onActivityResult(data);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (polarUIController != null) {
            polarUIController.onRequestPermissionsResult(requestCode, permissions, grantResults);
        }
        if (aiSpeechUIController != null) {
            aiSpeechUIController.onRequestPermissionsResult(requestCode, permissions, grantResults);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (fileLoggerController != null) {
            fileLoggerController.onDestroy();
        }
        
        spicy.tech.aispeech.TextToSpeechManager.getInstance(getApplicationContext()).shutdown();
        
        if (polarUIController != null) {
            try {
                polarUIController.onDestroy();
            } catch (PolarInvalidArgument e) {
                throw new RuntimeException(e);
            }
        }

        if (videoRecordingController != null) {
            videoRecordingController.onDestroy();
        }
    }

    // Layout
    private void LayoutOnCreate() {
        setContentView(R.layout.activity_main);
        textViewFooter = null;
        TextView headerView = findViewById(R.id.header_id);
        if (headerView != null) {
            spicy.tech.settings.AppSettingsManager settingsManager = new spicy.tech.settings.AppSettingsManager(this);
            headerView.setText(settingsManager.getAppHeaderTitle());
            headerView.setOnClickListener(v -> spicy.tech.settings.AppSettingsDialogHelper.showSettingsDialog(this, settingsManager));
        }
    }

    private void ResetButtonOnCreate() {
        spicy.tech.plotter.GraphSurfaceView graphView = findViewById(R.id.polar_surface_id);
        if (graphView != null) {
            android.view.ViewGroup root = (android.view.ViewGroup) graphView.getParent();
            spicy.tech.plotter.FullScreenManager fullScreenManager = new spicy.tech.plotter.FullScreenManager(this, root, graphView);
            graphView.setOnDoubleTapListener(fullScreenManager::toggleFullScreen);
        }
    }

    private void LayoutSetText(String msg) {
        Log.d(TAG, "[" + TAG + "] " + msg);

        if (textViewFooter == null)
            return;
        textViewFooter.setText(msg);
    }

}
