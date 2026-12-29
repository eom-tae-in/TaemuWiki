#!/usr/bin/env python3
"""교착을 한 번 일으키고, 각 제품이 남긴 보고서를 보여 줘요.

  python3 tools/deadlock_report.py            (MySQL과 PostgreSQL 모두)
  python3 tools/deadlock_report.py --save     (results/deadlock_report.txt에 저장)

MySQL은 SHOW ENGINE INNODB STATUS의 '마지막 교착' 부분에서 줄의 바이트 덤프를 뺀 것이에요.
"""
import re, sys, threading, time, pathlib
from engines import MySQL, PG
LAB = pathlib.Path(__file__).resolve().parents[1]
RESET = "UPDATE bike SET bike_state='AVAILABLE', version_no=7"
def hold(b): return f"UPDATE bike SET bike_state='HELD' WHERE tenant_id='A' AND bike_id='{b}'"

def deadlock(E):
    a, b, m = E('dbbike'), E('dbbike'), E('dbbike')
    m.run(RESET)
    a.run('BEGIN'); a.run(hold('B17')); b.run('BEGIN'); b.run(hold('B18'))
    res = {}
    ta = threading.Thread(target=lambda: res.update(A=a.run(hold('B18')))); ta.start(); time.sleep(0.3)
    res['B'] = b.run(hold('B17')); 
    for c in (a, b):                      # 진 쪽은 이미 되돌려졌고, 이긴 쪽을 놓아줘요
        if c is b or not ta.is_alive(): c.run('ROLLBACK')
    ta.join(); a.run('ROLLBACK')
    err = [r['text'] for r in res.values() if r['kind'] == 'error']
    st = m.run('SHOW ENGINE INNODB STATUS')['rows'][0][2] if E is MySQL else ''
    m.run(RESET)
    head = f'{E.name} {m.version}'
    for c in (a, b, m): c.close()
    return head, err[0], st

out = []
head, err, st = deadlock(MySQL)
sec = st[st.index('LATEST DETECTED DEADLOCK'):st.index('\nTRANSACTIONS\n')]
keep = [L for L in sec.split('\n') if L.strip() and not re.match(r'^( \d+: len|Record lock, heap|-+$|MySQL thread id|mysql tables|LOCK WAIT)', L)]
out += [head, err, ''] + [re.sub(r' trx id \d+$', '', L)[:150] for L in keep[1:]] + ['']
head, err, _ = deadlock(PG)
out += [head, err]
text = '\n'.join(out) + '\n'
print(text)
if '--save' in sys.argv: (LAB / 'results' / 'deadlock_report.txt').write_text(text)
