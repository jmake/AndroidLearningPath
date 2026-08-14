package spicy.tech.physiotracking;

import android.content.Context;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

public abstract class BaseLoggerASCII {
    protected BufferedWriter writer;
    protected String filePath;
    protected Context context;
    protected TelemetryFormatter formatter;

    public void setFormatter(TelemetryFormatter formatter) {
        this.formatter = formatter;
    }

    public void open(Context context, String filenamePrefix) {
        this.context = context;
        if (formatter == null) {
            throw new IllegalStateException("TelemetryFormatter must be explicitly set before opening the logger.");
        }
        
        try {
            File rootDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS);
            String dateFolder = new java.text.SimpleDateFormat("yyyyMMMdd-HHmm", java.util.Locale.US).format(new java.util.Date());
            File dir = new File(rootDir, dateFolder);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            
            String extension = formatter.getFileExtension();
            File file = new File(dir, filenamePrefix.toLowerCase() + extension);
            filePath = file.getAbsolutePath();
            writer = new BufferedWriter(new FileWriter(file, true));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    protected void appendFormattedData(long timestamp, Object... data) {
        if (writer != null && formatter != null) {
            try {
                writer.write(formatter.format(timestamp, data));
                writer.flush();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void close() {
        if (writer != null) {
            try {
                writer.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
            writer = null;
        }
    }
}
