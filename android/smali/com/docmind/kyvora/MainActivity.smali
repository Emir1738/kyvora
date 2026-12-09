.class public Lcom/docmind/kyvora/MainActivity;
.super Landroid/app/Activity;
.source "MainActivity.java"

.field private web:Landroid/webkit/WebView;

.field private filePathCallback:Landroid/webkit/ValueCallback;
.field private static final REQ_FILE:I = 0x3e9

.method public constructor <init>()V
    .locals 0
    invoke-direct {p0}, Landroid/app/Activity;-><init>()V
    return-void
.end method

.method static synthetic access$002(Lcom/docmind/kyvora/MainActivity;Landroid/webkit/ValueCallback;)Landroid/webkit/ValueCallback;
    .locals 0
    iput-object p1, p0, Lcom/docmind/kyvora/MainActivity;->filePathCallback:Landroid/webkit/ValueCallback;
    return-object p1
.end method

.method static synthetic access$100(Lcom/docmind/kyvora/MainActivity;)Landroid/content/res/AssetManager;
    .locals 0
    invoke-virtual {p0}, Landroid/content/Context;->getAssets()Landroid/content/res/AssetManager;
    move-result-object p0
    return-object p0
.end method

.method static synthetic access$000(Lcom/docmind/kyvora/MainActivity;)Landroid/webkit/WebView;
    .locals 0
    iget-object p0, p0, Lcom/docmind/kyvora/MainActivity;->web:Landroid/webkit/WebView;
    return-object p0
.end method

.method protected onCreate(Landroid/os/Bundle;)V
    .locals 9
    invoke-super {p0, p1}, Landroid/app/Activity;->onCreate(Landroid/os/Bundle;)V

    invoke-virtual {p0}, Landroid/app/Activity;->getWindow()Landroid/view/Window;
    move-result-object v0
    const/16 v1, 0x800
    invoke-virtual {v0, v1}, Landroid/view/Window;->addFlags(I)V
    const-string v1, "#FF07070C"
    invoke-static {v1}, Landroid/graphics/Color;->parseColor(Ljava/lang/String;)I
    move-result v1
    invoke-virtual {v0, v1}, Landroid/view/Window;->setStatusBarColor(I)V
    const-string v1, "#FF0A0B12"
    invoke-static {v1}, Landroid/graphics/Color;->parseColor(Ljava/lang/String;)I
    move-result v1
    invoke-virtual {v0, v1}, Landroid/view/Window;->setNavigationBarColor(I)V

    new-instance v1, Landroid/webkit/WebView;
    invoke-direct {v1, p0}, Landroid/webkit/WebView;-><init>(Landroid/content/Context;)V
    iput-object v1, p0, Lcom/docmind/kyvora/MainActivity;->web:Landroid/webkit/WebView;

    const-string v2, "#FF07070C"
    invoke-static {v2}, Landroid/graphics/Color;->parseColor(Ljava/lang/String;)I
    move-result v2
    invoke-virtual {v1, v2}, Landroid/webkit/WebView;->setBackgroundColor(I)V

    invoke-virtual {v1}, Landroid/webkit/WebView;->getSettings()Landroid/webkit/WebSettings;
    move-result-object v2
    const/4 v3, 0x1
    invoke-virtual {v2, v3}, Landroid/webkit/WebSettings;->setJavaScriptEnabled(Z)V
    invoke-virtual {v2, v3}, Landroid/webkit/WebSettings;->setDomStorageEnabled(Z)V
    invoke-virtual {v2, v3}, Landroid/webkit/WebSettings;->setAllowFileAccess(Z)V
    invoke-virtual {v2, v3}, Landroid/webkit/WebSettings;->setAllowContentAccess(Z)V
    invoke-virtual {v2, v3}, Landroid/webkit/WebSettings;->setAllowFileAccessFromFileURLs(Z)V
    invoke-virtual {v2, v3}, Landroid/webkit/WebSettings;->setAllowUniversalAccessFromFileURLs(Z)V
    invoke-virtual {v2, v3}, Landroid/webkit/WebSettings;->setMediaPlaybackRequiresUserGesture(Z)V
    invoke-virtual {v2, v3}, Landroid/webkit/WebSettings;->setUseWideViewPort(Z)V
    const/4 v3, 0x0
    invoke-virtual {v2, v3}, Landroid/webkit/WebSettings;->setSupportZoom(Z)V
    const/4 v4, -0x1
    invoke-virtual {v2, v4}, Landroid/webkit/WebSettings;->setCacheMode(I)V
    const/16 v4, 0x64
    invoke-virtual {v2, v4}, Landroid/webkit/WebSettings;->setTextZoom(I)V

    invoke-virtual {v1, v3}, Landroid/webkit/WebView;->setVerticalScrollBarEnabled(Z)V
    invoke-virtual {v1, v3}, Landroid/webkit/WebView;->setHorizontalScrollBarEnabled(Z)V

    new-instance v0, Lcom/docmind/kyvora/MainActivity$Bridge;
    invoke-direct {v0, p0}, Lcom/docmind/kyvora/MainActivity$Bridge;-><init>(Lcom/docmind/kyvora/MainActivity;)V
    const-string v2, "KyvoraNative"
    invoke-virtual {v1, v0, v2}, Landroid/webkit/WebView;->addJavascriptInterface(Ljava/lang/Object;Ljava/lang/String;)V

    new-instance v0, Lcom/docmind/kyvora/MainActivity$1;
    invoke-direct {v0, p0}, Lcom/docmind/kyvora/MainActivity$1;-><init>(Lcom/docmind/kyvora/MainActivity;)V
    invoke-virtual {v1, v0}, Landroid/webkit/WebView;->setWebViewClient(Landroid/webkit/WebViewClient;)V

    new-instance v0, Lcom/docmind/kyvora/MainActivity$2;
    invoke-direct {v0, p0}, Lcom/docmind/kyvora/MainActivity$2;-><init>(Lcom/docmind/kyvora/MainActivity;)V
    invoke-virtual {v1, v0}, Landroid/webkit/WebView;->setWebChromeClient(Landroid/webkit/WebChromeClient;)V

    invoke-virtual {p0, v1}, Landroid/app/Activity;->setContentView(Landroid/view/View;)V
    const-string v0, "https://appassets.kyvora/index.html"
    invoke-virtual {v1, v0}, Landroid/webkit/WebView;->loadUrl(Ljava/lang/String;)V
    return-void
.end method

.method protected onActivityResult(IILandroid/content/Intent;)V
    .locals 4
    const/16 v0, 0x3e9
    if-ne p1, v0, :cond_done
    iget-object v0, p0, Lcom/docmind/kyvora/MainActivity;->filePathCallback:Landroid/webkit/ValueCallback;
    if-eqz v0, :cond_done
    const/4 v1, 0x0
    const/4 v2, -0x1
    if-ne p2, v2, :cond_fin
    if-eqz p3, :cond_fin
    invoke-virtual {p3}, Landroid/content/Intent;->getData()Landroid/net/Uri;
    move-result-object v3
    if-eqz v3, :cond_fin
    const/4 v2, 0x1
    new-array v2, v2, [Landroid/net/Uri;
    const/4 v1, 0x0
    aput-object v3, v2, v1
    invoke-interface {v0, v2}, Landroid/webkit/ValueCallback;->onReceiveValue(Ljava/lang/Object;)V
    goto :clear
    :cond_fin
    const/4 v1, 0x0
    invoke-interface {v0, v1}, Landroid/webkit/ValueCallback;->onReceiveValue(Ljava/lang/Object;)V
    :clear
    const/4 v1, 0x0
    iput-object v1, p0, Lcom/docmind/kyvora/MainActivity;->filePathCallback:Landroid/webkit/ValueCallback;
    return-void
    :cond_done
    invoke-super {p0, p1, p2, p3}, Landroid/app/Activity;->onActivityResult(IILandroid/content/Intent;)V
    return-void
.end method

.method public onBackPressed()V
    .locals 2
    iget-object v0, p0, Lcom/docmind/kyvora/MainActivity;->web:Landroid/webkit/WebView;
    if-nez v0, :cond_go
    invoke-super {p0}, Landroid/app/Activity;->onBackPressed()V
    return-void
    :cond_go
    const-string v1, "(function(){var h=new Event('popstate');window.dispatchEvent(h);var e=document.getElementById('homeFlag');return (typeof kBack==='function')?kBack():'2';})();"
    new-instance v0, Lcom/docmind/kyvora/MainActivity$3;
    invoke-direct {v0, p0}, Lcom/docmind/kyvora/MainActivity$3;-><init>(Lcom/docmind/kyvora/MainActivity;)V
    iget-object p0, p0, Lcom/docmind/kyvora/MainActivity;->web:Landroid/webkit/WebView;
    invoke-virtual {p0, v1, v0}, Landroid/webkit/WebView;->evaluateJavascript(Ljava/lang/String;Landroid/webkit/ValueCallback;)V
    return-void
.end method

.method protected onDestroy()V
    .locals 2
    :try_start
    iget-object v0, p0, Lcom/docmind/kyvora/MainActivity;->web:Landroid/webkit/WebView;
    if-eqz v0, :cond_x
    const-string v1, "about:blank"
    invoke-virtual {v0, v1}, Landroid/webkit/WebView;->loadUrl(Ljava/lang/String;)V
    invoke-virtual {v0}, Landroid/webkit/WebView;->removeAllViews()V
    invoke-virtual {v0}, Landroid/webkit/WebView;->destroy()V
    :cond_x
    :try_end
    .catch Ljava/lang/Exception; {:try_start .. :try_end} :catch_all
    :catch_all
    invoke-super {p0}, Landroid/app/Activity;->onDestroy()V
    return-void
.end method
