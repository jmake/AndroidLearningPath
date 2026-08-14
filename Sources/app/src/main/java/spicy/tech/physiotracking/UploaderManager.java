package spicy.tech.physiotracking;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;
import android.widget.Toast;

import java.io.DataOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public class UploaderManager {

    private static final String API_KEY = "3tek853yzu358c3mtju7jdn0z"; // To be replaced by the user

    private static final String TAG = "UploaderManager";
    private static final String UPLOAD_URL = "https://intervals.icu/api/v1/athlete/0/activities";

    public static void testUpload(Context context) {
        new Thread(() -> {
            try {
                String boundary = "*****" + System.currentTimeMillis() + "*****";
                
                TcxTelemetryFormatter formatter = new TcxTelemetryFormatter();
                long currentTimestamp = System.currentTimeMillis();
                
                byte[] header = formatter.getFileHeader();
                byte[] trackpoint = formatter.format(currentTimestamp);
                byte[] footer = formatter.getFileFooter();
                
                byte[] tcxPayloadBytes = new byte[header.length + trackpoint.length + footer.length];
                System.arraycopy(header, 0, tcxPayloadBytes, 0, header.length);
                System.arraycopy(trackpoint, 0, tcxPayloadBytes, header.length, trackpoint.length);
                System.arraycopy(footer, 0, tcxPayloadBytes, header.length + trackpoint.length, footer.length);

                URL url = new URL(UPLOAD_URL);
                HttpURLConnection connection = (HttpURLConnection) url.openConnection();
                connection.setDoInput(true);
                connection.setDoOutput(true);
                connection.setUseCaches(false);
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Connection", "Keep-Alive");
                connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
                
                String credentials = "API_KEY:" + API_KEY;
                String basicAuth = "Basic " + Base64.encodeToString(credentials.getBytes(), Base64.NO_WRAP);
                connection.setRequestProperty("Authorization", basicAuth);

                DataOutputStream outputStream = new DataOutputStream(connection.getOutputStream());
                outputStream.writeBytes("--" + boundary + "\r\n");
                outputStream.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"test_upload.tcx\"\r\n");
                outputStream.writeBytes("Content-Type: application/octet-stream\r\n\r\n");
                outputStream.write(tcxPayloadBytes);
                outputStream.writeBytes("\r\n");
                outputStream.writeBytes("--" + boundary + "--\r\n");
                outputStream.flush();
                outputStream.close();

                int serverResponseCode = connection.getResponseCode();
                String serverResponseMessage = connection.getResponseMessage();
                
                if (serverResponseCode >= 400) {
                    InputStream errorStream = connection.getErrorStream();
                    if (errorStream != null) {
                        java.util.Scanner s = new java.util.Scanner(errorStream).useDelimiter("\\A");
                        String errorMsg = s.hasNext() ? s.next() : "";
                        Log.e(TAG, "Server Error: " + errorMsg);
                    }
                }
                
                new Handler(Looper.getMainLooper()).post(() -> {
                    Toast.makeText(context, "Upload Response: " + serverResponseCode + " " + serverResponseMessage, Toast.LENGTH_LONG).show();
                });
                
            } catch (Exception e) {
                e.printStackTrace();
                new Handler(Looper.getMainLooper()).post(() -> {
                    Toast.makeText(context, "Upload Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }
}
