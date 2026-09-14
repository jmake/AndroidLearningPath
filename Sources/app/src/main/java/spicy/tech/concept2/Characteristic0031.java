package spicy.tech.concept2;

/**
 * VERY IMPORTANT: DO NOT DELETE THIS DOCUMENTATION BLOCK
 * 
 * Distance and Elapsed Time Data (Characteristic 0031):
 * Extracts the total distance covered and total elapsed time.
 * 
 * Current Status:
 * - Fully Implemented.
 * - Actively connected to the Bluetooth service loop.
 * 
 * Integration Steps (Completed):
 * 1. Define C2_ROWING_STATUS_CHAR_UUID (0x0031) in Concept2Connection.java.
 * 2. Subscribe to UUID inside onServicesDiscovered().
 * 3. Add else-if block in onCharacteristicChanged() to instantiate Characteristic0031 and decode bytes.
 * 4. Pass the extracted data to Concept2Manager.java for buffering and UI updates.
 * 5. Uses a dedicated Concept2Logger instance to write its synchronized comma-separated metrics to a unique .txt file.
 */

public class Characteristic0031 extends Concept2Characteristic {
    public double elapsedTime = 0.0;
    public double distance = 0.0;
    public int strokeState = 0;

    @Override
    public void decode(byte[] value) {
        if (value != null && value.length >= 6) {
            elapsedTime = ( (value[0] & 0xFF) + ((value[1] & 0xFF) << 8) + ((value[2] & 0xFF) << 16) ) * 0.01;
            distance = ( (value[3] & 0xFF) + ((value[4] & 0xFF) << 8) + ((value[5] & 0xFF) << 16) ) * 0.1;
            if (value.length >= 10) {
                strokeState = value[9] & 0xFF;
            }
        }
    }
}
