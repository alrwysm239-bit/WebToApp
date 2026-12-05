package com.webforge.shell;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfRenderer;
import android.hardware.biometrics.BiometricPrompt;
import android.media.MediaScannerConnection;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.TextUtils;
import android.text.method.HideReturnsTransformationMethod;
import android.text.method.PasswordTransformationMethod;
import android.util.Base64;
import android.util.Log;
import android.util.LruCache;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.MimeTypeMap;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public class MainActivity extends Activity {

    private static final String TAG = "WebForgeShell";
    private static final String VIRTUAL_HOST = "webforge.app";
    private static final String VIRTUAL_HOME_URL = "https://" + VIRTUAL_HOST + "/index.html";
    private static final int REQ_FILE_CHOOSER = 4101;
    private static final int REQ_PERMISSIONS = 4102;

    private static final String[] AD_BLOCK_HOSTS = new String[]{
            "doubleclick.net", "googlesyndication.com", "adservice.google.",
            "ads.facebook.com", "an.facebook.com", "taboola.com",
            "outbrain.com", "scorecardresearch.com", "criteo.com",
            "ads.yahoo.com", "adnxs.com", "pubmatic.com"
    };

    private FrameLayout rootLayout;
    private LinearLayout mainColumn;
    private WebView webView;
    private ProgressBar loadingBar;
    private FrameLayout splashOverlay;
    private FrameLayout lockOverlay;
    private FrameLayout customVideoContainer;
    private View customVideoView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private LinearLayout floatingBar;
    private LinearLayout downloadBanner;
    private TextView downloadBannerText;
    private Button downloadOpenButton;

    private ValueCallback<Uri[]> filePathCallback;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService downloadExecutor = Executors.newSingleThreadExecutor();
    private final Runnable hideDownloadBannerRunnable = new Runnable() {
        @Override
        public void run() {
            if (downloadBanner != null) {
                downloadBanner.setVisibility(View.GONE);
            }
        }
    };

    private String sourceMode = "html";
    private String startUrl = "";
    private String appName = "WebForge App";
    private String themeColor = "#5B3DF5";
    private String statusBarColor = "#0C0A20";
    private String navBarColor = "#0C0A20";
    private String orientationMode = "auto";
    private boolean isFullscreen = false;
    private boolean pullToRefresh = true;
    private boolean keepScreenOn = false;
    private boolean enableZoom = false;
    private boolean desktopMode = false;
    private boolean showProgressBar = true;
    private boolean showFloatingBar = false;
    private boolean openExternalLinks = false;
    private String backBehavior = "history";
    private String customUserAgent = "";
    private boolean splashEnabled = true;
    private long splashDurationMs = 1500L;
    private String splashTitle = "";
    private String splashSubtitle = "";
    private String splashBgColor = "#0C0A20";
    private String splashAccentColor = "#00C6FF";
    private boolean showSplashSpinner = true;

    // Password Lock
    private boolean appLockEnabled = false;
    private String appLockPassword = "";
    private String appLockTitle = "";
    private boolean isAppUnlocked = true;

    // Ads Monetization
    private boolean adsEnabled = false;
    private String admobAppId = "";
    private String admobBannerId = "";
    private String admobInterstitialId = "";
    private String metaAudienceBannerId = "";
    private String unityGameId = "";
    private String appLovinSdkKey = "";
    private String customHtmlAdScript = "";
    private boolean adPlacementBottomBanner = true;

    // Extra WebToApp features
    private boolean blockAdsTrackers = false;
    private boolean preventScreenshots = false;
    private boolean bottomNavBarEnabled = false;
    private boolean exitDialogEnabled = false;
    private String deepLinkScheme = "";
    private String aboutAppText = "";
    private boolean biometricLockEnabled = false;
    private boolean localNotificationsEnabled = false;
    private boolean shareTargetEnabled = false;
    private boolean printPdfEnabled = false;
    private boolean offlinePageCacheEnabled = false;
    private String customOfflineHtml = "";
    private String pdfDefaultViewerMode = "external";

    private FrameLayout pdfViewerOverlay;
    private TextView pdfTopBarTitle;
    private TextView pdfPageCounterView;
    private Button pdfPrevButton;
    private Button pdfNextButton;
    private ImageView pdfPageImageView;
    private LinearLayout pdfErrorContainer;
    private TextView pdfErrorMessage;
    private PdfRenderer activePdfRenderer;
    private ParcelFileDescriptor activePdfFd;
    private File activePdfFile;
    private String activePdfTitle = "document.pdf";
    private int activePdfPageIndex = 0;
    private int activePdfPageCount = 0;
    private final Matrix pdfMatrix = new Matrix();
    private float pdfScale = 1f;
    private float pdfBaseScale = 1f;
    private LruCache<Integer, Bitmap> pdfBitmapCache;

    private String pendingSharedText = null;
    private String pendingSharedSubject = null;

    private long lastBackPressMs = 0L;
    private long createTimeMs = 0L;
    private boolean splashDismissed = false;
    private float pullStartY = -1f;
    private String homeTargetUrl = VIRTUAL_HOME_URL;

    @SuppressLint({"SetJavaScriptEnabled", "ClickableViewAccessibility"})
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        try {
            requestWindowFeature(Window.FEATURE_NO_TITLE);
        } catch (Throwable ignored) {
        }
        super.onCreate(savedInstanceState);
        createTimeMs = System.currentTimeMillis();

        try {
            loadConfig();
            applyOrientation(orientationMode);

            int splashBgInt = safeParseColor(splashBgColor, 0xFF0C0A20);
            int accentInt = safeParseColor(splashAccentColor, 0xFF00C6FF);
            int themeInt = safeParseColor(themeColor, 0xFF5B3DF5);
            int navInt = safeParseColor(navBarColor, 0xFF0C0A20);

            rootLayout = new FrameLayout(this);
            rootLayout.setBackgroundColor(splashBgInt);

            mainColumn = new LinearLayout(this);
            mainColumn.setOrientation(LinearLayout.VERTICAL);
            mainColumn.setLayoutParams(new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));

            webView = new WebView(this);
            webView.setBackgroundColor(splashBgInt);
            webView.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    0,
                    1f
            ));
            configureWebSettings();

            if (pullToRefresh) {
                webView.setOnTouchListener(new View.OnTouchListener() {
                    @Override
                    public boolean onTouch(View v, MotionEvent event) {
                        if (event.getAction() == MotionEvent.ACTION_DOWN && webView.getScrollY() == 0) {
                            pullStartY = event.getRawY();
                        } else if (event.getAction() == MotionEvent.ACTION_UP && pullStartY > 0f) {
                            float delta = event.getRawY() - pullStartY;
                            pullStartY = -1f;
                            if (delta > 280f && webView.getScrollY() == 0) {
                                webView.reload();
                                Toast.makeText(MainActivity.this, "↻ Refreshing...", Toast.LENGTH_SHORT).show();
                            }
                        } else if (event.getAction() == MotionEvent.ACTION_CANCEL) {
                            pullStartY = -1f;
                        }
                        return false;
                    }
                });
            }

            mainColumn.addView(webView);

            if (bottomNavBarEnabled) {
                mainColumn.addView(buildBottomNavBar(navInt, accentInt, themeInt));
            }

            if (adsEnabled && adPlacementBottomBanner) {
                View adSlot = buildAdBannerContainer(accentInt, navInt);
                if (adSlot != null) {
                    mainColumn.addView(adSlot);
                }
            }

            rootLayout.addView(mainColumn);

            loadingBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
            loadingBar.setMax(100);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                loadingBar.setProgressTintList(ColorStateList.valueOf(accentInt));
            }
            loadingBar.setVisibility(showProgressBar ? View.VISIBLE : View.GONE);
            rootLayout.addView(loadingBar, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(3), Gravity.TOP
            ));

            customVideoContainer = new FrameLayout(this);
            customVideoContainer.setBackgroundColor(Color.BLACK);
            customVideoContainer.setVisibility(View.GONE);
            rootLayout.addView(customVideoContainer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ));

            if (showFloatingBar) {
                floatingBar = buildFloatingBar(accentInt);
                FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
                );
                barLp.bottomMargin = dpToPx(bottomNavBarEnabled ? 72 : 18);
                rootLayout.addView(floatingBar, barLp);
            }

            downloadBanner = buildDownloadBanner(accentInt);
            FrameLayout.LayoutParams dlLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM
            );
            int dlBottomMargin = dpToPx(bottomNavBarEnabled ? 64 : 16);
            dlLp.setMargins(dpToPx(14), 0, dpToPx(14), dlBottomMargin);
            downloadBanner.setVisibility(View.GONE);
            rootLayout.addView(downloadBanner, dlLp);

            pdfViewerOverlay = buildPdfViewerOverlay(accentInt, themeInt);
            pdfViewerOverlay.setVisibility(View.GONE);
            rootLayout.addView(pdfViewerOverlay, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ));

            boolean hasPasswordLock = appLockEnabled && appLockPassword != null && !appLockPassword.trim().isEmpty();
            if (biometricLockEnabled || hasPasswordLock) {
                isAppUnlocked = false;
                lockOverlay = buildLockOverlay(splashBgInt, accentInt, themeInt, hasPasswordLock);
                rootLayout.addView(lockOverlay, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                ));
            }

            if (splashEnabled) {
                splashOverlay = buildSplashOverlay(splashBgInt, accentInt);
                rootLayout.addView(splashOverlay, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                ));
                handler.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        dismissSplash();
                    }
                }, Math.max(500L, splashDurationMs));
            } else {
                splashDismissed = true;
            }

            setContentView(rootLayout);
            applyWindowStyling();
            rootLayout.post(new Runnable() {
                @Override
                public void run() {
                    applyFullscreenInternal(isFullscreen);
                }
            });

            captureShareTargetIntent(getIntent());
            homeTargetUrl = resolveLaunchUrl(getIntent());
            webView.loadUrl(homeTargetUrl);
            requestMissingManifestPermissions();
            if (biometricLockEnabled && !isAppUnlocked) {
                handler.postDelayed(new Runnable() {
                    @Override public void run() { triggerBiometricPrompt(null); }
                }, splashEnabled ? Math.max(500L, splashDurationMs) + 120L : 250L);
            }
        } catch (Throwable err) {
            Log.e(TAG, "Initialization error", err);
            showSafeFallbackError(err);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        captureShareTargetIntent(intent);
        if (pendingSharedText != null && webView != null) {
            injectSharedPayloadToJs();
        }
    }

    private String resolveLaunchUrl(Intent intent) {
        if (intent != null && Intent.ACTION_VIEW.equals(intent.getAction()) && intent.getData() != null) {
            String raw = intent.getDataString();
            if (raw != null && (raw.startsWith("http://") || raw.startsWith("https://"))) {
                return raw;
            }
        }
        return ("url".equalsIgnoreCase(sourceMode) && startUrl != null && !startUrl.trim().isEmpty())
                ? normalizeUrl(startUrl.trim())
                : VIRTUAL_HOME_URL;
    }

    private void showSafeFallbackError(Throwable err) {
        try {
            ScrollView scroll = new ScrollView(this);
            scroll.setBackgroundColor(0xFF0C0A20);
            LinearLayout box = new LinearLayout(this);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dpToPx(24), dpToPx(36), dpToPx(24), dpToPx(24));

            TextView title = new TextView(this);
            title.setText(appName + " — Runtime Diagnostics");
            title.setTextColor(0xFF00C6FF);
            title.setTextSize(18f);
            title.setTypeface(Typeface.DEFAULT_BOLD);
            box.addView(title);

            TextView msg = new TextView(this);
            String detail = err.getClass().getSimpleName() + ": " + String.valueOf(err.getMessage());
            msg.setText(detail);
            msg.setTextColor(0xFFF4F6FF);
            msg.setTextSize(14f);
            msg.setTextIsSelectable(true);
            msg.setPadding(0, dpToPx(12), 0, dpToPx(12));
            box.addView(msg);

            scroll.addView(box);
            setContentView(scroll);
        } catch (Throwable ignored) {
        }
    }

    private void loadConfig() {
        try {
            InputStream is = getAssets().open("app_config.json");
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) {
                baos.write(buf, 0, n);
            }
            is.close();
            JSONObject obj = new JSONObject(new String(baos.toByteArray(), StandardCharsets.UTF_8));
            sourceMode = obj.optString("sourceMode", "html");
            startUrl = obj.optString("startUrl", "");
            appName = obj.optString("appName", "WebForge App");
            themeColor = obj.optString("themeColor", "#5B3DF5");
            statusBarColor = obj.optString("statusBarColor", "#0C0A20");
            navBarColor = obj.optString("navBarColor", "#0C0A20");
            orientationMode = obj.optString("orientation", "auto");
            isFullscreen = obj.optBoolean("fullscreen", false);
            pullToRefresh = obj.optBoolean("pullToRefresh", true);
            keepScreenOn = obj.optBoolean("keepScreenOn", false);
            enableZoom = obj.optBoolean("enableZoom", false);
            desktopMode = obj.optBoolean("desktopMode", false);
            showProgressBar = obj.optBoolean("showProgressBar", true);
            showFloatingBar = obj.optBoolean("showFloatingBar", false);
            openExternalLinks = obj.optBoolean("openExternalLinks", false);
            backBehavior = obj.optString("backBehavior", "history");
            customUserAgent = obj.optString("customUserAgent", "");
            splashEnabled = obj.optBoolean("splashEnabled", true);
            splashDurationMs = obj.optLong("splashDurationMs", 1500L);
            splashTitle = obj.optString("splashTitle", appName);
            splashSubtitle = obj.optString("splashSubtitle", "");
            splashBgColor = obj.optString("splashBgColor", "#0C0A20");
            splashAccentColor = obj.optString("splashAccentColor", "#00C6FF");
            showSplashSpinner = obj.optBoolean("showSplashSpinner", true);

            appLockEnabled = obj.optBoolean("appLockEnabled", false);
            appLockPassword = obj.optString("appLockPassword", "");
            appLockTitle = obj.optString("appLockTitle", "");

            adsEnabled = obj.optBoolean("adsEnabled", false);
            admobAppId = obj.optString("admobAppId", "");
            admobBannerId = obj.optString("admobBannerId", "");
            admobInterstitialId = obj.optString("admobInterstitialId", "");
            metaAudienceBannerId = obj.optString("metaAudienceBannerId", "");
            unityGameId = obj.optString("unityGameId", "");
            appLovinSdkKey = obj.optString("appLovinSdkKey", "");
            customHtmlAdScript = obj.optString("customHtmlAdScript", "");
            adPlacementBottomBanner = obj.optBoolean("adPlacementBottomBanner", true);

            blockAdsTrackers = obj.optBoolean("blockAdsTrackers", false);
            preventScreenshots = obj.optBoolean("preventScreenshots", false);
            bottomNavBarEnabled = obj.optBoolean("bottomNavBarEnabled", false);
            exitDialogEnabled = obj.optBoolean("exitDialogEnabled", false);
            deepLinkScheme = obj.optString("deepLinkScheme", "");
            aboutAppText = obj.optString("aboutAppText", "");
            biometricLockEnabled = obj.optBoolean("biometricLockEnabled", false);
            localNotificationsEnabled = obj.optBoolean("localNotificationsEnabled", false);
            shareTargetEnabled = obj.optBoolean("shareTargetEnabled", false);
            printPdfEnabled = obj.optBoolean("printPdfEnabled", false);
            offlinePageCacheEnabled = obj.optBoolean("offlinePageCacheEnabled", false);
            customOfflineHtml = obj.optString("customOfflineHtml", "");
            pdfDefaultViewerMode = normalizePdfViewerMode(obj.optString("pdfDefaultViewerMode", "external"));
        } catch (Throwable ignored) {
        }
    }

    private String normalizePdfViewerMode(String raw) {
        if (raw == null) return "external";
        String lower = raw.trim().toLowerCase(Locale.US);
        if ("internal".equals(lower)) return "internal";
        if ("ask".equals(lower) || "system".equals(lower)) return "ask";
        return "external";
    }

    @SuppressLint("SetJavaScriptEnabled")
    private void configureWebSettings() {
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setJavaScriptCanOpenWindowsAutomatically(true);
        ws.setSupportMultipleWindows(false);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setAllowFileAccess(true);
        ws.setAllowContentAccess(true);
        ws.setAllowFileAccessFromFileURLs(true);
        ws.setAllowUniversalAccessFromFileURLs(true);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setUseWideViewPort(true);
        ws.setLoadWithOverviewMode(true);
        ws.setSupportZoom(enableZoom);
        ws.setBuiltInZoomControls(enableZoom);
        ws.setDisplayZoomControls(false);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        if (offlinePageCacheEnabled && !isNetworkAvailable()) {
            ws.setCacheMode(WebSettings.LOAD_CACHE_ELSE_NETWORK);
        } else {
            ws.setCacheMode(WebSettings.LOAD_DEFAULT);
        }

        if (customUserAgent != null && !customUserAgent.trim().isEmpty()) {
            ws.setUserAgentString(customUserAgent.trim());
        } else if (desktopMode) {
            ws.setUserAgentString(
                    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
            );
        }

        try {
            CookieManager.getInstance().setAcceptCookie(true);
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        } catch (Throwable ignored) {
        }

        webView.addJavascriptInterface(new WebForgeBridge(), "WebForgeNative");

        webView.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(final String url, final String userAgent, final String contentDisposition, final String mimeType, long contentLength) {
                if (url == null || url.trim().isEmpty()) {
                    return;
                }
                final String trimmed = url.trim();
                final String resolvedName = sanitizeDownloadFileName(
                        URLUtil.guessFileName(trimmed, contentDisposition, mimeType),
                        mimeType
                );
                if (trimmed.startsWith("blob:")) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                        final String js = "window.__wfFetchBlobUrl && window.__wfFetchBlobUrl("
                                + JSONObject.quote(trimmed) + ","
                                + JSONObject.quote(resolvedName) + ","
                                + JSONObject.quote(mimeType == null ? "" : mimeType) + ");";
                        webView.post(new Runnable() {
                            @Override
                            public void run() {
                                webView.evaluateJavascript(js, null);
                            }
                        });
                    }
                    return;
                }
                if (trimmed.startsWith("data:")) {
                    downloadExecutor.execute(new Runnable() {
                        @Override
                        public void run() {
                            handleDataUrlDownload(trimmed, resolvedName, mimeType);
                        }
                    });
                    return;
                }
                final String referer = webView != null ? webView.getUrl() : homeTargetUrl;
                downloadExecutor.execute(new Runnable() {
                    @Override
                    public void run() {
                        startHttpDownload(trimmed, userAgent, contentDisposition, mimeType, resolvedName, referer);
                    }
                });
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                try {
                    Uri uri = request != null ? request.getUrl() : null;
                    if (uri != null) {
                        String host = uri.getHost();
                        if (VIRTUAL_HOST.equalsIgnoreCase(host)) {
                            String rawPath = uri.getPath();
                            String rel = (rawPath == null || rawPath.isEmpty() || "/".equals(rawPath))
                                    ? "index.html"
                                    : rawPath.replaceFirst("^/+", "");
                            if (rel.contains("..")) {
                                return null;
                            }
                            WebResourceResponse resp = openAssetResponse("www/" + rel);
                            if (resp != null) return resp;
                            if (!rel.contains(".")) {
                                return openAssetResponse("www/index.html");
                            }
                        } else if (blockAdsTrackers && host != null) {
                            String lowerHost = host.toLowerCase(Locale.US);
                            for (String blocked : AD_BLOCK_HOSTS) {
                                if (lowerHost.contains(blocked)) {
                                    return new WebResourceResponse(
                                            "text/plain",
                                            "UTF-8",
                                            new ByteArrayInputStream(new byte[0])
                                    );
                                }
                            }
                        }
                    }
                } catch (Throwable ignored) {
                }
                return super.shouldInterceptRequest(view, request);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                final String rawUrl = uri.toString();
                String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.US);
                if ("blob".equals(scheme)) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                        final String js = "window.__wfFetchBlobUrl && window.__wfFetchBlobUrl("
                                + JSONObject.quote(rawUrl) + ",'download','');";
                        view.post(new Runnable() {
                            @Override
                            public void run() {
                                view.evaluateJavascript(js, null);
                            }
                        });
                    }
                    return true;
                }
                if ("data".equals(scheme) && !rawUrl.startsWith("data:text/html")) {
                    downloadExecutor.execute(new Runnable() {
                        @Override
                        public void run() {
                            handleDataUrlDownload(rawUrl, "", "");
                        }
                    });
                    return true;
                }
                if (isPdfUrl(rawUrl)) {
                    final String refererUrl = view != null ? view.getUrl() : homeTargetUrl;
                    openPdfUrlAsync(rawUrl, refererUrl);
                    return true;
                }
                if (!"http".equals(scheme) && !"https".equals(scheme) && !"file".equals(scheme)
                        && !"about".equals(scheme) && !"data".equals(scheme) && !"blob".equals(scheme)) {
                    openExternalIntent(rawUrl);
                    return true;
                }
                if (openExternalLinks && ("http".equals(scheme) || "https".equals(scheme))) {
                    String targetHost = uri.getHost();
                    String homeHost = Uri.parse(homeTargetUrl).getHost();
                    if (targetHost != null && !VIRTUAL_HOST.equalsIgnoreCase(targetHost)
                            && (homeHost == null || !targetHost.equalsIgnoreCase(homeHost))) {
                        openExternalIntent(rawUrl);
                        return true;
                    }
                }
                return false;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                super.onPageStarted(view, url, favicon);
                injectDownloadInterceptorJs();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                injectDownloadInterceptorJs();
                if (pendingSharedText != null) {
                    injectSharedPayloadToJs();
                }
                if (showProgressBar && loadingBar != null) {
                    loadingBar.setVisibility(View.GONE);
                }
                if (adsEnabled) {
                    injectAdsConfigToJs();
                }
                if (splashEnabled && !splashDismissed) {
                    long elapsed = System.currentTimeMillis() - createTimeMs;
                    long remaining = Math.max(120L, Math.min(splashDurationMs, Math.max(500L, splashDurationMs) - elapsed));
                    handler.postDelayed(new Runnable() {
                        @Override
                        public void run() {
                            dismissSplash();
                        }
                    }, remaining);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request != null && request.isForMainFrame()) {
                    String reqUrl = request.getUrl() != null ? request.getUrl().toString() : "";
                    boolean isRemoteOrCustom = "url".equalsIgnoreCase(sourceMode) || !reqUrl.startsWith("https://" + VIRTUAL_HOST);
                    if (isRemoteOrCustom) {
                        dismissSplash();
                        if (customOfflineHtml != null && !customOfflineHtml.trim().isEmpty()) {
                            view.loadDataWithBaseURL(null, customOfflineHtml, "text/html", "utf-8", null);
                            return;
                        }
                        String safeHome = homeTargetUrl.replace("'", "\\'");
                        String offlineHtml = "<!DOCTYPE html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1.0'>"
                                + "<style>body{margin:0;background:#0C0A20;color:#F4F6FF;font-family:system-ui,sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;text-align:center;padding:24px}"
                                + ".box{max-width:340px;background:#1C1840;border:1px solid #5B3DF5;border-radius:22px;padding:28px}"
                                + "button{margin-top:14px;width:100%;padding:14px;border:none;border-radius:14px;font-weight:700;font-size:15px;color:#0C0A20;background:linear-gradient(90deg,#5B3DF5,#00C6FF)}</style></head>"
                                + "<body><div class='box'><h2>" + escapeHtml(appName) + "</h2>"
                                + "<p style='color:#A8AED8'>تعذر تحميل الصفحة — تحقق من الاتصال بالإنترنت.<br>Unable to reach page.</p>"
                                + "<button onclick=\"location.href='" + safeHome + "'\">إعادة المحاولة / Retry</button></div></body></html>";
                        view.loadDataWithBaseURL(null, offlineHtml, "text/html", "utf-8", null);
                    }
                }
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                if (showProgressBar && loadingBar != null) {
                    loadingBar.setProgress(newProgress);
                    loadingBar.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                }
            }

            @Override
            public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> callback, FileChooserParams fileChooserParams) {
                if (filePathCallback != null) {
                    filePathCallback.onReceiveValue(null);
                }
                filePathCallback = callback;
                try {
                    Intent intent = fileChooserParams.createIntent();
                    startActivityForResult(intent, REQ_FILE_CHOOSER);
                } catch (Exception e) {
                    filePathCallback = null;
                    return false;
                }
                return true;
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
                callback.invoke(origin, true, false);
            }

            @Override
            public void onPermissionRequest(PermissionRequest request) {
                try {
                    request.grant(request.getResources());
                } catch (Throwable ignored) {
                }
            }

            @Override
            public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
                Toast.makeText(MainActivity.this, message, Toast.LENGTH_SHORT).show();
                result.confirm();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
                result.confirm();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
                result.confirm(defaultValue);
                return true;
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback callback) {
                if (customVideoView != null) {
                    callback.onCustomViewHidden();
                    return;
                }
                customVideoView = view;
                customViewCallback = callback;
                customVideoContainer.addView(view, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                ));
                customVideoContainer.setVisibility(View.VISIBLE);
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                applyFullscreenInternal(true);
            }

            @Override
            public void onHideCustomView() {
                if (customVideoView == null) return;
                customVideoContainer.removeView(customVideoView);
                customVideoContainer.setVisibility(View.GONE);
                customVideoView = null;
                if (customViewCallback != null) {
                    customViewCallback.onCustomViewHidden();
                    customViewCallback = null;
                }
                applyOrientation(orientationMode);
                applyFullscreenInternal(isFullscreen);
            }
        });
    }

    private void injectAdsConfigToJs() {
        try {
            JSONObject ads = buildAdsJson();
            String js = "window.WEBFORGE_ADS=" + ads.toString() + ";";
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                webView.evaluateJavascript(js, null);
            }
        } catch (Throwable ignored) {
        }
    }

    private JSONObject buildAdsJson() {
        JSONObject ads = new JSONObject();
        try {
            ads.put("enabled", adsEnabled);
            ads.put("admobAppId", admobAppId);
            ads.put("admobBannerId", admobBannerId);
            ads.put("admobInterstitialId", admobInterstitialId);
            ads.put("metaAudienceBannerId", metaAudienceBannerId);
            ads.put("unityGameId", unityGameId);
            ads.put("appLovinSdkKey", appLovinSdkKey);
        } catch (Throwable ignored) {
        }
        return ads;
    }

    private FrameLayout buildLockOverlay(int bgInt, int accentInt, int themeInt, boolean hasPasswordLock) {
        final FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(bgInt);
        overlay.setClickable(true);
        overlay.setFocusable(true);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dpToPx(24), dpToPx(28), dpToPx(24), dpToPx(24));

        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFF1C1840);
        cardBg.setCornerRadius(dpToPx(22));
        cardBg.setStroke(dpToPx(1), themeInt);
        card.setBackground(cardBg);

        ImageView iconView = new ImageView(this);
        try {
            InputStream is = getAssets().open("splash_icon.png");
            Bitmap bmp = BitmapFactory.decodeStream(is);
            is.close();
            if (bmp != null) iconView.setImageBitmap(bmp);
        } catch (Throwable ignored) {
        }
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(dpToPx(64), dpToPx(64));
        iconLp.bottomMargin = dpToPx(12);
        card.addView(iconView, iconLp);

        TextView title = new TextView(this);
        String headerText = (appLockTitle != null && !appLockTitle.trim().isEmpty())
                ? appLockTitle.trim()
                : (appName + " 🔒");
        title.setText(headerText);
        title.setTextColor(Color.WHITE);
        title.setTextSize(19f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        card.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText(hasPasswordLock
                ? "أدخل كلمة المرور لفتح التطبيق\nEnter password to unlock"
                : "تحقق بالبصمة لفتح التطبيق\nAuthenticate to unlock");
        subtitle.setTextColor(0xFFA8AED8);
        subtitle.setTextSize(12.5f);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dpToPx(6), 0, dpToPx(16));
        card.addView(subtitle);

        final TextView errorView = new TextView(this);
        errorView.setTextColor(0xFFFF5C7C);
        errorView.setTextSize(12f);
        errorView.setGravity(Gravity.CENTER);
        errorView.setVisibility(View.GONE);

        if (hasPasswordLock) {
            final EditText passField = new EditText(this);
            passField.setHint("••••••");
            passField.setHintTextColor(0xFF7D85B2);
            passField.setTextColor(Color.WHITE);
            passField.setTextSize(16f);
            passField.setGravity(Gravity.CENTER);
            passField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            passField.setTransformationMethod(PasswordTransformationMethod.getInstance());
            GradientDrawable inputBg = new GradientDrawable();
            inputBg.setColor(0xFF0C0A20);
            inputBg.setCornerRadius(dpToPx(12));
            inputBg.setStroke(dpToPx(1), accentInt);
            passField.setBackground(inputBg);
            passField.setPadding(dpToPx(14), dpToPx(12), dpToPx(14), dpToPx(12));
            LinearLayout.LayoutParams inputLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            inputLp.bottomMargin = dpToPx(10);
            card.addView(passField, inputLp);
            card.addView(errorView);

            final boolean[] shown = new boolean[]{false};
            TextView toggleBtn = new TextView(this);
            toggleBtn.setText("👁 إظهار / إخفاء");
            toggleBtn.setTextColor(accentInt);
            toggleBtn.setTextSize(12f);
            toggleBtn.setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(12));
            toggleBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    shown[0] = !shown[0];
                    passField.setTransformationMethod(shown[0]
                            ? HideReturnsTransformationMethod.getInstance()
                            : PasswordTransformationMethod.getInstance());
                    passField.setSelection(passField.getText().length());
                }
            });
            card.addView(toggleBtn);

            Button unlockBtn = new Button(this);
            unlockBtn.setText("فتح التطبيق / Unlock");
            unlockBtn.setTextColor(0xFF0C0A20);
            unlockBtn.setTypeface(Typeface.DEFAULT_BOLD);
            GradientDrawable btnBg = new GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{accentInt, 0xFF34E0A1}
            );
            btnBg.setCornerRadius(dpToPx(14));
            unlockBtn.setBackground(btnBg);
            unlockBtn.setPadding(dpToPx(18), dpToPx(12), dpToPx(18), dpToPx(12));
            unlockBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    String entered = passField.getText() != null ? passField.getText().toString() : "";
                    if (entered.equals(appLockPassword)) {
                        unlockLockOverlay();
                    } else {
                        errorView.setText("كلمة المرور غير صحيحة • Incorrect password");
                        errorView.setVisibility(View.VISIBLE);
                    }
                }
            });
            card.addView(unlockBtn, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ));
        } else {
            card.addView(errorView);
        }

        if (biometricLockEnabled) {
            Button bioBtn = new Button(this);
            bioBtn.setText("🔓 فتح بالبصمة / Biometric");
            bioBtn.setTextColor(Color.WHITE);
            bioBtn.setTypeface(Typeface.DEFAULT_BOLD);
            GradientDrawable bioBg = new GradientDrawable();
            bioBg.setColor(0xFF2B2558);
            bioBg.setCornerRadius(dpToPx(14));
            bioBg.setStroke(dpToPx(1), accentInt);
            bioBtn.setBackground(bioBg);
            bioBtn.setPadding(dpToPx(18), dpToPx(12), dpToPx(18), dpToPx(12));
            LinearLayout.LayoutParams bioLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            bioLp.topMargin = dpToPx(10);
            bioBtn.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    triggerBiometricPrompt(errorView);
                }
            });
            card.addView(bioBtn, bioLp);
        }

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                dpToPx(310), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        );
        overlay.addView(card, cardLp);
        return overlay;
    }

    private void unlockLockOverlay() {
        isAppUnlocked = true;
        if (lockOverlay != null) {
            lockOverlay.animate().alpha(0f).setDuration(220L).withEndAction(new Runnable() {
                @Override
                public void run() {
                    if (lockOverlay != null) {
                        lockOverlay.setVisibility(View.GONE);
                    }
                }
            }).start();
        }
    }

    private void triggerBiometricPrompt(final TextView errorView) {
        if (Build.VERSION.SDK_INT < 28) {
            if (appLockPassword == null || appLockPassword.trim().isEmpty()) {
                unlockLockOverlay();
            }
            return;
        }
        try {
            BiometricPrompt.Builder builder = new BiometricPrompt.Builder(this)
                    .setTitle(appName)
                    .setSubtitle("التحقق بالبصمة / Biometric Unlock")
                    .setNegativeButton("إلغاء / Cancel", getMainExecutor(), new DialogInterface.OnClickListener() {
                        @Override
                        public void onClick(DialogInterface dialog, int which) {
                            if (errorView != null) {
                                errorView.setText("تم إلغاء التحقق الحيوي");
                                errorView.setVisibility(View.VISIBLE);
                            }
                        }
                    });
            BiometricPrompt prompt = builder.build();
            prompt.authenticate(new CancellationSignal(), getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    runOnUiThread(new Runnable() {
                        @Override public void run() { unlockLockOverlay(); }
                    });
                }

                @Override
                public void onAuthenticationError(int errorCode, final CharSequence errString) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (errorView != null) {
                                errorView.setText(String.valueOf(errString));
                                errorView.setVisibility(View.VISIBLE);
                            }
                        }
                    });
                }

                @Override
                public void onAuthenticationFailed() {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            if (errorView != null) {
                                errorView.setText("لم تتطابق البصمة، حاول مرة أخرى");
                                errorView.setVisibility(View.VISIBLE);
                            }
                        }
                    });
                }
            });
        } catch (Throwable err) {
            if (appLockPassword == null || appLockPassword.trim().isEmpty()) {
                unlockLockOverlay();
            } else if (errorView != null) {
                errorView.setText("Biometric unavailable: " + err.getMessage());
                errorView.setVisibility(View.VISIBLE);
            }
        }
    }

    private void captureShareTargetIntent(Intent intent) {
        if (!shareTargetEnabled || intent == null) return;
        if (Intent.ACTION_SEND.equals(intent.getAction()) && "text/plain".equals(intent.getType())) {
            String txt = intent.getStringExtra(Intent.EXTRA_TEXT);
            if (txt != null && !txt.trim().isEmpty()) {
                pendingSharedText = txt;
                pendingSharedSubject = intent.getStringExtra(Intent.EXTRA_SUBJECT);
            }
        }
    }

    private void injectSharedPayloadToJs() {
        if (webView == null || pendingSharedText == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) return;
        try {
            JSONObject payload = new JSONObject();
            payload.put("text", pendingSharedText);
            payload.put("subject", pendingSharedSubject == null ? "" : pendingSharedSubject);
            String js = "window.__wfSharedPayload=" + payload.toString() + ";"
                    + "try{window.dispatchEvent(new CustomEvent('webforge-share',{detail:window.__wfSharedPayload}));}catch(e){}";
            webView.evaluateJavascript(js, null);
        } catch (Throwable ignored) {
        }
    }

    private boolean isNetworkAvailable() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm == null) return true;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Network n = cm.getActiveNetwork();
                if (n == null) return false;
                NetworkCapabilities nc = cm.getNetworkCapabilities(n);
                return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            } else {
                NetworkInfo ni = cm.getActiveNetworkInfo();
                return ni != null && ni.isConnected();
            }
        } catch (Throwable e) {
            return true;
        }
    }

    private void printCurrentPageToPdf() {
        if (webView == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) return;
        try {
            PrintManager pm = (PrintManager) getSystemService(PRINT_SERVICE);
            if (pm != null) {
                String jobName = (appName != null && !appName.trim().isEmpty()) ? appName : "WebForge Document";
                PrintDocumentAdapter adapter = Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP
                        ? webView.createPrintDocumentAdapter(jobName)
                        : webView.createPrintDocumentAdapter();
                pm.print(jobName, adapter, new PrintAttributes.Builder().build());
            }
        } catch (Throwable err) {
            Toast.makeText(this, "Print error: " + err.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void showLocalNotificationInternal(String title, String body) {
        if (!localNotificationsEnabled) return;
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            String channelId = "webforge_alerts";
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        channelId,
                        appName,
                        NotificationManager.IMPORTANCE_DEFAULT
                );
                nm.createNotificationChannel(ch);
            }
            Notification.Builder nb = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                    ? new Notification.Builder(this, channelId)
                    : new Notification.Builder(this);
            nb.setSmallIcon(android.R.drawable.ic_dialog_info)
                    .setContentTitle((title == null || title.trim().isEmpty()) ? appName : title)
                    .setContentText(body == null ? "" : body)
                    .setAutoCancel(true);
            nm.notify((int) (System.currentTimeMillis() & 0x7FFF), nb.build());
        } catch (Throwable ignored) {
        }
    }

    private LinearLayout buildBottomNavBar(int navBgInt, int accentInt, int themeInt) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(navBgInt);
        bar.setGravity(Gravity.CENTER);
        bar.setPadding(dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(6));
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(52)
        ));

        bar.addView(makeNavTab("⌂ الرئيسية", Color.WHITE, new View.OnClickListener() {
            @Override public void onClick(View v) { if (webView != null) webView.loadUrl(homeTargetUrl); }
        }));
        bar.addView(makeNavTab("◀ رجوع", accentInt, new View.OnClickListener() {
            @Override public void onClick(View v) { if (webView != null && webView.canGoBack()) webView.goBack(); }
        }));
        bar.addView(makeNavTab("↻ تحديث", accentInt, new View.OnClickListener() {
            @Override public void onClick(View v) { if (webView != null) webView.reload(); }
        }));
        bar.addView(makeNavTab("↗ مشاركة", 0xFF34E0A1, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    String currentUrl = webView != null && webView.getUrl() != null ? webView.getUrl() : homeTargetUrl;
                    i.putExtra(Intent.EXTRA_TEXT, appName + " — " + currentUrl);
                    startActivity(Intent.createChooser(i, appName));
                } catch (Throwable ignored) {
                }
            }
        }));
        if (printPdfEnabled) {
            bar.addView(makeNavTab("🖨 PDF", accentInt, new View.OnClickListener() {
                @Override public void onClick(View v) { printCurrentPageToPdf(); }
            }));
        } else {
            bar.addView(makeNavTab("ℹ حول", themeInt, new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    showAboutDialog();
                }
            }));
        }
        return bar;
    }

    private TextView makeNavTab(String label, int color, View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(color);
        tv.setTextSize(11.5f);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        tv.setOnClickListener(listener);
        return tv;
    }

    @SuppressLint("SetJavaScriptEnabled")
    private View buildAdBannerContainer(int accentInt, int navBgInt) {
        String customScript = customHtmlAdScript != null ? customHtmlAdScript.trim() : "";
        boolean hasAnyNetworkId = (admobBannerId != null && !admobBannerId.trim().isEmpty())
                || (metaAudienceBannerId != null && !metaAudienceBannerId.trim().isEmpty())
                || (unityGameId != null && !unityGameId.trim().isEmpty())
                || (appLovinSdkKey != null && !appLovinSdkKey.trim().isEmpty())
                || (admobAppId != null && !admobAppId.trim().isEmpty());

        if (customScript.isEmpty() && !hasAnyNetworkId) {
            return null;
        }

        if (!customScript.isEmpty()) {
            WebView adWeb = new WebView(this);
            adWeb.setBackgroundColor(navBgInt);
            adWeb.getSettings().setJavaScriptEnabled(true);
            adWeb.getSettings().setDomStorageEnabled(true);
            adWeb.getSettings().setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
            adWeb.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(56)
            ));
            String adHtml = "<!DOCTYPE html><html><head><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1.0'>"
                    + "<style>html,body{margin:0;padding:0;width:100%;height:100%;display:flex;align-items:center;justify-content:center;background:transparent;overflow:hidden}</style>"
                    + "</head><body>" + customScript + "</body></html>";
            adWeb.loadDataWithBaseURL("https://webforge.app/", adHtml, "text/html", "utf-8", null);
            return adWeb;
        }

        // Network status banner strip showing active configured Ad Network (AdMob / Meta / Unity / AppLovin)
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setBackgroundColor(0xFF141132);
        strip.setPadding(dpToPx(12), dpToPx(6), dpToPx(12), dpToPx(6));
        strip.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dpToPx(50)
        ));

        String networkName = "AdMob";
        String unitId = admobBannerId;
        if (metaAudienceBannerId != null && !metaAudienceBannerId.trim().isEmpty()) {
            networkName = "Meta Ads";
            unitId = metaAudienceBannerId;
        } else if (unityGameId != null && !unityGameId.trim().isEmpty()) {
            networkName = "Unity Ads";
            unitId = unityGameId;
        } else if (appLovinSdkKey != null && !appLovinSdkKey.trim().isEmpty()) {
            networkName = "AppLovin";
            unitId = appLovinSdkKey;
        }

        TextView badge = new TextView(this);
        badge.setText("AD • " + networkName);
        badge.setTextColor(0xFF0C0A20);
        badge.setTextSize(10f);
        badge.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(accentInt);
        badgeBg.setCornerRadius(dpToPx(6));
        badge.setBackground(badgeBg);
        badge.setPadding(dpToPx(6), dpToPx(2), dpToPx(6), dpToPx(2));
        strip.addView(badge);

        TextView info = new TextView(this);
        String shortId = unitId != null && unitId.length() > 24 ? unitId.substring(0, 24) + "..." : String.valueOf(unitId);
        info.setText("  " + appName + " • " + shortId);
        info.setTextColor(0xFFA8AED8);
        info.setTextSize(11.5f);
        strip.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return strip;
    }

    private void showAboutDialog() {
        try {
            String msg = (aboutAppText != null && !aboutAppText.trim().isEmpty())
                    ? aboutAppText
                    : (appName + "\n" + getPackageName());
            new AlertDialog.Builder(this)
                    .setTitle(appName)
                    .setMessage(msg)
                    .setPositiveButton("OK", null)
                    .show();
        } catch (Throwable ignored) {
        }
    }

    private WebResourceResponse openAssetResponse(String assetPath) {
        try {
            InputStream is = getAssets().open(assetPath);
            String mime = guessMimeType(assetPath);
            Map<String, String> headers = new HashMap<>();
            headers.put("Access-Control-Allow-Origin", "*");
            headers.put("Cache-Control", "no-cache");
            return new WebResourceResponse(mime, "UTF-8", 200, "OK", headers, is);
        } catch (Throwable e) {
            return null;
        }
    }

    private String guessMimeType(String path) {
        String p = path.toLowerCase(Locale.US);
        if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".js") || p.endsWith(".mjs")) return "application/javascript";
        if (p.endsWith(".json") || p.endsWith(".webmanifest")) return "application/json";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".gif")) return "image/gif";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".woff")) return "font/woff";
        if (p.endsWith(".ttf")) return "font/ttf";
        if (p.endsWith(".mp4")) return "video/mp4";
        if (p.endsWith(".mp3")) return "audio/mpeg";
        return "application/octet-stream";
    }

    private FrameLayout buildSplashOverlay(int bgInt, int accentInt) {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(bgInt);
        overlay.setClickable(true);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));

        ImageView logo = new ImageView(this);
        try {
            InputStream is = getAssets().open("splash_icon.png");
            Bitmap bmp = BitmapFactory.decodeStream(is);
            is.close();
            if (bmp != null) {
                logo.setImageBitmap(bmp);
            }
        } catch (Throwable ignored) {
        }
        int iconSz = dpToPx(104);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconSz, iconSz);
        iconLp.bottomMargin = dpToPx(18);
        col.addView(logo, iconLp);

        String displayTitle = (splashTitle != null && !splashTitle.trim().isEmpty()) ? splashTitle : appName;
        TextView titleView = new TextView(this);
        titleView.setText(displayTitle);
        titleView.setTextColor(isLightColor(bgInt) ? 0xFF0C0A20 : Color.WHITE);
        titleView.setTextSize(22f);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setGravity(Gravity.CENTER);
        col.addView(titleView);

        if (splashSubtitle != null && !splashSubtitle.trim().isEmpty()) {
            TextView subView = new TextView(this);
            subView.setText(splashSubtitle);
            subView.setTextColor(isLightColor(bgInt) ? 0xFF444868 : 0xFFA8AED8);
            subView.setTextSize(14f);
            subView.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            );
            subLp.topMargin = dpToPx(8);
            col.addView(subView, subLp);
        }

        if (showSplashSpinner) {
            ProgressBar spinner = new ProgressBar(this);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                spinner.setIndeterminateTintList(ColorStateList.valueOf(accentInt));
            }
            LinearLayout.LayoutParams spLp = new LinearLayout.LayoutParams(dpToPx(32), dpToPx(32));
            spLp.topMargin = dpToPx(22);
            col.addView(spinner, spLp);
        }

        overlay.addView(col, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER
        ));
        return overlay;
    }

    private LinearLayout buildFloatingBar(int accentInt) {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xE61C1840);
        bg.setCornerRadius(dpToPx(24));
        bg.setStroke(dpToPx(1), accentInt);
        bar.setBackground(bg);
        bar.setPadding(dpToPx(8), dpToPx(4), dpToPx(8), dpToPx(4));

        bar.addView(makeBarBtn("◀", accentInt, new View.OnClickListener() {
            @Override public void onClick(View v) { if (webView != null && webView.canGoBack()) webView.goBack(); }
        }));
        bar.addView(makeBarBtn("▶", accentInt, new View.OnClickListener() {
            @Override public void onClick(View v) { if (webView != null && webView.canGoForward()) webView.goForward(); }
        }));
        bar.addView(makeBarBtn("⌂", Color.WHITE, new View.OnClickListener() {
            @Override public void onClick(View v) { if (webView != null) webView.loadUrl(homeTargetUrl); }
        }));
        bar.addView(makeBarBtn("↻", accentInt, new View.OnClickListener() {
            @Override public void onClick(View v) { if (webView != null) webView.reload(); }
        }));
        bar.addView(makeBarBtn("⟳", 0xFF34E0A1, new View.OnClickListener() {
            @Override public void onClick(View v) { toggleOrientationLive(); }
        }));
        bar.addView(makeBarBtn("⛶", Color.WHITE, new View.OnClickListener() {
            @Override public void onClick(View v) {
                isFullscreen = !isFullscreen;
                applyFullscreenInternal(isFullscreen);
            }
        }));
        if (printPdfEnabled) {
            bar.addView(makeBarBtn("🖨", accentInt, new View.OnClickListener() {
                @Override public void onClick(View v) { printCurrentPageToPdf(); }
            }));
        }
        return bar;
    }

    private TextView makeBarBtn(String label, int color, View.OnClickListener listener) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(color);
        tv.setTextSize(16f);
        tv.setGravity(Gravity.CENTER);
        tv.setMinWidth(dpToPx(40));
        tv.setMinHeight(dpToPx(38));
        tv.setOnClickListener(listener);
        return tv;
    }

    private void toggleOrientationLive() {
        int current = getResources().getConfiguration().orientation;
        if (current == Configuration.ORIENTATION_LANDSCAPE) {
            orientationMode = "portrait";
        } else {
            orientationMode = "landscape";
        }
        applyOrientation(orientationMode);
    }

    private void dismissSplash() {
        if (splashDismissed || splashOverlay == null) return;
        splashDismissed = true;
        try {
            splashOverlay.animate().alpha(0f).setDuration(260L).withEndAction(new Runnable() {
                @Override
                public void run() {
                    splashOverlay.setVisibility(View.GONE);
                }
            }).start();
        } catch (Throwable e) {
            splashOverlay.setVisibility(View.GONE);
        }
    }

    private void applyOrientation(String mode) {
        try {
            if ("portrait".equalsIgnoreCase(mode)) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            } else if ("landscape".equalsIgnoreCase(mode)) {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
            } else {
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            }
        } catch (Throwable ignored) {
        }
    }

    private void applyWindowStyling() {
        try {
            Window w = getWindow();
            w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
            if (preventScreenshots) {
                w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            }
            int statusColor = safeParseColor(statusBarColor, 0xFF0C0A20);
            int navColor = safeParseColor(navBarColor, 0xFF0C0A20);
            w.setStatusBarColor(statusColor);
            w.setNavigationBarColor(navColor);
            if (keepScreenOn) {
                w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    int lightStatus = isLightColor(statusColor) ? WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS : 0;
                    c.setSystemBarsAppearance(lightStatus, WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS);
                }
            }
            applyFullscreenInternal(isFullscreen);
        } catch (Throwable ignored) {
        }
    }

    private void applyFullscreenInternal(boolean enable) {
        try {
            Window w = getWindow();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsetsController controller = w.getInsetsController();
                if (controller != null) {
                    if (enable) {
                        controller.hide(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                        controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    } else {
                        controller.show(WindowInsets.Type.statusBars() | WindowInsets.Type.navigationBars());
                    }
                }
            } else {
                int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE;
                if (enable) {
                    flags |= View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                            | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
                }
                w.getDecorView().setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {
        }
    }

    private void requestMissingManifestPermissions() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return;
        java.util.ArrayList<String> needed = new java.util.ArrayList<>();
        java.util.ArrayList<String> candidates = new java.util.ArrayList<>();
        candidates.add(Manifest.permission.CAMERA);
        candidates.add(Manifest.permission.RECORD_AUDIO);
        candidates.add(Manifest.permission.ACCESS_FINE_LOCATION);
        candidates.add("android.permission.POST_NOTIFICATIONS");
        if (Build.VERSION.SDK_INT <= 28) {
            candidates.add(Manifest.permission.WRITE_EXTERNAL_STORAGE);
        }
        try {
            String[] declared = getPackageManager().getPackageInfo(getPackageName(), PackageManager.GET_PERMISSIONS).requestedPermissions;
            if (declared == null) return;
            java.util.HashSet<String> set = new java.util.HashSet<>(java.util.Arrays.asList(declared));
            for (String p : candidates) {
                if (set.contains(p) && checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
                    needed.add(p);
                }
            }
            if (!needed.isEmpty()) {
                requestPermissions(needed.toArray(new String[0]), REQ_PERMISSIONS);
            }
        } catch (Throwable ignored) {
        }
    }

    private void openExternalIntent(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    private String normalizeUrl(String url) {
        if (url.startsWith("http://") || url.startsWith("https://") || url.startsWith("file://")) {
            return url;
        }
        return "https://" + url;
    }

    private boolean isLightColor(int color) {
        double luma = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0;
        return luma > 0.65;
    }

    private int safeParseColor(String hex, int fallback) {
        try {
            return Color.parseColor(hex);
        } catch (Throwable e) {
            return fallback;
        }
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private String escapeHtml(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILE_CHOOSER && filePathCallback != null) {
            Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        } else {
            super.onActivityResult(requestCode, resultCode, data);
        }
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (pdfViewerOverlay != null && pdfViewerOverlay.getVisibility() == View.VISIBLE
                && activePdfRenderer != null && pdfPageImageView != null) {
            if (pdfBitmapCache != null) {
                pdfBitmapCache.evictAll();
            }
            pdfPageImageView.post(new Runnable() {
                @Override
                public void run() {
                    renderActivePdfPage();
                }
            });
        }
    }

    @Override
    public void onBackPressed() {
        if (!isAppUnlocked) {
            finish();
            return;
        }
        if (pdfViewerOverlay != null && pdfViewerOverlay.getVisibility() == View.VISIBLE) {
            closeInternalPdfViewer();
            return;
        }
        if (customVideoView != null && webView != null && webView.getWebChromeClient() != null) {
            webView.getWebChromeClient().onHideCustomView();
            return;
        }
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
            return;
        }
        if (exitDialogEnabled) {
            try {
                new AlertDialog.Builder(this)
                        .setTitle(appName)
                        .setMessage("هل تريد الخروج من التطبيق؟\nExit application?")
                        .setPositiveButton("خروج / Exit", new DialogInterface.OnClickListener() {
                            @Override public void onClick(DialogInterface dialog, int which) { finish(); }
                        })
                        .setNegativeButton("بقاء / Stay", null)
                        .show();
                return;
            } catch (Throwable ignored) {
            }
        }
        if ("confirm".equalsIgnoreCase(backBehavior)) {
            long now = System.currentTimeMillis();
            if (now - lastBackPressMs < 2000L) {
                super.onBackPressed();
            } else {
                lastBackPressMs = now;
                Toast.makeText(this, "اضغط مرة أخرى للخروج / Press back again to exit", Toast.LENGTH_SHORT).show();
            }
        } else {
            super.onBackPressed();
        }
    }

    public class WebForgeBridge {
        @JavascriptInterface
        public String getAdsConfigJson() {
            return buildAdsJson().toString();
        }

        @JavascriptInterface
        public void toast(final String msg) {
            runOnUiThread(new Runnable() {
                @Override public void run() { Toast.makeText(MainActivity.this, msg, Toast.LENGTH_SHORT).show(); }
            });
        }

        @JavascriptInterface
        public void vibrate(long ms) {
            try {
                Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (v != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        v.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                    } else {
                        v.vibrate(ms);
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        @JavascriptInterface
        public void share(String title, String text) {
            try {
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, title);
                i.putExtra(Intent.EXTRA_TEXT, text);
                startActivity(Intent.createChooser(i, title));
            } catch (Throwable ignored) {
            }
        }

        @JavascriptInterface
        public void openExternal(String url) {
            openExternalIntent(url);
        }

        @JavascriptInterface
        public void setOrientation(final String mode) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    orientationMode = mode;
                    applyOrientation(mode);
                }
            });
        }

        @JavascriptInterface
        public void setFullscreen(final boolean enable) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    isFullscreen = enable;
                    applyFullscreenInternal(enable);
                }
            });
        }

        @JavascriptInterface
        public void reload() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (webView != null) webView.reload();
                }
            });
        }

        @JavascriptInterface
        public void saveChunk(final String id, final String fileName, final String mimeType, final String base64Part, final boolean isLast) {
            downloadExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    handleSaveChunk(id, fileName, mimeType, base64Part, isLast);
                }
            });
        }

        @JavascriptInterface
        public void saveDataUrl(final String dataUrl, final String fileName, final String mimeType) {
            downloadExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    handleDataUrlDownload(dataUrl, fileName, mimeType);
                }
            });
        }

        @JavascriptInterface
        public void saveBase64(final String fileName, final String mimeType, final String base64) {
            downloadExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    if (fileName != null && fileName.startsWith("data:")) {
                        handleDataUrlDownload(fileName, mimeType, base64);
                    } else {
                        handleDataUrlDownload(base64, fileName, mimeType);
                    }
                }
            });
        }

        @JavascriptInterface
        public void saveText(final String fileName, final String mimeType, final String text) {
            downloadExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        byte[] bytes = (text == null ? "" : text).getBytes(StandardCharsets.UTF_8);
                        String mime = (mimeType == null || mimeType.trim().isEmpty()) ? "text/plain" : mimeType.trim();
                        saveStreamToDownloads(new ByteArrayInputStream(bytes), fileName, mime);
                    } catch (Throwable err) {
                        notifyDownloadError(err);
                    }
                }
            });
        }

        @JavascriptInterface
        public void downloadUrl(final String url, final String fileName, final String mimeType, final String userAgent) {
            downloadExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    startHttpDownload(url, userAgent, null, mimeType, fileName, null);
                }
            });
        }

        @JavascriptInterface
        public void printPage() {
            runOnUiThread(new Runnable() {
                @Override public void run() { printCurrentPageToPdf(); }
            });
        }

        @JavascriptInterface
        public void showNotification(final String title, final String body) {
            runOnUiThread(new Runnable() {
                @Override public void run() { showLocalNotificationInternal(title, body); }
            });
        }

        @JavascriptInterface
        public String getSharedText() {
            return pendingSharedText == null ? "" : pendingSharedText;
        }

        @JavascriptInterface
        public void openPdf(final String urlOrBase64) {
            if (urlOrBase64 == null || urlOrBase64.trim().isEmpty()) {
                return;
            }
            final String trimmed = urlOrBase64.trim();
            if (trimmed.startsWith("data:")) {
                downloadExecutor.execute(new Runnable() {
                    @Override
                    public void run() {
                        handleDataUrlDownload(trimmed, "document.pdf", "application/pdf");
                    }
                });
            } else if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("file://")) {
                openPdfUrlAsync(trimmed, homeTargetUrl);
            } else {
                downloadExecutor.execute(new Runnable() {
                    @Override
                    public void run() {
                        try {
                            byte[] decoded = Base64.decode(trimmed, Base64.DEFAULT);
                            saveStreamToDownloads(new ByteArrayInputStream(decoded), "document.pdf", "application/pdf");
                        } catch (Throwable err) {
                            notifyDownloadError(err);
                        }
                    }
                });
            }
        }

        @JavascriptInterface
        public void savePdf(final String fileName, final String base64) {
            downloadExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    try {
                        String safeName = sanitizeDownloadFileName(
                                (fileName == null || fileName.trim().isEmpty()) ? "document.pdf" : fileName.trim(),
                                "application/pdf"
                        );
                        if (!safeName.toLowerCase(Locale.US).endsWith(".pdf")) {
                            safeName = safeName + ".pdf";
                        }
                        if (base64 != null && base64.trim().startsWith("data:")) {
                            handleDataUrlDownload(base64.trim(), safeName, "application/pdf");
                        } else {
                            byte[] decoded = Base64.decode(base64 == null ? "" : base64.trim(), Base64.DEFAULT);
                            saveStreamToDownloads(new ByteArrayInputStream(decoded), safeName, "application/pdf");
                        }
                    } catch (Throwable err) {
                        notifyDownloadError(err);
                    }
                }
            });
        }
    }

    private LinearLayout buildDownloadBanner(int accentInt) {
        LinearLayout banner = new LinearLayout(this);
        banner.setOrientation(LinearLayout.HORIZONTAL);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xF21C1840);
        bg.setCornerRadius(dpToPx(16));
        bg.setStroke(dpToPx(1), accentInt);
        banner.setBackground(bg);
        banner.setPadding(dpToPx(12), dpToPx(8), dpToPx(8), dpToPx(8));
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            banner.setElevation(dpToPx(8));
        }

        downloadBannerText = new TextView(this);
        downloadBannerText.setTextColor(Color.WHITE);
        downloadBannerText.setTextSize(13f);
        downloadBannerText.setTypeface(Typeface.DEFAULT_BOLD);
        downloadBannerText.setMaxLines(2);
        downloadBannerText.setEllipsize(TextUtils.TruncateAt.END);
        banner.addView(downloadBannerText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ));

        downloadOpenButton = new Button(this);
        downloadOpenButton.setText("فتح");
        downloadOpenButton.setTextColor(0xFF0C0A20);
        downloadOpenButton.setTypeface(Typeface.DEFAULT_BOLD);
        downloadOpenButton.setTextSize(12.5f);
        downloadOpenButton.setAllCaps(false);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(accentInt);
        btnBg.setCornerRadius(dpToPx(10));
        downloadOpenButton.setBackground(btnBg);
        downloadOpenButton.setMinWidth(dpToPx(56));
        downloadOpenButton.setMinHeight(dpToPx(48));
        downloadOpenButton.setPadding(dpToPx(12), dpToPx(6), dpToPx(12), dpToPx(6));
        LinearLayout.LayoutParams openLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        openLp.leftMargin = dpToPx(8);
        openLp.rightMargin = dpToPx(4);
        banner.addView(downloadOpenButton, openLp);

        TextView closeBtn = new TextView(this);
        closeBtn.setText("✕");
        closeBtn.setTextColor(0xFFA8AED8);
        closeBtn.setTextSize(16f);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setMinWidth(dpToPx(48));
        closeBtn.setMinHeight(dpToPx(48));
        closeBtn.setContentDescription("إغلاق");
        closeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                banner.setVisibility(View.GONE);
            }
        });
        banner.addView(closeBtn);
        return banner;
    }

    private void injectDownloadInterceptorJs() {
        if (webView == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.KITKAT) return;
        final String js = "(function(){"
                + "if(window.__wfDownloadHooked)return;"
                + "window.__wfDownloadHooked=true;"
                + "var blobStore=new Map();"
                + "var origCreate=URL.createObjectURL;"
                + "var origRevoke=URL.revokeObjectURL;"
                + "URL.createObjectURL=function(obj){"
                + "  var u=origCreate.call(URL,obj);"
                + "  try{if(obj&&(obj instanceof Blob||typeof obj.slice==='function')){blobStore.set(u,obj);}}catch(e){}"
                + "  return u;"
                + "};"
                + "URL.revokeObjectURL=function(u){"
                + "  setTimeout(function(){try{blobStore.delete(u);origRevoke.call(URL,u);}catch(e){}},15000);"
                + "};"
                + "function sendBlob(blob,name,mime){"
                + "  if(!window.WebForgeNative)return;"
                + "  var finalMime=mime||blob.type||'application/octet-stream';"
                + "  var finalName=(name&&String(name).trim())?String(name).trim():'download';"
                + "  var id='dl_'+Date.now()+'_'+Math.random().toString(36).slice(2,8);"
                + "  var size=blob.size||0;"
                + "  if(size===0){window.WebForgeNative.saveChunk(id,finalName,finalMime,'',true);return;}"
                + "  var chunk=524288;"
                + "  var offset=0;"
                + "  function next(){"
                + "    var end=Math.min(offset+chunk,size);"
                + "    var slice=blob.slice(offset,end);"
                + "    var reader=new FileReader();"
                + "    reader.onloadend=function(){"
                + "      var res=reader.result||'';"
                + "      var comma=res.indexOf(',');"
                + "      var b64=comma>=0?res.slice(comma+1):res;"
                + "      var isLast=end>=size;"
                + "      window.WebForgeNative.saveChunk(id,finalName,finalMime,b64,isLast);"
                + "      offset=end;"
                + "      if(!isLast){next();}"
                + "    };"
                + "    reader.readAsDataURL(slice);"
                + "  }"
                + "  next();"
                + "}"
                + "window.__wfFetchBlobUrl=function(blobUrl,name,mime){"
                + "  try{"
                + "    var stored=blobStore.get(blobUrl);"
                + "    if(stored){sendBlob(stored,name,mime);return true;}"
                + "    fetch(blobUrl).then(function(r){return r.blob();}).then(function(b){sendBlob(b,name,mime);}).catch(function(){});"
                + "    return true;"
                + "  }catch(e){return false;}"
                + "};"
                + "function handleUrl(href,dlName,typeHint){"
                + "  if(!href||!window.WebForgeNative)return false;"
                + "  if(href.indexOf('blob:')===0){return window.__wfFetchBlobUrl(href,dlName||'download',typeHint||'');}"
                + "  if(href.indexOf('data:')===0){window.WebForgeNative.saveDataUrl(href,dlName||'download',typeHint||'');return true;}"
                + "  if(dlName!==null&&(href.indexOf('http://')===0||href.indexOf('https://')===0)){"
                + "    window.WebForgeNative.downloadUrl(href,dlName||'',typeHint||'',navigator.userAgent||'');"
                + "    return true;"
                + "  }"
                + "  return false;"
                + "}"
                + "document.addEventListener('click',function(e){"
                + "  var t=e.target;"
                + "  var a=t&&t.closest?t.closest('a[href]'):null;"
                + "  if(!a)return;"
                + "  var raw=a.getAttribute('href')||'';"
                + "  var href=a.href||raw;"
                + "  var hasDl=a.hasAttribute('download');"
                + "  var dlName=hasDl?(a.getAttribute('download')||''):null;"
                + "  if(hasDl||href.indexOf('blob:')===0||href.indexOf('data:')===0){"
                + "    if(handleUrl(href,dlName,a.getAttribute('type')||'')){e.preventDefault();e.stopPropagation();}"
                + "  }"
                + "},true);"
                + "var origAnchorClick=HTMLAnchorElement.prototype.click;"
                + "HTMLAnchorElement.prototype.click=function(){"
                + "  try{"
                + "    var href=this.href||this.getAttribute('href')||'';"
                + "    var hasDl=this.hasAttribute('download');"
                + "    var dlName=hasDl?(this.getAttribute('download')||''):null;"
                + "    if(hasDl||href.indexOf('blob:')===0||href.indexOf('data:')===0){"
                + "      if(handleUrl(href,dlName,this.getAttribute('type')||''))return;"
                + "    }"
                + "  }catch(e){}"
                + "  return origAnchorClick.apply(this,arguments);"
                + "};"
                + "var origOpen=window.open;"
                + "window.open=function(u){"
                + "  try{"
                + "    if(typeof u==='string'&&(u.indexOf('blob:')===0||u.indexOf('data:')===0)){"
                + "      handleUrl(u,'download','');return null;"
                + "    }"
                + "  }catch(e){}"
                + "  return origOpen.apply(window,arguments);"
                + "};"
                + "function enhanceEmbeddedPdfs(){"
                + "  try{"
                + "    var els=document.querySelectorAll('iframe[src],embed[src],object[data]');"
                + "    for(var i=0;i<els.length;i++){"
                + "      var el=els[i];"
                + "      if(el.getAttribute('data-wf-pdf-ready'))continue;"
                + "      var src=el.getAttribute('src')||el.getAttribute('data')||'';"
                + "      var lower=src.split('?')[0].split('#')[0].toLowerCase();"
                + "      if(lower.endsWith('.pdf')||src.indexOf('data:application/pdf')===0){"
                + "        el.setAttribute('data-wf-pdf-ready','1');"
                + "        var btn=document.createElement('button');"
                + "        btn.type='button';"
                + "        btn.textContent='📄 فتح ملف PDF';"
                + "        btn.style.cssText='display:block;width:100%;margin:8px 0;padding:12px 16px;border:none;border-radius:12px;background:#5B3DF5;color:#fff;font-weight:700;font-size:14px;cursor:pointer;';"
                + "        (function(pdfSrc){btn.addEventListener('click',function(){if(window.WebForgeNative&&window.WebForgeNative.openPdf){window.WebForgeNative.openPdf(pdfSrc);}});})(el.src||el.data||src);"
                + "        if(el.parentNode){el.parentNode.insertBefore(btn,el);}"
                + "      }"
                + "    }"
                + "  }catch(e){}"
                + "}"
                + "enhanceEmbeddedPdfs();"
                + "setTimeout(enhanceEmbeddedPdfs,900);"
                + "})();";
        try {
            webView.evaluateJavascript(js, null);
        } catch (Throwable ignored) {
        }
    }

    private void handleSaveChunk(String id, String fileName, String mimeType, String base64Part, boolean isLast) {
        File partFile = null;
        try {
            String safeId = (id == null ? "dl" : id).replaceAll("[^A-Za-z0-9_-]", "_");
            if (safeId.isEmpty()) safeId = "dl";
            File chunkDir = new File(getCacheDir(), "wf_dl_chunks");
            if (!chunkDir.exists()) chunkDir.mkdirs();
            partFile = new File(chunkDir, safeId + ".part");

            if (base64Part != null && !base64Part.isEmpty()) {
                byte[] decoded = Base64.decode(base64Part, Base64.DEFAULT);
                try (FileOutputStream fos = new FileOutputStream(partFile, true)) {
                    fos.write(decoded);
                }
            } else if (!partFile.exists()) {
                try (FileOutputStream fos = new FileOutputStream(partFile, false)) {
                    // Create empty placeholder for zero-byte download
                }
            }

            if (isLast) {
                try (FileInputStream fis = new FileInputStream(partFile)) {
                    saveStreamToDownloads(fis, fileName, mimeType);
                } finally {
                    //noinspection ResultOfMethodCallIgnored
                    partFile.delete();
                }
            }
        } catch (Throwable err) {
            if (partFile != null) {
                //noinspection ResultOfMethodCallIgnored
                partFile.delete();
            }
            notifyDownloadError(err);
        }
    }

    private void handleDataUrlDownload(String dataUrlOrBase64, String fileName, String mimeType) {
        try {
            if (dataUrlOrBase64 == null || dataUrlOrBase64.trim().isEmpty()) {
                throw new IllegalArgumentException("Empty data");
            }
            String raw = dataUrlOrBase64.trim();
            String resolvedMime = (mimeType == null) ? "" : mimeType.trim();
            byte[] bytes;

            if (raw.startsWith("data:")) {
                int comma = raw.indexOf(',');
                if (comma < 0) {
                    throw new IllegalArgumentException("Malformed data URL");
                }
                String meta = raw.substring(5, comma);
                String payload = raw.substring(comma + 1);
                boolean isBase64 = meta.contains(";base64");
                String metaMime = meta.split(";")[0].trim();
                if (resolvedMime.isEmpty() && !metaMime.isEmpty()) {
                    resolvedMime = metaMime;
                }
                if (isBase64) {
                    bytes = Base64.decode(payload, Base64.DEFAULT);
                } else {
                    String decodedText = URLDecoder.decode(payload, "UTF-8");
                    bytes = decodedText.getBytes(StandardCharsets.UTF_8);
                }
            } else {
                bytes = Base64.decode(raw, Base64.DEFAULT);
            }

            saveStreamToDownloads(new ByteArrayInputStream(bytes), fileName, resolvedMime);
        } catch (Throwable err) {
            notifyDownloadError(err);
        }
    }

    private void startHttpDownload(
            String urlStr,
            String userAgent,
            String contentDisposition,
            String mimeType,
            String suggestedName,
            String referer
    ) {
        String initialName = sanitizeDownloadFileName(
                (suggestedName != null && !suggestedName.trim().isEmpty())
                        ? suggestedName
                        : URLUtil.guessFileName(urlStr, contentDisposition, mimeType),
                mimeType
        );
        String cookie = null;
        try {
            cookie = CookieManager.getInstance().getCookie(urlStr);
        } catch (Throwable ignored) {
        }

        // For PDF files, download cleanly into Downloads + cache/pdfs so internal/WPS viewer launches right away
        if (isPdfDocument(initialName, mimeType) || isPdfUrl(urlStr)) {
            downloadViaHttpUrlConnection(urlStr, userAgent, cookie, referer, contentDisposition,
                    (mimeType == null || mimeType.trim().isEmpty()) ? "application/pdf" : mimeType, initialName);
            return;
        }

        // First try system DownloadManager and verify it doesn't immediately reject or fail
        DownloadManager dm = null;
        long dmId = -1L;
        try {
            dm = (DownloadManager) getSystemService(DOWNLOAD_SERVICE);
            if (dm != null) {
                DownloadManager.Request req = new DownloadManager.Request(Uri.parse(urlStr));
                if (mimeType != null && !mimeType.trim().isEmpty()) {
                    req.setMimeType(mimeType.trim());
                }
                if (userAgent != null && !userAgent.trim().isEmpty()) {
                    req.addRequestHeader("User-Agent", userAgent.trim());
                }
                if (cookie != null && !cookie.isEmpty()) {
                    req.addRequestHeader("Cookie", cookie);
                }
                if (referer != null && !referer.isEmpty()) {
                    req.addRequestHeader("Referer", referer);
                }
                req.setTitle(initialName);
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, initialName);
                dmId = dm.enqueue(req);

                // Poll briefly to catch immediate failures or fast completions
                for (int attempt = 0; attempt < 6; attempt++) {
                    Thread.sleep(250L);
                    DownloadManager.Query q = new DownloadManager.Query().setFilterById(dmId);
                    Cursor c = dm.query(q);
                    if (c != null) {
                        try {
                            if (c.moveToFirst()) {
                                int statusIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS);
                                int status = statusIdx >= 0 ? c.getInt(statusIdx) : -1;
                                if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                    Uri fileUri = null;
                                    try {
                                        fileUri = dm.getUriForDownloadedFile(dmId);
                                    } catch (Throwable ignored) {
                                    }
                                    notifyDownloadSuccess(initialName, mimeType, fileUri);
                                    return;
                                } else if (status == DownloadManager.STATUS_FAILED) {
                                    try {
                                        dm.remove(dmId);
                                    } catch (Throwable ignored) {
                                    }
                                    dmId = -1L;
                                    break;
                                }
                            }
                        } finally {
                            c.close();
                        }
                    }
                }
                if (dmId >= 0L) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            Toast.makeText(MainActivity.this, "جارٍ التنزيل: " + initialName, Toast.LENGTH_SHORT).show();
                        }
                    });
                    return;
                }
            }
        } catch (Throwable ignored) {
            if (dm != null && dmId >= 0L) {
                try {
                    dm.remove(dmId);
                } catch (Throwable ignored2) {
                }
            }
        }

        // Fallback: direct HttpURLConnection download with cookies/headers/redirects -> MediaStore/Downloads
        downloadViaHttpUrlConnection(urlStr, userAgent, cookie, referer, contentDisposition, mimeType, initialName);
    }

    private void downloadViaHttpUrlConnection(
            String urlStr,
            String userAgent,
            String cookie,
            String referer,
            String contentDisposition,
            String mimeType,
            String fallbackName
    ) {
        HttpURLConnection conn = null;
        try {
            String currentUrl = urlStr;
            for (int hop = 0; hop < 5; hop++) {
                URL url = new URL(currentUrl);
                conn = (HttpURLConnection) url.openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(30000);
                if (userAgent != null && !userAgent.trim().isEmpty()) {
                    conn.setRequestProperty("User-Agent", userAgent.trim());
                }
                if (cookie != null && !cookie.isEmpty()) {
                    conn.setRequestProperty("Cookie", cookie);
                }
                if (referer != null && !referer.isEmpty()) {
                    conn.setRequestProperty("Referer", referer);
                }
                int code = conn.getResponseCode();
                if (code == HttpURLConnection.HTTP_MOVED_PERM
                        || code == HttpURLConnection.HTTP_MOVED_TEMP
                        || code == HttpURLConnection.HTTP_SEE_OTHER
                        || code == 307
                        || code == 308) {
                    String location = conn.getHeaderField("Location");
                    conn.disconnect();
                    if (location == null || location.trim().isEmpty()) {
                        break;
                    }
                    currentUrl = new URL(url, location).toString();
                    continue;
                }
                break;
            }
            if (conn == null) {
                throw new IllegalStateException("Connection failed");
            }
            int status = conn.getResponseCode();
            if (status < 200 || status >= 400) {
                throw new IllegalStateException("HTTP " + status);
            }
            String respDisposition = conn.getHeaderField("Content-Disposition");
            String respMime = conn.getContentType();
            if (respMime != null && respMime.contains(";")) {
                respMime = respMime.substring(0, respMime.indexOf(';')).trim();
            }
            String finalMime = (respMime != null && !respMime.isEmpty()) ? respMime : mimeType;
            String headerFileName = (respDisposition != null && !respDisposition.isEmpty())
                    ? URLUtil.guessFileName(currentUrl, respDisposition, finalMime)
                    : URLUtil.guessFileName(currentUrl, contentDisposition, finalMime);
            String chosenName = (fallbackName != null && !fallbackName.isEmpty() && !"download".equals(fallbackName))
                    ? fallbackName
                    : headerFileName;

            try (InputStream is = new BufferedInputStream(conn.getInputStream())) {
                saveStreamToDownloads(is, chosenName, finalMime);
            }
        } catch (Throwable err) {
            notifyDownloadError(err);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private void saveStreamToDownloads(InputStream in, String rawFileName, String rawMimeType) throws Exception {
        String resolvedMime = normalizeMimeType(rawMimeType, rawFileName);
        String finalName = sanitizeDownloadFileName(rawFileName, resolvedMime);
        final boolean isPdf = isPdfDocument(finalName, resolvedMime);
        File cachedPdfFile = null;
        InputStream streamToSave = in;

        if (isPdf) {
            if (!finalName.toLowerCase(Locale.US).endsWith(".pdf")) {
                finalName = finalName + ".pdf";
            }
            resolvedMime = "application/pdf";
            File pdfCacheDir = new File(getCacheDir(), "pdfs");
            if (!pdfCacheDir.exists()) {
                //noinspection ResultOfMethodCallIgnored
                pdfCacheDir.mkdirs();
            }
            cachedPdfFile = uniqueTargetFile(pdfCacheDir, finalName);
            try (FileOutputStream cacheFos = new FileOutputStream(cachedPdfFile)) {
                copyStream(in, cacheFos);
            }
            streamToSave = new FileInputStream(cachedPdfFile);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContentResolver resolver = getContentResolver();
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, finalName);
            values.put(MediaStore.MediaColumns.MIME_TYPE, resolvedMime);
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);

            Uri itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (itemUri == null) {
                if (streamToSave != in) {
                    try { streamToSave.close(); } catch (Throwable ignored) {}
                }
                throw new IllegalStateException("MediaStore insert failed");
            }
            try {
                try (OutputStream out = resolver.openOutputStream(itemUri)) {
                    if (out == null) {
                        throw new IllegalStateException("Cannot open MediaStore stream");
                    }
                    copyStream(streamToSave, out);
                } finally {
                    if (streamToSave != in) {
                        try { streamToSave.close(); } catch (Throwable ignored) {}
                    }
                }
                ContentValues doneValues = new ContentValues();
                doneValues.put(MediaStore.MediaColumns.IS_PENDING, 0);
                resolver.update(itemUri, doneValues, null, null);
                notifyDownloadSuccess(finalName, resolvedMime, itemUri, cachedPdfFile);
            } catch (Throwable err) {
                try {
                    resolver.delete(itemUri, null, null);
                } catch (Throwable ignored) {
                }
                throw err instanceof Exception ? (Exception) err : new RuntimeException(err);
            }
        } else {
            File dir = null;
            try {
                File pub = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS);
                if (pub != null && (pub.exists() || pub.mkdirs()) && pub.canWrite()) {
                    dir = pub;
                }
            } catch (Throwable ignored) {
            }
            if (dir == null) {
                dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                if (dir != null && !dir.exists()) {
                    //noinspection ResultOfMethodCallIgnored
                    dir.mkdirs();
                }
            }
            if (dir == null) {
                dir = new File(getFilesDir(), "downloads");
                //noinspection ResultOfMethodCallIgnored
                dir.mkdirs();
            }

            File destFile = uniqueTargetFile(dir, finalName);
            try (FileOutputStream fos = new FileOutputStream(destFile)) {
                copyStream(streamToSave, fos);
                fos.flush();
            } finally {
                if (streamToSave != in) {
                    try { streamToSave.close(); } catch (Throwable ignored) {}
                }
            }

            final AtomicReference<Uri> scannedUriRef = new AtomicReference<>(null);
            final CountDownLatch scanLatch = new CountDownLatch(1);
            try {
                MediaScannerConnection.scanFile(
                        this,
                        new String[]{destFile.getAbsolutePath()},
                        new String[]{resolvedMime},
                        new MediaScannerConnection.OnScanCompletedListener() {
                            @Override
                            public void onScanCompleted(String path, Uri uri) {
                                scannedUriRef.set(uri);
                                scanLatch.countDown();
                            }
                        }
                );
                scanLatch.await(1500L, TimeUnit.MILLISECONDS);
            } catch (Throwable ignored) {
            }
            Uri safeUri = scannedUriRef.get();
            if (safeUri == null) {
                if (cachedPdfFile != null) {
                    safeUri = ShellFileProvider.uriForCacheFile(this, "pdfs/" + cachedPdfFile.getName());
                } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
                    safeUri = Uri.fromFile(destFile);
                }
            }
            notifyDownloadSuccess(destFile.getName(), resolvedMime, safeUri, cachedPdfFile);
        }
    }

    private void copyStream(InputStream in, OutputStream out) throws Exception {
        byte[] buf = new byte[16384];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
        }
        out.flush();
    }

    private File uniqueTargetFile(File dir, String fileName) {
        File candidate = new File(dir, fileName);
        if (!candidate.exists()) return candidate;
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        String ext = dot > 0 ? fileName.substring(dot) : "";
        for (int i = 1; i < 1000; i++) {
            File next = new File(dir, base + " (" + i + ")" + ext);
            if (!next.exists()) return next;
        }
        return new File(dir, base + "_" + System.currentTimeMillis() + ext);
    }

    private String normalizeMimeType(String mimeType, String fileName) {
        if (mimeType != null && !mimeType.trim().isEmpty()
                && !"application/octet-stream".equalsIgnoreCase(mimeType.trim())) {
            return mimeType.trim();
        }
        if (fileName != null) {
            String lower = fileName.toLowerCase(Locale.US);
            int dot = lower.lastIndexOf('.');
            if (dot >= 0 && dot < lower.length() - 1) {
                String ext = lower.substring(dot + 1);
                String guessed = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
                if (guessed != null && !guessed.isEmpty()) {
                    return guessed;
                }
            }
        }
        return "application/octet-stream";
    }

    private String sanitizeDownloadFileName(String rawName, String mimeType) {
        String name = rawName == null ? "" : rawName.trim();
        int slash = Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\'));
        if (slash >= 0 && slash < name.length() - 1) {
            name = name.substring(slash + 1);
        }
        name = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", "_").trim();
        while (name.startsWith(".")) {
            name = name.substring(1).trim();
        }
        if (name.isEmpty()) {
            name = "file_" + System.currentTimeMillis();
        }
        if (!name.contains(".") || name.endsWith(".")) {
            if (name.endsWith(".")) name = name.substring(0, name.length() - 1);
            String ext = null;
            if (mimeType != null && !mimeType.trim().isEmpty()) {
                String cleanMime = mimeType.trim().toLowerCase(Locale.US);
                if (cleanMime.contains(";")) cleanMime = cleanMime.substring(0, cleanMime.indexOf(';')).trim();
                ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(cleanMime);
                if (ext == null) {
                    if ("application/json".equals(cleanMime)) ext = "json";
                    else if ("text/csv".equals(cleanMime)) ext = "csv";
                    else if ("application/pdf".equals(cleanMime)) ext = "pdf";
                    else if ("image/svg+xml".equals(cleanMime)) ext = "svg";
                }
            }
            if (ext != null && !ext.isEmpty()) {
                name = name + "." + ext;
            }
        }
        return name;
    }

    private void notifyDownloadSuccess(final String fileName, final String mimeType, final Uri uri) {
        notifyDownloadSuccess(fileName, mimeType, uri, null);
    }

    private void notifyDownloadSuccess(final String fileName, final String mimeType, final Uri uri, final File cachedPdfFile) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                String msg = "تم الحفظ في التنزيلات: " + fileName;
                Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
                if (downloadBanner != null && downloadBannerText != null && downloadOpenButton != null) {
                    downloadBannerText.setText(msg);
                    downloadOpenButton.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            if (cachedPdfFile != null && cachedPdfFile.exists()) {
                                handlePdfFile(cachedPdfFile, fileName);
                            } else {
                                openDownloadedUri(uri, mimeType);
                            }
                        }
                    });
                    downloadBanner.setVisibility(View.VISIBLE);
                    handler.removeCallbacks(hideDownloadBannerRunnable);
                    handler.postDelayed(hideDownloadBannerRunnable, 12000L);
                }
                if (cachedPdfFile != null && cachedPdfFile.exists()) {
                    handlePdfFile(cachedPdfFile, fileName);
                }
            }
        });
    }

    private void notifyDownloadError(final Throwable err) {
        handler.post(new Runnable() {
            @Override
            public void run() {
                String detail = err != null && err.getMessage() != null ? err.getMessage() : "خطأ غير متوقع";
                Toast.makeText(MainActivity.this, "تعذر تنزيل الملف: " + detail, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void openDownloadedUri(Uri uri, String mimeType) {
        try {
            if (uri != null && ("content".equalsIgnoreCase(uri.getScheme())
                    || Build.VERSION.SDK_INT < Build.VERSION_CODES.N)) {
                Intent viewIntent = new Intent(Intent.ACTION_VIEW);
                String safeMime = (mimeType == null || mimeType.trim().isEmpty()) ? "*/*" : mimeType.trim();
                viewIntent.setDataAndType(uri, safeMime);
                viewIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(Intent.createChooser(viewIntent, "فتح الملف"));
                return;
            }
            Intent downloadsIntent = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
            downloadsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(downloadsIntent);
        } catch (Throwable err) {
            try {
                Intent downloadsIntent = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
                downloadsIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(downloadsIntent);
            } catch (Throwable ignored) {
                Toast.makeText(this, "تم حفظ الملف داخل مجلد التنزيلات.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private boolean isPdfUrl(String rawUrl) {
        if (rawUrl == null) return false;
        String clean = rawUrl.trim();
        int hashIdx = clean.indexOf('#');
        if (hashIdx >= 0) clean = clean.substring(0, hashIdx);
        int qIdx = clean.indexOf('?');
        if (qIdx >= 0) clean = clean.substring(0, qIdx);
        return clean.toLowerCase(Locale.US).endsWith(".pdf");
    }

    private boolean isPdfDocument(String fileName, String mimeType) {
        if (mimeType != null && mimeType.trim().toLowerCase(Locale.US).startsWith("application/pdf")) {
            return true;
        }
        return fileName != null && fileName.trim().toLowerCase(Locale.US).endsWith(".pdf");
    }

    private void openPdfUrlAsync(final String rawUrl, final String refererUrl) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                Toast.makeText(MainActivity.this, "جارٍ فتح ملف PDF...", Toast.LENGTH_SHORT).show();
            }
        });
        downloadExecutor.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    String suggested = sanitizeDownloadFileName(URLUtil.guessFileName(rawUrl, null, "application/pdf"), "application/pdf");
                    if (!suggested.toLowerCase(Locale.US).endsWith(".pdf")) {
                        suggested = suggested + ".pdf";
                    }
                    String virtualHttp = "http://" + VIRTUAL_HOST + "/";
                    String virtualHttps = "https://" + VIRTUAL_HOST + "/";
                    String assetPath = null;
                    if (rawUrl.startsWith(virtualHttps)) {
                        assetPath = "www/" + rawUrl.substring(virtualHttps.length()).split("[?#]")[0];
                    } else if (rawUrl.startsWith(virtualHttp)) {
                        assetPath = "www/" + rawUrl.substring(virtualHttp.length()).split("[?#]")[0];
                    } else if (rawUrl.startsWith("file:///android_asset/")) {
                        assetPath = rawUrl.substring("file:///android_asset/".length()).split("[?#]")[0];
                    }
                    if (assetPath != null) {
                        File pdfCacheDir = new File(getCacheDir(), "pdfs");
                        if (!pdfCacheDir.exists()) {
                            //noinspection ResultOfMethodCallIgnored
                            pdfCacheDir.mkdirs();
                        }
                        final File outFile = uniqueTargetFile(pdfCacheDir, suggested);
                        try (InputStream is = getAssets().open(assetPath);
                             FileOutputStream fos = new FileOutputStream(outFile)) {
                            copyStream(is, fos);
                        }
                        final String displayTitle = suggested;
                        handler.post(new Runnable() {
                            @Override
                            public void run() {
                                handlePdfFile(outFile, displayTitle);
                            }
                        });
                        return;
                    }
                    startHttpDownload(rawUrl, webView != null ? webView.getSettings().getUserAgentString() : null,
                            null, "application/pdf", suggested, refererUrl);
                } catch (Throwable err) {
                    notifyDownloadError(err);
                }
            }
        });
    }

    private void handlePdfFile(final File cachePdfFile, final String displayName) {
        if (cachePdfFile == null || !cachePdfFile.exists()) {
            return;
        }
        final String title = (displayName != null && !displayName.trim().isEmpty())
                ? displayName.trim()
                : cachePdfFile.getName();
        String mode = normalizePdfViewerMode(pdfDefaultViewerMode);
        if ("internal".equals(mode)) {
            openInternalPdfViewer(cachePdfFile, title);
        } else if ("ask".equals(mode)) {
            try {
                new AlertDialog.Builder(this)
                        .setTitle(title)
                        .setMessage("اختر طريقة فتح ملف PDF\nChoose how to open PDF")
                        .setPositiveButton("تطبيق خارجي / WPS", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                openPdfExternal(cachePdfFile, title);
                            }
                        })
                        .setNegativeButton("العارض الداخلي", new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                openInternalPdfViewer(cachePdfFile, title);
                            }
                        })
                        .setNeutralButton("إلغاء", null)
                        .show();
            } catch (Throwable ignored) {
                openInternalPdfViewer(cachePdfFile, title);
            }
        } else {
            openPdfExternal(cachePdfFile, title);
        }
    }

    private void openPdfExternal(File cachePdfFile, String title) {
        try {
            Uri uri = ShellFileProvider.uriForCacheFile(this, "pdfs/" + cachePdfFile.getName());
            String[] wpsPackages = new String[]{
                    "cn.wps.moffice_eng",
                    "cn.wps.moffice_i18n",
                    "cn.wps.moffice",
                    "com.kingsoft.moffice_eng"
            };
            PackageManager pm = getPackageManager();
            for (String pkg : wpsPackages) {
                Intent wpsIntent = new Intent(Intent.ACTION_VIEW);
                wpsIntent.setDataAndType(uri, "application/pdf");
                wpsIntent.setPackage(pkg);
                wpsIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
                if (wpsIntent.resolveActivity(pm) != null) {
                    startActivity(wpsIntent);
                    return;
                }
            }
            Intent generic = new Intent(Intent.ACTION_VIEW);
            generic.setDataAndType(uri, "application/pdf");
            generic.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            if (generic.resolveActivity(pm) != null) {
                startActivity(Intent.createChooser(generic, title));
                return;
            }
        } catch (Throwable ignored) {
        }
        Toast.makeText(this, "لا يوجد تطبيق PDF خارجي — تم الفتح بالعارض الداخلي", Toast.LENGTH_SHORT).show();
        openInternalPdfViewer(cachePdfFile, title);
    }

    @SuppressLint("ClickableViewAccessibility")
    private FrameLayout buildPdfViewerOverlay(int accentInt, int themeInt) {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(0xFF0C0A20);
        overlay.setClickable(true);
        overlay.setFocusable(true);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        // Top Bar
        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setBackgroundColor(0xFF151232);
        topBar.setPadding(dpToPx(6), dpToPx(6), dpToPx(6), dpToPx(6));

        TextView backBtn = new TextView(this);
        backBtn.setText("✕");
        backBtn.setTextColor(Color.WHITE);
        backBtn.setTextSize(18f);
        backBtn.setGravity(Gravity.CENTER);
        backBtn.setMinWidth(dpToPx(48));
        backBtn.setMinHeight(dpToPx(48));
        backBtn.setContentDescription("إغلاق عارض PDF");
        backBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                closeInternalPdfViewer();
            }
        });
        topBar.addView(backBtn);

        pdfTopBarTitle = new TextView(this);
        pdfTopBarTitle.setTextColor(Color.WHITE);
        pdfTopBarTitle.setTextSize(14f);
        pdfTopBarTitle.setTypeface(Typeface.DEFAULT_BOLD);
        pdfTopBarTitle.setSingleLine(true);
        pdfTopBarTitle.setEllipsize(TextUtils.TruncateAt.END);
        topBar.addView(pdfTopBarTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ));

        TextView shareBtn = new TextView(this);
        shareBtn.setText("مشاركة");
        shareBtn.setTextColor(accentInt);
        shareBtn.setTextSize(13f);
        shareBtn.setTypeface(Typeface.DEFAULT_BOLD);
        shareBtn.setGravity(Gravity.CENTER);
        shareBtn.setMinWidth(dpToPx(48));
        shareBtn.setMinHeight(dpToPx(48));
        shareBtn.setPadding(dpToPx(8), 0, dpToPx(8), 0);
        shareBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                shareActivePdfFile();
            }
        });
        topBar.addView(shareBtn);

        TextView extBtn = new TextView(this);
        extBtn.setText("خارجي");
        extBtn.setTextColor(0xFF34E0A1);
        extBtn.setTextSize(13f);
        extBtn.setTypeface(Typeface.DEFAULT_BOLD);
        extBtn.setGravity(Gravity.CENTER);
        extBtn.setMinWidth(dpToPx(48));
        extBtn.setMinHeight(dpToPx(48));
        extBtn.setPadding(dpToPx(8), 0, dpToPx(8), 0);
        extBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activePdfFile != null && activePdfFile.exists()) {
                    openPdfExternal(activePdfFile, activePdfTitle);
                }
            }
        });
        topBar.addView(extBtn);

        column.addView(topBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        // Center PDF Canvas + Error Container
        FrameLayout centerFrame = new FrameLayout(this);
        centerFrame.setBackgroundColor(0xFF100E28);

        pdfPageImageView = new ImageView(this);
        pdfPageImageView.setScaleType(ImageView.ScaleType.MATRIX);
        pdfPageImageView.setBackgroundColor(0xFF100E28);
        centerFrame.addView(pdfPageImageView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        final ScaleGestureDetector scaleDetector = new ScaleGestureDetector(
                this,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector detector) {
                        float prev = pdfScale;
                        float next = Math.max(1f, Math.min(5f, prev * detector.getScaleFactor()));
                        float factor = next / prev;
                        pdfScale = next;
                        pdfMatrix.postScale(factor, factor, detector.getFocusX(), detector.getFocusY());
                        constrainPdfMatrix();
                        pdfPageImageView.setImageMatrix(pdfMatrix);
                        return true;
                    }
                }
        );
        final GestureDetector gestureDetector = new GestureDetector(
                this,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onDown(MotionEvent e) {
                        return true;
                    }

                    @Override
                    public boolean onDoubleTap(MotionEvent e) {
                        if (pdfScale > 1.25f) {
                            resetPdfMatrixFit();
                        } else {
                            float target = 2.5f;
                            float factor = target / pdfScale;
                            pdfScale = target;
                            pdfMatrix.postScale(factor, factor, e.getX(), e.getY());
                            constrainPdfMatrix();
                            pdfPageImageView.setImageMatrix(pdfMatrix);
                        }
                        return true;
                    }

                    @Override
                    public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
                        if (pdfScale > 1.02f) {
                            pdfMatrix.postTranslate(-distanceX, -distanceY);
                            constrainPdfMatrix();
                            pdfPageImageView.setImageMatrix(pdfMatrix);
                            return true;
                        }
                        return false;
                    }
                }
        );
        pdfPageImageView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                boolean s = scaleDetector.onTouchEvent(event);
                boolean g = gestureDetector.onTouchEvent(event);
                return s || g;
            }
        });

        pdfErrorContainer = new LinearLayout(this);
        pdfErrorContainer.setOrientation(LinearLayout.VERTICAL);
        pdfErrorContainer.setGravity(Gravity.CENTER);
        pdfErrorContainer.setPadding(dpToPx(24), dpToPx(24), dpToPx(24), dpToPx(24));
        pdfErrorContainer.setVisibility(View.GONE);

        pdfErrorMessage = new TextView(this);
        pdfErrorMessage.setTextColor(0xFFFF7A90);
        pdfErrorMessage.setTextSize(15f);
        pdfErrorMessage.setGravity(Gravity.CENTER);
        pdfErrorMessage.setPadding(0, 0, 0, dpToPx(16));
        pdfErrorContainer.addView(pdfErrorMessage);

        Button retryExtBtn = new Button(this);
        retryExtBtn.setText("فتح بتطبيق خارجي (WPS / PDF)");
        retryExtBtn.setTextColor(0xFF0C0A20);
        retryExtBtn.setTypeface(Typeface.DEFAULT_BOLD);
        GradientDrawable errBtnBg = new GradientDrawable();
        errBtnBg.setColor(accentInt);
        errBtnBg.setCornerRadius(dpToPx(12));
        retryExtBtn.setBackground(errBtnBg);
        retryExtBtn.setMinHeight(dpToPx(48));
        retryExtBtn.setPadding(dpToPx(16), dpToPx(10), dpToPx(16), dpToPx(10));
        retryExtBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activePdfFile != null && activePdfFile.exists()) {
                    openPdfExternal(activePdfFile, activePdfTitle);
                }
            }
        });
        pdfErrorContainer.addView(retryExtBtn);
        centerFrame.addView(pdfErrorContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        column.addView(centerFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ));

        // Bottom Pager Bar
        LinearLayout bottomBar = new LinearLayout(this);
        bottomBar.setOrientation(LinearLayout.HORIZONTAL);
        bottomBar.setGravity(Gravity.CENTER);
        bottomBar.setBackgroundColor(0xFF151232);
        bottomBar.setPadding(dpToPx(12), dpToPx(8), dpToPx(12), dpToPx(8));

        pdfPrevButton = new Button(this);
        pdfPrevButton.setText("◀ السابق");
        pdfPrevButton.setTextColor(Color.WHITE);
        pdfPrevButton.setAllCaps(false);
        pdfPrevButton.setMinHeight(dpToPx(48));
        GradientDrawable navBtnBg = new GradientDrawable();
        navBtnBg.setColor(themeInt);
        navBtnBg.setCornerRadius(dpToPx(10));
        pdfPrevButton.setBackground(navBtnBg);
        pdfPrevButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activePdfPageIndex > 0) {
                    activePdfPageIndex--;
                    renderActivePdfPage();
                }
            }
        });
        bottomBar.addView(pdfPrevButton);

        pdfPageCounterView = new TextView(this);
        pdfPageCounterView.setTextColor(Color.WHITE);
        pdfPageCounterView.setTextSize(14f);
        pdfPageCounterView.setTypeface(Typeface.DEFAULT_BOLD);
        pdfPageCounterView.setGravity(Gravity.CENTER);
        pdfPageCounterView.setPadding(dpToPx(16), 0, dpToPx(16), 0);
        bottomBar.addView(pdfPageCounterView, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ));

        pdfNextButton = new Button(this);
        pdfNextButton.setText("التالي ▶");
        pdfNextButton.setTextColor(Color.WHITE);
        pdfNextButton.setAllCaps(false);
        pdfNextButton.setMinHeight(dpToPx(48));
        GradientDrawable navBtnBg2 = new GradientDrawable();
        navBtnBg2.setColor(themeInt);
        navBtnBg2.setCornerRadius(dpToPx(10));
        pdfNextButton.setBackground(navBtnBg2);
        pdfNextButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (activePdfPageIndex + 1 < activePdfPageCount) {
                    activePdfPageIndex++;
                    renderActivePdfPage();
                }
            }
        });
        bottomBar.addView(pdfNextButton);

        column.addView(bottomBar, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        overlay.addView(column);
        return overlay;
    }

    private void openInternalPdfViewer(File pdfFile, String title) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            openPdfExternal(pdfFile, title);
            return;
        }
        closePdfResources();
        activePdfFile = pdfFile;
        activePdfTitle = (title != null && !title.trim().isEmpty()) ? title.trim() : pdfFile.getName();
        activePdfPageIndex = 0;
        activePdfPageCount = 0;

        if (pdfTopBarTitle != null) {
            pdfTopBarTitle.setText(activePdfTitle);
        }
        if (pdfViewerOverlay != null) {
            pdfViewerOverlay.setVisibility(View.VISIBLE);
        }
        if (pdfErrorContainer != null) {
            pdfErrorContainer.setVisibility(View.GONE);
        }
        if (pdfBitmapCache == null) {
            int maxKb = (int) Math.min(24576L, Math.max(4096L, (Runtime.getRuntime().maxMemory() / 1024L) / 8L));
            pdfBitmapCache = new LruCache<Integer, Bitmap>(maxKb) {
                @Override
                protected int sizeOf(Integer key, Bitmap value) {
                    return Math.max(1, value.getByteCount() / 1024);
                }
            };
        } else {
            pdfBitmapCache.evictAll();
        }

        try {
            activePdfFd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY);
            activePdfRenderer = new PdfRenderer(activePdfFd);
            activePdfPageCount = activePdfRenderer.getPageCount();
            if (activePdfPageCount <= 0) {
                showPdfOverlayError("ملف PDF فارغ أو لا يحتوي على صفحات\nPDF has no pages");
                return;
            }
            pdfPageImageView.post(new Runnable() {
                @Override
                public void run() {
                    renderActivePdfPage();
                }
            });
        } catch (SecurityException sec) {
            showPdfOverlayError("ملف PDF محمي بكلمة مرور — جرّب فتحه بتطبيق خارجي مثل WPS\nPassword-protected PDF");
        } catch (Throwable err) {
            showPdfOverlayError("تعذر عرض ملف PDF: " + (err.getMessage() != null ? err.getMessage() : "تالف"));
        }
    }

    private void showPdfOverlayError(String message) {
        if (pdfPageImageView != null) {
            pdfPageImageView.setImageBitmap(null);
        }
        if (pdfErrorMessage != null) {
            pdfErrorMessage.setText(message);
        }
        if (pdfErrorContainer != null) {
            pdfErrorContainer.setVisibility(View.VISIBLE);
        }
        if (pdfPageCounterView != null) {
            pdfPageCounterView.setText("0 / 0");
        }
        if (pdfPrevButton != null) pdfPrevButton.setEnabled(false);
        if (pdfNextButton != null) pdfNextButton.setEnabled(false);
    }

    private void renderActivePdfPage() {
        if (activePdfRenderer == null || activePdfPageCount <= 0 || pdfPageImageView == null) {
            return;
        }
        if (activePdfPageIndex < 0) activePdfPageIndex = 0;
        if (activePdfPageIndex >= activePdfPageCount) activePdfPageIndex = activePdfPageCount - 1;

        if (pdfPageCounterView != null) {
            pdfPageCounterView.setText((activePdfPageIndex + 1) + " / " + activePdfPageCount);
        }
        if (pdfPrevButton != null) {
            pdfPrevButton.setEnabled(activePdfPageIndex > 0);
            pdfPrevButton.setAlpha(activePdfPageIndex > 0 ? 1f : 0.4f);
        }
        if (pdfNextButton != null) {
            pdfNextButton.setEnabled(activePdfPageIndex + 1 < activePdfPageCount);
            pdfNextButton.setAlpha(activePdfPageIndex + 1 < activePdfPageCount ? 1f : 0.4f);
        }

        Bitmap cached = pdfBitmapCache != null ? pdfBitmapCache.get(activePdfPageIndex) : null;
        if (cached != null && !cached.isRecycled()) {
            pdfPageImageView.setImageBitmap(cached);
            resetPdfMatrixFit();
            return;
        }

        PdfRenderer.Page page = null;
        try {
            page = activePdfRenderer.openPage(activePdfPageIndex);
            int viewW = pdfPageImageView.getWidth() > 0
                    ? pdfPageImageView.getWidth()
                    : getResources().getDisplayMetrics().widthPixels;
            int targetW = Math.max(720, Math.min(2048, viewW * 2));
            int targetH = Math.max(1, Math.round(targetW * ((float) page.getHeight() / (float) Math.max(1, page.getWidth()))));
            Bitmap bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888);
            bmp.eraseColor(Color.WHITE);
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
            if (pdfBitmapCache != null) {
                pdfBitmapCache.put(activePdfPageIndex, bmp);
            }
            pdfPageImageView.setImageBitmap(bmp);
            resetPdfMatrixFit();
        } catch (Throwable err) {
            showPdfOverlayError("تعذر عرض الصفحة: " + String.valueOf(err.getMessage()));
        } finally {
            if (page != null) {
                try {
                    page.close();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private void resetPdfMatrixFit() {
        if (pdfPageImageView == null || pdfPageImageView.getDrawable() == null) return;
        float vw = pdfPageImageView.getWidth();
        float vh = pdfPageImageView.getHeight();
        float bw = pdfPageImageView.getDrawable().getIntrinsicWidth();
        float bh = pdfPageImageView.getDrawable().getIntrinsicHeight();
        if (vw <= 0f || vh <= 0f || bw <= 0f || bh <= 0f) return;

        float scale = Math.min(vw / bw, vh / bh);
        float dx = (vw - bw * scale) / 2f;
        float dy = (vh - bh * scale) / 2f;
        pdfBaseScale = scale;
        pdfScale = 1f;
        pdfMatrix.reset();
        pdfMatrix.postScale(scale, scale);
        pdfMatrix.postTranslate(dx, dy);
        pdfPageImageView.setImageMatrix(pdfMatrix);
    }

    private void constrainPdfMatrix() {
        if (pdfPageImageView == null || pdfPageImageView.getDrawable() == null) return;
        float vw = pdfPageImageView.getWidth();
        float vh = pdfPageImageView.getHeight();
        RectF rect = new RectF(
                0f,
                0f,
                pdfPageImageView.getDrawable().getIntrinsicWidth(),
                pdfPageImageView.getDrawable().getIntrinsicHeight()
        );
        pdfMatrix.mapRect(rect);
        float dx = 0f;
        float dy = 0f;
        if (rect.width() <= vw) {
            dx = (vw - rect.width()) / 2f - rect.left;
        } else if (rect.left > 0f) {
            dx = -rect.left;
        } else if (rect.right < vw) {
            dx = vw - rect.right;
        }
        if (rect.height() <= vh) {
            dy = (vh - rect.height()) / 2f - rect.top;
        } else if (rect.top > 0f) {
            dy = -rect.top;
        } else if (rect.bottom < vh) {
            dy = vh - rect.bottom;
        }
        pdfMatrix.postTranslate(dx, dy);
    }

    private void shareActivePdfFile() {
        if (activePdfFile == null || !activePdfFile.exists()) return;
        try {
            Uri uri = ShellFileProvider.uriForCacheFile(this, "pdfs/" + activePdfFile.getName());
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("application/pdf");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.putExtra(Intent.EXTRA_SUBJECT, activePdfTitle);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, activePdfTitle));
        } catch (Throwable err) {
            Toast.makeText(this, "تعذر مشاركة PDF", Toast.LENGTH_SHORT).show();
        }
    }

    private void closeInternalPdfViewer() {
        if (pdfViewerOverlay != null) {
            pdfViewerOverlay.setVisibility(View.GONE);
        }
        closePdfResources();
    }

    private void closePdfResources() {
        if (pdfBitmapCache != null) {
            try {
                pdfBitmapCache.evictAll();
            } catch (Throwable ignored) {
            }
        }
        if (activePdfRenderer != null) {
            try {
                activePdfRenderer.close();
            } catch (Throwable ignored) {
            }
            activePdfRenderer = null;
        }
        if (activePdfFd != null) {
            try {
                activePdfFd.close();
            } catch (Throwable ignored) {
            }
            activePdfFd = null;
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(hideDownloadBannerRunnable);
        closePdfResources();
        try {
            downloadExecutor.shutdownNow();
        } catch (Throwable ignored) {
        }
        super.onDestroy();
    }
}
