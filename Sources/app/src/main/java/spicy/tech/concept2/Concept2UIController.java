package spicy.tech.concept2;

import android.app.Activity;
import android.widget.TextView;
import android.widget.Button;
import android.widget.PopupMenu;
import android.view.View;
import spicy.tech.R;
import spicy.tech.ble.DeviceScannerUI;
import spicy.tech.ble.ConnectionListener;
import spicy.tech.plotter.GraphSurfaceView;
import spicy.tech.plotter.ForceCurveView;

public class Concept2UIController {
    private final Activity activity;
    private final Concept2Connection concept2Connection;
    private int concept2GraphState = 0;
    private spicy.tech.polar.PolarUIController polarUIController;

    public Concept2UIController(Activity activity) {
        this.activity = activity;
        this.concept2Connection = new Concept2Connection(activity);
    }

    public void setPolarUIController(spicy.tech.polar.PolarUIController polarUIController) {
        this.polarUIController = polarUIController;
    }

    public void onCreate() {
        TextView concept2LoggerView = activity.findViewById(R.id.concept2_logger_id);
        TextView concept2TimeView = activity.findViewById(R.id.concept2_time_id);
        TextView concept2DistanceView = activity.findViewById(R.id.concept2_distance_id);
        concept2Connection.onCreate(concept2LoggerView, concept2TimeView, concept2DistanceView);
        concept2Connection.getConcept2Manager().setContext(activity);
        
        Button concept2ScanButton = activity.findViewById(R.id.concept2_scan_id);
        DeviceScannerUI concept2ScannerUI = new DeviceScannerUI(activity, concept2Connection, concept2ScanButton);

        Button concept2ToggleButton = activity.findViewById(R.id.button_concept2_toggle_graph);
        if (concept2ToggleButton != null) {
            concept2ToggleButton.setEnabled(false);
            concept2ToggleButton.setOnClickListener(v -> showGraphMenu(concept2ToggleButton));
        }

        concept2Connection.getConcept2Manager().setDrawListener(() -> {
            GraphSurfaceView gv = activity.findViewById(R.id.concept2_surface_id);
            if (gv != null) gv.requestDraw();
        });

        concept2Connection.setConnectionListener(new ConnectionListener() {
            @Override
            public void onDeviceConnected(String deviceName) {
                concept2ScannerUI.onDeviceConnected(deviceName);
                concept2Connection.getConcept2Manager().clearBuffers();
                activity.runOnUiThread(() -> {
                    if (concept2ToggleButton != null) {
                        concept2ToggleButton.setEnabled(true);
                    }
                    setGraphState(0, concept2ToggleButton);
                });
            }

            @Override
            public void onDeviceDisconnected() {
                String dataFilePath = concept2Connection.getDataLoggerFilePath();
                String polarHrFilePath = null;
                if (polarUIController != null && polarUIController.getConnection() != null && polarUIController.getConnection().getPolarManager() != null) {
                    polarHrFilePath = polarUIController.getConnection().getPolarManager().getHrLoggerFilePath();
                }

                activity.runOnUiThread(() -> {
                    if (concept2ToggleButton != null) {
                        concept2ToggleButton.setEnabled(false);
                        concept2ToggleButton.setText("---");
                    }
                    Button scanButton = activity.findViewById(R.id.concept2_scan_id);
                    if (scanButton != null) {
                        scanButton.setEnabled(false);
                        scanButton.setBackgroundColor(android.graphics.Color.GRAY);
                        scanButton.setText("Processing...");
                    }
                });

                if (dataFilePath != null) {
                    spicy.tech.physiotracking.FitPostProcessor.processAndUploadConcept2(activity, dataFilePath, polarHrFilePath, () -> {
                        concept2ScannerUI.onDeviceDisconnected();
                    });
                } else {
                    concept2ScannerUI.onDeviceDisconnected();
                }
            }

            @Override
            public void onForceCurveData(java.util.List<Integer> forceData) {
                ForceCurveView forceCurveView = activity.findViewById(R.id.concept2_force_curve_id);
                if (forceCurveView != null) {
                    forceCurveView.setForceData(forceData);
                }
            }

            @Override
            public void onStrokeMetrics(int strokeCount, double driveTime, double recoveryTime) {
                ForceCurveView forceCurveView = activity.findViewById(R.id.concept2_force_curve_id);
                if (forceCurveView != null) {
                    forceCurveView.setStrokeMetrics(strokeCount, driveTime, recoveryTime);
                }
            }
        });
    }

    private void showGraphMenu(Button toggleButton) {
        PopupMenu popup = new PopupMenu(activity, toggleButton);
        popup.getMenu().add(0, 0, 0, "Distance");
        popup.getMenu().add(0, 1, 1, "Pace");
        popup.getMenu().add(0, 2, 2, "Calories");
        popup.getMenu().add(0, 3, 3, "Power");
        popup.getMenu().add(0, 4, 4, "Force Stream");
        popup.getMenu().add(0, 5, 5, "HR");
        popup.getMenu().add(0, 6, 6, "Stroke Rate");
        popup.getMenu().add(0, 7, 7, "Stroke State");
        popup.getMenu().add(0, 8, 8, "Force Curve");

        popup.setOnMenuItemClickListener(item -> {
            int state = item.getItemId();
            setGraphState(state, toggleButton);
            return true;
        });
        popup.show();
    }

    private void setGraphState(int state, Button toggleButton) {
        this.concept2GraphState = state;
        GraphSurfaceView graphView = activity.findViewById(R.id.concept2_surface_id);
        ForceCurveView forceCurveView = activity.findViewById(R.id.concept2_force_curve_id);
        if (state == 0) {
            if (toggleButton != null) toggleButton.setText("Distance");
            if (graphView != null) {
                graphView.setVisibility(View.VISIBLE);
                graphView.setFunctionView(concept2Connection.getConcept2Manager().distanceBuffer.getAsFunctionView());
                graphView.resetGraph();
            }
            if (forceCurveView != null) forceCurveView.setVisibility(View.GONE);
        } else if (state == 1) {
            if (toggleButton != null) toggleButton.setText("Pace");
            if (graphView != null) {
                graphView.setVisibility(View.VISIBLE);
                graphView.setFunctionView(concept2Connection.getConcept2Manager().currentPaceBuffer.getAsFunctionView());
            }
            if (forceCurveView != null) forceCurveView.setVisibility(View.GONE);
        } else if (state == 2) {
            if (toggleButton != null) toggleButton.setText("Calories");
            if (graphView != null) {
                graphView.setVisibility(View.VISIBLE);
                graphView.setFunctionView(concept2Connection.getConcept2Manager().strokeCaloriesBuffer.getAsFunctionView());
            }
            if (forceCurveView != null) forceCurveView.setVisibility(View.GONE);
        } else if (state == 3) {
            if (toggleButton != null) toggleButton.setText("Power");
            if (graphView != null) {
                graphView.setVisibility(View.VISIBLE);
                graphView.setFunctionView(concept2Connection.getConcept2Manager().powerBuffer.getAsFunctionView());
            }
            if (forceCurveView != null) forceCurveView.setVisibility(View.GONE);
        } else if (state == 4) {
            if (toggleButton != null) toggleButton.setText("Force Stream");
            if (graphView != null) {
                graphView.setVisibility(View.VISIBLE);
                graphView.setFunctionView(concept2Connection.getConcept2Manager().forceStreamBuffer.getAsFunctionView());
            }
            if (forceCurveView != null) forceCurveView.setVisibility(View.GONE);
        } else if (state == 5) {
            if (toggleButton != null) toggleButton.setText("HR");
            if (graphView != null) {
                graphView.setVisibility(View.VISIBLE);
                graphView.setFunctionView(concept2Connection.getConcept2Manager().concept2HrBuffer.getAsFunctionView());
            }
            if (forceCurveView != null) forceCurveView.setVisibility(View.GONE);
        } else if (state == 6) {
            if (toggleButton != null) toggleButton.setText("Stroke Rate");
            if (graphView != null) {
                graphView.setVisibility(View.VISIBLE);
                graphView.setFunctionView(concept2Connection.getConcept2Manager().strokeRateBuffer.getAsFunctionView());
            }
            if (forceCurveView != null) forceCurveView.setVisibility(View.GONE);
        } else if (state == 7) {
            if (toggleButton != null) toggleButton.setText("Stroke State");
            if (graphView != null) {
                graphView.setVisibility(View.VISIBLE);
                graphView.setFunctionView(concept2Connection.getConcept2Manager().strokeStateBuffer.getAsFunctionView());
            }
            if (forceCurveView != null) forceCurveView.setVisibility(View.GONE);
        } else if (state == 8) {
            if (toggleButton != null) toggleButton.setText("Force Curve");
            if (graphView != null) graphView.setVisibility(View.GONE);
            if (forceCurveView != null) forceCurveView.setVisibility(View.VISIBLE);
        }
    }
}
