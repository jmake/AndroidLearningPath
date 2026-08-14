package spicy.tech.physiotracking;

public interface TelemetryFormatterBinary {
    void initialize(String sport, long startTimeMillis);
    byte[] getFileHeader();
    byte[] newLap(long startTimeMillis);
    byte[] format(long timestamp, Object... data);
    byte[] getFileFooter();
    String getFileExtension();
}
