// Candidate to be refactored
package spicy.tech.concept2;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.content.Context;
import android.widget.TextView;
import android.os.ParcelUuid;
import android.util.Log;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import spicy.tech.ble.BleGattManager;
import spicy.tech.ble.DeviceConnection;
import spicy.tech.ble.ConnectionListener;
import spicy.tech.ble.DeviceInfo;
import io.reactivex.rxjava3.core.Observable;

/**
 * Never delete this section, even if the implementation is finished!
 * 
 * Concept2 BLE Connection Manager.
 * 
 * TODOs derived from prototype analysis:
 * 1. Create the BLE connection:
 *    - Base UUID: ce06XXXX-43e5-11e4-916c-0800200c9a66
 *    - Connect to Rowing Service: 0030
 *    - Subscribe to General Status Characteristic: 0031
 * 2. Decode and write received information to files:
 *    - Payload is Uint8Array
 *    - Time elapsed: bytes 0-2 (LSB first) * 0.01
 *    - Distance: bytes 3-5 (LSB first) * 0.1
 *    - Log Format: [Android_Timestamp, Concept2_RawTime, Distance]
 * 3. Create real-time 2D plots for the data streaming.
 *
 * 4. See for details
 *    - app\concept2_manager.md
 *    - 'https://github.com/jmake/GlitchBackUp/blob/main/SpyciTech-2025-08-28/Concept2/connection_e.html'
 * 
 */
public class Concept2Connection implements DeviceConnection {

    private static final String TAG = "Concept2Connection";
    public static final UUID C2_BASE_SERVICE_UUID = UUID.fromString("ce060000-43e5-11e4-916c-0800200c9a66");
    public static final UUID C2_ROWING_SERVICE_UUID = UUID.fromString("ce060030-43e5-11e4-916c-0800200c9a66");
    public static final UUID C2_ROWING_STATUS_CHAR_UUID = UUID.fromString("ce060031-43e5-11e4-916c-0800200c9a66");
    public static final UUID C2_ADDITIONAL_STATUS1_CHAR_UUID = UUID.fromString("ce060032-43e5-11e4-916c-0800200c9a66");
    public static final UUID C2_STROKE_DATA_CHAR_UUID = UUID.fromString("ce060035-43e5-11e4-916c-0800200c9a66");
    public static final UUID C2_ADDITIONAL_STROKE_DATA_CHAR_UUID = UUID.fromString("ce060036-43e5-11e4-916c-0800200c9a66");
    public static final UUID C2_FORCE_CURVE_CHAR_UUID = UUID.fromString("ce06003d-43e5-11e4-916c-0800200c9a66");

    private final Context context;
    private ConnectionListener listener;
    private BluetoothAdapter bluetoothAdapter;
    private BluetoothLeScanner bleScanner;
    private BleGattManager bleGattManager;
    private String currentDeviceName = "Unknown PM5";
    private final Concept2Logger dataLogger = new Concept2Logger();
    private final Concept2Logger forceCurveLogger = new Concept2Logger();
    private final Concept2Logger strokeDataLogger = new Concept2Logger();
    private final Concept2Logger status1Logger = new Concept2Logger();
    private final Concept2Logger strokeCaloriesLogger = new Concept2Logger();
    private final Characteristic003D char003D = new Characteristic003D();
    private final Characteristic0035 char0035 = new Characteristic0035();
    private final Characteristic0032 char0032 = new Characteristic0032();
    private final Characteristic0036 char0036 = new Characteristic0036();
    private final Characteristic0031 char0031 = new Characteristic0031();
    private final Concept2Manager concept2Manager = new Concept2Manager();
    private TextView concept2TextView;
    private TextView timeTextView;
    private TextView distanceTextView;

    public Concept2Manager getConcept2Manager() {
        return concept2Manager;
    }

    public String getDataLoggerFilePath() {
        return dataLogger.getFilePath();
    }

    public void onCreate(TextView loggerView, TextView timeView, TextView distanceView) {
        this.concept2TextView = loggerView;
        this.timeTextView = timeView;
        this.distanceTextView = distanceView;
    }

    private void uiLog(String msg) {
        Log.d(TAG, msg);
        if (concept2TextView != null && context instanceof android.app.Activity) {
            ((android.app.Activity) context).runOnUiThread(() -> {
                concept2TextView.setText(msg);
                concept2TextView.setSelected(true);
            });
        }
    }

    public Concept2Connection(Context context) {
        this.context = context;
        BluetoothManager bluetoothManager = (BluetoothManager) context.getSystemService(Context.BLUETOOTH_SERVICE);
        if (bluetoothManager != null) {
            bluetoothAdapter = bluetoothManager.getAdapter();
            if (bluetoothAdapter != null) {
                bleScanner = bluetoothAdapter.getBluetoothLeScanner();
            }
        }
        bleGattManager = new BleGattManager(context, TAG);
        bleGattManager.setGattListener(new BleGattManager.GattListener() 
        {
            @Override
            public void onConnected() 
            {
                uiLog("Connected to GATT server");
                firstMillis = null;
                long ts = System.currentTimeMillis();

                dataLogger.open(context, "Concept2Data_" + ts);
                status1Logger.open(context, "Concept2Status1_" + ts);
                forceCurveLogger.open(context, "Concept2ForceCurve_" + ts);
                strokeDataLogger.open(context, "Concept2StrokeData_" + ts);
                strokeCaloriesLogger.open(context, "Concept2StrokeCalories_" + ts);

                if (listener != null) listener.onDeviceConnected(currentDeviceName);
            }

            @Override
            public void onDisconnected() {
                uiLog("Disconnected from GATT server");
                firstMillis = null;
                dataLogger.close();
                forceCurveLogger.close();
                strokeDataLogger.close();
                status1Logger.close();
                strokeCaloriesLogger.close();
                if (listener != null) listener.onDeviceDisconnected();
            }

            @Override
            public void onServicesDiscovered() {
                uiLog("Services discovered, subscribing to Rowing Status, Stroke Data, Additional Status 1, Additional Stroke Data & Force Curve...");
                bleGattManager.subscribeToCharacteristic(C2_ROWING_SERVICE_UUID, C2_ROWING_STATUS_CHAR_UUID);
                bleGattManager.subscribeToCharacteristic(C2_ROWING_SERVICE_UUID, C2_ADDITIONAL_STATUS1_CHAR_UUID);
                bleGattManager.subscribeToCharacteristic(C2_ROWING_SERVICE_UUID, C2_STROKE_DATA_CHAR_UUID);
                bleGattManager.subscribeToCharacteristic(C2_ROWING_SERVICE_UUID, C2_ADDITIONAL_STROKE_DATA_CHAR_UUID);
                bleGattManager.subscribeToCharacteristic(C2_ROWING_SERVICE_UUID, C2_FORCE_CURVE_CHAR_UUID);
            }

            @Override
            public void onCharacteristicChanged(UUID characteristicUuid, byte[] value) {
                if (value == null) return;
                
                if (characteristicUuid.equals(C2_ROWING_STATUS_CHAR_UUID) && value.length >= 6) {
                    handleCharacteristic0031(value);
                } else if (characteristicUuid.equals(C2_STROKE_DATA_CHAR_UUID)) {
                    handleCharacteristic0035(value);
                } else if (characteristicUuid.equals(C2_ADDITIONAL_STATUS1_CHAR_UUID)) {
                    handleCharacteristic0032(value);
                } else if (characteristicUuid.equals(C2_ADDITIONAL_STROKE_DATA_CHAR_UUID)) {
                    handleCharacteristic0036(value);
                } else if (characteristicUuid.equals(C2_FORCE_CURVE_CHAR_UUID)) {
                    handleCharacteristic003D(value);
                }
            }

            private Long firstMillis = null;

            private double getRelativeTimeSeconds() {
                long current = System.currentTimeMillis();
                if (firstMillis == null) firstMillis = current;
                return (current - firstMillis) / 1000.0;
            }

            private void handleCharacteristic0031(byte[] value) {
                char0031.decode(value);
                double timeElapsed = char0031.elapsedTime;
                double distance = char0031.distance;
                Log.d(TAG, "Decoded -> timeElapsed: " + timeElapsed + "s, distance: " + distance + "m");
                long currentMillis = System.currentTimeMillis();
                double relativeTime = getRelativeTimeSeconds();
                dataLogger.writeArray(new double[]{relativeTime, timeElapsed, distance, char0031.strokeState});
                concept2Manager.addRawData(currentMillis, timeElapsed, distance);
                concept2Manager.addStrokeStateData(timeElapsed, char0031.strokeState);

                if (context instanceof android.app.Activity) {
                    ((android.app.Activity) context).runOnUiThread(() -> {
                        if (timeTextView != null) timeTextView.setText(String.format(java.util.Locale.US, "Time: %.2fs", timeElapsed));
                        if (distanceTextView != null) distanceTextView.setText(String.format(java.util.Locale.US, "Dist: %.1fm", distance));
                    });
                }
            }

            private void handleCharacteristic0035(byte[] value) {
                char0035.decode(value);
                long currentMillis = System.currentTimeMillis();
                double relativeTime = getRelativeTimeSeconds();
                strokeDataLogger.writeArray(new double[]{
                        relativeTime,
                        char0035.elapsedTime,
                        char0035.distance,
                        char0035.driveLength,
                        char0035.driveTime,
                        char0035.strokeRecoveryTime,
                        char0035.strokeDistance,
                        char0035.peakDriveForce,
                        char0035.averageDriveForce,
                        char0035.workPerStroke,
                        char0035.strokeCount
                });
            }

            private void handleCharacteristic0032(byte[] value) {
                char0032.decode(value);
                long currentMillis = System.currentTimeMillis();
                double relativeTime = getRelativeTimeSeconds();
                status1Logger.writeArray(new double[]{
                        relativeTime,
                        char0032.elapsedTime,
                        char0032.speed,
                        char0032.strokeRate,
                        char0032.heartrate,
                        char0032.currentPace,
                        char0032.averagePace,
                        char0032.restDistance,
                        char0032.restTime,
                        char0032.ergMachineType
                });
                concept2Manager.addPaceData(char0032.elapsedTime, char0032.currentPace);
                concept2Manager.addHeartRateData(char0032.elapsedTime, char0032.heartrate);
                concept2Manager.addStrokeRateData(char0032.elapsedTime, char0032.strokeRate);
            }

            private void handleCharacteristic0036(byte[] value) {
                char0036.decode(value);
                long currentMillis = System.currentTimeMillis();
                double relativeTime = getRelativeTimeSeconds();
                strokeCaloriesLogger.writeArray(new double[]{
                        relativeTime,
                        char0036.elapsedTime,
                        char0036.power,
                        char0036.strokeCalories
                });
                concept2Manager.addCaloriesData(char0036.elapsedTime, char0036.strokeCalories);
                concept2Manager.addPowerData(char0036.elapsedTime, char0036.power);
            }

            private void handleCharacteristic003D(byte[] value) {
                char003D.decode(value);
                if (char003D.isComplete) {
                    Log.d(TAG, "Force Curve Assembled! Size: " + char003D.forceCurveData.size());
                    long currentMillis = System.currentTimeMillis();
                    double relativeTime = getRelativeTimeSeconds();
                    double[] outData = new double[char003D.forceCurveData.size() + 1];
                    outData[0] = relativeTime;
                    for (int i = 0; i < char003D.forceCurveData.size(); i++) {
                        outData[i + 1] = char003D.forceCurveData.get(i);
                    }
                    forceCurveLogger.writeArray(outData);
                    
                    if (listener != null) {
                        listener.onStrokeMetrics((int)char0035.strokeCount, char0035.driveTime, char0035.strokeRecoveryTime);
                        listener.onForceCurveData(char003D.forceCurveData);
                    }
                    concept2Manager.addForceCurveStream(char0035.elapsedTime, char0035.driveTime, char003D.forceCurveData);
                }
            }
        });
    }

    @Override
    public void setConnectionListener(ConnectionListener listener) {
        this.listener = listener;
    }

    @SuppressLint("MissingPermission")
    @Override
    public Observable<DeviceInfo> searchForDevice() {
        uiLog("Starting Concept2 BLE Scan...");
        
        if (bleScanner == null) {
            return Observable.error(new IllegalStateException("Bluetooth LE Scanner not available"));
        }

        return Observable.create(emitter -> {
            ScanCallback scanCallback = new ScanCallback() {
                @Override
                public void onScanResult(int callbackType, ScanResult result) {
                    BluetoothDevice device = result.getDevice();
                    String name = device.getName() != null ? device.getName() : "Unknown PM5";
                    String address = device.getAddress();
                    uiLog("Found Device: " + name + " - " + address);
                    emitter.onNext(new DeviceInfo(address, name));
                }

                @Override
                public void onScanFailed(int errorCode) {
                    Log.e(TAG, "Scan failed with error: " + errorCode);
                    uiLog("Scan failed: " + errorCode);
                    emitter.onError(new RuntimeException("BLE Scan Failed: " + errorCode));
                }
            };

            List<ScanFilter> filters = new ArrayList<>();
            filters.add(new ScanFilter.Builder().setServiceUuid(new ParcelUuid(C2_BASE_SERVICE_UUID)).build());

            ScanSettings settings = new ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build();

            bleScanner.startScan(filters, settings, scanCallback);

            emitter.setCancellable(() -> {
                uiLog("Stopping Concept2 BLE Scan...");
                bleScanner.stopScan(scanCallback);
            });
        });
    }

    @Override
    public void connectToSelectedDevice(String selectedDeviceId) {
        if (bluetoothAdapter == null || bleGattManager == null) return;
        BluetoothDevice device = bluetoothAdapter.getRemoteDevice(selectedDeviceId);
        currentDeviceName = device.getName() != null ? device.getName() : "Unknown PM5";
        bleGattManager.connect(device);
    }

    @Override
    public void disconnect() {
        if (bleGattManager != null) {
            bleGattManager.disconnect();
        }
    }
}
