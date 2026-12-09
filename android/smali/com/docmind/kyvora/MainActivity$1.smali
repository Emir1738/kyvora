.class Lcom/docmind/kyvora/MainActivity$1;
.super Landroid/webkit/WebViewClient;
.source "MainActivity.java"

.field final synthetic this$0:Lcom/docmind/kyvora/MainActivity;

.method constructor <init>(Lcom/docmind/kyvora/MainActivity;)V
    .locals 0
    iput-object p1, p0, Lcom/docmind/kyvora/MainActivity$1;->this$0:Lcom/docmind/kyvora/MainActivity;
    invoke-direct {p0}, Landroid/webkit/WebViewClient;-><init>()V
    return-void
.end method

.method public shouldInterceptRequest(Landroid/webkit/WebView;Landroid/webkit/WebResourceRequest;)Landroid/webkit/WebResourceResponse;
    .locals 6
    :try_start
    invoke-interface {p2}, Landroid/webkit/WebResourceRequest;->getUrl()Landroid/net/Uri;
    move-result-object v0
    invoke-virtual {v0}, Landroid/net/Uri;->toString()Ljava/lang/String;
    move-result-object v0
    const-string v1, "https://appassets.kyvora/"
    invoke-virtual {v0, v1}, Ljava/lang/String;->startsWith(Ljava/lang/String;)Z
    move-result v2
    if-eqz v2, :cond_null

    const-string v3, "www/index.html"
    invoke-virtual {v0, v1}, Ljava/lang/String;->substring(I)Ljava/lang/String;
    move-result-object v4
    invoke-virtual {v4}, Ljava/lang/String;->length()I
    move-result v5
    if-lez v5, :cond_open
    new-instance v1, Ljava/lang/StringBuilder;
    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V
    const-string v3, "www/"
    invoke-virtual {v1, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1, v4}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v3
    :cond_open
    iget-object v1, p0, Lcom/docmind/kyvora/MainActivity$1;->this$0:Lcom/docmind/kyvora/MainActivity;
    invoke-static {v1}, Lcom/docmind/kyvora/MainActivity;->access$100(Lcom/docmind/kyvora/MainActivity;)Landroid/content/res/AssetManager;
    move-result-object v1
    invoke-virtual {v1, v3}, Landroid/content/res/AssetManager;->open(Ljava/lang/String;)Ljava/io/InputStream;
    move-result-object v1

    new-instance v2, Landroid/webkit/WebResourceResponse;
    const-string v3, "text/html"
    const-string v4, "utf-8"
    invoke-direct {v2, v3, v4, v1}, Landroid/webkit/WebResourceResponse;-><init>(Ljava/lang/String;Ljava/lang/String;Ljava/io/InputStream;)V
    const-string v3, "Cache-Control"
    const-string v4, "no-store"
    invoke-virtual {v2, v3, v4}, Landroid/webkit/WebResourceResponse;->setResponseHeader(Ljava/lang/String;Ljava/lang/String;)V
    :try_end
    .catch Ljava/lang/Exception; {:try_start .. :try_end} :catch_e
    return-object v2
    :catch_e
    :cond_null
    const/4 v0, 0x0
    return-object v0
.end method

.method public shouldOverrideUrlLoading(Landroid/webkit/WebView;Landroid/webkit/WebResourceRequest;)Z
    .locals 4
    invoke-interface {p2}, Landroid/webkit/WebResourceRequest;->getUrl()Landroid/net/Uri;
    move-result-object v0
    invoke-virtual {v0}, Landroid/net/Uri;->getScheme()Ljava/lang/String;
    move-result-object v1
    if-nez v1, :cond_1
    const-string v1, ""
    :cond_1
    const-string v2, "http"
    invoke-virtual {v1, v2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-nez v2, :cond_local
    const-string v2, "https"
    invoke-virtual {v1, v2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-nez v2, :cond_local
    const-string v2, "file"
    invoke-virtual {v1, v2}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v2
    if-eqz v2, :cond_ext
    :cond_local
    const/4 v0, 0x0
    return v0
    :cond_ext
    :try_start
    new-instance v2, Landroid/content/Intent;
    const-string v3, "android.intent.action.VIEW"
    invoke-direct {v2, v3, v0}, Landroid/content/Intent;-><init>(Ljava/lang/String;Landroid/net/Uri;)V
    iget-object v3, p0, Lcom/docmind/kyvora/MainActivity$1;->this$0:Lcom/docmind/kyvora/MainActivity;
    invoke-virtual {v3, v2}, Landroid/app/Activity;->startActivity(Landroid/content/Intent;)V
    :try_end
    .catch Ljava/lang/Exception; {:try_start .. :try_end} :catch_e
    :catch_e
    const/4 v0, 0x1
    return v0
.end method
