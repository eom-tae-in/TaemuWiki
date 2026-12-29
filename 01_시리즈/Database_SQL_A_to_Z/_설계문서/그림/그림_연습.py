"""연습문제와 해설의 그림. 값은 _실습/results/W*.mysql.json 에서 읽어요"""
import json
from 공통 import Fig, ROOT
def 결과(k, eng='mysql'):
    d = json.loads((ROOT / '_실습/results' / f'{k.split("-")[0]}.{eng}.json').read_text())['results'][k]
    return [r for r in d if r['kind'] == 'rows'][-1]['rows']
원 = lambda v: '' if v is None else f'{int(v):,}'
시 = lambda s: s[11:16]

# ── 문제의 대표 그림: 두 데이터 ───────────────────────────────
f = Fig('기본에서 맞은 답이 변형에서 깨져요', 900, '조인을 세 번 이어 붙인 SQL이 기본 데이터의 네 명은 모두 찾지만, 변형 데이터에서는 다섯 명 가운데 한 명을 놓치는 그림')
f.text(24, 78, 'U1이 초대한 사람을 조인 세 번으로 찾기', 14, 'rest')
for x, k, name in ((24, 'W2-23', '기본 데이터'), (376, 'W2-23~v', '변형 데이터')):
    right = 결과(k); mine = {r[0] for r in 결과(k.replace('23', '23x'))}
    f.text(x, 108, name, 15, 'plain', True)
    for i, (u, s) in enumerate(right):
        ok = u in mine; f.box(x + i * 64, 122, 56, 48, u, sub=f'{s}다리', tone='good' if ok else 'bad', size=14, dashed=not ok)
    n = len(right); m = len(mine); f.text(x, 200, f'{n}명 중 {m}명', 16, 'good' if m == n else 'bad', True)
f.end(204)
f.save('DB-연습_두_데이터')

# ── 모두 낸 사람 ─────────────────────────────────────────────
f = Fig('덜 낸 대여가 하나라도 있으면 빠져요', 900, 'A 지역 이용자마다 반납한 대여가 다 냈는지 표시하고, 덜 낸 대여가 없고 대여가 있는 U2와 U3만 남는 그림')
빚 = {r[0] for r in 결과('W2-13')}; 대여 = [r for r in 결과('W0-02') if r[0] == 'A' and r[5] == 'CLOSED']; 답 = {r[1] for r in 결과('W2-15') if r[0] == 'A'}
for i, u in enumerate(('U1', 'U2', 'U3', 'U4', 'U5')):
    y = 72 + i * 42; f.box(24, y, 60, 34, u, size=14)
    rs = [r[1] for r in 대여 if r[3] == u]
    for j, r in enumerate(rs): f.box(110 + j * 100, y, 90, 34, r + (' 덜 냄' if r in 빚 else ' 다 냄'), tone='bad' if r in 빚 else 'good', size=13)
    if not rs: f.text(112, y + 22, '반납한 대여 없음', 13, 'rest')
    f.box(576, y, 120, 34, '남아요' if u in 답 else '빠져요', tone='good' if u in 답 else 'rest', size=14)
f.end(280)
f.save('DB-연습_모두_낸_사람')

# ── 양쪽 대조 ────────────────────────────────────────────────
f = Fig('어긋나는 모양은 셋이에요', 900, '우리의 성공 결제와 결제사의 정산표를 나란히 놓고, 우리만 있는 P03, 금액이 다른 P05, 결제사만 있는 P09를 찾는 그림')
우리 = {r[1]: r[4] for r in 결과('W0-03') if r[0] == 'A' and r[3] == 'CAPTURED'}; 저쪽 = {r[1]: r[2] for r in 결과('W0-06') if r[0] == 'A'}; 차 = {r[0]: r[3] for r in 결과('W2-16')}
f.text(150, 78, '우리', 14, 'plain', True, 'middle'); f.text(380, 78, '결제사', 14, 'plain', True, 'middle')
for i, k in enumerate(sorted({**우리, **저쪽})):
    y = 90 + i * 40; t = {'우리만': 'bad', '결제사만': 'bad', '금액 다름': 'shared'}.get(차.get(k), 'plain')
    for x, d in ((60, 우리), (290, 저쪽)):
        if k in d: f.box(x, y, 180, 32, f'{k}   {원(d[k])}원', tone=t, size=14)
        else: f.empty(x, y, 180, 32, '없음')
    f.text(500, y + 21, 차.get(k, '같음'), 15, t if k in 차 else 'rest', k in 차)
f.end(290)
f.save('DB-연습_양쪽_대조')

# ── 빈 날의 누적 ─────────────────────────────────────────────
f = Fig('20일에는 대여가 없어도 줄이 있어요', 900, '변형 데이터에서 17일부터 21일까지의 하루 요금 막대와 누적 요금. 대여가 없는 20일은 0원이고 누적은 그대로 이어짐')
rows = 결과('W2-21~v'); top = max(int(r[2]) for r in rows); f.text(24, 78, '누적(파랑)과 그날의 요금(주황)', 13, 'rest')
for i, (d, a, s) in enumerate(rows):
    x = 40 + i * 132; h = 130 * int(s) / top; ha = 130 * int(a) / top
    f.bar(x, 246 - h, 46, h, tone='main'); f.text(x + 23, 240 - h, 원(s), 13, 'main', True, 'middle')
    if int(a): f.bar(x + 52, 246 - ha, 46, ha, tone='shared'); f.text(x + 75, 240 - ha, 원(a), 13, 'shared', True, 'middle')
    else: f.text(x + 75, 240, '0', 15, 'bad', True, 'middle')
    f.text(x + 49, 266, f'{int(d[8:])}일', 14, 'plain', True, 'middle')
f.line(30, 246, 690, 246, 'rest', width=1.5)
f.end(272)
f.save('DB-연습_빈_날의_누적')

# ── 가운데 값 ────────────────────────────────────────────────
f = Fig('가운데 번호는 건수로 정해져요', 900, 'S1의 요금을 작은 것부터 늘어놓고, 네 건이면 2번과 3번의 평균 950원, 다섯 건이면 3번 1,200원이 중앙값인 그림')
for y, k, name in ((72, '', '기본: 네 건'), (164, '~v', '변형: 다섯 건')):
    v = sorted(int(r[6]) for r in 결과('W0-02' + k) if r[0] == 'A' and r[2] == 'S1' and r[5] == 'CLOSED'); n = len(v)
    med = next(r[2] for r in 결과('W2-22' + k) if r[0] == 'S1'); f.text(24, y + 34, name, 14, 'plain', True)
    for i, x in enumerate(v, 1):
        mid = n <= i * 2 <= n + 2; f.box(140 + (i - 1) * 88, y, 80, 56, f'{x:,}', sub=f'{i}번', tone='main' if mid else 'plain', size=14)
    f.text(696, y + 34, f'{float(med):,.0f}원', 18, 'main', True, 'end')
f.end(230)
f.save('DB-연습_가운데_값')

# ── 초대 나무 ────────────────────────────────────────────────
f = Fig('나온 사람에게서 다시 찾아요', 900, '변형 데이터에서 U1이 초대한 U2와 U6, 그다음 U3, U4, U5까지 네 다리를 따라 내려가는 나무')
P = {'U1': (24, 100), 'U2': (164, 72), 'U6': (164, 140), 'U3': (304, 72), 'U4': (444, 72), 'U5': (584, 72)}
par = {r[1]: r[2] for r in 결과('W0-04~v') if r[0] == 'A'}; step = dict(결과('W2-23~v'))
for u, (x, y) in P.items(): f.box(x, y, 100, 50, u, sub=f'{step[u]}다리' if u in step else '시작', tone='main' if u == 'U1' else 'plain', size=15)
for u, (x, y) in P.items():
    if par[u]: px, py = P[par[u]]; f.arrow(px + 100, py + 25, x - 2, y + 25, tone='main')
assert set(step) == set(P) - {'U1'}
f.end(196)
f.save('DB-연습_초대_나무')

# ── 이어진 구간 ──────────────────────────────────────────────
f = Fig('이어진 줄은 두 순번의 차이가 같아요', 900, 'S1의 점검 다섯 번에 전체 순번과 DOWN끼리의 순번을 적고, 차이가 1인 두 줄과 2인 한 줄이 서로 다른 고장 구간이 되는 표')
W = (100, 110, 110, 130, 90); rows, tones, d = [], [], 0
for i, r in enumerate([r for r in 결과('W0-05') if r[:2] == ['A', 'S1']], 1):
    down = r[3] == 'DOWN'; d += down; rows.append((시(r[2]), r[3], f'{i}', f'{d}' if down else '', f'{i - d}' if down else '')); tones.append(('main' if i - d == 1 else 'shared') if down else 'plain')
y = f.table(24, 66, W, ('점검', '상태', '전체 순번', 'DOWN 순번', '차이'), rows, tones, h=32, gap=5, ends=(2, 3, 4))
f.text(590, 86 + 37 + 42, '구간 하나', 14, 'main', True); f.text(590, 86 + 37 * 4 + 22, '다른 구간', 14, 'shared', True)
f.end(y)
f.save('DB-연습_이어진_구간')

# ── 다음 페이지 ──────────────────────────────────────────────
f = Fig('같은 시각의 R03을 놓치지 않아요', 900, '최신순으로 늘어선 대여에서 앞 페이지가 R04에서 끝났을 때, 시각만 견주면 같은 시각의 R03을 건너뛰고 한 쌍으로 견주면 R03부터 이어지는 그림')
rows = sorted(((r[4], r[1]) for r in 결과('W0-02') if r[0] == 'A'), reverse=True); i = [r[1] for r in rows].index('R04'); show = rows[i - 1:i + 4]
빠짐 = {r[1] for r in rows[i + 1:]} - {r[0] for r in 결과('W3-25x')}
f.text(140, 78, '최신순', 14, 'plain', True, 'middle'); f.text(385, 78, '시각만 견줌', 14, 'plain', True, 'middle'); f.text(596, 78, '시각과 번호를 견줌', 14, 'plain', True, 'middle')
for j, (t, r) in enumerate(show):
    y = 90 + j * 42; past = j < 2
    f.row(24, y, (60, 172), (r, t[5:].replace('-', '/', 1)), 'rest' if past else 'plain', 34)
    if past: f.text(385, y + 22, '앞 페이지' if j == 0 else '앞 페이지의 끝', 13, 'rest', anchor='middle'); f.text(596, y + 22, '', 13)
    else:
        f.box(300, y, 170, 34, '빠짐' if r in 빠짐 else '나와요', tone='bad' if r in 빠짐 else 'good', size=14); f.box(511, y, 170, 34, '나와요', tone='good', size=14)
assert 빠짐 == {'R03'}
f.end(300)
f.save('DB-연습_다음_페이지')

# ── 통계표 검산 ──────────────────────────────────────────────
f = Fig('쌓아서 묶으면 빠진 쪽도 보여요', 900, '변형 데이터에서 통계표의 줄과 원천에서 다시 센 줄을 견줘, 통계에 없는 시청 17일, 건수가 다른 도서관, 원천에 없는 공원을 찾는 표')
W = (110, 90, 130, 130, 190); name = {r[1]: r[2] for r in 결과('W0-01~v') if r[0] == 'A'}
rows = [(name[a], f'{int(d[8:])}일', f'{n}건 {원(w)}원' if n != '0' else '없음', f'{m}건 {원(x)}원' if m != '0' else '없음', '통계에 빠졌어요' if n == '0' else '원천에 없어요' if m == '0' else '건수만 달라요') for a, d, n, m, w, x in 결과('W3-27~v')]
y = f.table(24, 66, W, ('대여소', '날짜', '적힌 값', '다시 센 값', ''), rows, ['bad', 'shared', 'bad'], h=36, gap=6)
f.end(y)
f.save('DB-연습_통계표_검산')

# ── 잔액 빼기 ────────────────────────────────────────────────
S = {k: json.loads((ROOT / f'_실습/results/session_{k}.mysql.json').read_text())['steps'] for k in ('W3-30', 'W3-32', 'W3-32a')}
assert [s['result'] for s in S['W3-30']][-2:] == ['대기 끝: 0 rows affected', '**300**']
f = Fig('두 번째는 기다렸다가 다시 확인해요', 900, '잔액 1,000원에서 A가 700원을 빼고 커밋할 때까지 B가 기다렸다가, 남은 300원으로 조건을 다시 확인해 0줄을 바꾸는 시간표')
for y, n in ((84, 'A'), (142, 'B')): f.text(24, y + 25, n, 17, 'plain', True)
f.bar(60, 84, 220, 40, '700원 빼기: 1줄', 'main'); f.box(296, 84, 90, 40, '커밋', tone='good', size=14)
f.bar(150, 142, 236, 40, '기다림', wait=True); f.box(402, 142, 170, 40, '300 ≥ 700? 아니요', tone='shared', size=14); f.box(586, 142, 110, 40, '0줄', tone='bad', size=15)
f.text(60, 214, '잔액 1,000원', 14, 'rest'); f.text(341, 214, '300원', 16, 'good', True, 'middle'); f.text(696, 214, '그대로 300원', 14, 'good', True, 'end')
f.end(218)
f.save('DB-연습_잔액_빼기')

# ── 일감 나누기 ──────────────────────────────────────────────
assert [s['result'] for s in S['W3-32'] if 'SELECT' in s['sql']] == ['**2**', '**3**'] and '대기 끝: **3**' in [s['result'] for s in S['W3-32a']]
f = Fig('기다리느냐, 건너뛰느냐', 900, 'A가 2번 일감을 잠근 동안, SKIP LOCKED가 없으면 B가 커밋까지 기다린 뒤 3번을 받고, 있으면 바로 3번을 받는 비교')
for y, h, skip in ((70, 'FOR UPDATE', False), (194, 'FOR UPDATE SKIP LOCKED', True)):
    f.code(24, y + 10, h, 14) if hasattr(f, 'code') else f.text(24, y + 10, h, 14, 'plain', True)
    f.text(24, y + 44, 'A', 16, 'plain', True); f.text(24, y + 86, 'B', 16, 'plain', True)
    f.bar(60, y + 22, 330, 34, '2번을 잠금', 'main'); f.box(404, y + 22, 80, 34, '커밋', tone='good', size=14)
    if skip: f.bar(130, y + 64, 354, 34, '바로 3번', 'good')
    else: f.bar(130, y + 64, 354, 34, '기다림', wait=True); f.box(498, y + 64, 198, 34, '이제야 3번', tone='shared', size=14)
f.end(298)
f.save('DB-연습_일감_나누기')
