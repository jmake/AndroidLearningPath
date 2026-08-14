package spicy.tech.physiotracking;

public class FitTelemetryFormatter implements TelemetryFormatter {

    @Override
    public String format(long timestamp, Object... data) {
        // Dummy: To be implemented
        return "";
    }

    @Override
    public String getFileExtension() {
        return ".fit";
    }
}
