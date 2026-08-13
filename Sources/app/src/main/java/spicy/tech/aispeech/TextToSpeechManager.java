package spicy.tech.aispeech;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import java.util.LinkedList;
import java.util.Locale;
import java.util.Queue;

public class TextToSpeechManager {
    private static TextToSpeechManager instance;
    private TextToSpeech textToSpeech;
    private boolean isInitialized = false;
    private final Queue<String> messageQueue = new LinkedList<>();

    public interface PlaybackCallback {
        void onPlaybackComplete();
    }
    
    private PlaybackCallback currentPlaybackCallback;

    private TextToSpeechManager(Context context) {
        textToSpeech = new TextToSpeech(context.getApplicationContext(), status -> {
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech.setLanguage(Locale.US);
                
                textToSpeech.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener() {
                    @Override
                    public void onStart(String utteranceId) {}
                    
                    @Override
                    public void onDone(String utteranceId) {
                        if (currentPlaybackCallback != null) {
                            currentPlaybackCallback.onPlaybackComplete();
                            currentPlaybackCallback = null;
                        }
                    }
                    
                    @Override
                    public void onError(String utteranceId) {
                        if (currentPlaybackCallback != null) {
                            currentPlaybackCallback.onPlaybackComplete();
                            currentPlaybackCallback = null;
                        }
                    }
                });
                
                isInitialized = true;
                flushQueue();
            }
        });
    }

    public static synchronized TextToSpeechManager getInstance(Context context) {
        if (instance == null) {
            instance = new TextToSpeechManager(context);
        }
        return instance;
    }

    public void speak(String text) {
        speak(text, null);
    }

    public void speak(String text, PlaybackCallback callback) {
        this.currentPlaybackCallback = callback;
        if (isInitialized) {
            String utteranceId = java.util.UUID.randomUUID().toString();
            textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId);
        } else {
            messageQueue.add(text);
            if (callback != null) {
                callback.onPlaybackComplete();
                currentPlaybackCallback = null;
            }
        }
    }

    private void flushQueue() {
        while (!messageQueue.isEmpty()) {
            String text = messageQueue.poll();
            textToSpeech.speak(text, TextToSpeech.QUEUE_ADD, null, null);
        }
    }

    public void shutdown() {
        if (textToSpeech != null) {
            textToSpeech.stop();
            textToSpeech.shutdown();
        }
        instance = null;
    }
}
