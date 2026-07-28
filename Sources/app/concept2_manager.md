# Concept2 Telemetry Metrics

### Characteristic 0031 (Rowing Status)
| ID | Metric | Ready | UI | Description | Bytes | Resolution/Multiplier |
|---|---|---|---|---|---|---|
| 1 | Elapsed Time | Yes | True | Total time since workout start | 3 bytes | 0.01 sec |
| 2 | Distance | Yes | True | Total distance covered | 3 bytes | 0.1 m |

### Characteristic 0032 (Rowing Additional Status 1)
| ID | Metric | Ready | UI | Description | Bytes | Resolution/Multiplier |
|---|---|---|---|---|---|---|
| 1 | Elapsed Time | ... | False | Total time since workout start | 3 bytes | 0.01 sec |
| 2 | Speed | ... | False | Current speed | 2 bytes | 0.001 m/s |
| 3 | Stroke Rate | ... | False | Cadence in strokes per minute | 1 byte | 1 spm |
| 4 | Heartrate | ... | False | Current heartrate | 1 byte | 1 bpm |
| 5 | Current Pace | True | True | Current speed (time per 500m) | 2 bytes | 0.01 sec |
| 6 | Average Pace | ... | False | Mean speed (time per 500m) | 2 bytes | 0.01 sec |
| 7 | Rest Distance | ... | False | Distance during rest | 2 bytes | 1 m |
| 8 | Rest Time | ... | False | Time during rest | 3 bytes | 0.01 sec |
| 9 | Erg Machine Type | ... | False | Hardware identifier enum | 1 byte | N/A |

### Characteristic 0033 (Rowing Additional Status 2)
| ID | Metric | Ready | UI | Description | Bytes | Resolution/Multiplier |
|---|---|---|---|---|---|---|
| 1 | Elapsed Time | False | False | Total time since workout start | 3 bytes | 0.01 sec |
| 2 | Total Calories | False | False | Total energy burned | 2 bytes | 1 cal |

### Characteristic 0035 (Rowing Stroke Data)
| ID | Metric | Ready | UI | Description | Bytes | Resolution/Multiplier |
|---|---|---|---|---|---|---|
| 1 | Elapsed Time | ... | False | Total time since workout start | 3 bytes | 0.01 sec |
| 2 | Distance | ... | False | Total distance covered | 3 bytes | 0.1 m |
| 3 | Drive Length | ... | False | Handle pull distance | 1 byte | 0.01 m |
| 4 | Drive Time | ... | False | Pull duration | 1 byte | 0.01 sec |
| 5 | Stroke Recovery Time | ... | False | Return to catch duration | 2 bytes | 0.01 sec |
| 6 | Stroke Distance | ... | False | Virtual distance of one cycle | 2 bytes | 0.01 m |
| 7 | Peak Drive Force | ... | False | Max physical force | 2 bytes | 0.1 lbs |
| 8 | Average Drive Force | ... | False | Mean physical force | 2 bytes | 0.1 lbs |
| 9 | Stroke Count | ... | False | Total strokes | 2 bytes | 1 stroke |

### Characteristic 0036 (Rowing Additional Stroke Data)
| ID | Metric | Ready | UI | Description | Bytes | Resolution/Multiplier |
|---|---|---|---|---|---|---|
| 1 | Elapsed Time | ... | False | Total time since workout start | 3 bytes | 0.01 sec |
| 2 | Stroke Calories | True | True | Instantaneous calorie burn rate per stroke | 2 bytes | 1 cal/hr |

### Characteristic 0037 (Rowing Split/Interval Data)
| ID | Metric | Ready | UI | Description | Bytes | Resolution/Multiplier |
|---|---|---|---|---|---|---|
| 1 | Elapsed Time | False | False | Total time since workout start | 3 bytes | 0.01 sec |
| 2 | Distance | False | False | Total distance covered | 3 bytes | 0.1 m |
| 3 | Split/Interval Time | False | False | Time within current segment | 3 bytes | 0.1 sec |
| 4 | Split/Interval Distance | False | False | Distance within current segment | 3 bytes | 1 m |
| 5 | Interval Rest Time | False | False | Coasting time during rest | 2 bytes | 1 sec |
| 6 | Interval Rest Distance | False | False | Coasting distance during rest | 2 bytes | 1 m |
| 7 | Split/Interval Type | False | False | Segment rule enum | 1 byte | N/A |
| 8 | Split/Interval Number | False | False | Segment index | 1 byte | N/A |

### Characteristic 003D (Force Curve Data)
| ID | Metric | Ready | UI | Description | Bytes | Resolution/Multiplier |
|---|---|---|---|---|---|---|
| 1 | Force Curve Data Points | Yes | False | Continuous physical force | Variable | N/A (Array of 16-bit) |

---
### Real-time stroke metrics
Real-time stroke metrics are tabulated below with their corresponding protocol characteristics, 
current implementation statuses, and concrete technical descriptions.


| Metric | Charc | Status | Description |
|---|---|---|---|
| Stroke State | 0031 | Yes | The current physical phase of the rowing cycle such as drive or recovery. |
| Stroke Rate | 0032 | Yes | The current rowing cadence calculated in strokes per minute. |
| Current Pace | 0032 | Yes | The current speed expressed as the time required to row 500 meters. |
| Drive Length | 0035 | Yes | The physical distance the handle is pulled during the drive phase. |
| Drive Time | 0035 | Yes | The temporal duration of the physical pull phase in seconds. |
| Stroke Recovery Time | 0035 | Yes | The temporal duration of the recovery phase returning to the catch. |
| Stroke Distance | 0035 | Yes | The virtual distance traveled during one complete stroke cycle. |
| Peak Drive Force | 0035 | Yes | The maximum physical force applied to the handle during the drive. |
| Average Drive Force | 0035 | Yes | The mean physical force applied throughout the entire drive phase. |
| Work Per Stroke | 0035 | Yes | The total mechanical work generated during the stroke measured in Joules. |
| Stroke Count | 0035 | Yes | The accumulated total number of strokes taken since the workout started. |
| Stroke Power | 0036 | No | The mechanical power of the most recent stroke measured in watts. |
| Stroke Calories | 0036 | Yes | The instantaneous calorie burn rate calculated from the current stroke. |
| Projected Work Time | 0036 | No | The estimated total workout time based on the current pace algorithm. |
| Projected Work Distance | 0036 | No | The estimated total workout distance based on the current pace algorithm. |
| Force Curve Data Points | 003D | Yes | A continuous stream of high-resolution force measurements plotted throughout the drive. |

---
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
