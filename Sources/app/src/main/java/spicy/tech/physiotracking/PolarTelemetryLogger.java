package spicy.tech.physiotracking;

public class PolarTelemetryLogger extends BaseLogger {
    
    public void logData(long timestamp, Object... data) {
        appendFormattedData(timestamp, data);
    }
}
