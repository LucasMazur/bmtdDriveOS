package com.bmtd.driveos;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Handler;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private final Handler clockHandler = new Handler();
    private TextView clockText;
    private TextView dateText;

    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            updateClock();
            clockHandler.postDelayed(this, 30 * 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        clockText = findViewById(R.id.clockText);
        dateText = findViewById(R.id.dateText);
        updateClock();

        findViewById(R.id.wazeTile).setOnClickListener(v -> openApp("com.waze", "Waze"));
        findViewById(R.id.musicTile).setOnClickListener(v ->
                openApp("com.google.android.apps.youtube.music", "YouTube Music"));
        findViewById(R.id.youtubeTile).setOnClickListener(v ->
                openApp("com.google.android.youtube", "YouTube"));
        findViewById(R.id.mapsTile).setOnClickListener(v ->
                openApp("com.google.android.apps.maps", "Google Maps"));
    }

    private void updateClock() {
        Date now = new Date();
        clockText.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        dateText.setText(new SimpleDateFormat("EEEE, dd 'de' MMMM", new Locale("pt", "BR")).format(now));
    }

    private void openApp(String packageName, String appLabel) {
        PackageManager pm = getPackageManager();
        Intent launchIntent = pm.getLaunchIntentForPackage(packageName);
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(launchIntent);
        } else {
            Toast.makeText(this, appLabel + " não está instalado neste tablet.", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        clockHandler.removeCallbacks(clockRunnable);
        clockHandler.post(clockRunnable);
    }

    @Override
    protected void onPause() {
        clockHandler.removeCallbacks(clockRunnable);
        super.onPause();
    }
}
