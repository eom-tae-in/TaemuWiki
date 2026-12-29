#!/usr/bin/env python3
"""24장 실습: 새 열을 채우는 두 가지 방법

  python3 tools/backfill.py mysql compare [--save]   한 번에 채우기와 나눠 채우기를 비교해요
  python3 tools/backfill.py pg    resume  [--save]   도중에 멈췄다가 이어서 해요

성능 DB(dbperf)에 rental을 복사한 rental_mig를 만들어 쓰고, 끝나면 지워요.
채우는 동안 다른 연결(손님)이 계속 한 줄씩 바꾸면서, 가장 오래 기다린 시간을 재요.
"""
import sys, time, threading, random, pathlib
from engines import MySQL, PG
LAB = pathlib.Path(__file__).resolve().parents[1]
SIZE = 2000
FILL = "SET fee_amount = fee_krw, currency_code = 'KRW'"
TODO = "fee_krw IS NOT NULL AND fee_amount IS NULL"

def must(con, q):
    r = con.run(q)
    if r['kind'] == 'error': sys.exit(q + '\n' + r['text'])
    return r

def prepare(con, E):
    must(con, 'DROP TABLE IF EXISTS rental_mig'); must(con, 'DROP TABLE IF EXISTS migration_progress')
    must(con, 'CREATE TABLE rental_mig LIKE rental' if E is MySQL else 'CREATE TABLE rental_mig (LIKE rental INCLUDING ALL)')
    must(con, 'INSERT INTO rental_mig SELECT * FROM rental')
    must(con, 'ALTER TABLE rental_mig ADD COLUMN fee_amount BIGINT, ADD COLUMN currency_code CHAR(3)')
    must(con, """CREATE TABLE migration_progress (job_name VARCHAR(40) PRIMARY KEY, tenant_id VARCHAR(8) NOT NULL,
                 last_rental_id VARCHAR(24) NOT NULL, batches INTEGER NOT NULL)""")
    must(con, 'ANALYZE TABLE rental_mig' if E is MySQL else 'ANALYZE rental_mig')

class Guest(threading.Thread):
    """채우는 동안에도 계속 일하는 손님. 대여 한 건을 골라 바꾸고 걸린 시간을 적어요"""
    def __init__(s, E):
        super().__init__(daemon=True); s.con, s.ms, s.on = E('dbperf'), [], True; s.start()
    def run(s):
        rnd = random.Random(7)
        while s.on:
            i = rnd.randrange(100) * 1000 + rnd.randrange(800)          # A 지역의 대여
            t = time.perf_counter()
            must(s.con, f"UPDATE rental_mig SET ride_state = ride_state WHERE tenant_id = 'A' AND rental_id = 'R{i:06d}'")
            s.ms.append((time.perf_counter() - t) * 1000); time.sleep(0.005)
    def stop(s):
        s.on = False; s.join(); s.con.close(); return s.ms

def once(con):
    must(con, f'UPDATE rental_mig {FILL} WHERE {TODO}'); return 1

def batches(con, stop_after=None):
    """한 묶음 = 트랜잭션 하나. 어디까지 했는지를 '같은 트랜잭션'에 적어요"""
    p = must(con, "SELECT tenant_id, last_rental_id, batches FROM migration_progress WHERE job_name = 'fee_amount'")['rows']
    tenants, done = ['A', 'B'], 0
    if p: tenant, last, n = p[0][0], p[0][1], int(p[0][2])
    else:
        tenant, last, n = 'A', '', 0
        must(con, "INSERT INTO migration_progress VALUES ('fee_amount', 'A', '', 0)")
    for t in tenants[tenants.index(tenant):]:
        if t != tenant: last = ''
        while True:
            r = must(con, f"SELECT MAX(rental_id) FROM (SELECT rental_id FROM rental_mig WHERE tenant_id = '{t}' AND rental_id > '{last}' ORDER BY rental_id LIMIT {SIZE}) AS chunk")
            upper = r['rows'][0][0]
            if upper is None: break
            must(con, 'BEGIN')
            must(con, f"UPDATE rental_mig {FILL} WHERE tenant_id = '{t}' AND rental_id > '{last}' AND rental_id <= '{upper}' AND {TODO}")
            n += 1; done += 1; last = upper
            must(con, f"UPDATE migration_progress SET tenant_id = '{t}', last_rental_id = '{upper}', batches = {n} WHERE job_name = 'fee_amount'")
            must(con, 'COMMIT')
            if stop_after and done >= stop_after: return done
            time.sleep(0.01)
    return done

def left(con): return must(con, f'SELECT COUNT(*) FROM rental_mig WHERE {TODO}')['rows'][0][0]

def main():
    a = [x for x in sys.argv[1:] if not x.startswith('--')]
    if len(a) != 2 or a[1] not in ('compare', 'resume'): print(__doc__); return
    E = MySQL if a[0] == 'mysql' else PG
    con, out = E('dbperf'), []
    say = lambda s: (print(s), out.append(s))
    say(f'{E.name} {con.version}')
    if a[1] == 'compare':
        say('방법                       묶음    전체 시간    손님의 변경    가장 오래 기다림')
        for name, work in (('한 번에 90,000줄', once), (f'나눠서 {SIZE:,}줄씩', batches)):
            prepare(con, E); g = Guest(E); time.sleep(0.2); t = time.perf_counter()
            n = work(con); sec = time.perf_counter() - t
            ms = g.stop()
            say(f'{name:<20}{n:>8}{sec * 1000:>10.0f} ms{len(ms):>10}번{max(ms):>14.0f} ms    (남은 줄 {left(con)})')
    else:
        prepare(con, E)
        def show(label):
            p = must(con, 'SELECT tenant_id, last_rental_id, batches FROM migration_progress')['rows']
            say(f'{label:<14} 묶음 {p[0][2]:>2}개, 여기까지 {p[0][0]}/{p[0][1]}, 남은 줄 {left(con)}')
        batches(con, stop_after=12); show('12묶음 뒤 멈춤')
        con.run('BEGIN'); con.run(f"UPDATE rental_mig {FILL} WHERE tenant_id = 'A' AND rental_id > 'R029999' AND rental_id <= 'R031999'"); con.run('ROLLBACK')
        show('묶음 도중 죽음')
        batches(con); show('이어서 끝냄')
        n = batches(con); show(f'한 번 더({n}묶음)')
    con.run('DROP TABLE rental_mig'); con.run('DROP TABLE migration_progress'); con.close()
    if '--save' in sys.argv: (LAB / 'results' / f'backfill_{a[1]}.{a[0]}.txt').write_text('\n'.join(out) + '\n')

if __name__ == '__main__': main()
