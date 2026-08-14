package spicy.tech.physiotracking;

public class Concept2TelemetryLogger extends BaseLoggerASCII {
    
    public void logData(long timestamp, Object... data) {
        appendFormattedData(timestamp, data);
    }
}
