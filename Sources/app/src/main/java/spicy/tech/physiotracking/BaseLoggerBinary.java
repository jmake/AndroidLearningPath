package spicy.tech.physiotracking;

import android.content.Context;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

public abstract class BaseLoggerBinary {
    protected FileOutputStream outputStream;
    protected String filePath;
    protected Context context;
    protected TelemetryFormatterBinary formatter;

    public void setFormatter(TelemetryFormatterBinary formatter) {
        this.formatter = formatter;
    }

    public void open(Context context, String filenamePrefix) {
        this.context = context;
        if (formatter == null) {
            throw new IllegalStateException("TelemetryFormatterBinary must be explicitly set before opening the logger.");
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
            outputStream = new FileOutputStream(file, true);
            
            byte[] header = formatter.getFileHeader();
            if (header != null && header.length > 0) {
                outputStream.write(header);
                outputStream.flush();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    protected void appendFormattedData(long timestamp, Object... data) {
        if (outputStream != null && formatter != null) {
            try {
                byte[] payload = formatter.format(timestamp, data);
                if (payload != null && payload.length > 0) {
                    outputStream.write(payload);
                    outputStream.flush();
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    public void close() {
        if (outputStream != null && formatter != null) {
            try {
                byte[] footer = formatter.getFileFooter();
                if (footer != null && footer.length > 0) {
                    outputStream.write(footer);
                    outputStream.flush();
                }
                outputStream.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
            outputStream = null;
        }
    }
}
