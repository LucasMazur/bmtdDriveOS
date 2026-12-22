package com.bmtd.driveos;

import android.os.Bundle;
import android.view.View;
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
    private final android.os.Handler clockHandler = new android.os.Handler();
    private TextView clockText, dateText;
    private View homeScreen, navigationScreen, mediaScreen;
    private WebView navigationWebView, mediaWebView;

    private final Runnable clockRunnable = new Runnable() {
        @Override public void run() {
            updateClock();
            clockHandler.postDelayed(this, 30000);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        homeScreen = findViewById(R.id.homeScreen);
        navigationScreen = findViewById(R.id.navigationScreen);
        mediaScreen = findViewById(R.id.mediaScreen);
        clockText = findViewById(R.id.clockText);
        dateText = findViewById(R.id.dateText);
        navigationWebView = findViewById(R.id.navigationWebView);
        mediaWebView = findViewById(R.id.mediaWebView);

        configureWebView(navigationWebView);
        configureWebView(mediaWebView);

        findViewById(R.id.wazeTile).setOnClickListener(v -> showNavigation());
        findViewById(R.id.musicTile).setOnClickListener(v -> showMedia("https://music.youtube.com"));
        findViewById(R.id.youtubeTile).setOnClickListener(v -> showMedia("https://m.youtube.com"));
        findViewById(R.id.mapsTile).setOnClickListener(v -> showNavigation());

        findViewById(R.id.navigationBack).setOnClickListener(v -> showHome());
        findViewById(R.id.mediaBack).setOnClickListener(v -> showHome());
        updateClock();
    }

    private void configureWebView(WebView webView) {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
    }

    private void updateClock() {
        Date now = new Date();
        clockText.setText(new SimpleDateFormat("HH:mm", Locale.getDefault()).format(now));
        dateText.setText(new SimpleDateFormat("EEEE, dd 'de' MMMM", new Locale("pt", "BR")).format(now));
    }

    private void showNavigation() {
        homeScreen.setVisibility(View.GONE);
        mediaScreen.setVisibility(View.GONE);
        navigationScreen.setVisibility(View.VISIBLE);
        if (navigationWebView.getUrl() == null) {
            // Waze Live Map opens inside this app; full turn-by-turn embedding requires Waze's restricted SDK.
            navigationWebView.loadUrl("https://www.waze.com/live-map");
        }
    }

    private void showMedia(String url) {
        homeScreen.setVisibility(View.GONE);
        navigationScreen.setVisibility(View.GONE);
        mediaScreen.setVisibility(View.VISIBLE);
        if (mediaWebView.getUrl() == null || !url.equals(mediaWebView.getUrl())) {
            mediaWebView.loadUrl(url);
        }
    }

    private void showHome() {
        navigationScreen.setVisibility(View.GONE);
        mediaScreen.setVisibility(View.GONE);
        homeScreen.setVisibility(View.VISIBLE);
    }

    @Override public void onBackPressed() {
        if (navigationScreen.getVisibility() == View.VISIBLE) {
            if (navigationWebView.canGoBack()) navigationWebView.goBack();
            else showHome();
        } else if (mediaScreen.getVisibility() == View.VISIBLE) {
            if (mediaWebView.canGoBack()) mediaWebView.goBack();
            else showHome();
        } else {
            super.onBackPressed();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        clockHandler.removeCallbacks(clockRunnable);
        clockHandler.post(clockRunnable);
    }

    @Override protected void onPause() {
        clockHandler.removeCallbacks(clockRunnable);
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (navigationWebView != null) navigationWebView.destroy();
        if (mediaWebView != null) mediaWebView.destroy();
        clockHandler.removeCallbacks(clockRunnable);
        super.onDestroy();
    }
}
