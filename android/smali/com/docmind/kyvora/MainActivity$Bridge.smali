.class Lcom/docmind/kyvora/MainActivity$Bridge;
.super Ljava/lang/Object;
.source "MainActivity.java"

.field final synthetic this$0:Lcom/docmind/kyvora/MainActivity;

.method constructor <init>(Lcom/docmind/kyvora/MainActivity;)V
    .locals 0
    iput-object p1, p0, Lcom/docmind/kyvora/MainActivity$Bridge;->this$0:Lcom/docmind/kyvora/MainActivity;
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

.method public vibrate(I)V
    .locals 4
    .annotation runtime Landroid/webkit/JavascriptInterface;
    .end annotation
    :try_start
    iget-object v0, p0, Lcom/docmind/kyvora/MainActivity$Bridge;->this$0:Lcom/docmind/kyvora/MainActivity;
    const-string v1, "vibrator"
    invoke-virtual {v0, v1}, Landroid/app/Activity;->getSystemService(Ljava/lang/String;)Ljava/lang/Object;
    move-result-object v0
    check-cast v0, Landroid/os/Vibrator;
    if-nez v0, :cond_ok
    return-void
    :cond_ok
    if-gez p1, :cond_pos
    const/4 p1, 0x1
    :cond_pos
    invoke-virtual {v0, p1}, Landroid/os/Vibrator;->vibrate(I)V
    :try_end
    .catch Ljava/lang/Exception; {:try_start .. :try_end} :catch_e
    :catch_e
    return-void
.end method

.method public platform()Ljava/lang/String;
    .locals 1
    .annotation runtime Landroid/webkit/JavascriptInterface;
    .end annotation
    const-string v0, "android"
    return-object v0
.end method
