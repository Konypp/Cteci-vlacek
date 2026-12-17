package cz.vlacek.cteci;

import android.content.Context;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.webkit.JavascriptInterface;

import java.util.Locale;
import java.util.Set;

/**
 * Čtení zadání nahlas pro předškolní hry. Používá český hlas telefonu
 * (Google převod textu na řeč) a vybere ten nejkvalitnější nainstalovaný.
 */
final class Speech implements TextToSpeech.OnInitListener {
    private static final Locale CS = new Locale("cs", "CZ");
    private final TextToSpeech tts;
    private boolean ready;
    private String pending;

    Speech(Context c) {
        tts = new TextToSpeech(c.getApplicationContext(), this);
    }

    @Override
    public void onInit(int status) {
        if (status != TextToSpeech.SUCCESS) return;
        tts.setLanguage(CS);
        try {
            Voice best = null;
            Set<Voice> voices = tts.getVoices();
            if (voices != null) {
                for (Voice v : voices) {
                    if (v.getLocale() == null || !"cs".equals(v.getLocale().getLanguage())) continue;
                    if (v.getFeatures() != null && v.getFeatures().contains("notInstalled")) continue;
                    if (best == null || v.getQuality() > best.getQuality()) best = v;
                }
            }
            if (best != null) tts.setVoice(best);
        } catch (Exception ignored) {
        }
        tts.setSpeechRate(0.9f);
        ready = true;
        if (pending != null) {
            speak(pending);
            pending = null;
        }
    }

    @JavascriptInterface
    public void speak(String text) {
        if (!ready) {
            pending = text;
            return;
        }
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "vlacek");
    }

    void stop() {
        tts.stop();
    }

    void shutdown() {
        tts.shutdown();
    }
}
