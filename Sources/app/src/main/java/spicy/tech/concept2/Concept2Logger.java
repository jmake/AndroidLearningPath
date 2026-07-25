package spicy.tech.concept2;

import android.content.Context;
import android.util.Log;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;

public class Concept2Logger {
    private static final String TAG = "Concept2Logger";
    private BufferedWriter writer;
    private final StringBuilder sb = new StringBuilder(64);

    public void open(Context context, String filename) {
        try {
            File dir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
            File file = new File(dir, filename + ".txt");
            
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
            } catch (Exception e) { }
        }
    }
}
