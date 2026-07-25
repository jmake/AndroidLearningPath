package spicy.tech.ble;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.util.Log;

import java.util.LinkedList;
import java.util.Queue;
import java.util.UUID;

/**
 * Generic BLE GATT Manager.
 * 
 * TODOs for implementation:
 * 1. Establish the GATT connection and override BluetoothGattCallback.
 * 2. Handle onConnectionStateChange to trigger discoverServices().
 * 3. Implement a sequential Queue for GATT operations (e.g., writeDescriptor) to prevent the Android Bluetooth stack from dropping simultaneous requests.
 * 4. Process the queue sequentially using onDescriptorWrite() to safely enable multiple characteristic notifications one by one.
 * 5. Route characteristic value changes (onCharacteristicChanged) to dynamically registered listeners.
 */
public class BleGattManager {

    private final String TAG;
    public static final UUID CLIENT_CHARACTERISTIC_CONFIG_UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");

    private BluetoothGatt bluetoothGatt;
    private final Context context;
    private final Queue<Runnable> commandQueue = new LinkedList<>();
    private boolean commandQueueBusy = false;
    private GattListener gattListener;

    public interface GattListener {
        void onConnected();
        void onDisconnected();
        void onServicesDiscovered();
        void onCharacteristicChanged(UUID characteristicUuid, byte[] value);
    }

    public BleGattManager(Context context, String tag) {
        this.context = context;
        this.TAG = tag;
    }

    public void setGattListener(GattListener listener) {
        this.gattListener = listener;
    }

    @SuppressLint("MissingPermission")
    public void connect(BluetoothDevice device) {
        Log.d(TAG, "Connecting to " + device.getAddress());
        bluetoothGatt = device.connectGatt(context, false, gattCallback);
    }

    @SuppressLint("MissingPermission")
    public void disconnect() {
        if (bluetoothGatt != null) {
            bluetoothGatt.disconnect();
            bluetoothGatt.close();
            bluetoothGatt = null;
        }
        commandQueue.clear();
        commandQueueBusy = false;
        if (gattListener != null) {
            gattListener.onDisconnected();
        }
    }

    @SuppressLint("MissingPermission")
    public void subscribeToCharacteristic(UUID serviceUuid, UUID characteristicUuid) {
        enqueueCommand(() -> {
            if (bluetoothGatt == null) {
                nextCommand();
                return;
            }
            BluetoothGattService service = bluetoothGatt.getService(serviceUuid);
            if (service != null) {
                BluetoothGattCharacteristic characteristic = service.getCharacteristic(characteristicUuid);
                if (characteristic != null) {
                    bluetoothGatt.setCharacteristicNotification(characteristic, true);
                    BluetoothGattDescriptor descriptor = characteristic.getDescriptor(CLIENT_CHARACTERISTIC_CONFIG_UUID);
                    if (descriptor != null) {
                        descriptor.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                        boolean success = bluetoothGatt.writeDescriptor(descriptor);
                        if (!success) {
                            Log.e(TAG, "Failed to write descriptor for " + characteristicUuid);
                            nextCommand();
                        }
                        return; // Wait for onDescriptorWrite callback
                    }
                }
            }
            nextCommand(); // Skip if failed to find service/characteristic
        });
    }

    private void enqueueCommand(Runnable command) {
        commandQueue.add(command);
        if (!commandQueueBusy) {
            nextCommand();
        }
    }

    private void nextCommand() {
        commandQueueBusy = true;
        Runnable command = commandQueue.poll();
        if (command != null) {
            command.run();
        } else {
            commandQueueBusy = false;
        }
    }

    private final BluetoothGattCallback gattCallback = new BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        @Override
        public void onConnectionStateChange(BluetoothGatt gatt, int status, int newState) {
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                Log.d(TAG, "Connected to GATT server.");
                if (gattListener != null) gattListener.onConnected();
                gatt.discoverServices();
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                Log.d(TAG, "Disconnected from GATT server.");
                if (gattListener != null) gattListener.onDisconnected();
            }
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt gatt, int status) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                Log.d(TAG, "Services discovered.");
                if (gattListener != null) gattListener.onServicesDiscovered();
            }
        }

        @Override
        public void onDescriptorWrite(BluetoothGatt gatt, BluetoothGattDescriptor descriptor, int status) {
            Log.d(TAG, "Descriptor write completed: " + status);
            nextCommand();
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt gatt, BluetoothGattCharacteristic characteristic) {
            if (gattListener != null) {
                gattListener.onCharacteristicChanged(characteristic.getUuid(), characteristic.getValue());
            }
        }
    };
}
