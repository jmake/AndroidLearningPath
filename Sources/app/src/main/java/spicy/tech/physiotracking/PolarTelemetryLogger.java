package spicy.tech.physiotracking;

public class PolarTelemetryLogger extends BaseLoggerASCII {
    
    public void logData(long timestamp, Object... data) {
        appendFormattedData(timestamp, data);
    }
}
