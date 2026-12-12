"""Rebind the glass layer after the visible clock has laid out."""
from pathlib import Path
import sys

base = 'Lcom/miui/clock/allInOne/AllInOneBase;'
task = 'Lcom/miui/clock/allInOne/GauguinGlassRefresh;'
style = 'Lcom/miui/clock/module/ClockStyleInfo;'
src, = Path(sys.argv[1]).glob('smali*/com/miui/clock/allInOne/AllInOneBase.smali')
s = src.read_text()
anchor = '.method public final onWindowVisibilityChanged(I)V\n    .locals 0'
hook = f'''    invoke-super {{p0, p1}}, Lcom/miui/clock/MiuiBaseClock2;->onWindowVisibilityChanged(I)V'''
if task not in s:
    assert s.count(anchor)==s.count(hook)==1
    s = s.replace(anchor,anchor[:-1]+'1').replace(hook,hook+f'''
    if-nez p1, :skip_refresh
    new-instance v0, {task}
    invoke-direct {{v0, p0}}, {task}-><init>({base})V
    invoke-virtual {{p0, v0}}, Landroid/view/View;->postOnAnimation(Ljava/lang/Runnable;)V
    :skip_refresh''')
    src.write_text(s)
src.with_name('GauguinGlassRefresh.smali').write_text(f'''.class public final {task}
.super Ljava/lang/Object;
.implements Ljava/lang/Runnable;
.field private final clock:{base}

.method public constructor <init>({base})V
    .locals 0
    invoke-direct {{p0}}, Ljava/lang/Object;-><init>()V
    iput-object p1, p0, {task}->clock:{base}
    return-void
.end method

.method public run()V
    .locals 4
    iget-object v0, p0, {task}->clock:{base}
    invoke-virtual {{v0}}, Landroid/view/View;->isShown()Z
    move-result v1
    if-eqz v1, :end
    invoke-virtual {{v0}}, Landroid/view/View;->getWindowVisibility()I
    move-result v1
    if-nez v1, :end
    iget-boolean v1, v0, {base}->mEditMode:Z
    if-nez v1, :end
    invoke-virtual {{v0}}, {base}->getClockStyleInfo(){style}
    move-result-object v1
    if-eqz v1, :end
    iget-boolean v2, v1, {style}->isSuperSaveOpen:Z
    if-nez v2, :end
    invoke-virtual {{v1}}, {style}->getDisplayType()I
    move-result v2
    invoke-static {{v2}}, {style}->isAODType(I)Z
    move-result v2
    if-nez v2, :end
    iget v2, v1, {style}->clockEffect:I
    invoke-static {{v2}}, Lcom/miui/clock/utils/ClockEffectUtils;->isGlassType(I)Z
    move-result v2
    if-eqz v2, :end
    invoke-virtual {{v0}}, {base}->updateClockEffectsContainer()V
    iget v2, v1, {style}->glassColor:I
    if-nez v2, :secondary
    const/4 v2, -0x1
    :secondary
    iget v3, v1, {style}->secondaryGlassColor:I
    if-nez v3, :apply
    const/4 v3, -0x1
    :apply
    invoke-virtual {{v0, v2, v3}}, {base}->updateClockGlassColor(II)V
    invoke-virtual {{v0}}, Landroid/view/View;->invalidate()V
    :end
    return-void
.end method
''')
