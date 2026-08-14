package spicy.tech.physiotracking;

public interface TelemetryFormatter {
    String format(long timestamp, Object... data);
    String getFileExtension();
}
