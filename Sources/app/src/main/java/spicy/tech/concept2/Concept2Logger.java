package spicy.tech.concept2;

import android.content.Context;
import android.util.Log;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;

public class Concept2Logger 
{
    private BufferedWriter writer;
    private static final String TAG = "Concept2Logger";
    private final StringBuilder sb = new StringBuilder(64);
    private String filePath;
    private Context context;

    public String getFilePath() {
        return filePath;
    }

    public void open(Context context, String filename) {
        this.context = context;
        try {
            File rootDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOCUMENTS);
            String dateFolder = new java.text.SimpleDateFormat("yyyyMMMdd-HHmm", java.util.Locale.US).format(new java.util.Date());
            File dir = new File(rootDir, dateFolder);
            if (!dir.exists()) dir.mkdirs();
            File file = new File(dir, filename.toLowerCase() + ".txt");
            this.filePath = file.getAbsolutePath();
            
            writer = new BufferedWriter(new FileWriter(file, false));
            Log.d(TAG, "Opened file: " + file.getAbsolutePath());
        } catch (Exception e) {
            Log.e(TAG, "Failed to open file: " + filename, e);
        }
    }

    public void writeArray(double[] data) {
        if (writer != null && data != null) {
            try {
                sb.setLength(0);
                for (int i = 0; i < data.length; i++) {
                    sb.append(data[i]);
                    if (i < data.length - 1) sb.append(", ");
                }
                sb.append("\n");
                writer.write(sb.toString());
            } catch (Exception e) { }
        }
    }

    public void flush() {
        if (writer != null) {
            try {
                writer.flush();
            } catch (Exception e) { }
        }
    }

    public void close() {
        if (writer != null) {
            try {
                writer.flush();
                writer.close();
                writer = null;
                if (context != null && filePath != null) {
                    // Force the Android MediaStore database to instantly index the newly created text file 
                    // so external applications (e.g., GitHub via web browser) can successfully read it without errors.
                    android.media.MediaScannerConnection.scanFile(context, new String[]{filePath}, null, null);
                }
            } catch (Exception e) { }
        }
    }
}
