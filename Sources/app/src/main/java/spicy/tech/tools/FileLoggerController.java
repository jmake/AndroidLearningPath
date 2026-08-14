package spicy.tech.tools;

import android.app.Activity;
import android.content.Intent;

public class FileLoggerController {
    public static final int CREATE_FILE_REQUEST = 100;
    private final Activity activity;
    
    private FileLogger fileLogger = null;
    private Thread loggingThread = null;
    private volatile boolean logging = false;
    private int row = 0;
    private long time0 = 0;

    public FileLoggerController(Activity activity) {
        this.activity = activity;
    }

    public void onCreate() {
        fileLogger = new FileLogger(activity);
        activity.startActivityForResult(fileLogger.createFilePickerIntent(), CREATE_FILE_REQUEST);
    }

    public void onActivityResult(Intent data) {
        if (fileLogger == null)
            return;

        time0 = System.currentTimeMillis();
        fileLogger.setFileUri(data.getData());
        fileLogger.append("time;value1;value2;value3");
        startLogging();
    }

    private void startLogging() {
        if (fileLogger == null)
            return;

        logging = true;
        loggingThread = new Thread(() -> {
            String msg = "";
            while (logging) {
                long time = System.currentTimeMillis();
                long value1 = time - time0;
                int value2 = row;
                double value3 = Math.sin(2.0 * Math.PI * value1 / 1000.0);

                msg = time + ";" + value1 + ";" + value2 + ";" + value3;
                fileLogger.append(msg);
                row++;

                try {
                    Thread.sleep(10);
                } catch (InterruptedException e) {
                    return;
                }
            }
        });
        loggingThread.start();
    }

    public void onDestroy() {
        if (loggingThread == null)
            return;

        logging = false;
        loggingThread.interrupt();
    }
}
