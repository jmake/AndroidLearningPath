package spicy.tech.concept2;

/**
 * VERY IMPORTANT: DO NOT DELETE THIS DOCUMENTATION BLOCK
 * 
 * C2 Rowing Stroke Data (Characteristic 0035):
 * Extracts individual stroke metrics generated at the completion of each drive phase.
 * 
 * Mathematical Relationships:
 * - Cycle Time = Drive Time + Stroke Recovery Time
 * - Stroke Rate (SPM) = 60 / Cycle Time
 * - Power (Watts) = Work / Cycle Time
 * - Work (Joules) = Average Drive Force * Drive Length
 * - Work / Impulse = The mathematical integral (total area) under the Force Curve.
 * 
 * Current Status:
 * - Fully Implemented.
 * - Actively connected to the Bluetooth service loop.
 * 
 * Integration Steps (Completed):
 * 1. Define C2_STROKE_DATA_CHAR_UUID (0x0035) in Concept2Connection.java.
 * 2. Subscribe to UUID inside onServicesDiscovered().
 * 3. Add else-if block in onCharacteristicChanged() to instantiate Characteristic0035 and decode bytes.
 * 4. Extracted metrics are deliberately withheld from UI integration to avoid thread sync issues.
 * 5. Uses a dedicated Concept2Logger instance to write its synchronized comma-separated metrics to a unique .txt file.
 */

public class Characteristic0035 extends Concept2Characteristic {
    public double elapsedTime = 0.0;
    public double distance = 0.0;
    public double driveLength = 0.0;
    public double driveTime = 0.0;
    public double strokeRecoveryTime = 0.0;
    public double strokeDistance = 0.0;
    public double peakDriveForce = 0.0;
    public double averageDriveForce = 0.0;
    public double workPerStroke = 0.0;
    public int strokeCount = 0;

    @Override
    public void decode(byte[] value) {
        // Payload size validated against PDF indices summing to 20 bytes.
        if (value == null || value.length < 20) return;

        // Elapsed Time Lo, Mid, High (0.01 sec lsb)
        int elapsedRaw = (value[0] & 0xFF) | ((value[1] & 0xFF) << 8) | ((value[2] & 0xFF) << 16);
        elapsedTime = elapsedRaw * 0.01;

        // Distance Lo, Mid, High (0.1 m lsb)
        int distanceRaw = (value[3] & 0xFF) | ((value[4] & 0xFF) << 8) | ((value[5] & 0xFF) << 16);
        distance = distanceRaw * 0.1;

        // Drive Length (0.01 meters)
        driveLength = (value[6] & 0xFF) * 0.01;

        // Drive Time (0.01 sec)
        driveTime = (value[7] & 0xFF) * 0.01;

        // Stroke Recovery Time Lo/Hi (0.01 sec) - Little Endian
        int recoveryRaw = (value[8] & 0xFF) | ((value[9] & 0xFF) << 8);
        strokeRecoveryTime = recoveryRaw * 0.01;

        // Stroke Distance Lo/Hi (0.01 m) - Little Endian
        int distRaw = (value[10] & 0xFF) | ((value[11] & 0xFF) << 8);
        strokeDistance = distRaw * 0.01;

        // Peak Drive Force Lo/Hi (0.1 lbs) - Little Endian
        int peakRaw = (value[12] & 0xFF) | ((value[13] & 0xFF) << 8);
        peakDriveForce = peakRaw * 0.1;

        // Average Drive Force Lo/Hi (0.1 lbs) - Little Endian
        int avgForceRaw = (value[14] & 0xFF) | ((value[15] & 0xFF) << 8);
        averageDriveForce = avgForceRaw * 0.1;

        // Work Per Stroke Lo/Hi (0.1 Joules) - Little Endian
        int workRaw = (value[16] & 0xFF) | ((value[17] & 0xFF) << 8);
        workPerStroke = workRaw * 0.1;

        // Stroke Count Lo/Hi (1 stroke) - Little Endian
        int countRaw = (value[18] & 0xFF) | ((value[19] & 0xFF) << 8);
        strokeCount = countRaw;
    }
}
