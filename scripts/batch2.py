"""Run in a dedicated staging directory with apktool.jar (2.11.1)."""
import os, shutil, sys, subprocess, re, hashlib, zipfile, tempfile
from pathlib import Path
repo = Path(__file__).resolve().parents[1]
root = Path(sys.argv[1])
helper = 'Lcom/gauguin/advanced/GauguinNative;'
paths = {'framework':'system/system/framework/framework.jar',
         'miui-services':'system_ext/framework/miui-services.jar',
         'miui-framework':'system_ext/framework/miui-framework.jar',
         'Settings':'system_ext/priv-app/Settings/Settings.apk'}

def run(*args):
    subprocess.run(args, check=True)

def apk(*args):
    run('java','-Xmx1050m','-jar','apktool.jar',*args)

def patch(path, anchor, injection, after=False):
    src = path.read_text()
    if injection in src:
        return
    assert src.count(anchor)==1, (path,anchor)
    path.write_text(src.replace(anchor,anchor+injection if after else injection+anchor))

def rebuild(name):
    target = root/paths[name]
    src = Path(target.name)
    if not src.exists():
        shutil.copy2(target,src)
    tree = Path(name)
    if not (tree/'apktool.yml').exists():
        apk('d','-r','-o',tree,src)
    dex = 'classes.dex'
    sm = tree/'smali'
    if name=='framework':
        dest = sm/'com/gauguin/advanced'
        dest.mkdir(parents=True,exist_ok=True)
        shutil.copy(repo/'overlays/smali/com/gauguin/advanced/GauguinNative.smali',dest)
        patch(sm/'android/app/ActivityThread.smali', '    .line 8981\n    move-object/from16 v1, p0',
              '    move-object/from16 v0, p1\n    iget-object v0, v0, Landroid/app/ActivityThread$AppBindData;->appInfo:Landroid/content/pm/ApplicationInfo;\n    invoke-static {v0}, '+helper+'->onBindApplication(Landroid/content/pm/ApplicationInfo;)V\n\n')
    if name=='miui-services':
        patch(sm/'com/android/server/am/ProcessManagerService.smali',
              '    .line 262\n    const-class v0, Lcom/miui/app/PerfShielderServiceInternal;',
              '    :try_gauguin\n    iget-object v0, p0, Lcom/android/server/am/ProcessManagerService;->mContext:Landroid/content/Context;\n    invoke-static {v0}, Lcom/android/server/GauguinProfiles;->init(Landroid/content/Context;)V\n    :end_gauguin\n    .catch Ljava/lang/Throwable; {:try_gauguin .. :end_gauguin} :skip_gauguin\n    :skip_gauguin\n')
        p=sm/'com/android/server/am/PreloadAppControllerImpl.smali'
        patch(p,'    .line 155\n    .local v2, "config":Lmiui/process/LifecycleConfig;\n    sget-boolean v3, Lcom/android/server/am/PreloadAppControllerImpl;->ENABLE:Z',
              '\n    if-eqz v3, :gauguin_disabled\n    const-string/jumbo v3, "gauguin_ban_preload"\n    const/4 v4, 1\n    invoke-static {v3, v4}, '+helper+'->getSecureIntNoCtx(Ljava/lang/String;I)I\n    move-result v3\n    xor-int/lit8 v3, v3, 1\n    :gauguin_disabled\n',True)
    if name=='miui-framework':
        patch(sm/'miui/drm/ThemeReceiver.smali','    .line 46\n    const-string v0, "miui.intent.action.CHECK_TIME_UP"',
              '    const-string/jumbo v0, "gauguin_allow_third_party_theme"\n    const/4 v1, 1\n    invoke-static {p1, v0, v1}, '+helper+'->getSecureInt(Landroid/content/Context;Ljava/lang/String;I)I\n    move-result v0\n    if-ne v0, v1, :stock_theme\n    return-void\n    :stock_theme\n')
    if name=='Settings':
        sm=tree/'smali_classes3'
        patch(sm/'com/android/settings/device/MiuiVersionCard.smali',
              '    invoke-direct {p0}, Lcom/android/settings/device/MiuiVersionCard;->setLogoBlur()V',
              '\n    iget-object v0, p0, Lcom/android/settings/device/MiuiVersionCard;->mIconImageView:Landroid/widget/ImageView;\n    invoke-static {v0}, Lcom/android/settings/GauguinPage;->brand(Landroid/widget/ImageView;)V\n', after=True)
        patch(sm/'com/android/settings/personal/OtherPersonalSettings.smali',
              '    .line 98\n    invoke-virtual {p0}, Lcom/android/settings/SettingsPreferenceFragment;->hasRecommendLayout()Z',
              '    invoke-virtual {p0}, Landroidx/preference/PreferenceFragmentCompat;->getPreferenceScreen()Landroidx/preference/PreferenceScreen;\n    move-result-object v0\n    invoke-static {v0}, Lcom/android/settings/GauguinPage;->attach(Landroidx/preference/PreferenceScreen;)V\n')
    with tempfile.TemporaryDirectory(dir='.') as tmp:
        work=Path(tmp)
        shutil.copy(tree/'apktool.yml',work)
        (work/'smali').symlink_to(sm.resolve())
        apk('b',work,'-o',work/'scratch.apk')
        shutil.copy(work/'build/apk/classes.dex',name+'.dex')

if __name__=='__main__':
    for item in sys.argv[2:]:
        rebuild(item)
