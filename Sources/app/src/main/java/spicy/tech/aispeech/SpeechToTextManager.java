package spicy.tech.aispeech;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import java.util.ArrayList;

public class SpeechToTextManager {
    private static SpeechToTextManager instance;
    private final SpeechRecognizer speechRecognizer;
    private final Intent speechRecognizerIntent;
    private TranscriptionCallback callback;

    public interface TranscriptionCallback {
        void onTranscriptionResult(String text);
        void onError(String error);
    }

    private SpeechToTextManager(Context context) {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.getApplicationContext());
        speechRecognizerIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        speechRecognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        speechRecognizerIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US");

        speechRecognizer.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {}
            @Override
            public void onBeginningOfSpeech() {}
            @Override
            public void onRmsChanged(float rmsdB) {}
            @Override
            public void onBufferReceived(byte[] buffer) {}
            @Override
            public void onEndOfSpeech() {}
            @Override
            public void onError(int error) {
                if (callback != null) callback.onError("Error code: " + error);
            }
            @Override
            public void onResults(Bundle results) {
                if (callback != null) {
                    ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        callback.onTranscriptionResult(matches.get(0));
                    }
                }
            }
            @Override
            public void onPartialResults(Bundle partialResults) {}
            @Override
            public void onEvent(int eventType, Bundle params) {}
        });
    }

    public static synchronized SpeechToTextManager getInstance(Context context) {
        if (instance == null) {
            instance = new SpeechToTextManager(context);
        }
        return instance;
    }

    public void startListening(TranscriptionCallback callback) {
        this.callback = callback;
        speechRecognizer.startListening(speechRecognizerIntent);
    }

    public void stopListening() {
        speechRecognizer.stopListening();
    }

    public void shutdown() {
        if (speechRecognizer != null) {
            speechRecognizer.destroy();
        }
        instance = null;
    }
}
