package com.ai.app;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.View;
import android.webkit.ValueCallback;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private ValueCallback<Uri[]> filePathCallback;
    private static final int REQUEST_CODE = 1001;
    private static final int REQUEST_PERMISSION = 1002;
    private File photoFile;
    private String apiKey;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 加载本地 HTML
        webView = new WebView(this);
        setContentView(webView);

        // WebView 设置
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowFileAccessFromFileURLs(true);
        settings.setAllowUniversalAccessFromFileURLs(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMixedContentMode(android.webkit.WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        // 加载本地页面
        webView.loadUrl("file:///android_asset/index.html");

        // WebViewClient - 处理文件上传等
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                // 注入 API Key 设置方法
                injectApiKeyMethod();
            }
        });
    }

    /**
     * 注入 JavaScript 方法让 HTML 获取 API Key
     */
    private void injectApiKeyMethod() {
        String js = "(function() {" +
            "window.getApiKey = function() { return '" + getStoredApiKey() + "'; };" +
            "window.setApiKey = function(key) { localStorage.setItem('agnes_api_key', key); };" +
            "window.showApiKeyDialog = function() { " +
            "  var key = prompt('请输入 Agnes API Key:', window.getApiKey()); " +
            "  if (key) { window.setApiKey(key); }" +
            "};" +
            "})();";
        webView.evaluateJavascript(js, null);
    }

    /**
     * 从 SharedPreferences 获取 API Key
     */
    private String getStoredApiKey() {
        android.preference.PreferenceManager prefs = android.preference.PreferenceManager.getDefaultSharedPreferences(this);
        return prefs.getString("agnes_api_key", "");
    }

    /**
     * 保存 API Key
     */
    private void saveApiKey(String key) {
        android.preference.PreferenceManager.getDefaultSharedPreferences(this)
            .edit()
            .putString("agnes_api_key", key)
            .apply();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_CODE) {
            if (filePathCallback != null) {
                Uri[] results = null;
                if (resultCode == RESULT_OK && data != null) {
                    String dataString = data.getDataString();
                    if (dataString != null) {
                        results = new Uri[]{Uri.parse(dataString)};
                    }
                }
                filePathCallback.onReceiveValue(results);
                filePathCallback = null;
            }
        }
    }

    /**
     * 请求权限
     */
    private void requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+ 不需要额外权限
            openFileChooser(null);
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Android 10+ Scoped Storage，不需要 WRITE_EXTERNAL_STORAGE
            openFileChooser(null);
        } else {
            // Android 9 及以下需要权限
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE},
                    REQUEST_PERMISSION);
            } else {
                openFileChooser(null);
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_PERMISSION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                openFileChooser(null);
            } else {
                Toast.makeText(this, "需要存储权限才能上传图片", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * 打开文件选择器
     */
    private void openFileChooser(ValueCallback<Uri> uploadMsg) {
        filePathCallback = new ValueCallback<Uri[]>() {
            @Override
            public void onReceiveValue(Uri[] results) {
                if (uploadMsg != null) {
                    uploadMsg.onReceiveValue(results);
                }
            }
        };

        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(Intent.createChooser(intent, "选择文件"), REQUEST_CODE);
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.destroy();
        }
        super.onDestroy();
    }
}
