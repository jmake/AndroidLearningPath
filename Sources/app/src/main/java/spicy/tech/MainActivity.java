package spicy.tech;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.polar.sdk.api.errors.PolarInvalidArgument;

import spicy.tech.polar.PolarConnection;
import spicy.tech.tools.FileLogger;

public class MainActivity extends Activity {
    private static final String TAG = "MainActivity";
    private static final int CREATE_FILE_REQUEST = 100;

    private TextView textViewBody = null;
    private TextView textViewFooter = null;

    private FileLogger fileLogger = null;
    private PolarConnection polarConnection = null;

    private int row = 0;
    private long time0 = 0;
    private Thread loggingThread = null;
    private volatile boolean logging = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LayoutOnCreate();
        ResetButtonOnCreate();
        ToggleButtonOnCreate();
        LayoutSetText("onCreate");

        // LoggingThreadOnCreate();
        PolarConnectionOnCreate();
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

        PolarConnectionOnRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        LoggingThreadOnDestroy();
        PolarConnectionOnDestroy();
    }

    // Layout
    private void LayoutOnCreate() {
        setContentView(R.layout.activity_main);

        textViewBody = findViewById(R.id.polar_logger_id);
        // String msg = "Ready ...";
        // textViewBody.setText(msg);

        textViewFooter = null;
    }

    private void ResetButtonOnCreate() {
        android.widget.Button resetButton = findViewById(R.id.button_reset);
        spicy.tech.plotter.GraphSurfaceView graphView = findViewById(R.id.polar_surface_id);
        resetButton.setOnClickListener(v -> graphView.resetGraph());
    }

    private int graphState = 0;
    private int concept2GraphState = 0;
    private void ToggleButtonOnCreate() {
        android.widget.Button toggleButton = findViewById(R.id.button_toggle_graph);
        spicy.tech.plotter.GraphSurfaceView graphView = findViewById(R.id.polar_surface_id);
        graphView.setFunctionView(new spicy.tech.plotter.SyntheticECGView());
        toggleButton.setText("Math >");
        
        toggleButton.setOnClickListener(v -> {
            graphState = (graphState + 1) % 6;
            
            if (polarConnection != null && polarConnection.getPolarManager() != null) {
                if (graphState == 0) {
                    toggleButton.setText("Math >");
                    graphView.setFunctionView(new spicy.tech.plotter.SyntheticECGView());
                } else if (graphState == 1) {
                    toggleButton.setText("HR >");
                    graphView.setFunctionView(polarConnection.getPolarManager().hrBuffer.getAsFunctionView());
                } else if (graphState == 2) {
                    toggleButton.setText("ACC >");
                    graphView.setFunctionView(polarConnection.getPolarManager().accBuffer.getAsFunctionView());
                } else if (graphState == 3) {
                    toggleButton.setText("ACC_X >");
                    graphView.setFunctionView(polarConnection.getPolarManager().accXBuffer.getAsFunctionView());
                } else if (graphState == 4) {
                    toggleButton.setText("ACC_Y >");
                    graphView.setFunctionView(polarConnection.getPolarManager().accYBuffer.getAsFunctionView());
                } else if (graphState == 5) {
                    toggleButton.setText("ACC_Z >");
                    graphView.setFunctionView(polarConnection.getPolarManager().accZBuffer.getAsFunctionView());
                }
            } else {
                graphState = 0;
                toggleButton.setText("Math (Connect Device First) >");
                graphView.setFunctionView(new spicy.tech.plotter.SyntheticECGView());
            }
        });
    }

    private void LayoutSetText(String msg) {
        Log.d(TAG, "[" + TAG + "] " + msg);

        if (textViewFooter == null)
            return;
        textViewFooter.setText(msg);
    }

    // PolarConnection
    private void PolarConnectionOnCreate() {
        polarConnection = new PolarConnection(this);
        
        TextView textViewAcc = findViewById(R.id.polar_acc_id);
        TextView textViewHr = findViewById(R.id.polar_hr_id);
        polarConnection.onCreate(textViewBody, textViewAcc, textViewHr);
        
        android.view.View viewAccColor = findViewById(R.id.polar_acc_color_id);
        if (viewAccColor != null) {
            polarConnection.getPolarManager().setViewAccColor(viewAccColor);
        }
        
        polarConnection.getPolarManager().setDrawListener(() -> {
            spicy.tech.plotter.GraphSurfaceView gv = findViewById(R.id.polar_surface_id);
            if (gv != null) gv.requestDraw();
        });

        android.widget.Button scanButton = findViewById(R.id.polar_scan_id);
        spicy.tech.ble.DeviceScannerUI scannerUI = new spicy.tech.ble.DeviceScannerUI(this, polarConnection, scanButton);

        spicy.tech.concept2.Concept2Connection concept2Connection = new spicy.tech.concept2.Concept2Connection(this);
        TextView concept2LoggerView = findViewById(R.id.concept2_logger_id);
        TextView concept2TimeView = findViewById(R.id.concept2_time_id);
        TextView concept2DistanceView = findViewById(R.id.concept2_distance_id);
        concept2Connection.onCreate(concept2LoggerView, concept2TimeView, concept2DistanceView);
        android.widget.Button concept2ScanButton = findViewById(R.id.concept2_scan_id);
        spicy.tech.ble.DeviceScannerUI concept2ScannerUI = new spicy.tech.ble.DeviceScannerUI(this, concept2Connection, concept2ScanButton);

        android.widget.Button concept2ToggleButton = findViewById(R.id.button_concept2_toggle_graph);
        if (concept2ToggleButton != null) {
            concept2ToggleButton.setOnClickListener(v -> {
                concept2GraphState = (concept2GraphState + 1) % 4;
                spicy.tech.plotter.GraphSurfaceView graphView = findViewById(R.id.concept2_surface_id);
                spicy.tech.plotter.ForceCurveView forceCurveView = findViewById(R.id.concept2_force_curve_id);
                if (concept2GraphState == 0) {
                    concept2ToggleButton.setText("Distance >");
                    if (graphView != null) {
                        graphView.setVisibility(android.view.View.VISIBLE);
                        graphView.setFunctionView(concept2Connection.getConcept2Manager().distanceBuffer.getAsFunctionView());
                    }
                    if (forceCurveView != null) forceCurveView.setVisibility(android.view.View.GONE);
                } else if (concept2GraphState == 1) {
                    concept2ToggleButton.setText("Pace >");
                    if (graphView != null) {
                        graphView.setVisibility(android.view.View.VISIBLE);
                        graphView.setFunctionView(concept2Connection.getConcept2Manager().currentPaceBuffer.getAsFunctionView());
                    }
                    if (forceCurveView != null) forceCurveView.setVisibility(android.view.View.GONE);
                } else if (concept2GraphState == 2) {
                    concept2ToggleButton.setText("Calories >");
                    if (graphView != null) {
                        graphView.setVisibility(android.view.View.VISIBLE);
                        graphView.setFunctionView(concept2Connection.getConcept2Manager().strokeCaloriesBuffer.getAsFunctionView());
                    }
                    if (forceCurveView != null) forceCurveView.setVisibility(android.view.View.GONE);
                } else if (concept2GraphState == 3) {
                    concept2ToggleButton.setText("Force Curve >");
                    if (graphView != null) graphView.setVisibility(android.view.View.GONE);
                    if (forceCurveView != null) forceCurveView.setVisibility(android.view.View.VISIBLE);
                }
            });
        }

        concept2Connection.getConcept2Manager().setDrawListener(() -> {
            spicy.tech.plotter.GraphSurfaceView gv = findViewById(R.id.concept2_surface_id);
            if (gv != null) gv.requestDraw();
        });

        concept2Connection.setConnectionListener(new spicy.tech.ble.ConnectionListener() {
            @Override
            public void onDeviceConnected(String deviceName) {
                concept2ScannerUI.onDeviceConnected(deviceName);
                concept2Connection.getConcept2Manager().clearBuffers();
                runOnUiThread(() -> {
                    spicy.tech.plotter.GraphSurfaceView graphView = findViewById(R.id.concept2_surface_id);
                    if (graphView != null) {
                        graphView.setFunctionView(concept2Connection.getConcept2Manager().distanceBuffer.getAsFunctionView());
                        graphView.resetGraph();
                    }
                });
            }

            @Override
            public void onDeviceDisconnected() {
                concept2ScannerUI.onDeviceDisconnected();
            }

            @Override
            public void onForceCurveData(java.util.List<Integer> forceData) {
                spicy.tech.plotter.ForceCurveView forceCurveView = findViewById(R.id.concept2_force_curve_id);
                if (forceCurveView != null) {
                    forceCurveView.setForceData(forceData);
                }
            }

            @Override
            public void onStrokeMetrics(int strokeCount, double driveTime, double recoveryTime) {
                spicy.tech.plotter.ForceCurveView forceCurveView = findViewById(R.id.concept2_force_curve_id);
                if (forceCurveView != null) {
                    forceCurveView.setStrokeMetrics(strokeCount, driveTime, recoveryTime);
                }
            }
        });

        polarConnection.setConnectionListener(new spicy.tech.ble.ConnectionListener() {
            @Override
            public void onDeviceConnected(String deviceName) {
                scannerUI.onDeviceConnected(deviceName);
                runOnUiThread(() -> {
                    graphState = 1;
                    android.widget.Button toggleButton = findViewById(R.id.button_toggle_graph);
                    toggleButton.setText("HR >");
                    spicy.tech.plotter.GraphSurfaceView graphView = findViewById(R.id.polar_surface_id);
                    graphView.setFunctionView(polarConnection.getPolarManager().hrBuffer.getAsFunctionView());
                    graphView.resetGraph();
                });
            }

            @Override
            public void onDeviceDisconnected() {
                scannerUI.onDeviceDisconnected();
                runOnUiThread(() -> {
                    graphState = 0;
                    android.widget.Button toggleButton = findViewById(R.id.button_toggle_graph);
                    toggleButton.setText("Math >");
                    spicy.tech.plotter.GraphSurfaceView graphView = findViewById(R.id.polar_surface_id);
                    graphView.setFunctionView(new spicy.tech.plotter.SyntheticECGView());
                });
            }
        });
    }

    private void PolarConnectionOnRequestPermissionsResult(
            int requestCode,
            @NonNull String[] permissions,
            @NonNull int[] grantResults) {
        if (polarConnection == null)
            return;

        polarConnection.onRequestPermissionsResult(requestCode, permissions, grantResults);
    }

    private void PolarConnectionOnDestroy() {
        if (polarConnection == null)
            return;

        try {
            polarConnection.onDestroy();
        } catch (PolarInvalidArgument e) {
            throw new RuntimeException(e);
        }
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
                // textView.setText( msg );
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

} // MainActivity