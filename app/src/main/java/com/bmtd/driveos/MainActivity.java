package com.bmtd.driveos;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private static final int REQUEST_LOCATION_FOR_BLE = 101;
    private final android.os.Handler handler = new android.os.Handler();
    private TextView clockText, dateText;
    private WebView mapWebView, musicWebView;
    private TextView obdStatus;
    private ObdBleManager obdManager;
    private int accentIndex = 0;
    private final int[] accents = new int[] {0xFFC000F0, 0xFF00BCD4, 0xFFFF5722, 0xFF8BC34A};

    private final Runnable refreshRunnable = new Runnable() {
        @Override public void run() {
            Date now = new Date();
            clockText.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
            dateText.setText(new SimpleDateFormat("EEE, dd MMM", new Locale("pt", "BR")).format(now).toUpperCase(Locale.getDefault()));
            handler.postDelayed(this, 30000);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        clockText = findViewById(R.id.clockText);
        dateText = findViewById(R.id.dateText);
        obdStatus = findViewById(R.id.obdStatus);
        mapWebView = findViewById(R.id.mapWebView);
        musicWebView = findViewById(R.id.musicWebView);

        configureWebView(mapWebView);
        configureWebView(musicWebView);
        mapWebView.loadUrl("file:///android_asset/map_dashboard.html");
        musicWebView.loadUrl("https://music.youtube.com");

        findViewById(R.id.settingsButton).setOnClickListener(v -> cycleAccent());
        obdManager = new ObdBleManager(this, new ObdBleManager.Listener() {
            @Override public void onStatus(String status) {
                obdStatus.setText(status.length() > 18 ? status.substring(0, 18) : status);
                obdStatus.setTextColor(status.contains("dados reais") ? 0xFF8BC34A : 0xFFFFB36B);
                Toast.makeText(MainActivity.this, status, Toast.LENGTH_SHORT).show();
            }
            @Override public void onValues(float speedKmh, float rpm, float coolantC, float voltage) {
                ((InstrumentClusterView) findViewById(R.id.instrumentCluster)).setObdValues(speedKmh, rpm, coolantC, voltage);
            }
        });
        obdStatus.setOnClickListener(v -> startObdWithRequiredPermission());
        startObdWithRequiredPermission();
    }

    private void startObdWithRequiredPermission() {
        // Android 6–9 require runtime location permission for BLE scanning.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION}, REQUEST_LOCATION_FOR_BLE);
            obdStatus.setText("Permissão localização");
            return;
        }
        obdManager.start();
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_LOCATION_FOR_BLE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                obdManager.start();
            } else {
                obdStatus.setText("BLE requer localização");
                Toast.makeText(this, "Autorize localização para procurar o adaptador OBD BLE.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void configureWebView(WebView webView) {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setGeolocationEnabled(true);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient() {
            @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, false);
            }
        });
    }

    private void cycleAccent() {
        accentIndex = (accentIndex + 1) % accents.length;
        int color = accents[accentIndex];
        findViewById(R.id.brandAccent).setBackgroundColor(color);
        ((InstrumentClusterView) findViewById(R.id.instrumentCluster)).setAccentColor(color);
        findViewById(R.id.settingsButton).setBackgroundColor(color);
        Toast.makeText(this, "Cor de destaque alterada", Toast.LENGTH_SHORT).show();
    }

    @Override protected void onResume() {
        super.onResume();
        handler.removeCallbacks(refreshRunnable);
        handler.post(refreshRunnable);
        if (mapWebView != null) mapWebView.onResume();
        if (musicWebView != null) musicWebView.onResume();
    }

    @Override protected void onPause() {
        handler.removeCallbacks(refreshRunnable);
        if (mapWebView != null) mapWebView.onPause();
        if (musicWebView != null) musicWebView.onPause();
        super.onPause();
    }

    @Override public void onBackPressed() {
        // The main dashboard is the app's home surface. Avoid exiting accidentally.
        Toast.makeText(this, "BMTD DRIVE OS: painel principal", Toast.LENGTH_SHORT).show();
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(refreshRunnable);
        if (obdManager != null) obdManager.stop();
        if (mapWebView != null) mapWebView.destroy();
        if (musicWebView != null) musicWebView.destroy();
        super.onDestroy();
    }
}
