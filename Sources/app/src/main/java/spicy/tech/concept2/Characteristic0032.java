package spicy.tech.concept2;

/**
 * VERY IMPORTANT: DO NOT DELETE THIS DOCUMENTATION BLOCK
 * 
 * Current Pace Data (Characteristic 0032):
 * Extracts the current pace and additional status metrics.
 * 
 * Current Status:
 * - Fully Implemented.
 * - Actively connected to the Bluetooth service loop.
 * 
 * Integration Steps (Completed):
 * 1. Define C2_ADDITIONAL_STATUS1_CHAR_UUID (0x0032) in Concept2Connection.java.
 * 2. Subscribe to UUID inside onServicesDiscovered().
 * 3. Add else-if block in onCharacteristicChanged() to instantiate Characteristic0032 and decode bytes.
 * 4. Extracted metrics are deliberately withheld from UI integration to avoid thread sync issues.
 * 5. Uses a dedicated Concept2Logger instance to write its synchronized comma-separated metrics to a unique .txt file.
 */

public class Characteristic0032 extends Concept2Characteristic {
    public double elapsedTime = 0.0;
    public double speed = 0.0;
    public double strokeRate = 0.0;
    public double heartrate = 0.0;
    public double currentPace = 0.0;
    public double averagePace = 0.0;
    public double restDistance = 0.0;
    public double restTime = 0.0;
    public double ergMachineType = 0.0;

    @Override
    public void decode(byte[] value) {
        if (value == null || value.length < 17) return;

        // Elapsed Time Lo, Mid, High (0.01 sec lsb)
        int elapsedRaw = (value[0] & 0xFF) | ((value[1] & 0xFF) << 8) | ((value[2] & 0xFF) << 16);
        elapsedTime = elapsedRaw * 0.01;

        // Speed Lo, Hi (0.001 m/s lsb)
        int speedRaw = (value[3] & 0xFF) | ((value[4] & 0xFF) << 8);
        speed = speedRaw * 0.001;

        // Stroke Rate (strokes/min)
        strokeRate = value[5] & 0xFF;

        // Heartrate (bpm, 255=invalid)
        heartrate = value[6] & 0xFF;

        // Current Pace Lo, Hi (0.01 sec lsb)
        int currentPaceRaw = (value[7] & 0xFF) | ((value[8] & 0xFF) << 8);
        currentPace = currentPaceRaw * 0.01;

        // Average Pace Lo, Hi (0.01 sec lsb)
        int avgPaceRaw = (value[9] & 0xFF) | ((value[10] & 0xFF) << 8);
        averagePace = avgPaceRaw * 0.01;

        // Rest Distance Lo, Hi (1m)
        int restDistRaw = (value[11] & 0xFF) | ((value[12] & 0xFF) << 8);
        restDistance = restDistRaw;

        // Rest Time Lo, Mid, Hi (0.01 sec lsb)
        int restTimeRaw = (value[13] & 0xFF) | ((value[14] & 0xFF) << 8) | ((value[15] & 0xFF) << 16);
        restTime = restTimeRaw * 0.01;

        // Erg Machine Type
        ergMachineType = value[16] & 0xFF;
    }
}
