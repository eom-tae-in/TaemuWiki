#!/usr/bin/env python3
"""격리 수준 4개 × 이상 현상 5개를 실제로 돌려서 표로 만들어요.

  python3 tools/isolation_matrix.py            (MySQL과 PostgreSQL 모두)
  python3 tools/isolation_matrix.py --save     (results/isolation_matrix.txt에 저장)

같은 대본(sessions/21-*.txt)을 격리 수준만 바꿔 다시 실행하고, 결과에서 현상이 나타났는지 판정해요.
이 표는 '이 대본에서 관찰한 것'이에요. '막힘'이 모든 경우를 보장한다는 증명은 아니에요.
"""
import sys, unicodedata, pathlib
from two_sessions import play, LAB

LEVELS = ['READ UNCOMMITTED', 'READ COMMITTED', 'REPEATABLE READ', 'SERIALIZABLE']

def reads(r, who, word):
    """who가 실행한, word가 들어간 문장의 결과들"""
    return [s['result'] for s in r['steps'] if s['s'] == who and word in s['sql']]

def how(r):
    """막혔다면 무엇 때문에 막혔는지"""
    t = ' '.join(s['result'] for s in r['steps'])
    if 'Deadlock' in t: return '막힘(교착 오류)'
    if '40001' in t: return '막힘(40001 오류)'
    if '잠금 대기 시작' in t: return '막힘(상대가 대기)'
    return '막힘'

CASES = [
    ('더티 리드',       '21-01', lambda r: 'HELD' in reads(r, 'B', 'SELECT')[0]),
    ('반복 불가능 읽기', '21-02', lambda r: len(set(reads(r, 'B', 'SELECT'))) > 1),
    ('팬텀',            '21-06', lambda r: len(set(reads(r, 'B', 'COUNT')[:2])) > 1),
    ('갱신 유실',       '21-07', lambda r: reads(r, 'A', 'SELECT')[-1] == '**7**' and '오류' not in how(r)),
    ('쓰기 편향',       '21-10', lambda r: reads(r, 'A', 'COUNT')[-1] == '**0**'),
]

def pad(s, n): return s + ' ' * (n - sum(2 if unicodedata.east_asian_width(c) in 'WF' else 1 for c in s))

def main():
    out = []
    for eng in ('mysql', 'pg'):
        W = [18, 12, 18, 19, 19, 19]
        rows = []
        for lv in LEVELS:
            cells = []
            for name, ident, seen in CASES:
                r = play(eng, ident, quiet=True, isolation=lv)
                cells.append('나타남' if seen(r) else how(r))
            rows.append([lv] + cells)
        out.append(r['engine'])
        for row in [['격리 수준'] + [c[0] for c in CASES]] + rows:
            out.append(' '.join(pad(c, w) for c, w in zip(row, W)).rstrip())
        out.append('')
    text = '\n'.join(out).rstrip() + '\n'
    print(text)
    if '--save' in sys.argv: (LAB / 'results' / 'isolation_matrix.txt').write_text(text)

if __name__ == '__main__': main()
