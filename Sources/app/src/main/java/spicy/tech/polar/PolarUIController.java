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

        Button toggleButton = activity.findViewById(R.id.button_polar_1);
        GraphSurfaceView graphView = activity.findViewById(R.id.polar_surface_id);
        if (graphView != null) {
            graphView.setFunctionView(new SyntheticECGView());
        }
        
        if (toggleButton != null) {
            toggleButton.setText("SyntheticECG");
            toggleButton.setEnabled(false);
            toggleButton.setOnClickListener(v -> showGraphMenu(toggleButton, graphView));
        }

        spicy.tech.physiotracking.LapManager.getInstance().bindButton(activity, R.id.button_polar_3);
        spicy.tech.physiotracking.LapManager.getInstance().setActiveLogger(polarConnection.getPolarManager().hrLogger);

        polarConnection.setConnectionListener(new ConnectionListener() {
            @Override
            public void onDeviceConnected(String deviceName) {
                isDeviceConnected = true;
                spicy.tech.physiotracking.LapManager.getInstance().setConnected(true);
                spicy.tech.aispeech.TextToSpeechManager.getInstance(activity.getApplicationContext()).speak("Polar device connected");
                scannerUI.onDeviceConnected(deviceName);
                activity.runOnUiThread(() -> {
                    if (toggleButton != null) toggleButton.setEnabled(true);
                    setGraphState(1, graphView, toggleButton);
                });
            }

            @Override
            public void onDeviceDisconnected() {
                isDeviceConnected = false;
                spicy.tech.physiotracking.LapManager.getInstance().setConnected(false);
                spicy.tech.aispeech.TextToSpeechManager.getInstance(activity.getApplicationContext()).speak("Polar device disconnected");
                scannerUI.onDeviceDisconnected();
                activity.runOnUiThread(() -> {
                    if (toggleButton != null) toggleButton.setEnabled(false);
                    setGraphState(0, graphView, toggleButton);
                });
            }
        });
    }

    private void showGraphMenu(Button toggleButton, GraphSurfaceView graphView) {
        android.widget.PopupMenu popup = new android.widget.PopupMenu(activity, toggleButton);
        if (!isDeviceConnected) {
            popup.getMenu().add(0, 0, 0, "SyntheticECG");
        }
        popup.getMenu().add(0, 1, 1, "HR");
        popup.getMenu().add(0, 2, 2, "ACC");
        popup.getMenu().add(0, 3, 3, "ACC_X");
        popup.getMenu().add(0, 4, 4, "ACC_Y");
        popup.getMenu().add(0, 5, 5, "ACC_Z");
        popup.getMenu().add(0, 6, 6, "ACC_XYZ");

        popup.setOnMenuItemClickListener(item -> {
            int state = item.getItemId();
            setGraphState(state, graphView, toggleButton);
            return true;
        });
        popup.show();
    }

    private void setGraphState(int state, GraphSurfaceView graphView, Button toggleButton) {
        this.graphState = state;
        
        if (graphState == 0) {
            if (toggleButton != null) toggleButton.setText("SyntheticECG");
            if (graphView != null) graphView.setFunctionView(new SyntheticECGView());
        } else if (graphState == 1) {
            if (toggleButton != null) toggleButton.setText("HR");
            if (graphView != null) {
                graphView.setFunctionView(polarConnection.getPolarManager().dataRouter.hrBuffer.getAsFunctionView());
                graphView.resetGraph();
            }
        } else if (graphState == 2) {
            if (toggleButton != null) toggleButton.setText("ACC");
            if (graphView != null) graphView.setFunctionView(polarConnection.getPolarManager().dataRouter.accBuffer.getAsFunctionView());
        } else if (graphState == 3) {
            if (toggleButton != null) toggleButton.setText("ACC_X");
            if (graphView != null) graphView.setFunctionView(polarConnection.getPolarManager().dataRouter.accXBuffer.getAsFunctionView());
        } else if (graphState == 4) {
            if (toggleButton != null) toggleButton.setText("ACC_Y");
            if (graphView != null) graphView.setFunctionView(polarConnection.getPolarManager().dataRouter.accYBuffer.getAsFunctionView());
        } else if (graphState == 5) {
            if (toggleButton != null) toggleButton.setText("ACC_Z");
            if (graphView != null) {
                spicy.tech.plotter.FunctionView zCompositeView = new spicy.tech.plotter.FunctionView(polarConnection.getPolarManager().dataRouter.accZBuffer::getValueAtTime, -1.2f, 1.1f, android.graphics.Color.BLUE);
                zCompositeView.addSignal(polarConnection.getPolarManager().dataRouter.accZFilteredBuffer::getValueAtTime, android.graphics.Color.RED);
                zCompositeView.setTimeProvider(polarConnection.getPolarManager().dataRouter.accZBuffer::getLatestTime);
                zCompositeView.addHorizontalLine(1f, android.graphics.Color.BLACK, 4f);
                zCompositeView.addHorizontalLine(-1f, android.graphics.Color.BLACK, 4f);
                zCompositeView.addHorizontalLine(0f, android.graphics.Color.BLACK, 2f);
                graphView.setFunctionView(zCompositeView);
            }
        } else if (graphState == 6) {
            if (toggleButton != null) toggleButton.setText("ACC_XYZ");
            if (graphView != null) {
                spicy.tech.plotter.FunctionView xyzView = new spicy.tech.plotter.FunctionView(null, -1.2f, 1.1f, android.graphics.Color.BLACK);
                xyzView.addSignal(polarConnection.getPolarManager().dataRouter.accXBuffer::getValueAtTime, android.graphics.Color.RED);
                xyzView.addSignal(polarConnection.getPolarManager().dataRouter.accYBuffer::getValueAtTime, android.graphics.Color.GREEN);
                xyzView.addSignal(polarConnection.getPolarManager().dataRouter.accZBuffer::getValueAtTime, android.graphics.Color.BLUE);
                xyzView.setTimeProvider(polarConnection.getPolarManager().dataRouter.accXBuffer::getLatestTime);
                xyzView.addHorizontalLine(1f, android.graphics.Color.BLACK, 4f);
                xyzView.addHorizontalLine(-1f, android.graphics.Color.BLACK, 4f);
                xyzView.addHorizontalLine(0f, android.graphics.Color.BLACK, 2f);
                graphView.setFunctionView(xyzView);
            }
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
