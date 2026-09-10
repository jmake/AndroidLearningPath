package spicy.tech.aispeech;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.widget.Button;
import android.widget.Toast;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import spicy.tech.R;

public class AISpeechUIController {
    private static final int RECORD_AUDIO_REQUEST_CODE = 200;
    private final Activity activity;

    public AISpeechUIController(Activity activity) {
        this.activity = activity;
    }

    private android.os.Handler timerHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private long startTime = 0;
    private android.content.res.ColorStateList originalButtonTint;
    private Runnable timerRunnable;

    public void onCreate() {
        Button speechButton = activity.findViewById(R.id.button_polar_2);
        if (speechButton != null) {
            speechButton.setText("Start Record");
            originalButtonTint = speechButton.getBackgroundTintList();
            
            speechButton.setOnTouchListener((v, event) -> {
                if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                        ActivityCompat.requestPermissions(activity, new String[]{Manifest.permission.RECORD_AUDIO}, RECORD_AUDIO_REQUEST_CODE);
                    } else {
                        startSpeechLoopback(speechButton);
                        speechButton.setBackgroundTintList(android.content.res.ColorStateList.valueOf(android.graphics.Color.RED));
                        startTime = System.currentTimeMillis();
                        
                        timerRunnable = new Runnable() {
                            @Override
                            public void run() {
                                long elapsed = (System.currentTimeMillis() - startTime) / 1000;
                                speechButton.setText(String.format("Recording... %02d:%02d", elapsed / 60, elapsed % 60));
                                timerHandler.postDelayed(this, 500);
                            }
                        };
                        timerHandler.post(timerRunnable);
                    }
                    return true;
                } else if (event.getAction() == android.view.MotionEvent.ACTION_UP || event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    if (timerRunnable != null) {
                        timerHandler.removeCallbacks(timerRunnable);
                    }
                    speechButton.setBackgroundTintList(originalButtonTint);
                    speechButton.setText("Start Record");
                    SpeechToTextManager.getInstance(activity.getApplicationContext()).stopListening();
                    
                    if (System.currentTimeMillis() - startTime < 300) {
                        speechButton.performClick();
                    }
                    return true;
                }
                return false;
            });
        }
    }

    private void startSpeechLoopback(Button speechButton) {
        SpeechToTextManager.getInstance(activity.getApplicationContext()).startListening(new SpeechToTextManager.TranscriptionCallback() {
            @Override
            public void onTranscriptionResult(String text) {
                Toast.makeText(activity, text, Toast.LENGTH_LONG).show();
                speechButton.setEnabled(false);
                TextToSpeechManager.getInstance(activity.getApplicationContext()).speak(text, () -> {
                    activity.runOnUiThread(() -> speechButton.setEnabled(true));
                });
            }

            @Override
            public void onError(String error) {
                if (error != null && error.contains("7")) {
                    Toast.makeText(activity, "??", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(activity, error, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == RECORD_AUDIO_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Button speechButton = activity.findViewById(R.id.button_polar_2);
                if (speechButton != null) {
                    startSpeechLoopback(speechButton);
                }
            } else {
                Toast.makeText(activity, "Microphone permission strictly required", Toast.LENGTH_SHORT).show();
            }
        }
    }
}
