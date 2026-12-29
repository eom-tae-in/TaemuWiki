#!/usr/bin/env python3
"""연습문제 채점기

내가 쓴 SQL을 기본 데이터(dbdrill)와 변형 데이터(dbdrillv)에서 실행하고, 정답의 결과와 줄 단위로 견줘요.
실행한 뒤에는 되돌려서(ROLLBACK) 데이터가 바뀌지 않아요.

  python3 tools/drill.py 04 내답.sql          MySQL에서 채점
  python3 tools/drill.py 04 내답.sql pg       PostgreSQL에서 채점

먼저 ./lab.sh reset drill 로 연습 데이터를 넣어요. 열의 이름은 달라도 되고, 열의 차례와 줄의 순서는 문제에 적힌 대로여야 해요.
"""
import sys, re, json, pathlib
from decimal import Decimal, InvalidOperation
from engines import MySQL, PG
LAB = pathlib.Path(__file__).resolve().parents[1]
BY_HAND = {29: '실행 계획을 읽는 문제', 32: '두 접속을 함께 쓰는 문제', 33: '여러 번 나눠 실행하는 문제'}

def answer(no, eng):
    for f in sorted((LAB / 'results').glob(f'W[1-3].{eng}.json')):
        d = json.loads(f.read_text())['results']
        for k in d:
            m = re.fullmatch(r'W\d-(\d\d)[ab]?', k)
            if m and int(m[1]) == no: return last(d[k]), last(d[k + '~v'])
    sys.exit(f'{no}번 문제의 정답 결과가 없어요')

def last(rs):
    return next((r for r in reversed(rs) if r['kind'] == 'rows'), None)

def norm(v):
    if v is None: return None
    try: return Decimal(v).normalize()
    except InvalidOperation: return v.strip()

def split(sql):
    """따옴표와 주석 안의 ;는 건너뛰고 문장으로 나눠요"""
    toks = re.findall(r"'(?:[^']|'')*'|--[^\n]*|/\*.*?\*/|;|[^';/-]+|.", sql, re.S)
    out = ['']
    for t in toks:
        if t == ';': out.append('')
        elif not t.startswith(('--', '/*')): out[-1] += t
    return [s.strip() for s in out if s.strip()]

def show(v): return 'NULL' if v is None else str(v)

def compare(mine, right):
    """다른 곳을 한 줄로. 같으면 None"""
    if len(mine['cols']) != len(right['cols']): return f'열이 {len(right["cols"])}개여야 하는데 {len(mine["cols"])}개예요'
    a = [[norm(v) for v in r] for r in mine['rows']]; b = [[norm(v) for v in r] for r in right['rows']]
    if len(a) != len(b): return f'{len(b)}줄이어야 하는데 {len(a)}줄이에요'
    if a != b and sorted(map(str, a)) == sorted(map(str, b)): return '줄은 모두 맞는데 순서가 달라요. 문제의 순서 규칙을 다시 봐요'
    for i, (x, y) in enumerate(zip(a, b), 1):
        for j, (p, q) in enumerate(zip(x, y)):
            if p != q: return f'{i}번째 줄의 {right["cols"][j]}: 정답 {show(right["rows"][i-1][j])}, 내 값 {show(mine["rows"][i-1][j])}'

def main():
    a = sys.argv[1:]
    if len(a) < 2 or not a[0].isdigit(): print(__doc__); return 2
    no, eng = int(a[0]), (a[2] if len(a) > 2 else 'mysql')
    if no in BY_HAND: print(f'{no}번은 {BY_HAND[no]}라서 채점기가 없어요. 풀이 {no:02}의 확인 방법을 따라 해요'); return 0
    sql = split(pathlib.Path(a[1]).read_text())
    for q in sql:
        if re.match(r'(?i)(create|alter|drop|truncate|rename|commit|begin|start|grant|vacuum)\b', q):
            print(f'채점기에는 SELECT, INSERT, UPDATE, DELETE만 넣어요: {q[:40]}'); return 2
    right, ok = answer(no, eng), True
    for name, db, ans in (('기본 데이터', 'dbdrill', right[0]), ('변형 데이터', 'dbdrillv', right[1])):
        try: c = {'mysql': MySQL, 'pg': PG}[eng](db)
        except Exception as x: print(f'{db}에 접속하지 못했어요. ./lab.sh reset drill 을 먼저 실행해요\n{x}'); return 2
        c.run('BEGIN'); rs = [c.run(q) for q in sql]; c.run('ROLLBACK'); c.close()
        bad = next((r for r in rs if r['kind'] == 'error'), None); mine = last(rs)
        why = bad['text'] if bad else '결과를 보여 주는 SELECT가 없어요' if not mine else compare(mine, ans)
        print(f'{name}: ' + ('맞았어요' if not why else '달라요. ' + why)); ok &= not why
    if not ok: print('답을 보기 전에, 다르게 나온 데이터에서 중간 결과를 한 단계씩 열어 봐요')
    return 0 if ok else 1

if __name__ == '__main__': sys.exit(main())
