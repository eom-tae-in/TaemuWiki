#!/usr/bin/env python3
"""31장 실습: 느린 화면과 틀린 통계가 동시에 신고됐다면?

  python3 tools/incident_lab.py mysql|pg setup               사고를 재현할 DB 둘을 만들어요
  python3 tools/incident_lab.py mysql|pg numbers  [--save]   통계 네 판의 값을, 한가할 때와 바쁠 때 따로 세요
  python3 tools/incident_lab.py mysql|pg reads    [--save]   화면 조회 세 판의 답과 읽은 양
  python3 tools/incident_lab.py mysql|pg load     [--save]   한 명일 때와 열여섯 명일 때의 응답 시간
  python3 tools/incident_lab.py mysql|pg fixtures [--save]   시험 데이터에서 한 줄을 빼면 틀린 통계를 잡는지
  python3 tools/incident_lab.py mysql    digest   [--save]   DB가 스스로 적어 둔 문장별 기록에서 느린 조회 찾기
  python3 tools/incident_lab.py mysql|pg drop                만든 DB를 지워요

dbcase_stat(대여와 결제)과 dbcase_api(대여 10만 건, 후보 A 인덱스 있음)만 만들고 지워요. 다른 실습 DB는 건드리지 않아요.
"""
import pathlib, re, statistics, sys, threading, time
from engines import MySQL, PG
from index_lab import INDEX, left, must, p95, read_amount, right, used, val
LAB = pathlib.Path(__file__).resolve().parents[1]

DAY = """r.tenant_id = 'A' AND r.ride_state = 'CLOSED'
  AND r.started_utc >= '2026-05-17 15:00:00' AND r.started_utc < '2026-05-18 15:00:00'"""
STAT = {
    '배포 전': f"SELECT SUM(r.fee_krw) FROM rental r WHERE {DAY}",
    '배포한 것': f"""SELECT SUM(r.fee_krw) FROM rental r
LEFT JOIN payment_attempt p ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
                           AND p.pay_state = 'CAPTURED' WHERE {DAY}""",
    '급히 고친 것': f"""SELECT SUM(DISTINCT r.fee_krw) FROM rental r
LEFT JOIN payment_attempt p ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
                           AND p.pay_state = 'CAPTURED' WHERE {DAY}""",
    '제대로 고친 것': f"""SELECT SUM(r.fee_krw) FROM rental r
LEFT JOIN (SELECT tenant_id, rental_id, SUM(amount_krw) AS paid_krw FROM payment_attempt
           WHERE pay_state = 'CAPTURED' GROUP BY tenant_id, rental_id) p
  ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id WHERE {DAY}""",
}
def screen(E):
    """대여소 화면의 조회 세 판. 배포한 것과 고친 것은 둘 다 한국 날짜로 2월 1일부터 7일까지예요"""
    q = """SELECT rental_id, started_utc, fee_krw FROM rental
WHERE tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED' AND {} ORDER BY started_utc DESC, rental_id DESC LIMIT 20"""
    kst = 'DATE(started_utc + INTERVAL 9 HOUR)' if E is MySQL else "(started_utc + INTERVAL '9 hours')::date"
    return {'배포 전': q.format("started_utc >= '2026-02-01 00:00:00' AND started_utc < '2026-02-08 00:00:00'"),
            '배포한 것': q.format(f"{kst} BETWEEN '2026-02-01' AND '2026-02-07'"),
            '고친 것': q.format("started_utc >= '2026-01-31 15:00:00' AND started_utc < '2026-02-07 15:00:00'")}

def script(c, name):
    for q in re.split(r';\s*\n', re.sub(r'(?m)^--.*$', '', (LAB / 'sql' / name).read_text())):
        if q.strip().rstrip(';'): must(c, q.strip().rstrip(';'))
def connect(E, db):
    c = E(db)
    if E is PG: c.c.prepare_threshold = None
    return c
def setup(E):
    root = E(None) if E is MySQL else E('postgres')
    for db in ('dbcase_stat', 'dbcase_api'):
        must(root, f'DROP DATABASE IF EXISTS {db}' + ('' if E is MySQL else ' WITH (FORCE)')); must(root, f'CREATE DATABASE {db}')
    script(E('dbcase_stat'), 'base_a.sql')
    c = E('dbcase_api'); script(c, 'perf.mysql.sql' if E is MySQL else 'perf.postgres.sql')
    must(c, INDEX['a']); must(c, 'ANALYZE TABLE station, rental' if E is MySQL else 'VACUUM (ANALYZE) rental')
    print('dbcase_stat 대여', val(E('dbcase_stat'), 'SELECT COUNT(*) FROM rental'), '건, dbcase_api 대여', val(c, 'SELECT COUNT(*) FROM rental'), '건')

class Crowd:
    """여러 접속이 같은 조회를 쉬지 않고 보내요. with를 나가면 멈춰요"""
    def __init__(s, E, query, people): s.E, s.q, s.n = E, query, people
    def __enter__(s):
        s.stop, s.ms, s.lock = False, [], threading.Lock()
        s.t = [threading.Thread(target=s.one) for _ in range(s.n)]; [t.start() for t in s.t]; return s
    def one(s):
        c, mine = connect(s.E, 'dbcase_api'), []
        while not s.stop:
            t = time.perf_counter(); must(c, s.q); mine.append((time.perf_counter() - t) * 1000)
        c.close()
        with s.lock: s.ms += mine
    def __exit__(s, *a): s.stop = True; [t.join() for t in s.t]

def numbers(E, say, times=50):
    c = connect(E, 'dbcase_stat')
    say(left('통계의 판', 18) + right('한가할 때', 12) + right('바쁠 때', 12) + f'   바쁠 때는 느린 화면 조회를 16명이 보내는 동안 {times}번 센 값')
    for n, q in STAT.items():
        calm = {val(c, q) for _ in range(times)}
        with Crowd(E, screen(E)['배포한 것'], 16): busy = {val(c, q) for _ in range(times)}
        say(left(n, 18) + right(' '.join(sorted(calm)), 12) + right(' '.join(sorted(busy)), 12))

def reads(E, say):
    c, Q = connect(E, 'dbcase_api'), screen(E)
    say(left('화면 조회의 판', 18) + right('살펴본 줄' if E is MySQL else '만진 페이지', 14) + right('고른 인덱스', 22) + right('첫 줄', 12) + right('끝줄', 12) + right('답', 14))
    base = must(c, Q['배포한 것'])['rows']
    for n, q in Q.items():
        r = must(c, q)['rows']
        say(left(n, 18) + right(f'{read_amount(E, c, q):,}', 14) + right(used(E, c, q), 22) + right(r[0][0], 12) + right(r[-1][0], 12) + right('같음' if r == base else '다름', 14))
    for n in ('배포한 것', '고친 것'):
        say(''); say(f'■ {n}')
        for row in must(c, ('EXPLAIN ANALYZE ' if E is MySQL else 'EXPLAIN (ANALYZE, BUFFERS) ') + Q[n])['rows']:
            for L in row[0].rstrip().split('\n'): say('  ' + L)

def load(E, say, rounds=6, seconds=1.0):
    Q = screen(E); got = {(n, k): [] for k in (1, 16) for n in Q}
    for _ in range(rounds):                                   # 세 판을 1초씩 번갈아 돌려요
        for k in (1, 16):
            for n, q in Q.items():
                with Crowd(E, q, k) as crowd: time.sleep(seconds)
                got[n, k] += crowd.ms
    say(f'1초씩 {rounds}번 번갈아 실행 (단위 ms, 같은 컴퓨터의 클라이언트에서 잼)')
    say(left('동시에 쓰는 사람', 18) + left('화면 조회의 판', 18) + right('중앙값', 10) + right('p95', 10) + right('1초에 처리', 14))
    for (n, k), xs in got.items(): say(left(f'{k}명', 18) + left(n, 18) + right(f'{statistics.median(xs):.1f}', 10) + right(f'{p95(xs):.1f}', 10) + right(f'{len(xs) / rounds / seconds:,.0f}번', 14))

def fixtures(E, say):
    """시험 데이터에서 특별한 줄을 빼면, 틀린 통계가 맞는 답과 같아져서 시험이 통과해 버려요"""
    c = connect(E, 'dbcase_stat')
    cut = {'다 있음': [], '두 번 나눠 낸 대여(R02) 없음': ["DELETE FROM payment_attempt WHERE rental_id = 'R02'", "DELETE FROM rental WHERE rental_id = 'R02'"],
           '요금이 같은 대여(R03) 없음': ["DELETE FROM payment_attempt WHERE rental_id = 'R03'", "DELETE FROM rental WHERE rental_id = 'R03'"],
           '둘 다 없음': ["DELETE FROM payment_attempt WHERE rental_id IN ('R02', 'R03')", "DELETE FROM rental WHERE rental_id IN ('R02', 'R03')"]}
    say(left('시험 데이터', 34) + right('정답', 8) + right('배포한 것', 18) + right('급히 고친 것', 18))
    for n, qs in cut.items():
        must(c, 'BEGIN'); [must(c, q) for q in qs]
        v = {k: val(c, q) for k, q in STAT.items()}; must(c, 'ROLLBACK')
        assert v['배포 전'] == v['제대로 고친 것']
        say(left(n, 34) + right(v['배포 전'], 8) + ''.join(right(f"{v[k]} {'잡음' if v[k] != v['배포 전'] else '못 잡음'}", 18) for k in ('배포한 것', '급히 고친 것')))

def digest(E, say):
    if E is PG: sys.exit('PostgreSQL은 pg_stat_statements 확장이 필요해요. 이 실습의 컨테이너에는 켜 두지 않았어요')
    c = connect(E, 'dbcase_api'); must(c, 'TRUNCATE performance_schema.events_statements_summary_by_digest')
    for n, q in screen(E).items():
        for _ in range(100): must(c, q)
    r = must(c, """SELECT count_star, ROUND(avg_timer_wait / 1e9, 1), ROUND(quantile_95 / 1e9, 1), ROUND(sum_rows_examined / count_star), digest_text
FROM performance_schema.events_statements_summary_by_digest WHERE schema_name = 'dbcase_api' AND digest_text LIKE 'SELECT `rental_id`%' ORDER BY sum_timer_wait DESC""")
    say(right('호출', 6) + right('평균 ms', 10) + right('p95 ms', 10) + right('rows_examined', 16) + '   날짜 조건')
    for n, ms, p, ex, text in r['rows']:
        say(right(n, 6) + right(ms, 10) + right(p, 10) + right(ex, 16) + '   ' + re.search(r'`ride_state` = \? AND (.*?) ORDER', text)[1])

def main():
    a = [x for x in sys.argv[1:] if x != '--save']
    if len(a) != 2 or a[0] not in ('mysql', 'pg'): sys.exit(__doc__)
    E = {'mysql': MySQL, 'pg': PG}[a[0]]; out = []
    if a[1] == 'setup': return setup(E)
    if a[1] == 'drop':
        root = E(None) if E is MySQL else E('postgres')
        for db in ('dbcase_stat', 'dbcase_api'): must(root, f'DROP DATABASE IF EXISTS {db}' + ('' if E is MySQL else ' WITH (FORCE)'))
        return print('지웠어요')
    def say(s): print(s, flush=True); out.append(s.rstrip())
    say(f"{'MySQL' if E is MySQL else 'PostgreSQL'} {E('dbcase_api').version}"); say('')
    {'numbers': numbers, 'reads': reads, 'load': load, 'fixtures': fixtures, 'digest': digest}[a[1]](E, say)
    if '--save' in sys.argv: (LAB / 'results' / f'incident_{a[1]}.{a[0]}.txt').write_text('\n'.join(out) + '\n')

if __name__ == '__main__': main()
