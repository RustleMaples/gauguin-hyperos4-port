.class Lcom/gauguin/advanced/GauguinWeather$1;
.super Ljava/lang/Object;
.source "GauguinWeather.java"

# interfaces
.implements Ljava/lang/Runnable;


# annotations
.annotation system Ldalvik/annotation/EnclosingMethod;
    value = Lcom/gauguin/advanced/GauguinWeather;->start(Landroid/content/Context;)V
.end annotation

.annotation system Ldalvik/annotation/InnerClass;
    accessFlags = 0x0
    name = null
.end annotation


# instance fields
.field final synthetic val$appFlag:I

.field final synthetic val$cityFlag:I

.field final synthetic val$hyperFlag:I


# direct methods
.method constructor <init>(III)V
    .locals 0
    .annotation system Ldalvik/annotation/Signature;
        value = {
            "()V"
        }
    .end annotation

    .line 34
    iput p1, p0, Lcom/gauguin/advanced/GauguinWeather$1;->val$hyperFlag:I

    iput p2, p0, Lcom/gauguin/advanced/GauguinWeather$1;->val$appFlag:I

    iput p3, p0, Lcom/gauguin/advanced/GauguinWeather$1;->val$cityFlag:I

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method


# virtual methods
.method public run()V
    .locals 3

    .line 37
    iget v0, p0, Lcom/gauguin/advanced/GauguinWeather$1;->val$hyperFlag:I

    iget v1, p0, Lcom/gauguin/advanced/GauguinWeather$1;->val$appFlag:I

    iget v2, p0, Lcom/gauguin/advanced/GauguinWeather$1;->val$cityFlag:I

    or-int/2addr v1, v2

    invoke-static {v0, v1}, Lcom/gauguin/advanced/GauguinWeather;->access$000(II)V

    .line 38
    return-void
.end method
