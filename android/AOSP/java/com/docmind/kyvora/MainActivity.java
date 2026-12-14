package com.docmind.kyvora;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.media.AudioManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * DocMind Kyvora — single activity shell.
 *
 * The whole UI and all cryptography (WebCrypto: PBKDF2 / HKDF / AES-256-GCM)
 * run inside the WebView. The shell only supplies:
 *   - a secure https origin (https://appassets.kyvora/) so that WebCrypto is
 *     always available (file:// origins are blocked by several engines),
 *   - an image picker for encrypted photo sharing,
 *   - vibration, and hardware back-button handling.
 *
 * Nothing is ever written to disk by this app.
 */
public class MainActivity extends Activity {

    private static final String ORIGIN = "https://appassets.kyvora/";
    private static final int REQ_PICK = 1001;

    private SecureWebView web;
    private ValueCallback<Uri[]> pendingPick;

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private int audioMode = AudioManager.MODE_NORMAL;
    /** true = oda ekrani acik ve gizlilik kilidi isteniyor (yalnizca o zaman FLAG_SECURE). */
    private volatile boolean secureWanted = false;
    /** pencerede gercekten uygulanan durum (dogrulama icin) */
    private volatile boolean secureApplied = false;
    private android.os.Handler mainHandler;
    /** siyah ekran yerine gosterilen mesaj katmani */
    private android.view.View fatalView;
    /** Ayni Wi-Fi aginda host koprusu (sunucu gerekmez). */
    private LanHub lanHub;
    private FrameLayout rootView;
    private final android.os.Handler pump = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean pumping = false;
    /** JS tarafinda sifreli bir oda acik; servis hicbir oda verisi tutmaz. */
    private volatile boolean roomActive = false;
    private final Runnable pumpTask = new Runnable() {
        public void run() {
            if (!pumping) return;
            if (web != null) {
                try {
                    web.evaluateJavascript(
                        "try{window.__kyvRoomPump&&window.__kyvRoomPump();}" +
                        "catch(e){}try{window.__kyvCallPump&&window.__kyvCallPump();}catch(e){}", null);
                } catch (Exception ignored) {}
            }
            pump.postDelayed(this, 1500);
        }
    };

    /** Oda veya arama boyunca JS motorunu disaridan durt: Android zamanlayici kisitini asar. */
    private void startPump() {
        if (pumping) return;
        pumping = true;
        pump.post(pumpTask);
    }

    private void stopPump() {
        pumping = false;
        try { pump.removeCallbacks(pumpTask); } catch (Exception ignored) {}
    }

    private void refreshPump() {
        if (roomActive || audioMode == AudioManager.MODE_IN_COMMUNICATION) startPump();
        else stopPump();
    }
    private String callLabel = "Kyvora";
    private AudioManager.OnAudioFocusChangeListener focusListener;
    private Object focusReq;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Android 13+: arama bildirimi gorunsun diye bildirim izni
        try {
            if (Build.VERSION.SDK_INT >= 33
                    && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                       != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 90);
            }
        } catch (Exception ignored) {}

        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setStatusBarColor(Color.parseColor("#0B0A14"));
        w.setNavigationBarColor(Color.parseColor("#0B0A14"));
        if (Build.VERSION.SDK_INT >= 29) {
            w.setStatusBarContrastEnforced(false);
            w.setNavigationBarContrastEnforced(false);
        }

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#0B0A14"));

        web = new SecureWebView(this);
        web.setBackgroundColor(Color.parseColor("#0B0A14"));
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);
        web.setVerticalScrollBarEnabled(false);
        web.setHorizontalScrollBarEnabled(false);

        WebSettings s = web.getSettings();
        mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        s.setJavaScriptEnabled(true);
        // modern JS (async/await) icin: eski WebView'larda da calissin
        try { s.setJavaScriptCanOpenWindowsAutomatically(false); } catch (Exception ignored) {}
        // WebView guncel degilse anlasilir mesaj goster (sessiz bozulma olmasin)
        checkWebViewVersion();
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(false);
        // Uygulama varliklari yalnizca appassets origininden gelir; file:// erisimi gerekmez.
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(false);
        s.setTextZoom(100);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        if (Build.VERSION.SDK_INT >= 26) s.setSafeBrowsingEnabled(true);
        if (Build.VERSION.SDK_INT >= 21) s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        if (Build.VERSION.SDK_INT >= 19) {
            ApplicationInfo ai = getApplicationInfo();
            if ((ai.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                WebView.setWebContentsDebuggingEnabled(true);
            }
        }

        /* Ekran goruntusu / kayit: WebView icerigi Surface'e yazilirsa bazi
           kayit uygulamalari pencere bayragini atlayabiliyor. Bu yuzden
           yalnizca oda ekraninda icerik Surface'e konur; diger zaman normal
           (donanim) cizim kullanilir ve ekran goruntusu sorunsuz alinir. */
        // arama sirasinda ekran kapanmasin
        try { getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); } catch (Exception ignored) {}

        web.addJavascriptInterface(new Bridge(), "KyvoraNative");
        web.setBackgroundColor(Color.parseColor("#0B0A14"));
        try {
            final String wv = android.os.Build.VERSION.SDK_INT >= 26 && android.webkit.WebView.getCurrentWebViewPackage() != null
                    ? android.webkit.WebView.getCurrentWebViewPackage().versionName : "?";
            web.post(new Runnable() { public void run() {
                try { web.evaluateJavascript("window.__wv='" + wv + "';", null); } catch (Exception ignored) {}
            }});
        } catch (Exception ignored) {}

        web.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (u == null) return null;
                String url = u.toString();
                if (!url.startsWith(ORIGIN)) return null;
                String path = url.substring(ORIGIN.length());
                if (path.isEmpty() || path.indexOf('?') == 0) path = "index.html";
                int q = path.indexOf('?');
                if (q >= 0) path = path.substring(0, q);
                if (path.indexOf("..") >= 0) return null;
                try {
                    InputStream in = getAssets().open("www/" + path);
                    String mime = path.endsWith(".html") ? "text/html"
                                : path.endsWith(".css") ? "text/css"
                                : path.endsWith(".js") ? "application/javascript"
                                : path.endsWith(".svg") ? "image/svg+xml"
                                : path.endsWith(".png") ? "image/png"
                                : "application/octet-stream";
                    WebResourceResponse r = new WebResourceResponse(mime, "utf-8", in);
                    java.util.Map<String, String> h = new java.util.HashMap<>();
                    h.put("Cache-Control", "no-store");
                    r.setResponseHeaders(h);
                    return r;
                } catch (IOException e) {
                    return new WebResourceResponse("text/plain", "utf-8",
                            new ByteArrayInputStream("not found".getBytes()));
                }
            }

            @Override
            public boolean onRenderProcessGone(WebView view, android.webkit.RenderProcessGoneDetail d) {
                /* Render sureci coktu: siyah ekran birakMA, mesaj goster ve yeniden yukle */
                try {
                    showFatal("The app's renderer crashed. Reopening...", true);
                } catch (Exception ignored) {}
                return true;
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, android.webkit.WebResourceError err) {
                try {
                    if (req != null && req.isForMainFrame()) {
                        showFatal("Page could not load: " + (err == null ? "" : err.getDescription()), false);
                    }
                } catch (Exception ignored) {}
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (u == null) return false;
                String sch = u.getScheme() == null ? "" : u.getScheme();
                if (sch.equals("https") || sch.equals("http") || sch.equals("file")) {
                    String url = u.toString();
                    return !url.startsWith(ORIGIN);   // ic kaynak: yukle, digerleri: engelle
                }
                try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (Exception ignored) {}
                return true;
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final android.webkit.PermissionRequest request) {
                // Yalnizca kendi guvenli originimize mikrofon/kamera ver. WebView'un
                // isteyebilecegi diger kaynaklar (MIDI, protected media vb.) reddedilir.
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        try {
                            Uri origin = request.getOrigin();
                            if (origin == null || !"https".equalsIgnoreCase(origin.getScheme())
                                    || !"appassets.kyvora".equalsIgnoreCase(origin.getHost())) {
                                request.deny();
                                return;
                            }
                            java.util.ArrayList<String> allowed = new java.util.ArrayList<>();
                            for (String r : request.getResources()) {
                                if (android.webkit.PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)
                                        || android.webkit.PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) {
                                    allowed.add(r);
                                }
                            }
                            if (allowed.isEmpty()) request.deny();
                            else request.grant(allowed.toArray(new String[allowed.size()]));
                        } catch (Exception ignored) {
                            try { request.deny(); } catch (Exception ignored2) {}
                        }
                    }
                });
            }
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams params) {
                if (pendingPick != null) { pendingPick.onReceiveValue(null); pendingPick = null; }
                pendingPick = cb;
                try {
                    Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("image/*");
                    startActivityForResult(Intent.createChooser(i, "Select photo"), REQ_PICK);
                    return true;
                } catch (Exception e) {
                    pendingPick = null;
                    return false;
                }
            }
        });

        rootView = root;
        root.addView(web, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        setContentView(root);
        /* Bazi cihazlar icerigi sistem cubuklarinin altina kadar yayar; arama ekranindaki
           alt dugmeler (kamera ac, cevir, hoparlor, kapat) navigasyon cubugunun altinda
           kalip gorunmez/tiklanmaz olur. Gorunur alan disina tasan kisim kadar ic bosluk ver. */
        root.getViewTreeObserver().addOnGlobalLayoutListener(
                new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override public void onGlobalLayout() { applySystemBarGuard(); }
                });
        root.post(new Runnable() { @Override public void run() { applySystemBarGuard(); } });
        web.loadUrl(ORIGIN + "index.html");
        askMicPermission();
    }

    /** WebView'in sistem cubuklari altinda kalan kismi kadar koke ic bosluk uygular. */
    private void applySystemBarGuard() {
        try {
            if (rootView == null || rootView.getWidth() == 0) return;
            android.graphics.Rect frame = new android.graphics.Rect();
            rootView.getWindowVisibleDisplayFrame(frame);
            int[] loc = new int[2];
            rootView.getLocationOnScreen(loc);
            int left = loc[0], top = loc[1];
            int right = left + rootView.getWidth(), bottom = top + rootView.getHeight();
            int pl = Math.max(0, frame.left - left), pt = Math.max(0, frame.top - top);
            int pr = Math.max(0, right - frame.right), pb = Math.max(0, bottom - frame.bottom);
            if (rootView.getPaddingLeft() != pl || rootView.getPaddingTop() != pt
                    || rootView.getPaddingRight() != pr || rootView.getPaddingBottom() != pb) {
                rootView.setPadding(pl, pt, pr, pb);
            }
        } catch (Exception ignored) {}
    }

    private void askMicPermission() {
        if (Build.VERSION.SDK_INT < 23) return;
        try {
            /* Mikrofon VEYA kamera verilmemisse ikisini de iste. */
            if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED
                    || checkSelfPermission(android.Manifest.permission.CAMERA)
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{
                        android.Manifest.permission.RECORD_AUDIO,
                        android.Manifest.permission.CAMERA}, 2001);
            }
        } catch (Exception ignored) {}
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_PICK) {
            if (pendingPick != null) {
                Uri[] out = null;
                if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                    out = new Uri[]{ data.getData() };
                }
                pendingPick.onReceiveValue(out);
                pendingPick = null;
            }
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (web == null) { super.onBackPressed(); return; }
        web.evaluateJavascript(
                "(function(){try{return (window.kBack&&window.kBack())||'2';}catch(e){return '2';}})();",
                new ValueCallback<String>() {
                    @Override
                    public void onReceiveValue(String v) {
                        boolean handled = v != null && (v.equals("\"1\"") || v.equals("1"));
                        if (!handled) moveTaskToBack(true);
                    }
                });
    }

    /**
     * Ekran goruntusu / ekran kaydi kilidini UYGULAR.
     * Tek yol: pencere bayragi. Bayragin gercekten oturdugunu dogrular ve
     * oturmadiysa yeniden dener (bazi OEM cihazlarda ilk deneme kayboluyor).
     */
    private void applySecureNow(final boolean on) {
        if (secureWanted != on) return;          // daha yeni bir istek var
        /* ZATEN ISTENEN DURUMDA: pencereye HIC DOKUNMA (titreme/siyah kare olmaz) */
        try {
            boolean has = (getWindow() != null)
                    && (getWindow().getAttributes().flags
                        & WindowManager.LayoutParams.FLAG_SECURE) != 0;
            if (has == on) {
                secureApplied = on;
                if (web != null) web.setSecureWanted(on);
                return;
            }
        } catch (Exception ignored) {}
        try {
            Window w = getWindow();
            if (w == null) { // pencere henuz yok: sonra tekrar dene
                if (mainHandler != null) mainHandler.postDelayed(new Runnable() {
                    @Override public void run() { applySecureNow(on); }
                }, 200);
                return;
            }
            if (on) {
                w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            } else {
                w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            }
            // bayrak gercekten oturdu mu?
            boolean has = (w.getAttributes().flags
                    & WindowManager.LayoutParams.FLAG_SECURE) != 0;
            if (has != on) {
                try {
                    WindowManager.LayoutParams lp = w.getAttributes();
                    if (on) lp.flags |= WindowManager.LayoutParams.FLAG_SECURE;
                    else    lp.flags &= ~WindowManager.LayoutParams.FLAG_SECURE;
                    w.setAttributes(lp);
                } catch (Exception ignored) {}
            }
            if (web != null) {
                web.setSecureWanted(on);   // WebView tarafinda da ayni karar
                web.invalidate();
            }
            secureApplied = on;
        } catch (Exception ignored) {}
    }

    /** Siyah ekran yerine OKUNUR mesaj goster (asla bos ekran birakma). */
    private void showFatal(final String msg, final boolean reload) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                try {
                    if (fatalView != null) { try { removeContentView(); } catch (Exception ignored) {} }
                    android.widget.LinearLayout box = new android.widget.LinearLayout(MainActivity.this);
                    box.setOrientation(android.widget.LinearLayout.VERTICAL);
                    box.setBackgroundColor(Color.parseColor("#0B0A14"));
                    int pad = (int) (24 * getResources().getDisplayMetrics().density);
                    box.setPadding(pad, pad * 2, pad, pad);
                    android.widget.TextView t = new android.widget.TextView(MainActivity.this);
                    t.setText("Kyvora\n\n" + msg);
                    t.setTextColor(Color.WHITE);
                    t.setTextSize(16);
                    box.addView(t);
                    android.widget.Button b = new android.widget.Button(MainActivity.this);
                    b.setText("Reload");
                    b.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            try {
                                fatalView = null;
                                setContentView(web);
                                web.reload();
                            } catch (Exception ignored) {}
                        }
                    });
                    box.addView(b);
                    fatalView = box;
                    setContentView(box);
                    if (reload && mainHandler != null) {
                        mainHandler.postDelayed(new Runnable() {
                            @Override public void run() {
                                try {
                                    fatalView = null;
                                    setContentView(web);
                                    web.reload();
                                } catch (Exception ignored) {}
                            }
                        }, 1500);
                    }
                } catch (Exception ignored) {}
            }
        });
    }

    private void removeContentView() {
        try { ((android.view.ViewGroup) getWindow().getDecorView()).removeAllViews(); } catch (Exception ignored) {}
    }

    /** Eski WebView (Chrome < 55) async/await desteklemez: kullaniciya soyle. */
    private void checkWebViewVersion() {
        try {
            String pkg = null;
            if (Build.VERSION.SDK_INT >= 26) {
                android.content.pm.PackageInfo pi = android.webkit.WebView.getCurrentWebViewPackage();
                if (pi != null) pkg = pi.versionName;
            }
            if (pkg == null) {
                android.content.pm.PackageInfo pi = getPackageManager()
                        .getPackageInfo("com.google.android.webview", 0);
                pkg = pi.versionName;
            }
            int major = 0;
            if (pkg != null) {
                int dot = pkg.indexOf('.');
                major = Integer.parseInt(dot > 0 ? pkg.substring(0, dot) : pkg);
            }
            if (major > 0 && major < 55) {
                final String msg = "Your Android System WebView is too old (" + pkg
                        + "). Please update \"Android System WebView\" and \"Chrome\" "
                        + "from the Play Store, then open Kyvora again.";
                runOnUiThread(new Runnable() { public void run() {
                    try {
                        new android.app.AlertDialog.Builder(MainActivity.this)
                            .setTitle("Update needed")
                            .setMessage(msg)
                            .setPositiveButton("OK", null)
                            .show();
                    } catch (Exception ignored) {}
                }});
            }
        } catch (Exception ignored) {}
    }

    @Override
    protected void onPause() {
        super.onPause();
        // gecmis uygulamalar onizlemesinde icerik gorunmesin.
        // ONEMLI: kilit yalnizca oda ekrani acikken uygulanir; ana ekranda
        // ekran goruntusu alinabilsin. Kilidi burada acip kapatmiyoruz.
        try {
            if (secureWanted && !isFinishing()) {
                Window w = getWindow();
                if ((w.getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) == 0) {
                    w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
                }
            }
        } catch (Exception ignored) {}
        // WebView'i dondur MUYORUZ: arka planda JS sayaclari, arama sesi ve
        // kayit akisi calismaya devam etsin. Yalnizca gorunurluk bildirilir.
        notifyWeb(false);
        // Arama suruyorsa: servis mikrofonu ve agi acik tutar, ses oDagi alinir.
        if (audioMode == AudioManager.MODE_IN_COMMUNICATION) {
            CallService.start(this, callLabel);
            keepAudioFocus();
        }
    }

    /** JS'e gorunurluk bilgisi verir (arka planda "gitti" sayilmasin). */
    private void notifyWeb(final boolean visible) {
        if (web == null) return;
        try {
            web.post(new Runnable() {
                public void run() {
                    if (web == null) return;
                    String js = "window.__kyvoraVisible=" + visible + ";" +
                        "try{document.dispatchEvent(new Event('visibilitychange'));}catch(e){}";
                    web.evaluateJavascript(js, null);
                }
            });
        } catch (Exception ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (web != null) web.onResume();
        notifyWeb(true);
        if (audioMode == AudioManager.MODE_IN_COMMUNICATION) keepAudioFocus();
        refreshPump();
        // ekran donusunde pencere bayragi kaybolabiliyor: istenen durumu yeniden uygula
        try {
            Window w = getWindow();
            if (secureWanted) w.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            else w.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        } catch (Exception ignored) {}
    }

    @Override
    protected void onDestroy() {
        try { if (lanHub != null) lanHub.stop(); } catch (Exception ignored) {}
        roomActive = false;
        RoomService.stop(this);
        stopPump();
        try {
            if (web != null) {
                web.loadUrl("about:blank");
                web.removeAllViews();
                web.destroy();
                web = null;
            }
        } catch (Exception ignored) {}
        super.onDestroy();
    }

    /** Arama bildiriminde gorunecek ad (JS tarafindan ayarlanir). */
    private void setCallLabel(String who) {
        callLabel = (who == null || who.isEmpty()) ? "Kyvora" : who;
        if (CallService.running) CallService.start(this, callLabel);
    }

    /** Konusma sirasinda ses odagi: muzik/baska uygulama sesini kisar, bizi kesmez. */
    private void keepAudioFocus() {
        try {
            final AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am == null) return;
            if (focusListener == null) {
                focusListener = new AudioManager.OnAudioFocusChangeListener() {
                    public void onAudioFocusChange(int f) {
                        // kaybi kabul etmiyoruz: arama sesi devam eder
                        if (f == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT ||
                            f == AudioManager.AUDIOFOCUS_LOSS) {
                            keepAudioFocus();
                        }
                    }
                };
            }
            int type = Build.VERSION.SDK_INT >= 26
                    ? AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE
                    : AudioManager.AUDIOFOCUS_GAIN_TRANSIENT;
            int r = am.requestAudioFocus(focusListener, AudioManager.STREAM_VOICE_CALL, type);
            if (Build.VERSION.SDK_INT >= 26 && r == AudioManager.AUDIOFOCUS_REQUEST_FAILED) {
                am.requestAudioFocus(focusListener, AudioManager.STREAM_VOICE_CALL,
                        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT);
            }
        } catch (Exception ignored) {}
    }

    private void dropAudioFocus() {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am != null && focusListener != null) am.abandonAudioFocus(focusListener);
        } catch (Exception ignored) {}
    }

    /** Small JS bridge: vibration + platform tag. */
    public class Bridge {
        @JavascriptInterface
        public boolean inCall() {
            return audioMode == AudioManager.MODE_IN_COMMUNICATION;
        }

        /** JS tarafindan izin istegi: mikrofon/kamera verilmemisse SISTEM
         *  izin penceresini acar ("izin vermediyse izin istesin"). */
        @JavascriptInterface
        public void requestMediaPerms() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    try { askMicPermission(); } catch (Exception ignored) {}
                }
            });
        }

        /** Arama baslarken hoparlor/ahize modunu ayarla, bitince birak. */
        @JavascriptInterface
        public void setCallMode(final boolean on) {
            try {
                final AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                if (am == null) return;
                if (on) {
                    audioMode = AudioManager.MODE_IN_COMMUNICATION;
                    am.setMode(AudioManager.MODE_IN_COMMUNICATION);
                    am.setSpeakerphoneOn(false);
                    // arka plana atilsa da mikrofon/ses kesilmesin
                    CallService.start(MainActivity.this, callLabel);
                    keepAudioFocus();
                    refreshPump();
                } else {
                    audioMode = AudioManager.MODE_NORMAL;
                    am.setMode(AudioManager.MODE_NORMAL);
                    am.setSpeakerphoneOn(false);
                    CallService.stop(MainActivity.this);
                    dropAudioFocus();
                    refreshPump();
                }
            } catch (Exception ignored) {}
        }

        /**
         * Sifreli oda yasam dongusu. Servise kod, anahtar veya mesaj verilmez;
         * yalnizca Android'in WebView'i arka planda uyutmamasi saglanir.
         */
        @JavascriptInterface
        public void setRoomActive(final boolean on, final String label) {
            roomActive = on;
            if (on) RoomService.start(MainActivity.this, label);
            else RoomService.stop(MainActivity.this);
            runOnUiThread(new Runnable() {
                @Override public void run() { refreshPump(); }
            });
        }

        @JavascriptInterface
        public boolean roomServiceRunning() { return RoomService.running; }

        /** Onayli odaya yeni istek geldiyse arka plandaki hostu uyar. */
        @JavascriptInterface
        public void notifyJoinRequest(String text) {
            RoomService.notifyJoinRequest(MainActivity.this, text);
        }

        @JavascriptInterface
        public void clearJoinRequest() { RoomService.clearJoinRequest(MainActivity.this); }

        /** Arama bildiriminde kiminle konusuldugu yazsin. */
        @JavascriptInterface
        public void setCallLabel(String who) { MainActivity.this.setCallLabel(who); }

        /** Goruntulu aramada ekran sonmesin; arama bitince normal haline donsün. */
        @JavascriptInterface
        public void keepScreenOn(final boolean on) {
            try {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        try {
                            android.view.Window w = getWindow();
                            if (w == null) return;
                            if (on) w.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                            else w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                        } catch (Exception ignored) {}
                    }
                });
            } catch (Exception ignored) {}
        }

        /** Su an mikrofon gercekten acik mi (arka planda kesilme tespiti icin). */
        @JavascriptInterface
        public boolean foregroundServiceRunning() { return CallService.running; }

        @JavascriptInterface
        public boolean speakerOn() {
            try {
                AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                return am != null && am.isSpeakerphoneOn();
            } catch (Exception e) { return false; }
        }

        @JavascriptInterface
        public void setSpeaker(final boolean on) {
            try {
                AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
                if (am != null) am.setSpeakerphoneOn(on);
            } catch (Exception ignored) {}
        }

        /** JS'ten titreşim deseni: JSON dizi [gecikme, acik, kapali, ...] */
        @JavascriptInterface
        public void vibratePattern(final String json) {
            try {
                org.json.JSONArray a = new org.json.JSONArray(json);
                if (a.length() == 0) {
                    Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                    if (v != null) v.cancel();
                    return;
                }
                long[] pat = new long[a.length()];
                for (int i = 0; i < a.length(); i++) pat[i] = a.optLong(i, 0);
                Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (v == null || !v.hasVibrator()) return;
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createWaveform(pat, -1));
                } else {
                    v.vibrate(pat, -1);
                }
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public void vibrate(int ms) {
            try {
                Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
                if (v == null || !v.hasVibrator()) return;
                int d = ms <= 0 ? 1 : ms;
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createOneShot(d, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(d);
                }
            } catch (Exception ignored) {}
        }

        /** Ekran goruntusu / kayit engeli (FLAG_SECURE). */
        @JavascriptInterface
        public void setSecure(final boolean on) {
            secureWanted = on;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    applySecureNow(on);
                }
            });
            /* bazı cihazlarda ilk cagri pencere hazir olmadan gelir: tekrar dene */
            if (mainHandler != null) {
                mainHandler.postDelayed(new Runnable() {
                    @Override public void run() { if (secureWanted == on) applySecureNow(on); }
                }, 120);
                mainHandler.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (secureWanted != on) return;
                        try {
                            boolean has = (getWindow() != null)
                                    && (getWindow().getAttributes().flags
                                        & WindowManager.LayoutParams.FLAG_SECURE) != 0;
                            if (has != on) applySecureNow(on);   // yalnizca gercekten eksikse
                        } catch (Exception ignored) {}
                    }
                }, 700);
            }
        }

        /** LAN: host koprusunu baslat (ayni Wi-Fi'daki cihazlar baglanir). */
        @JavascriptInterface
        public String lanShare() {
            try {
                if (lanHub == null) lanHub = new LanHub();
                int port = lanHub.start();
                String ip = LanHub.ipv4();
                if (ip == null) return "{\"ok\":false,\"why\":\"no-wifi\"}";
                return "{\"ok\":true,\"ip\":\"" + ip + "\",\"port\":" + port + "}";
            } catch (Exception e) {
                return "{\"ok\":false,\"why\":\"" + (e.getMessage() == null ? "error" : e.getMessage().replace("\"","")) + "\"}";
            }
        }

        @JavascriptInterface
        public void lanStop() {
            try { if (lanHub != null) lanHub.stop(); } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public boolean lanActive() {
            try { return lanHub != null && lanHub.isRunning(); } catch (Exception e) { return false; }
        }

        /** Su an gercekten kilitli mi (JS tarafi dogrulama icin). */
        @JavascriptInterface
        public boolean secureActive() {
            try {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                return (lp.flags & WindowManager.LayoutParams.FLAG_SECURE) != 0
                        && secureApplied;
            } catch (Exception e) { return secureApplied; }
        }

        @JavascriptInterface
        public boolean canRecord() {
            if (Build.VERSION.SDK_INT < 23) return true;
            return checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED;
        }

        @JavascriptInterface
        public void requestMic() {
            runOnUiThread(new Runnable() {
                @Override public void run() { askMicPermission(); }
            });
        }

        /** Izin kalici reddedildiyse kullaniciyi uygulama ayarlarina goturur. */
        @JavascriptInterface
        public void openAppSettings() {
            try {
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        try {
                            Intent i = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                            i.setData(Uri.parse("package:" + getPackageName()));
                            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(i);
                        } catch (Exception ignored) {}
                    }
                });
            } catch (Exception ignored) {}
        }

        @JavascriptInterface
        public String platform() { return "android"; }
    }
}
