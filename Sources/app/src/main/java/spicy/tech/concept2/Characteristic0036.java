package spicy.tech.concept2;

/**
 * VERY IMPORTANT: DO NOT DELETE THIS DOCUMENTATION BLOCK
 * 
 * Rowing Additional Stroke Data (Characteristic 0036):
 * Extracts the elapsed time and instantaneous stroke calories.
 * 
 * Current Status:
 * - Fully Implemented (Restricted parsing).
 * - Actively connected to the Bluetooth service loop.
 * 
 * Integration Steps (Completed):
 * 1. Define C2_ADDITIONAL_STROKE_DATA_CHAR_UUID (0x0036) in Concept2Connection.java.
 * 2. Subscribe to UUID inside onServicesDiscovered().
 * 3. Add else-if block in onCharacteristicChanged() to instantiate Characteristic0036 and decode bytes.
 * 4. Extracted metrics are deliberately withheld from UI integration to avoid thread sync issues.
 * 5. Uses a dedicated Concept2Logger instance to write its synchronized comma-separated metrics to a unique .txt file.
 */

public class Characteristic0036 extends Concept2Characteristic {
    public double elapsedTime = 0.0;
    public double power = 0.0;
    public double strokeCalories = 0.0;

    @Override
    public void decode(byte[] value) {
        if (value == null || value.length < 7) return;

        // Elapsed Time Lo, Mid, High (0.01 sec lsb)
        int elapsedRaw = (value[0] & 0xFF) | ((value[1] & 0xFF) << 8) | ((value[2] & 0xFF) << 16);
        elapsedTime = elapsedRaw * 0.01;

        // Instantaneous Power Lo, Hi (1 Watt LSB)
        int powerRaw = (value[3] & 0xFF) | ((value[4] & 0xFF) << 8);
        power = powerRaw;

        // Stroke Calories Lo, Hi (1 cal/hr)
        int strokeCalsRaw = (value[5] & 0xFF) | ((value[6] & 0xFF) << 8);
        strokeCalories = strokeCalsRaw;
    }
}
