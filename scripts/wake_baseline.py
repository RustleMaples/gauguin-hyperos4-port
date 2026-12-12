"""Capture three lockscreen wakes. Requires adb and pip install perfetto."""
from pathlib import Path
import subprocess, sys, time
from perfetto.trace_processor import TraceProcessor

serial, target=sys.argv[1:]
path=Path(target)
adb=['adb','-s',serial]
def shell(*cmd):
    return subprocess.check_output(adb+['shell',*cmd],text=True)
if path.exists() or 'mWakefulness=Asleep' not in shell('dumpsys','power'):
    raise SystemExit('Start asleep and specify a new trace file')
remote='/data/misc/perfetto-traces/gauguin-'+str(time.time_ns())
cfg=b'''buffers { size_kb: 8192 fill_policy: RING_BUFFER }
duration_ms: 21500
data_sources { config { name: "android.surfaceflinger.frametimeline" } }
data_sources { config { name: "linux.process_stats" process_stats_config { scan_all_processes_on_start: true } } }
'''
subprocess.run(adb+['shell','perfetto','--background-wait','--txt','-c','-','-o',remote],input=cfg,check=True)
try:
    shell('for i in 1 2 3; do input keyevent WAKEUP; sleep 3; input keyevent SLEEP; sleep 3; done')
    time.sleep(5)
    subprocess.run(adb+['pull',remote,str(path)],check=True)
finally:
    shell('rm','-f',remote)
with TraceProcessor(trace=str(path)) as tp:
    rows=list(tp.query("""SELECT process.name, jank_type, count(distinct surface_frame_token) AS frames
      FROM actual_frame_timeline_slice JOIN process USING(upid)
      WHERE process.name='com.android.systemui' AND dur>0
      GROUP BY 1,2 ORDER BY frames DESC"""))
    if not rows: raise SystemExit('No SystemUI frames')
    print(rows)
