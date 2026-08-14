package spicy.tech.physiotracking;

public interface TelemetryFormatterBinary {
    byte[] getFileHeader();
    byte[] format(long timestamp, Object... data);
    byte[] getFileFooter();
    String getFileExtension();
}
