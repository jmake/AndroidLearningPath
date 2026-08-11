package spicy.tech.polar;

import android.app.Activity;
import android.widget.TextView;
import android.widget.Button;
import spicy.tech.R;
import spicy.tech.ble.DeviceScannerUI;
import spicy.tech.ble.ConnectionListener;
import spicy.tech.plotter.GraphSurfaceView;
import spicy.tech.plotter.SyntheticECGView;

public class PolarUIController {
    private final Activity activity;
    private final PolarConnection polarConnection;
    private int graphState = 0;

    public PolarUIController(Activity activity) {
        this.activity = activity;
        this.polarConnection = new PolarConnection(activity);
    }

    public PolarConnection getConnection() {
        return polarConnection;
    }

    public void onCreate() {
        TextView textViewBody = activity.findViewById(R.id.polar_logger_id);
        TextView textViewAcc = activity.findViewById(R.id.polar_acc_id);
        TextView textViewHr = activity.findViewById(R.id.polar_hr_id);
        polarConnection.onCreate(textViewBody, textViewAcc, textViewHr);
        
        android.view.View viewAccColor = activity.findViewById(R.id.polar_acc_color_id);
        if (viewAccColor != null) {
            polarConnection.getPolarManager().setViewAccColor(viewAccColor);
        }
        
        polarConnection.getPolarManager().setDrawListener(() -> {
            GraphSurfaceView gv = activity.findViewById(R.id.polar_surface_id);
            if (gv != null) gv.requestDraw();
        });

        Button scanButton = activity.findViewById(R.id.polar_scan_id);
        DeviceScannerUI scannerUI = new DeviceScannerUI(activity, polarConnection, scanButton);

        Button toggleButton = activity.findViewById(R.id.button_toggle_graph);
        GraphSurfaceView graphView = activity.findViewById(R.id.polar_surface_id);
        if (graphView != null) {
            graphView.setFunctionView(new SyntheticECGView());
        }
        
        if (toggleButton != null) {
            toggleButton.setText("Math >");
            toggleButton.setOnClickListener(v -> {
                graphState = (graphState + 1) % 6;
                if (polarConnection != null && polarConnection.getPolarManager() != null) {
                    if (graphState == 0) {
                        toggleButton.setText("Math >");
                        graphView.setFunctionView(new SyntheticECGView());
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
                    graphView.setFunctionView(new SyntheticECGView());
                }
            });
        }

        polarConnection.setConnectionListener(new ConnectionListener() {
            @Override
            public void onDeviceConnected(String deviceName) {
                scannerUI.onDeviceConnected(deviceName);
                activity.runOnUiThread(() -> {
                    graphState = 1;
                    if (toggleButton != null) toggleButton.setText("HR >");
                    if (graphView != null) {
                        graphView.setFunctionView(polarConnection.getPolarManager().hrBuffer.getAsFunctionView());
                        graphView.resetGraph();
                    }
                });
            }

            @Override
            public void onDeviceDisconnected() {
                scannerUI.onDeviceDisconnected();
                activity.runOnUiThread(() -> {
                    graphState = 0;
                    if (toggleButton != null) toggleButton.setText("Math >");
                    if (graphView != null) {
                        graphView.setFunctionView(new SyntheticECGView());
                    }
                });
            }
        });
    }

    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (polarConnection != null) {
            polarConnection.onRequestPermissionsResult(requestCode, permissions, grantResults);
        }
    }

    public void onDestroy() throws com.polar.sdk.api.errors.PolarInvalidArgument {
        if (polarConnection != null) {
            polarConnection.onDestroy();
        }
    }
}
