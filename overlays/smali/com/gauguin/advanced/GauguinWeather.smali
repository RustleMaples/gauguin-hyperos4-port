.class public final Lcom/gauguin/advanced/GauguinWeather;
.super Ljava/lang/Object;
.source "GauguinWeather.java"


# static fields
.field private static final CITY_LIMIT:I = 0x3ff

.field private static final LIB_PATH:Ljava/lang/String; = "/system_ext/lib64/libgauguin_weather.so"

.field private static final TAG:Ljava/lang/String; = "GauguinWeather"

.field private static final TARGET_APP:I = 0x2

.field private static final TARGET_HYPER:I = 0x1

.field private static final sStarted:Ljava/util/concurrent/atomic/AtomicBoolean;


# direct methods
.method static constructor <clinit>()V
    .locals 2

    .line 17
    new-instance v0, Ljava/util/concurrent/atomic/AtomicBoolean;

    const/4 v1, 0x0

    invoke-direct {v0, v1}, Ljava/util/concurrent/atomic/AtomicBoolean;-><init>(Z)V

    sput-object v0, Lcom/gauguin/advanced/GauguinWeather;->sStarted:Ljava/util/concurrent/atomic/AtomicBoolean;

    return-void
.end method

.method private constructor <init>()V
    .locals 0

    .line 19
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method

.method static synthetic access$000(II)V
    .locals 0

    .line 11
    invoke-static {p0, p1}, Lcom/gauguin/advanced/GauguinWeather;->runPatch(II)V

    return-void
.end method

.method private static parseZeroOffsetStart(Ljava/lang/String;)J
    .locals 7

    .line 112
    const/16 v0, 0x20

    invoke-virtual {p0, v0}, Ljava/lang/String;->indexOf(I)I

    move-result v1

    .line 113
    const-wide/16 v2, 0x0

    if-gtz v1, :cond_0

    return-wide v2

    .line 114
    :cond_0
    const/16 v4, 0x2d

    invoke-virtual {p0, v4}, Ljava/lang/String;->indexOf(I)I

    move-result v4

    .line 115
    if-lez v4, :cond_6

    if-lt v4, v1, :cond_1

    goto :goto_0

    .line 116
    :cond_1
    add-int/lit8 v1, v1, 0x1

    invoke-virtual {p0, v0, v1}, Ljava/lang/String;->indexOf(II)I

    move-result v5

    .line 117
    if-gt v5, v1, :cond_2

    return-wide v2

    .line 118
    :cond_2
    add-int/lit8 v5, v5, 0x1

    invoke-virtual {p0, v0, v5}, Ljava/lang/String;->indexOf(II)I

    move-result v0

    .line 119
    if-gt v0, v5, :cond_3

    return-wide v2

    .line 120
    :cond_3
    invoke-virtual {p0, v1}, Ljava/lang/String;->charAt(I)C

    move-result v1

    const/16 v6, 0x72

    if-eq v1, v6, :cond_4

    return-wide v2

    .line 122
    :cond_4
    :try_start_0
    invoke-virtual {p0, v5, v0}, Ljava/lang/String;->substring(II)Ljava/lang/String;

    move-result-object v0

    const/16 v1, 0x10

    invoke-static {v0, v1}, Ljava/lang/Long;->parseUnsignedLong(Ljava/lang/String;I)J

    move-result-wide v5

    .line 123
    cmp-long v0, v5, v2

    if-eqz v0, :cond_5

    return-wide v2

    .line 124
    :cond_5
    const/4 v0, 0x0

    invoke-virtual {p0, v0, v4}, Ljava/lang/String;->substring(II)Ljava/lang/String;

    move-result-object p0

    invoke-static {p0, v1}, Ljava/lang/Long;->parseUnsignedLong(Ljava/lang/String;I)J

    move-result-wide v0
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_0

    return-wide v0

    .line 125
    :catchall_0
    move-exception p0

    .line 126
    return-wide v2

    .line 115
    :cond_6
    :goto_0
    return-wide v2
.end method

.method private static runPatch(II)V
    .locals 17

    .line 46
    const-string v1, "GauguinWeather"

    :try_start_0
    const-string v0, "/system_ext/lib64/libgauguin_weather.so"

    invoke-static {v0}, Ljava/lang/System;->load(Ljava/lang/String;)V
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_1

    .line 50
    nop

    .line 52
    nop

    .line 54
    const/16 v2, 0x1000

    :try_start_1
    sget v0, Landroid/system/OsConstants;->_SC_PAGESIZE:I

    invoke-static {v0}, Landroid/system/Os;->sysconf(I)J

    move-result-wide v3
    :try_end_1
    .catchall {:try_start_1 .. :try_end_1} :catchall_0

    long-to-int v0, v3

    .line 55
    if-lt v0, v2, :cond_0

    .line 56
    move v2, v0

    goto :goto_0

    .line 58
    :catchall_0
    move-exception v0

    :cond_0
    :goto_0
    move v8, v2

    .line 60
    const/4 v0, 0x0

    const/4 v2, 0x1

    if-nez p0, :cond_1

    move v3, v2

    goto :goto_1

    :cond_1
    move v3, v0

    .line 61
    :goto_1
    if-nez p1, :cond_2

    move v4, v2

    goto :goto_2

    :cond_2
    move v4, v0

    .line 62
    :goto_2
    nop

    .line 63
    nop

    .line 65
    move v11, v0

    move v12, v11

    move v13, v12

    move v9, v3

    move v10, v4

    :goto_3
    const/16 v3, 0x1e

    if-ge v11, v3, :cond_7

    if-eqz v9, :cond_3

    if-nez v10, :cond_7

    .line 66
    :cond_3
    xor-int/lit8 v3, v9, 0x1

    xor-int/lit8 v4, v10, 0x1

    invoke-static {v3, v4}, Lcom/gauguin/advanced/GauguinWeather;->scanBases(ZZ)[J

    move-result-object v14

    .line 67
    const-wide/16 v15, 0x0

    if-nez v9, :cond_4

    aget-wide v3, v14, v0

    cmp-long v3, v3, v15

    if-eqz v3, :cond_4

    .line 68
    aget-wide v3, v14, v0

    const/4 v5, 0x1

    const/4 v7, 0x0

    move/from16 v6, p0

    invoke-static/range {v3 .. v8}, Lcom/gauguin/advanced/GauguinNative;->nativePatchWeather(JIIII)I

    move-result v3

    .line 69
    if-ltz v3, :cond_4

    .line 70
    nop

    .line 71
    move v9, v2

    move v12, v3

    .line 74
    :cond_4
    if-nez v10, :cond_5

    aget-wide v3, v14, v2

    cmp-long v3, v3, v15

    if-eqz v3, :cond_5

    .line 75
    aget-wide v3, v14, v2

    const/4 v5, 0x2

    const/16 v7, 0x3ff

    move/from16 v6, p1

    invoke-static/range {v3 .. v8}, Lcom/gauguin/advanced/GauguinNative;->nativePatchWeather(JIIII)I

    move-result v3

    .line 76
    if-ltz v3, :cond_5

    .line 77
    nop

    .line 78
    move v10, v2

    move v13, v3

    .line 81
    :cond_5
    if-eqz v9, :cond_6

    if-eqz v10, :cond_6

    .line 82
    goto :goto_4

    .line 85
    :cond_6
    const-wide/16 v3, 0x96

    :try_start_2
    invoke-static {v3, v4}, Ljava/lang/Thread;->sleep(J)V
    :try_end_2
    .catch Ljava/lang/InterruptedException; {:try_start_2 .. :try_end_2} :catch_0

    .line 88
    nop

    .line 65
    add-int/lit8 v11, v11, 0x1

    goto :goto_3

    .line 86
    :catch_0
    move-exception v0

    .line 87
    nop

    .line 90
    :cond_7
    :goto_4
    new-instance v0, Ljava/lang/StringBuilder;

    invoke-direct {v0}, Ljava/lang/StringBuilder;-><init>()V

    const-string v2, "patched hyper="

    invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v0

    invoke-virtual {v0, v12}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object v0

    const-string v2, " app="

    invoke-virtual {v0, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;

    move-result-object v0

    invoke-virtual {v0, v13}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;

    move-result-object v0

    invoke-virtual {v0}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;

    move-result-object v0

    invoke-static {v1, v0}, Landroid/util/Log;->i(Ljava/lang/String;Ljava/lang/String;)I

    .line 91
    return-void

    .line 47
    :catchall_1
    move-exception v0

    .line 48
    const-string v2, "load failed"

    invoke-static {v1, v2, v0}, Landroid/util/Log;->w(Ljava/lang/String;Ljava/lang/String;Ljava/lang/Throwable;)I

    .line 49
    return-void
.end method

.method private static scanBases(ZZ)[J
    .locals 9

    .line 94
    const/4 v0, 0x2

    new-array v0, v0, [J

    .line 95
    :try_start_0
    new-instance v1, Ljava/io/BufferedReader;

    new-instance v2, Ljava/io/FileReader;

    const-string v3, "/proc/self/maps"

    invoke-direct {v2, v3}, Ljava/io/FileReader;-><init>(Ljava/lang/String;)V

    invoke-direct {v1, v2}, Ljava/io/BufferedReader;-><init>(Ljava/io/Reader;)V
    :try_end_0
    .catchall {:try_start_0 .. :try_end_0} :catchall_2

    .line 97
    :cond_0
    :try_start_1
    invoke-virtual {v1}, Ljava/io/BufferedReader;->readLine()Ljava/lang/String;

    move-result-object v2

    if-eqz v2, :cond_4

    .line 98
    const/4 v3, 0x1

    const/4 v4, 0x0

    const-wide/16 v5, 0x0

    if-eqz p0, :cond_1

    aget-wide v7, v0, v4

    cmp-long v7, v7, v5

    if-nez v7, :cond_1

    const-string v7, "/libhyper_opengl.so"

    invoke-virtual {v2, v7}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z

    move-result v7

    if-eqz v7, :cond_1

    .line 99
    invoke-static {v2}, Lcom/gauguin/advanced/GauguinWeather;->parseZeroOffsetStart(Ljava/lang/String;)J

    move-result-wide v7

    aput-wide v7, v0, v4

    goto :goto_0

    .line 100
    :cond_1
    if-eqz p1, :cond_2

    aget-wide v7, v0, v3

    cmp-long v7, v7, v5

    if-nez v7, :cond_2

    const-string v7, "/libapp.so"

    invoke-virtual {v2, v7}, Ljava/lang/String;->endsWith(Ljava/lang/String;)Z

    move-result v7

    if-eqz v7, :cond_2

    .line 101
    invoke-static {v2}, Lcom/gauguin/advanced/GauguinWeather;->parseZeroOffsetStart(Ljava/lang/String;)J

    move-result-wide v7

    aput-wide v7, v0, v3

    .line 103
    :cond_2
    :goto_0
    if-eqz p0, :cond_3

    aget-wide v7, v0, v4

    cmp-long v2, v7, v5

    if-eqz v2, :cond_0

    :cond_3
    if-eqz p1, :cond_4

    aget-wide v2, v0, v3
    :try_end_1
    .catchall {:try_start_1 .. :try_end_1} :catchall_0

    cmp-long v2, v2, v5

    if-eqz v2, :cond_0

    .line 104
    nop

    .line 107
    :cond_4
    :try_start_2
    invoke-virtual {v1}, Ljava/io/BufferedReader;->close()V
    :try_end_2
    .catchall {:try_start_2 .. :try_end_2} :catchall_2

    goto :goto_2

    .line 95
    :catchall_0
    move-exception p0

    :try_start_3
    invoke-virtual {v1}, Ljava/io/BufferedReader;->close()V
    :try_end_3
    .catchall {:try_start_3 .. :try_end_3} :catchall_1

    goto :goto_1

    :catchall_1
    move-exception p1

    :try_start_4
    invoke-virtual {p0, p1}, Ljava/lang/Throwable;->addSuppressed(Ljava/lang/Throwable;)V

    :goto_1
    throw p0
    :try_end_4
    .catchall {:try_start_4 .. :try_end_4} :catchall_2

    .line 107
    :catchall_2
    move-exception p0

    .line 108
    :goto_2
    return-object v0
.end method

.method public static start(Landroid/content/Context;)V
    .locals 5

    .line 22
    if-nez p0, :cond_0

    .line 23
    return-void

    .line 25
    :cond_0
    const-string v0, "gauguin_weather_hyper"

    const/4 v1, 0x1

    invoke-static {p0, v0, v1}, Lcom/gauguin/advanced/GauguinNative;->getSecureInt(Landroid/content/Context;Ljava/lang/String;I)I

    move-result v0

    const/4 v2, 0x0

    if-eqz v0, :cond_1

    move v0, v1

    goto :goto_0

    :cond_1
    move v0, v2

    .line 26
    :goto_0
    const-string v3, "gauguin_weather_app"

    invoke-static {p0, v3, v1}, Lcom/gauguin/advanced/GauguinNative;->getSecureInt(Landroid/content/Context;Ljava/lang/String;I)I

    move-result v3

    if-eqz v3, :cond_2

    const/4 v3, 0x2

    goto :goto_1

    :cond_2
    move v3, v2

    .line 27
    :goto_1
    const-string v4, "gauguin_weather_city"

    invoke-static {p0, v4, v1}, Lcom/gauguin/advanced/GauguinNative;->getSecureInt(Landroid/content/Context;Ljava/lang/String;I)I

    move-result p0

    if-eqz p0, :cond_3

    const/4 p0, 0x4

    goto :goto_2

    :cond_3
    move p0, v2

    .line 28
    :goto_2
    or-int v4, v0, v3

    or-int/2addr v4, p0

    if-nez v4, :cond_4

    .line 29
    return-void

    .line 31
    :cond_4
    sget-object v4, Lcom/gauguin/advanced/GauguinWeather;->sStarted:Ljava/util/concurrent/atomic/AtomicBoolean;

    invoke-virtual {v4, v2, v1}, Ljava/util/concurrent/atomic/AtomicBoolean;->compareAndSet(ZZ)Z

    move-result v2

    if-nez v2, :cond_5

    .line 32
    return-void

    .line 34
    :cond_5
    new-instance v2, Ljava/lang/Thread;

    new-instance v4, Lcom/gauguin/advanced/GauguinWeather$1;

    invoke-direct {v4, v0, v3, p0}, Lcom/gauguin/advanced/GauguinWeather$1;-><init>(III)V

    const-string p0, "GauguinWeather"

    invoke-direct {v2, v4, p0}, Ljava/lang/Thread;-><init>(Ljava/lang/Runnable;Ljava/lang/String;)V

    .line 40
    invoke-virtual {v2, v1}, Ljava/lang/Thread;->setDaemon(Z)V

    .line 41
    invoke-virtual {v2}, Ljava/lang/Thread;->start()V

    .line 42
    return-void
.end method
