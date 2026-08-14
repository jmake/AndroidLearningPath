package spicy.tech.physiotracking;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;
import java.nio.charset.StandardCharsets;

public class TcxTelemetryFormatter implements TelemetryFormatterBinary {
    private String sport;
    private long startTimeMillis;

    @Override
    public void initialize(String sport, long startTimeMillis) {
        this.sport = sport;
        this.startTimeMillis = startTimeMillis;
    }

    private String getTimestamp(long timestampMillis) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        sdf.setTimeZone(TimeZone.getTimeZone("UTC"));
        return sdf.format(new Date(timestampMillis));
    }

    @Override
    public byte[] getFileHeader() {
        String timestamp = getTimestamp(startTimeMillis);
        String header = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<TrainingCenterDatabase \n" +
                "  xsi:schemaLocation=\"http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2 http://www.garmin.com/xmlschemas/TrainingCenterDatabasev2.xsd\" \n" +
                "  xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" \n" +
                "  xmlns=\"http://www.garmin.com/xmlschemas/TrainingCenterDatabase/v2\">\n" +
                "  <Activities>\n" +
                "    <Activity Sport=\"" + sport + "\">\n" +
                "      <Id>" + timestamp + "</Id>\n" +
                "      <Lap StartTime=\"" + timestamp + "\">\n" +
                "        <TotalTimeSeconds>0.0</TotalTimeSeconds>\n" +
                "        <DistanceMeters>0.0</DistanceMeters>\n" +
                "        <Calories>0</Calories>\n" +
                "        <Intensity>Active</Intensity>\n" +
                "        <TriggerMethod>Manual</TriggerMethod>\n" +
                "        <Track>\n";
        return header.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public byte[] format(long timestamp, Object... data) {
        String isoTime = getTimestamp(timestamp);
        int hr = 0;
        if (data != null && data.length > 0 && data[0] instanceof Integer) {
            hr = (Integer) data[0];
        }
        
        String trackpoint = "          <Trackpoint>\n" +
                            "            <Time>" + isoTime + "</Time>\n" +
                            "            <HeartRateBpm>\n" +
                            "              <Value>" + hr + "</Value>\n" +
                            "            </HeartRateBpm>\n" +
                            "          </Trackpoint>\n";
        return trackpoint.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public byte[] getFileFooter() {
        String footer = "        </Track>\n" +
                        "      </Lap>\n" +
                        "    </Activity>\n" +
                        "  </Activities>\n" +
                        "</TrainingCenterDatabase>";
        return footer.getBytes(StandardCharsets.UTF_8);
    }

    @Override
    public String getFileExtension() {
        return ".tcx";
    }
}
