package spicy.tech.concept2;

public class Concept2Manager {
    public final spicy.tech.plotter.DataBuffer timeBuffer = new spicy.tech.plotter.DataBuffer("TIME", 5f, 1800, 0f, 1000f, android.graphics.Color.BLACK);
    public final spicy.tech.plotter.DataBuffer distanceBuffer = new spicy.tech.plotter.DataBuffer("DIST", 5f, 1800, 0f, 2000f, android.graphics.Color.BLACK);

    public Concept2Manager() {
        timeBuffer.setAutoScale(true);
        distanceBuffer.setAutoScale(true);
    }

    public interface DrawListener {
        void requestDraw();
    }
    
    private DrawListener drawListener;
    
    public void setDrawListener(DrawListener listener) { 
        this.drawListener = listener; 
    }

    public void clearBuffers() {
        timeBuffer.clear();
        distanceBuffer.clear();
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    public void addRawData(long timestamp, double timeElapsed, double distance) {
        timeBuffer.addData((float)timeElapsed, (float)timeElapsed);
        distanceBuffer.addData((float)timeElapsed, (float)distance);
        if (drawListener != null) {
        if (drawListener != null) {
            drawListener.requestDraw();
        }
    }

    /*
     * FUTURE IMPLEMENTATION PLANNING
     * 
     * Instructions to implement a new characteristic:
     * 1. Add the characteristic UUID in Concept2Connection.java (e.g., C2_ROWING_STATUS_CHAR_UUID2).
     * 2. In Concept2Connection.java `onServicesDiscovered()`, add a call to subscribe to the new UUID:
     *    bleGattManager.subscribeToCharacteristic(C2_ROWING_SERVICE_UUID, NEW_CHAR_UUID);
     * 3. In Concept2Connection.java `onCharacteristicChanged()`, add an `else if (characteristicUuid.equals(NEW_CHAR_UUID))` block.
     * 4. Parse the `value` byte array according to the payload documentation below.
     * 5. Add new DataBuffers in Concept2Manager.java and pass the parsed data to them via a new method.
     * 6. Update the layout `activity_main.xml` and UI bindings in `MainActivity.java` if new views are needed.
     * 
     * Available Characteristics under C2_ROWING_SERVICE_UUID (0x0030):
     * 
     * 0031: C2 Rowing General Status (19 bytes) [CURRENTLY IMPLEMENTED]
     *  - Elapsed Time (3 bytes), Distance (3 bytes), Workout Type (1 byte), Interval Type (1 byte), Workout State (1 byte)
     *  - Rowing State (1 byte), Stroke State (1 byte), Total Work Distance (3 bytes), Workout Duration (3 bytes)
     *  - Workout Duration Type (1 byte), Drag Factor (1 byte)
     * 
     * 0032: C2 Rowing Additional Status 1 (19 bytes)
     *  - Elapsed Time (3 bytes), Speed (2 bytes), Stroke Rate (1 byte), Heart Rate (1 byte), Current Pace (2 bytes)
     *  - Average Pace (2 bytes), Rest Distance (2 bytes), Rest Time (3 bytes), Average Power (2 bytes), Erg Machine Type (1 byte)
     * 
     * 0033: C2 Rowing Additional Status 2 (18 bytes)
     *  - Elapsed Time (3 bytes), Interval Count (1 byte), Total Calories (2 bytes), Split/Int Avg Pace (2 bytes)
     *  - Split/Int Avg Power (2 bytes), Split/Int Avg Calories (2 bytes), Last Split Time (3 bytes), Last Split Distance (3 bytes)
     * 
     * 0034: C2 Rowing General/Additional Status Sample Rate (1 byte)
     *  - Sample Rate (1 byte)
     * 
     * 0035: C2 Rowing Stroke Data (18 bytes)
     *  - Elapsed Time (3 bytes), Distance (3 bytes), Drive Length (1 byte), Drive Time (1 byte), Stroke Recovery Time (2 bytes)
     *  - Stroke Distance (2 bytes), Peak Drive Force (2 bytes), Average Drive Force (2 bytes), Stroke Count (2 bytes)
     * 
     * 0036: C2 Rowing Additional Stroke Data (17 bytes)
     *  - Elapsed Time (3 bytes), Stroke Power (2 bytes), Stroke Calories (2 bytes), Stroke Count (2 bytes)
     *  - Projected Work Time (3 bytes), Projected Work Distance (3 bytes), Work Per Stroke (2 bytes)
     * 
     * 0037: C2 Rowing Split/Interval Data (18 bytes)
     *  - Elapsed Time (3 bytes), Distance (3 bytes), Split/Interval Time (3 bytes), Split/Interval Distance (3 bytes)
     *  - Interval Rest Time (2 bytes), Interval Rest Distance (2 bytes), Split/Interval Type (1 byte), Split/Interval Number (1 byte)
     * 
     * 0038: C2 Rowing Additional Split/Interval Data (19 bytes)
     *  - Elapsed Time (3 bytes), Split/Interval Avg Stroke Rate (1 byte), Split/Interval Work Heart Rate (1 byte)
     *  - Split/Interval Rest Heart Rate (1 byte), Split/Interval Avg Pace (2 bytes), Split/Interval Total Calories (2 bytes)
     *  - Split/Interval Avg Calories (2 bytes), Split/Interval Speed (2 bytes), Split/Interval Power (2 bytes)
     *  - Split Avg Drag Factor (1 byte), Split/Interval Number (1 byte), Erg Machine Type (1 byte)
     * 
     * 0039: C2 Rowing End of Workout Summary Data (20 bytes)
     *  - Log Entry Date (2 bytes), Log Entry Time (2 bytes), Elapsed Time (3 bytes), Distance (3 bytes), Average Stroke Rate (1 byte)
     *  - Ending Heart Rate (1 byte), Average Heart Rate (1 byte), Min Heart Rate (1 byte), Max Heart Rate (1 byte)
     *  - Drag Factor Average (1 byte), Recovery Heart Rate (1 byte), Workout Type (1 byte), Avg Pace (2 bytes)
     * 
     * 003A: C2 Rowing End of Workout Additional Summary Data 1 (19 bytes)
     *  - Log Entry Date (2 bytes), Log Entry Time (2 bytes), Split/Interval Type (1 byte), Split/Interval Size (2 bytes)
     *  - Split/Interval Count (1 byte), Total Calories (2 bytes), Watts (2 bytes), Total Rest Distance (3 bytes)
     *  - Interval Rest Time (2 bytes), Avg Calories (2 bytes)
     * 
     * 003B: C2 Rowing Heart Rate Belt Information (6 bytes)
     *  - Manufacturer ID (1 byte), Device Type (1 byte), Belt ID (4 bytes)
     * 
     * 003C: C2 Rowing End of Workout Additional Summary Data 2 (10 bytes)
     *  - Log Entry Date (2 bytes), Log Entry Time (2 bytes), Avg Pace (2 bytes), Game Identifier/Workout Verified (1 byte)
     *  - Game Score (2 bytes), Erg Machine Type (1 byte)
     * 
     * 003D: C2 Force Curve Data (2 - 288 bytes)
     *  - Sequence number (1 byte), Force Curve Data Points (Variable bytes)
     */
}
