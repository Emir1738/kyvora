.class Lcom/docmind/kyvora/MainActivity$3;
.super Ljava/lang/Object;
.source "MainActivity.java"

# WebView ValueCallback<String> implementasyonu (geri tusu)
.implements Landroid/webkit/ValueCallback;

.field final synthetic this$0:Lcom/docmind/kyvora/MainActivity;

.method constructor <init>(Lcom/docmind/kyvora/MainActivity;)V
    .locals 0
    iput-object p1, p0, Lcom/docmind/kyvora/MainActivity$3;->this$0:Lcom/docmind/kyvora/MainActivity;
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

.method public onReceiveValue(Ljava/lang/String;)V
    .locals 2
    # "1" -> JS geri tusunu isledi (uygulamada kal)
    # aksi halde uygulamayi arka plana al
    if-eqz p1, :cond_exit
    const-string v0, "\"1\""
    invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-nez v0, :cond_ok
    const-string v0, "1"
    invoke-virtual {p1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :cond_exit
    :cond_ok
    return-void
    :cond_exit
    iget-object v0, p0, Lcom/docmind/kyvora/MainActivity$3;->this$0:Lcom/docmind/kyvora/MainActivity;
    const/4 v1, 0x1
    invoke-virtual {v0, v1}, Landroid/app/Activity;->moveTaskToBack(Z)Z
    return-void
.end method

.method public bridge synthetic onReceiveValue(Ljava/lang/Object;)V
    .locals 0
    check-cast p1, Ljava/lang/String;
    invoke-virtual {p0, p1}, Lcom/docmind/kyvora/MainActivity$3;->onReceiveValue(Ljava/lang/String;)V
    return-void
.end method
