#!/usr/bin/env python3
"""KF_버전별_설정표의 기본값을 배포본에서 뽑은 값으로 채우고, 이미 있는 표를 확인해요.

  python3 settings.py rows producer < 이름|뜻|장 목록     표의 줄을 만들어요
  python3 settings.py check                               노트의 표와 기록을 견줘요
기록: _실습/기록/first/Defaults-3.8.1.txt, Defaults-4.2.2.txt (record.sh 13)
"""
import re, sys
from pathlib import Path
ROOT = Path(__file__).resolve().parents[2]; BOX = ROOT / '_실습/기록/first'
def load(v): return {tuple(l.split('\t')[:2]): l.split('\t')[2] for l in (BOX / f'Defaults-{v}.txt').read_text(encoding='utf-8').splitlines() if l.count('\t') == 2}
OLD, NEW = load('3.8.1'), load('4.2.2')
MS = [(86_400_000, '일'), (3_600_000, '시간'), (60_000, '분'), (1000, '초')]
def human(name, v):
    if v is None: return '없는 설정'
    if re.fullmatch(r'\[.*\]', v): v = v[1:-1] or '빈 값'                    # 여럿을 적는 설정
    v = re.sub(r'(\w)Assignor\b', r'\1', v)
    if v.startswith('org.apache.'): v = v.rsplit('.', 1)[1]
    if v == '9223372036854775807' or (v == '2147483647' and name != 'retries'): return '한도 없음'
    if v == '2147483647': return '거의 끝없이'
    if not re.fullmatch(r'-?\d+', v) or int(v) < 1: return f'`{v}`' if v not in ('없음', '빈 값', '(꼭 적어야 함)') else v.strip('()')
    n = int(v)
    if name.endswith('.ms') and n >= 1000:
        for size, unit in MS:
            if n % size == 0: return f'{n // size}{unit}'
    if name.endswith('minutes') and n % 1440 == 0: return f'{n // 1440}일'
    if re.search(r'bytes|memory|size$', name) and n >= 1024:
        for size, unit in [(1 << 30, 'GB'), (1 << 20, 'MB'), (1 << 10, 'KB')]:
            if n >= size: return f'{n // size}{unit}' if n % size == 0 else f'{n / size:.0f}{unit}쯤'
    return f'{n:,}' + ('ms' if name.endswith('.ms') else '')
def cells(kind, name):
    a, b = human(name, OLD.get((kind, name))), human(name, NEW.get((kind, name)))
    return (a, b if a == b else f'**{b}**')
if __name__ == '__main__':
    if sys.argv[1] == 'rows':
        for line in sys.stdin:
            if not line.strip(): continue
            name, meaning, ch = line.rstrip('\n').split('|'); a, b = cells(sys.argv[2], name)
            assert a != '없는 설정' or b != '**없는 설정**', name
            print(f'| `{name}`<br/>{meaning} | {a} | {b} | {ch} |')
    else:
        note = (ROOT / 'KF_버전별_설정표.md').read_text(encoding='utf-8'); kind, n, bad = None, 0, 0
        for line in note.splitlines():
            if m := re.search(r'<!-- 기본값: (\w+) -->', line): kind = m[1]
            m = re.match(r'\| `([\w.-]+)`<br/>.*? \| (.*?) \| (.*?) \|', line)
            if kind and m:
                n += 1
                if (m[2], m[3]) != cells(kind, m[1]): bad += 1; print('다름', kind, m[1], (m[2], m[3]), cells(kind, m[1]))
            if line.startswith('## '): kind = None
        print(f'기본값 {n}줄 확인, 다른 것 {bad}줄'); sys.exit(bad > 0)
