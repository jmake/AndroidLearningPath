package spicy.tech.concept2;

/**
 * VERY IMPORTANT: DO NOT DELETE THIS DOCUMENTATION BLOCK
 * 
 * Force Curve Data Points:
 * Expects a sequential array of 16-bit positive integers (typically containing between 30 and 100 values per stroke).
 * These integers represent the physical force magnitude applied to the handle at evenly spaced intervals from the 
 * beginning of the pull (catch) to the end of the pull (finish). The values will start near 0, ramp up to represent 
 * the Peak Drive Force, and drop back down to 0. This array is designed to be plotted directly onto a 2D line graph 
 * (X-axis = array index, Y-axis = integer value) to visualize the smoothness and efficiency of the rower's technique.
 * 
 * Example Force Curve:
 * 
 * Force
 *  Peak |         _---_
 *       |       /       \
 *       |      /         \
 *       |    /             \_
 *     0 |___/                 \_______
 *       +-----------------------------+
 *     Catch                       Finish
 *              Drive Phase
 * 
 * Current Status:
 * - Parser exists and correctly implements the multi-packet byte-parsing logic.
 * - Isolated (Not actively connected to the Bluetooth service loop).
 * 
 * Integration Steps:
 * 1. Define C2_FORCE_CURVE_CHAR_UUID in Concept2Connection.java.
 * 2. Subscribe to UUID inside onServicesDiscovered().
 * 3. Add else-if block in onCharacteristicChanged() to feed byte arrays to a persistent Characteristic003D instance.
 * 4. Check if isComplete is true, then pass forceCurveData to Concept2Manager.java.
 * 5. Instantiate a dedicated Concept2Logger for 003D to save the assembled comma-separated array to a unique .txt file.
 */

import java.util.ArrayList;
import java.util.List;

public class Characteristic003D extends Concept2Characteristic {
    public List<Integer> forceCurveData = new ArrayList<>();
    public boolean isComplete = false;
    private int expectedSequenceLength = -1;

    @Override
    public void decode(byte[] value) {
        if (value == null || value.length < 2) return;

        int msNibble = ((value[0] & 0xFF) >> 4); // Total number of characteristics
        int lsNibble = (value[0] & 0x0F);        // Number of 16-bit data points in THIS characteristic
        int sequenceNumber = value[1] & 0xFF;

        if (sequenceNumber == 0) {
            // First packet in the curve
            forceCurveData.clear();
            isComplete = false;
            expectedSequenceLength = msNibble;
        }

        // Read the data points
        // Byte 2 is LS, Byte 3 is MS of the first word, etc.
        for (int i = 0; i < lsNibble; i++) {
            int byteIndex = 2 + (i * 2);
            if (byteIndex + 1 < value.length) {
                int dataPoint = (value[byteIndex] & 0xFF) + ((value[byteIndex + 1] & 0xFF) << 8);
                forceCurveData.add(dataPoint);
            }
        }

        if (sequenceNumber == expectedSequenceLength - 1) {
            isComplete = true;
        }
    }
}
