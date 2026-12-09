package com.nexusai.assistant;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;

import androidx.core.app.NotificationCompat;

import java.util.ArrayList;
import java.util.Locale;

public class NexusVoiceService extends Service {

    private static final String CHANNEL_ID = "nexus_wake_channel";
    private SpeechRecognizer recognizer;
    private Handler mainHandler;
    private boolean isRunning = false;

    @Override
    public void onCreate() {
        super.onCreate();
        mainHandler = new Handler(Looper.getMainLooper());
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification notif = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Nexus AI Active")
                .setContentText("Background mein 'Hello Nexus' sun raha hai...")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();

        startForeground(1001, notif);
        isRunning = true;
        mainHandler.post(this::startListeningLoop);
        return START_STICKY;
    }

    private void startListeningLoop() {
        if (!isRunning) return;
        try {
            if (recognizer != null) {
                recognizer.destroy();
                recognizer = null;
            }
            if (!SpeechRecognizer.isRecognitionAvailable(this)) return;
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {}
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {}
                @Override public void onPartialResults(Bundle partialResults) {}
                @Override public void onEvent(int eventType, Bundle params) {}

                @Override
                public void onError(int error) {
                    if (isRunning) mainHandler.postDelayed(() -> startListeningLoop(), 600);
                }

                @Override
                public void onResults(Bundle results) {
                    ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        String spoken = matches.get(0);
                        String low = spoken.toLowerCase(Locale.ROOT);
                        if (low.contains("hello nexus") || low.contains("hey nexus") || low.contains("nexus")) {
                            try {
                                new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
                                    .startTone(ToneGenerator.TONE_PROP_ACK, 180);
                            } catch (Exception ignored) {}

                            String query = spoken.replaceAll("(?i)(hello|hey|ok)\\s*nexus[,:]?\\s*", "").trim();
                            Intent wake = new Intent(NexusVoiceService.this, MainActivity.class);
                            wake.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                            if (!query.isEmpty()) wake.putExtra("wake_query", query);
                            startActivity(wake);
                        }
                    }
                    if (isRunning) mainHandler.postDelayed(() -> startListeningLoop(), 400);
                }
            });

            Intent recIntent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            recIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            recIntent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN");
            recognizer.startListening(recIntent);
        } catch (Exception e) {
            if (isRunning) mainHandler.postDelayed(() -> startListeningLoop(), 1200);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Nexus AI Wake Word", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }

    @Override
    public void onDestroy() {
        isRunning = false;
        if (recognizer != null) {
            try { recognizer.destroy(); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
