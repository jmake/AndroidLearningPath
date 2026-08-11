package spicy.tech.polar;

import android.app.Activity;
import android.widget.TextView;
import android.widget.Button;
import spicy.tech.R;
import spicy.tech.ble.DeviceScannerUI;
import spicy.tech.ble.ConnectionListener;
import spicy.tech.plotter.GraphSurfaceView;
import spicy.tech.plotter.SyntheticECGView;
import spicy.tech.tools.SwipeableButton;

public class PolarUIController {
    private final Activity activity;
    private final PolarConnection polarConnection;
    private int graphState = 0;
    private boolean isDeviceConnected = false;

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

        SwipeableButton toggleButton = activity.findViewById(R.id.button_toggle_graph);
        GraphSurfaceView graphView = activity.findViewById(R.id.polar_surface_id);
        if (graphView != null) {
            graphView.setFunctionView(new SyntheticECGView());
        }
        
        if (toggleButton != null) {
            toggleButton.setText("SyntheticECG");
            toggleButton.setSwipeListener(new SwipeableButton.SwipeListener() {
                @Override
                public void onSwipeLeft() {
                    updateGraphState(1, graphView, toggleButton);
                }

                @Override
                public void onSwipeRight() {
                    updateGraphState(-1, graphView, toggleButton);
                }
            });
        }

        polarConnection.setConnectionListener(new ConnectionListener() {
            @Override
            public void onDeviceConnected(String deviceName) {
                isDeviceConnected = true;
                scannerUI.onDeviceConnected(deviceName);
                activity.runOnUiThread(() -> {
                    graphState = 1;
                    if (toggleButton != null) toggleButton.setText("< HR >");
                    if (graphView != null) {
                        graphView.setFunctionView(polarConnection.getPolarManager().hrBuffer.getAsFunctionView());
                        graphView.resetGraph();
                    }
                });
            }

            @Override
            public void onDeviceDisconnected() {
                isDeviceConnected = false;
                scannerUI.onDeviceDisconnected();
                activity.runOnUiThread(() -> {
                    graphState = 0;
                    if (toggleButton != null) toggleButton.setText("< Math >");
                    if (graphView != null) {
                        graphView.setFunctionView(new SyntheticECGView());
                    }
                });
            }
        });
    }

    private void updateGraphState(int direction, GraphSurfaceView graphView, SwipeableButton toggleButton) {
        graphState += direction;
        
        if (isDeviceConnected) {
            if (graphState > 5) graphState = 1;
            if (graphState < 1) graphState = 5;
        } else {
            if (graphState > 5) graphState = 0;
            if (graphState < 0) graphState = 5;
        }
        
        if (graphState == 0) {
            if (toggleButton != null) toggleButton.setText("< Math >");
            if (graphView != null) graphView.setFunctionView(new SyntheticECGView());
        } else if (graphState == 1) {
            if (toggleButton != null) toggleButton.setText("< HR >");
            if (graphView != null) graphView.setFunctionView(polarConnection.getPolarManager().hrBuffer.getAsFunctionView());
        } else if (graphState == 2) {
            if (toggleButton != null) toggleButton.setText("< ACC >");
            if (graphView != null) graphView.setFunctionView(polarConnection.getPolarManager().accBuffer.getAsFunctionView());
        } else if (graphState == 3) {
            if (toggleButton != null) toggleButton.setText("< ACC_X >");
            if (graphView != null) graphView.setFunctionView(polarConnection.getPolarManager().accXBuffer.getAsFunctionView());
        } else if (graphState == 4) {
            if (toggleButton != null) toggleButton.setText("< ACC_Y >");
            if (graphView != null) graphView.setFunctionView(polarConnection.getPolarManager().accYBuffer.getAsFunctionView());
        } else if (graphState == 5) {
            if (toggleButton != null) toggleButton.setText("< ACC_Z >");
            if (graphView != null) graphView.setFunctionView(polarConnection.getPolarManager().accZBuffer.getAsFunctionView());
        }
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
