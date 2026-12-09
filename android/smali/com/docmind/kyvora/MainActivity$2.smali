.class Lcom/docmind/kyvora/MainActivity$2;
.super Landroid/webkit/WebChromeClient;
.source "MainActivity.java"

.field final synthetic this$0:Lcom/docmind/kyvora/MainActivity;

.method constructor <init>(Lcom/docmind/kyvora/MainActivity;)V
    .locals 0
    iput-object p1, p0, Lcom/docmind/kyvora/MainActivity$2;->this$0:Lcom/docmind/kyvora/MainActivity;
    invoke-direct {p0}, Landroid/webkit/WebChromeClient;-><init>()V
    return-void
.end method

.method public onShowFileChooser(Landroid/webkit/WebView;Landroid/webkit/ValueCallback;Landroid/webkit/WebChromeClient$FileChooserParams;)Z
    .locals 4
    iget-object v0, p0, Lcom/docmind/kyvora/MainActivity$2;->this$0:Lcom/docmind/kyvora/MainActivity;
    invoke-static {v0, p2}, Lcom/docmind/kyvora/MainActivity;->access$002(Lcom/docmind/kyvora/MainActivity;Landroid/webkit/ValueCallback;)Landroid/webkit/ValueCallback;
    :try_start
    new-instance v1, Landroid/content/Intent;
    const-string v2, "android.intent.action.GET_CONTENT"
    invoke-direct {v1, v2}, Landroid/content/Intent;-><init>(Ljava/lang/String;)V
    const-string v2, "android.intent.category.OPENABLE"
    invoke-virtual {v1, v2}, Landroid/content/Intent;->addCategory(Ljava/lang/String;)Landroid/content/Intent;
    const-string v2, "image/*"
    invoke-virtual {v1, v2}, Landroid/content/Intent;->setType(Ljava/lang/String;)Landroid/content/Intent;
    const-string v2, "Foto\u011fraf se\u00e7"
    invoke-static {v1, v2}, Landroid/content/Intent;->createChooser(Landroid/content/Intent;Ljava/lang/CharSequence;)Landroid/content/Intent;
    move-result-object v1
    const/16 v2, 0x3e9
    invoke-virtual {v0, v1, v2}, Landroid/app/Activity;->startActivityForResult(Landroid/content/Intent;I)V
    :try_end
    .catch Ljava/lang/Exception; {:try_start .. :try_end} :catch_e
    const/4 v0, 0x1
    return v0
    :catch_e
    iget-object v0, p0, Lcom/docmind/kyvora/MainActivity$2;->this$0:Lcom/docmind/kyvora/MainActivity;
    const/4 v1, 0x0
    invoke-static {v0, v1}, Lcom/docmind/kyvora/MainActivity;->access$002(Lcom/docmind/kyvora/MainActivity;Landroid/webkit/ValueCallback;)Landroid/webkit/ValueCallback;
    const/4 v0, 0x0
    return v0
.end method
