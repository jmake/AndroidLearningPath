package spicy.tech;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.polar.sdk.api.errors.PolarInvalidArgument;

import spicy.tech.polar.PolarUIController;
import spicy.tech.concept2.Concept2UIController;
import spicy.tech.tools.FileLogger;

public class MainActivity extends Activity {
    private static final String TAG = "MainActivity";
    private static final int CREATE_FILE_REQUEST = 100;

    private TextView textViewFooter = null;

    private FileLogger fileLogger = null;
    
    private PolarUIController polarUIController;
    private Concept2UIController concept2UIController;
    private spicy.tech.aispeech.AISpeechUIController aiSpeechUIController;

    private int row = 0;
    private long time0 = 0;
    private Thread loggingThread = null;
    private volatile boolean logging = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LayoutOnCreate();
        ResetButtonOnCreate();
        LayoutSetText("onCreate");

        // LoggingThreadOnCreate();
        
        polarUIController = new PolarUIController(this);
        polarUIController.onCreate();
        
        concept2UIController = new Concept2UIController(this);
        concept2UIController.onCreate();
        
        aiSpeechUIController = new spicy.tech.aispeech.AISpeechUIController(this);
        aiSpeechUIController.onCreate();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == CREATE_FILE_REQUEST && resultCode == RESULT_OK && data != null) {
            LoggingThreadOnActivityResult(data);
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
        LoggingThreadOnDestroy();
        
        spicy.tech.aispeech.TextToSpeechManager.getInstance(getApplicationContext()).shutdown();
        
        if (polarUIController != null) {
            try {
                polarUIController.onDestroy();
            } catch (PolarInvalidArgument e) {
                throw new RuntimeException(e);
            }
        }
    }

    // Layout
    private void LayoutOnCreate() {
        setContentView(R.layout.activity_main);
        textViewFooter = null;
    }

    private void ResetButtonOnCreate() {
        android.widget.Button resetButton = findViewById(R.id.button_reset);
        spicy.tech.plotter.GraphSurfaceView graphView = findViewById(R.id.polar_surface_id);
        resetButton.setOnClickListener(v -> graphView.resetGraph());

        android.view.ViewGroup root = (android.view.ViewGroup) graphView.getParent();
        spicy.tech.plotter.FullScreenManager fullScreenManager = new spicy.tech.plotter.FullScreenManager(this, root, graphView);
        graphView.setOnDoubleTapListener(fullScreenManager::toggleFullScreen);
    }

    private void LayoutSetText(String msg) {
        Log.d(TAG, "[" + TAG + "] " + msg);

        if (textViewFooter == null)
            return;
        textViewFooter.setText(msg);
    }

    // LoggingThread
    private void LoggingThreadOnCreate() {
        fileLogger = new FileLogger(this);
        startActivityForResult(fileLogger.createFilePickerIntent(), CREATE_FILE_REQUEST);
    }

    private void LoggingThreadOnActivityResult(Intent data) {
        if (fileLogger == null)
            return;

        time0 = System.currentTimeMillis();
        fileLogger.setFileUri(data.getData());
        fileLogger.append("time;value1;value2;value3");
        LoggingThreadStart();
    }

    private void LoggingThreadStart() {
        if (fileLogger == null)
            return;

        logging = true;
        loggingThread = new Thread(() -> {
            String msg = "";
            while (logging) {
                long time = System.currentTimeMillis();
                long value1 = time - time0;
                int value2 = row;
                double value3 = Math.sin(2.0 * Math.PI * value1 / 1000.0);

                msg = time + ";" + value1 + ";" + value2 + ";" + value3;
                fileLogger.append(msg);
                row++;

                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        loggingThread.start();
    }

    protected void LoggingThreadOnDestroy() {
        if (loggingThread == null)
            return;

        logging = false;
        loggingThread.interrupt();
    }
}