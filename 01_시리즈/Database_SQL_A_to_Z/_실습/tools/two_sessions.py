#!/usr/bin/env python3
"""두 세션 실습 실행기

sessions/<번호>.txt 대본을 읽어서, 서로 다른 연결 A와 B(필요하면 C)로 한 줄씩 순서대로 실행해요.
어떤 문장이 잠금을 기다리면 정해진 시간만큼 자는 대신, DB의 잠금 정보에 물어서 '대기 중'임을 확인하고 다음 줄로 넘어가요.

  pip install pymysql "psycopg[binary]" cryptography
  python3 tools/two_sessions.py mysql 21-02
  python3 tools/two_sessions.py pg    21-02 --save     (results/에 저장, 교재 집필용)

대본 형식
  [db] dblab | dbbike | dbperf          (없으면 dblab)
  [engine] mysql | pg                   (없으면 둘 다)
  [isolation] READ COMMITTED            (없으면 제품 기본값)
  [setup] 아래 줄은 시작 전에 실행. 'mysql:' 'pg:'로 시작하면 그 제품에서만
  [steps] 아래 줄은 'A> SQL' 또는 'B> SQL'
  [cleanup] 끝난 뒤 실행
"""
import sys, re, json, time, threading, queue, pathlib
from engines import MySQL, PG
LAB = pathlib.Path(__file__).resolve().parents[1]

def connect(eng, db):
    return (MySQL if eng == 'mysql' else PG)(db)

class Session:
    def __init__(s, name, eng, db):
        s.name, s.con, s.q, s.done = name, connect(eng, db), queue.Queue(), queue.Queue()
        s.busy = None
        threading.Thread(target=s.loop, daemon=True).start()
    def loop(s):
        while True:
            q = s.q.get()
            if q is None: return
            s.done.put(s.con.run(q))
    def start(s, sql, i): s.busy = (sql, i); s.q.put(sql)

def blocked(eng, mon, pid):
    if eng == 'mysql':
        # innodb_trx를 아주 짧은 간격으로 계속 물으면 옛 답이 그대로 오는 것을 봐서(8.4.13), 0.1초 남짓 쉬고 물어요.
        time.sleep(0.11)
        r = mon.run(f"SELECT COUNT(*) FROM information_schema.innodb_trx WHERE trx_state = 'LOCK WAIT' AND trx_mysql_thread_id = {pid}")
        r2 = mon.run(f"SELECT COUNT(*) FROM performance_schema.threads WHERE PROCESSLIST_ID={pid} AND PROCESSLIST_STATE LIKE 'Waiting for%lock'")
        return int(r['rows'][0][0]) + int(r2['rows'][0][0]) > 0
    r = mon.run(f'SELECT cardinality(pg_blocking_pids({pid}))')
    return int(r['rows'][0][0]) > 0

def eng_ok(t): return t == '0 rows affected'

def brief(r):
    w = ''.join(f'<br>{x}' for x in r.get('warnings', []))
    if r['kind'] == 'error':
        t = r['text'].split('\n'); st = re.search(r'\(SQLSTATE (\w+)\)', r['text'])
        return '**오류**: ' + t[0] + (f' (SQLSTATE {st[1]})' if st else '')
    if r['kind'] == 'ok':
        t = r['text'].replace('Query OK, ', '')
        m = re.search(r' \(Rows matched: (\d+)  Changed: (\d+).*\)$', t)
        if m: t = t[:m.start()] + (f' (matched {m[1]}, changed {m[2]})' if m[1] != m[2] else '')
        elif eng_ok(t): t = '성공'
        return t + w
    if not r['rows']: return '0행' + w
    rows = ['NULL' if False else ', '.join('NULL' if v is None else v for v in row) for row in r['rows']]
    head = ', '.join(r['cols'])
    if len(r['cols']) == 1 and len(rows) == 1: return f'**{rows[0]}**' + w
    return f'({head})<br>' + '<br>'.join(rows) + w

def parse(ident):
    d = dict(db='dblab', engine=None, isolation=None, setup=[], steps=[], cleanup=[], title='')
    sec = None
    for L in (LAB / 'sessions' / f'{ident}.txt').read_text().split('\n'):
        if L.startswith('#'): d['title'] = d['title'] or L[1:].strip(); continue
        if not L.strip(): continue
        m = re.match(r'^\[(\w+)\]\s*(.*)$', L)
        if m:
            sec = m[1]
            if m[2]: d[sec] = m[2] if sec not in ('setup', 'steps', 'cleanup') else [m[2]]
            continue
        d[sec].append(L.strip())
    return d

def play(eng, ident, quiet=False, isolation=None):
    d = parse(ident)
    if isolation: d['isolation'] = isolation
    if d['engine'] and d['engine'] != eng: sys.exit(f'{ident}은 {d["engine"]} 전용이에요')
    mon = connect(eng, d['db'])
    def side(lines):
        for q in lines:
            m = re.match(r'^(mysql|pg):\s*(.*)$', q)
            if m:
                if m[1] != eng: continue
                q = m[2]
            r = mon.run(q.rstrip(';'))
            if r['kind'] == 'error': sys.exit(f'준비 실패: {q}\n{r["text"]}')
    side(d['setup'])
    S, out = {}, []
    iso = d['isolation']
    def sess(n):
        if n not in S:
            S[n] = Session(n, eng, d['db'])
            if iso:
                q = f'SET SESSION TRANSACTION ISOLATION LEVEL {iso}' if eng == 'mysql' else f'SET SESSION CHARACTERISTICS AS TRANSACTION ISOLATION LEVEL {iso}'
                S[n].start(q, 0); S[n].done.get(); S[n].busy = None
        return S[n]
    def log(n, sql, res):
        out.append(dict(s=n, sql=sql, result=res))
        if not quiet: print(f'{len(out):>3}  [{n}] {sql or "(앞에서 기다리던 문장)"}\n       → {res.replace("<br>", chr(10) + "         ")}')
    def settle(fresh=None, limit=60):
        """막 시작한 문장이 끝나거나 대기 상태가 될 때까지, 그리고 풀려난 문장이 끝날 때까지 기다려요"""
        t0 = time.time()
        while True:
            moved = False
            for n, s in S.items():
                if not s.busy: continue
                try: r = s.done.get(timeout=0.01)
                except queue.Empty: continue
                sql, i = s.busy; s.busy = None; moved = True
                log(n, sql if n == fresh else '', brief(r) if n == fresh else '대기 끝: ' + brief(r))
                if n == fresh: fresh = None
            wait = [s for s in S.values() if s.busy]
            if not moved:
                if not wait: return
                if all(blocked(eng, mon, s.con.pid) for s in wait):
                    time.sleep(0.05)
                    if all(blocked(eng, mon, s.con.pid) and s.done.empty() for s in wait):
                        if fresh: log(fresh, S[fresh].busy[0], '⏳ 잠금 대기 시작')
                        return
            if time.time() - t0 > limit: sys.exit('60초 안에 정리되지 않았어요')
    for L in d['steps']:
        m = re.match(r'^(\w)> (?:(mysql|pg): )?(.*)$', L)
        if m[2] and m[2] != eng: continue
        n, q = m[1], m[3].rstrip(';')
        if q == '(대기가 끝날 때까지 기다림)':
            t0 = time.time()
            while sess(n).busy and time.time() - t0 < 60:
                try: r = S[n].done.get(timeout=0.2); S[n].busy = None; log(n, '', '대기 끝: ' + brief(r))
                except queue.Empty: pass
            continue
        s = sess(n)
        if s.busy: sys.exit(f'{n}은 아직 앞 문장을 기다리는 중이에요: {L}')
        s.start(q, len(out)); settle(n)
    iso_now = mon.run('SELECT @@transaction_isolation')['rows'][0][0].replace('-', ' ') if eng == 'mysql' else mon.run('SHOW default_transaction_isolation')['rows'][0][0].upper()
    for s in S.values():
        if s.busy: sys.exit(f'{s.name}이 끝나지 않았어요')
        s.con.close()
    side(d['cleanup'])
    v = mon.version
    res = dict(id=ident, title=d['title'], engine=f'{"MySQL" if eng == "mysql" else "PostgreSQL"} {v}',
               isolation=(iso or iso_now) + ('' if iso else ' (기본값)'), sessions=sorted(S), steps=out)
    mon.close()
    return res

if __name__ == '__main__':
    a = [x for x in sys.argv[1:] if not x.startswith('--')]
    if len(a) != 2: print(__doc__); sys.exit()
    r = play(a[0], a[1])
    if '--save' in sys.argv:
        (LAB / 'results' / f'session_{a[1]}.{a[0]}.json').write_text(json.dumps(r, ensure_ascii=False, indent=1))
