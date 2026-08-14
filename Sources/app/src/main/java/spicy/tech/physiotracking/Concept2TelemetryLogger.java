package spicy.tech.physiotracking;

public class Concept2TelemetryLogger extends BaseLogger {
    
    public void logData(long timestamp, Object... data) {
        appendFormattedData(timestamp, data);
    }
}
