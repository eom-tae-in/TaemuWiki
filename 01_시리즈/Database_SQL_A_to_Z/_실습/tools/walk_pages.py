#!/usr/bin/env python3
"""목록을 첫 페이지부터 끝까지 넘겨 보며 빠진 줄과 겹친 줄을 세는 실험 (18장)

  python3 tools/walk_pages.py mysql          python3 tools/walk_pages.py pg          (--save: results/에 저장)

준비: ./lab.sh up 으로 성능 DB(dbperf)가 만들어져 있어야 해요. 이 실험은 rental을 복사한 rental_walk만 바꿔요.
"""
import sys, time, pathlib, statistics, unicodedata
from engines import MySQL, PG

LAB = pathlib.Path(__file__).resolve().parents[1]
WHERE = "tenant_id = 'A' AND station_id = 'S1' AND ride_state = 'CLOSED'"
ORDER = "ORDER BY started_utc DESC, rental_id DESC"
SIZE = 100

def rows(db, sql):
    r = db.run(sql)
    if r['kind'] == 'error': raise SystemExit(sql + '\n' + r['text'])
    return r.get('rows', [])

def prepare(db):
    rows(db, 'DROP TABLE IF EXISTS rental_walk')
    rows(db, 'CREATE TABLE rental_walk AS SELECT * FROM rental')
    rows(db, 'ALTER TABLE rental_walk ADD PRIMARY KEY (tenant_id, rental_id)')
    rows(db, 'CREATE INDEX walk_list ON rental_walk (tenant_id, station_id, ride_state, started_utc, rental_id)')
    rows(db, 'ANALYZE TABLE rental_walk' if db.key == 'mysql' else 'VACUUM ANALYZE rental_walk')

def by_offset(no, last):
    return f"SELECT rental_id, started_utc FROM rental_walk WHERE {WHERE} {ORDER} LIMIT {SIZE} OFFSET {no * SIZE}"

def by_time_only(no, last):
    cur = f"AND started_utc < '{last[1]}'" if last else ''
    return f"SELECT rental_id, started_utc FROM rental_walk WHERE {WHERE} {cur} {ORDER} LIMIT {SIZE}"

def by_cursor(no, last):
    cur = f"AND started_utc <= '{last[1]}' AND (started_utc < '{last[1]}' OR rental_id < '{last[0]}')" if last else ''
    return f"SELECT rental_id, started_utc FROM rental_walk WHERE {WHERE} {cur} {ORDER} LIMIT {SIZE}"

def walk(db, page_sql, between=None):
    seen, last, no, took = [], None, 0, []
    while True:
        sql = page_sql(no, last)
        t = time.perf_counter(); page = rows(db, sql); took.append((time.perf_counter() - t) * 1000)
        if not page: break
        seen += [p[0] for p in page]; last = page[-1]; no += 1
        if between: between(db, no, page)
    return seen, took[:-1]

def insert_newest(db, no, page):          # 사용자가 페이지를 넘기는 사이 새 대여가 하나 들어와요
    rows(db, f"INSERT INTO rental_walk VALUES ('A', 'N{no:06}', 'S1', 'U1', '2026-05-01 00:00:00', 'CLOSED', 1000)")

def delete_read(db, no, page):            # 방금 본 페이지의 첫 줄이 삭제돼요
    rows(db, f"DELETE FROM rental_walk WHERE tenant_id = 'A' AND rental_id = '{page[0][0]}'")

def pad(s, n, right=False):               # 한글을 두 칸으로 세어 줄을 맞춰요
    w = sum(2 if unicodedata.east_asian_width(c) in 'WF' else 1 for c in s)
    return ' ' * (n - w) + s if right else s + ' ' * (n - w)

def line(cells):
    return (pad(cells[0], 16) + pad(cells[1], 14) + ''.join(pad(c, w, True) for c, w in zip(cells[2:], (8, 7, 7, 11, 11, 11)))).rstrip()

def main():
    eng = MySQL if sys.argv[1] == 'mysql' else PG
    db = eng('dbperf')
    out = [f'{db.name} {db.version} · 페이지 크기 {SIZE} · 조건에 맞는 대여 43,200건', '']
    out.append(line(['방법', '사이에 생긴 일', '본 줄', '겹침', '빠짐', '첫 쪽', '끝 쪽', '전체']))
    for label, fn, act, act_label in [
        ('OFFSET', by_offset, None, '없음'), ('OFFSET', by_offset, insert_newest, '새 줄 삽입'), ('OFFSET', by_offset, delete_read, '본 줄 삭제'),
        ('시각만 커서', by_time_only, None, '없음'),
        ('시각+번호 커서', by_cursor, None, '없음'), ('시각+번호 커서', by_cursor, insert_newest, '새 줄 삽입'), ('시각+번호 커서', by_cursor, delete_read, '본 줄 삭제')]:
        prepare(db)
        original = {r[0] for r in rows(db, f'SELECT rental_id FROM rental_walk WHERE {WHERE}')}
        seen, took = walk(db, fn, act)
        dup, miss = len(seen) - len(set(seen)), len(original - set(seen))
        out.append(line([label, act_label, f'{len(seen):,}', f'{dup:,}', f'{miss:,}', f'{statistics.median(took[:5]):.2f} ms',
                         f'{statistics.median(took[-5:]):.2f} ms', f'{sum(took) / 1000:.2f} 초']))
    rows(db, 'DROP TABLE rental_walk')
    text = '\n'.join(out)
    print(text)
    if '--save' in sys.argv: (LAB / f'results/walk_pages.{db.key}.txt').write_text(text + '\n')
main()
