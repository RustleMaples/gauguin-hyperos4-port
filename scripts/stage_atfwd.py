"""Android 17 compatibility for the gauguin ATFWD worker."""
from pathlib import Path
import sys
p = Path(sys.argv[1]) / 'etc/seccomp_policy/atfwd@2.0.policy'
lines = p.read_text().splitlines()
if not any(line.startswith('gettid:') for line in lines):
    with p.open('a', newline='\n') as f:
        f.write('\ngettid: 1\n')
if p.read_text().splitlines().count('gettid: 1') != 1:
    raise ValueError('Unexpected gettid policy')

