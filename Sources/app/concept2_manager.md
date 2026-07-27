# Concept2 Telemetry Metrics

| ID | Metric | Implemented | UI | Description | Characteristic | Bytes | Resolution/Multiplier |
|---|---|---|---|---|---|---|---|
| 1 | Distance | Yes | True | Total distance covered | `0031` | 3 bytes | 0.1 m |
| 2 | Elapsed Time | Yes | True | Total time since workout start | `0031` | 3 bytes | 0.01 sec |
| 3 | Stroke Rate | False | False | Cadence in strokes per minute | `0032` | 1 byte | 1 spm |
| 4 | Current Pace | False | False | Current speed (time per 500m) | `0032` | 2 bytes | 0.01 sec |
| 5 | Average Pace | False | False | Mean speed (time per 500m) | `0032` | 2 bytes | 0.01 sec |
| 6 | Erg Machine Type | False | False | Hardware identifier enum | `0032` | 1 byte | N/A |
| 7 | Total Calories | False | False | Total energy burned | `0033` | 2 bytes | 1 cal |
| 8 | Distance | ... | False | Total distance covered | `0035` | 3 bytes | 0.1 m |
| 9 | Drive Length | ... | False | Handle pull distance | `0035` | 1 byte | 0.01 m |
| 10 | Drive Time | ... | False | Pull duration | `0035` | 1 byte | 0.01 sec |
| 11 | Stroke Recovery Time | ... | False | Return to catch duration | `0035` | 2 bytes | 0.01 sec |
| 12 | Stroke Distance | ... | False | Virtual distance of one cycle | `0035` | 2 bytes | 0.01 m |
| 13 | Peak Drive Force | ... | False | Max physical force | `0035` | 2 bytes | 0.1 lbs |
| 14 | Average Drive Force | ... | False | Mean physical force | `0035` | 2 bytes | 0.1 lbs |
| 15 | Stroke Count | ... | False | Total strokes | `0035` | 2 bytes | 1 stroke |
| 16 | Split/Interval Time | False | False | Time within current segment | `0037` | 3 bytes | 0.1 sec |
| 17 | Split/Interval Distance | False | False | Distance within current segment | `0037` | 3 bytes | 1 m |
| 18 | Interval Rest Time | False | False | Coasting time during rest | `0037` | 2 bytes | 1 sec |
| 19 | Interval Rest Distance | False | False | Coasting distance during rest | `0037` | 2 bytes | 1 m |
| 20 | Split/Interval Type | False | False | Segment rule enum | `0037` | 1 byte | N/A |
| 21 | Split/Interval Number | False | False | Segment index | `0037` | 1 byte | N/A |
| 22 | Force Curve Data Points | Yes | False | Continuous physical force | `003D` | Variable | N/A (Array of 16-bit) |

## Future Implementation Planning

**Note:** Never delete this section, even if the implementation is finished!

### Instructions to Implement a New Characteristic
1. Add the characteristic UUID in `Concept2Connection.java` (e.g., `C2_ROWING_STATUS_CHAR_UUID2`).
2. In `Concept2Connection.java` inside `onServicesDiscovered()`, add a call to subscribe to the new UUID:
   ```java
   bleGattManager.subscribeToCharacteristic(C2_ROWING_SERVICE_UUID, NEW_CHAR_UUID);
   ```
3. In `Concept2Connection.java` inside `onCharacteristicChanged()`, add an `else if (characteristicUuid.equals(NEW_CHAR_UUID))` block.
4. Parse the `value` byte array according to the payload documentation.
5. Add new `DataBuffer` instances in `Concept2Manager.java` and pass the parsed data to them via a new method.
6. Update the layout `activity_main.xml` and UI bindings in `MainActivity.java` if new views are needed.
