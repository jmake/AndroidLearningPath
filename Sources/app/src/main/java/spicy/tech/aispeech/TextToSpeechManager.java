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

    private TextToSpeechManager(Context context) {
        textToSpeech = new TextToSpeech(context.getApplicationContext(), status -> {
            if (status == TextToSpeech.SUCCESS) {
                textToSpeech.setLanguage(Locale.US);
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
        if (isInitialized) {
            textToSpeech.speak(text, TextToSpeech.QUEUE_FLUSH, null, null);
        } else {
            messageQueue.add(text);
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
