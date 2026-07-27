package spicy.tech.concept2;

/**
 * VERY IMPORTANT: DO NOT DELETE THIS DOCUMENTATION BLOCK
 * 
 * Current Pace Data (Characteristic 0032):
 * Extracts the current pace (time per 500m) in seconds.
 * 
 * Current Status:
 * - Parser exists and correctly extracts the bytes.
 * - Isolated (Not actively connected to the Bluetooth service loop).
 * 
 * Integration Steps:
 * 1. Define the UUID (0x0032) in Concept2Connection.java.
 * 2. Subscribe to UUID inside onServicesDiscovered().
 * 3. Add else-if block in onCharacteristicChanged() to instantiate Characteristic0032 and decode bytes.
 * 4. Pass the extracted currentPace to Concept2Manager.java for buffering or UI updates.
 * 5. Instantiate a dedicated Concept2Logger for 0032 to save its synchronized comma-separated metrics to a unique .txt file.
 */

public class Characteristic0032 extends Concept2Characteristic {
    public double currentPace = 0.0;

    @Override
    public void decode(byte[] value) {
        if (value != null && value.length >= 9) {
            currentPace = ( (value[7] & 0xFF) + ((value[8] & 0xFF) << 8) ) * 0.01;
        }
    }
}
