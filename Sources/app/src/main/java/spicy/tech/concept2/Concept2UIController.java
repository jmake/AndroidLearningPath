package spicy.tech.concept2;

import android.app.Activity;
import android.widget.TextView;
import android.widget.Button;
import spicy.tech.R;
import spicy.tech.ble.DeviceScannerUI;
import spicy.tech.ble.ConnectionListener;
import spicy.tech.plotter.GraphSurfaceView;
import spicy.tech.plotter.ForceCurveView;

public class Concept2UIController {
    private final Activity activity;
    private final Concept2Connection concept2Connection;
    private int concept2GraphState = 0;

    public Concept2UIController(Activity activity) {
        this.activity = activity;
        this.concept2Connection = new Concept2Connection(activity);
    }

    public void onCreate() {
        TextView concept2LoggerView = activity.findViewById(R.id.concept2_logger_id);
        TextView concept2TimeView = activity.findViewById(R.id.concept2_time_id);
        TextView concept2DistanceView = activity.findViewById(R.id.concept2_distance_id);
        concept2Connection.onCreate(concept2LoggerView, concept2TimeView, concept2DistanceView);
        
        Button concept2ScanButton = activity.findViewById(R.id.concept2_scan_id);
        DeviceScannerUI concept2ScannerUI = new DeviceScannerUI(activity, concept2Connection, concept2ScanButton);

        Button concept2ToggleButton = activity.findViewById(R.id.button_concept2_toggle_graph);
        if (concept2ToggleButton != null) {
            concept2ToggleButton.setOnClickListener(v -> {
                concept2GraphState = (concept2GraphState + 1) % 6;
                GraphSurfaceView graphView = activity.findViewById(R.id.concept2_surface_id);
                ForceCurveView forceCurveView = activity.findViewById(R.id.concept2_force_curve_id);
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
                    concept2ToggleButton.setText("Power >");
                    if (graphView != null) {
                        graphView.setVisibility(android.view.View.VISIBLE);
                        graphView.setFunctionView(concept2Connection.getConcept2Manager().powerBuffer.getAsFunctionView());
                    }
                    if (forceCurveView != null) forceCurveView.setVisibility(android.view.View.GONE);
                } else if (concept2GraphState == 4) {
                    concept2ToggleButton.setText("Force Stream >");
                    if (graphView != null) {
                        graphView.setVisibility(android.view.View.VISIBLE);
                        graphView.setFunctionView(concept2Connection.getConcept2Manager().forceStreamBuffer.getAsFunctionView());
                    }
                    if (forceCurveView != null) forceCurveView.setVisibility(android.view.View.GONE);
                } else if (concept2GraphState == 5) {
                    concept2ToggleButton.setText("Force Curve >");
                    if (graphView != null) graphView.setVisibility(android.view.View.GONE);
                    if (forceCurveView != null) forceCurveView.setVisibility(android.view.View.VISIBLE);
                }
            });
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
                    GraphSurfaceView graphView = activity.findViewById(R.id.concept2_surface_id);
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
}
