.class public final Lcom/gauguin/advanced/GauguinNative;
.super Ljava/lang/Object;


# Native helper injected into system/framework/framework.jar by
# scripts/patch_framework_native.py. Lives on the boot classpath so both system_server
# (services.jar / miui-services.jar) and app processes can call it.
#
# All entry points are defensive: they never throw into framework code paths.

.method public constructor <init>()V
    .locals 0

    invoke-direct {p0}, Ljava/lang/Object;-><init>()V

    return-void
.end method


# int getSecureInt(Context ctx, String key, int def)
.method public static getSecureInt(Landroid/content/Context;Ljava/lang/String;I)I
    .locals 2

    if-eqz p0, :null_ctx

    :try_start_0
    invoke-virtual {p0}, Landroid/content/Context;->getContentResolver()Landroid/content/ContentResolver;

    move-result-object v0

    invoke-static {v0, p1, p2}, Landroid/provider/Settings$Secure;->getInt(Landroid/content/ContentResolver;Ljava/lang/String;I)I

    move-result p2
    :try_end_0
    .catch Ljava/lang/Throwable; {:try_start_0 .. :try_end_0} :catch_0

    :null_ctx
    return p2

    :catch_0
    move-exception v0

    return p2
.end method


# int getSecureIntNoCtx(String key, int def) - resolves the system Context lazily.
.method public static getSecureIntNoCtx(Ljava/lang/String;I)I
    .locals 2

    :try_start_0
    invoke-static {}, Landroid/app/ActivityThread;->currentActivityThread()Landroid/app/ActivityThread;

    move-result-object v0

    invoke-virtual {v0}, Landroid/app/ActivityThread;->getSystemContext()Landroid/app/ContextImpl;

    move-result-object v0

    invoke-static {v0, p0, p1}, Lcom/gauguin/advanced/GauguinNative;->getSecureInt(Landroid/content/Context;Ljava/lang/String;I)I

    move-result p1
    :try_end_0
    .catch Ljava/lang/Throwable; {:try_start_0 .. :try_end_0} :catch_0

    return p1

    :catch_0
    move-exception v0

    return p1
.end method


.method public static native nativePatchWeather(JIIII)I
.end method


# void onBindApplication(ApplicationInfo info)
# Called from ActivityThread.handleBindApplication for every app process start.
.method public static onBindApplication(Landroid/content/pm/ApplicationInfo;)V
    .locals 4

    if-eqz p0, :done

    iget-object v0, p0, Landroid/content/pm/ApplicationInfo;->packageName:Ljava/lang/String;

    const-string v1, "com.ss.android.ugc.aweme"

    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result v1

    if-eqz v1, :check_weather

    invoke-static {}, Landroid/app/ActivityThread;->currentActivityThread()Landroid/app/ActivityThread;

    move-result-object v0

    invoke-virtual {v0}, Landroid/app/ActivityThread;->getSystemContext()Landroid/app/ContextImpl;

    move-result-object v0

    const-string v1, "gauguin_douyin_lowend_spoof"

    const/4 v2, 0x1

    invoke-static {v0, v1, v2}, Lcom/gauguin/advanced/GauguinNative;->getSecureInt(Landroid/content/Context;Ljava/lang/String;I)I

    move-result v0

    if-ne v0, v2, :done

    invoke-static {}, Lcom/gauguin/advanced/GauguinNative;->spoofBuild()V

    goto :done

    :check_weather
    const-string v1, "com.miui.weather2"

    invoke-virtual {v1, v0}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z

    move-result v1

    if-eqz v1, :done

    :try_start_weather
    invoke-static {}, Landroid/app/ActivityThread;->currentActivityThread()Landroid/app/ActivityThread;

    move-result-object v0

    invoke-virtual {v0}, Landroid/app/ActivityThread;->getSystemContext()Landroid/app/ContextImpl;

    move-result-object v0

    invoke-static {v0}, Lcom/gauguin/advanced/GauguinWeather;->start(Landroid/content/Context;)V
    :try_end_weather
    .catch Ljava/lang/Throwable; {:try_start_weather .. :try_end_weather} :done

    :done
    return-void
.end method


# void spoofBuild() - rewrite android.os.Build constants for the current (aweme) process only.
.method public static spoofBuild()V
    .locals 2

    const-string v0, "BRAND"

    const-string v1, "OPPO"

    invoke-static {v0, v1}, Lcom/gauguin/advanced/GauguinNative;->setBuildField(Ljava/lang/String;Ljava/lang/String;)V

    const-string v0, "MANUFACTURER"

    const-string v1, "OPPO"

    invoke-static {v0, v1}, Lcom/gauguin/advanced/GauguinNative;->setBuildField(Ljava/lang/String;Ljava/lang/String;)V

    const-string v0, "MODEL"

    const-string v1, "PBAM00"

    invoke-static {v0, v1}, Lcom/gauguin/advanced/GauguinNative;->setBuildField(Ljava/lang/String;Ljava/lang/String;)V

    const-string v0, "DEVICE"

    const-string v1, "PBAM00"

    invoke-static {v0, v1}, Lcom/gauguin/advanced/GauguinNative;->setBuildField(Ljava/lang/String;Ljava/lang/String;)V

    const-string v0, "PRODUCT"

    const-string v1, "PBAM00"

    invoke-static {v0, v1}, Lcom/gauguin/advanced/GauguinNative;->setBuildField(Ljava/lang/String;Ljava/lang/String;)V

    return-void
.end method


.method private static setBuildField(Ljava/lang/String;Ljava/lang/String;)V
    .locals 3

    :try_start_0
    const-class v0, Landroid/os/Build;

    invoke-virtual {v0, p0}, Ljava/lang/Class;->getDeclaredField(Ljava/lang/String;)Ljava/lang/reflect/Field;

    move-result-object v0

    const/4 v1, 0x1

    invoke-virtual {v0, v1}, Ljava/lang/reflect/Field;->setAccessible(Z)V

    const/4 v1, 0x0

    invoke-virtual {v0, v1, p1}, Ljava/lang/reflect/Field;->set(Ljava/lang/Object;Ljava/lang/Object;)V
    :try_end_0
    .catch Ljava/lang/Throwable; {:try_start_0 .. :try_end_0} :catch_0

    :catch_0
    return-void
.end method
