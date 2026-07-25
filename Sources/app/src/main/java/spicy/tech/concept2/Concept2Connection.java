package spicy.tech.concept2;

import spicy.tech.ble.DeviceConnection;
import spicy.tech.ble.ConnectionListener;
import spicy.tech.ble.DeviceInfo;
import io.reactivex.rxjava3.core.Observable;

/**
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
 * 3. Create real-time 2D plots for the data streaming.
 *
 * 4. See for details 
 * 'https://github.com/jmake/GlitchBackUp/blob/main/SpyciTech-2025-08-28/Concept2/connection_e.html'
 */
public class Concept2Connection implements DeviceConnection {

    @Override
    public void setConnectionListener(ConnectionListener listener) {
        // Do nothing for now
    }

    @Override
    public Observable<DeviceInfo> searchForDevice() {
        android.util.Log.d("Concept2Connection", "hi");
        return Observable.empty();
    }

    @Override
    public void connectToSelectedDevice(String selectedDeviceId) {
        // Do nothing for now
    }

    @Override
    public void disconnect() {
        // Do nothing for now
    }
}
