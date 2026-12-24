"""명령 대본을 위에서 아래로 실행하면서, 친 명령과 나온 결과를 함께 보여줘요.   python3 cli/play.py cli/00-three.sh

대본은 보통의 셸 명령이에요. '\\'나 '|'로 끝나는 줄은 다음 줄과 한 명령이에요. '#:'으로 시작하는 줄은 보여 주지 않고 실행만 해요.
"""
import os, shlex, subprocess, sys
from pathlib import Path

LAB = Path(__file__).resolve().parent.parent
script, cmds = Path(sys.argv[1]).read_text(encoding='utf-8'), []
buffer = []
for line in script.splitlines():
    if line.startswith(('#!', '# #region', '# #endregion')) or (not line.strip() and not buffer): continue
    buffer.append(line)
    if line.rstrip().endswith(('\\', '|', '&&')): continue
    cmds.append('\n'.join(buffer)); buffer = []
out = ['set -o pipefail', f'cd {shlex.quote(str(LAB))}', '. single/env.sh', 'PATH=$PWD:$PATH']
for c in cmds:
    if c.startswith('#:'): out.append(c[2:]); continue
    if c.startswith('#'): out.append('printf "%s\\n" ' + shlex.quote(c)); continue
    shown = '$ ' + c.replace('\n', '\n  ')
    out += ['printf "%s\\n" ' + shlex.quote(shown), c]
sys.exit(subprocess.run(['bash', '-c', '\n'.join(out)], stderr=subprocess.STDOUT, env={**os.environ, 'PYTHONUTF8': '1'}).returncode)
