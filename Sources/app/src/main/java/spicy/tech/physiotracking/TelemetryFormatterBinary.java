package spicy.tech.physiotracking;

public interface TelemetryFormatterBinary {
    void initialize(String sport, long startTimeMillis);
    byte[] getFileHeader();
    byte[] format(long timestamp, Object... data);
    byte[] getFileFooter();
    String getFileExtension();
}
