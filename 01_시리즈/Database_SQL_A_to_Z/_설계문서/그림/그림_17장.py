"""17장의 그림. 값은 _실습/results/17.*.json 에서 읽어요 (변동 값은 저장된 실행 결과)"""
import re
from 공통 import Fig, 결과
계획 = lambda k, e='pg', n=-1: '\n'.join(r[0] for r in 결과(k, e, n))
won = lambda v: f'{float(v):,.0f}'
def 찾기(p, s): return [float(x) for x in re.search(p, s, re.S).groups()]
실행 = lambda k, n=-1: 찾기(r'Execution Time: ([\d.]+)', 계획(k, 'pg', n))[0]
맨위 = lambda k, n=-1: 찾기(r'actual time=[\d.]+\.\.([\d.]+)', 계획(k, 'mysql', n))[0]

# ── 대표: 계산을 옮기기 ───────────────────────────────────────
읽음 = [찾기(r'(?:Covering index (?:range )?scan).*?rows=\d+\).*?rows=(\d+)', 계획('17-02', 'mysql', n))[0] for n in (0, 1)]; 답 = 결과('17-01')[0]
f = Fig('답은 같고, 읽은 줄은 백분의 일', 900, f'날짜로 바꿔 비교하면 {읽음[0]:.0f}줄을 읽고, 시각의 구간으로 비교하면 {읽음[1]:.0f}줄만 읽는데 답은 둘 다 {답[0]}건인 비교')
f.text(24, 78, '조건', 14, 'rest', True); f.text(390, 78, '읽은 줄', 14, 'rest', True); f.text(696, 78, '답', 14, 'rest', True, 'end')
for y, ls, v, a, tone in ((90, ("CAST(started_utc AS DATE)", "  = '2026-02-01'"), 읽음[0], 답[0], 'bad'), (156, ("started_utc >= '2026-02-01'", "started_utc <  '2026-02-02'"), 읽음[1], 답[1], 'good')):
    f.box(24, y, 340, 56, '', tone=tone); [f.code(38, y + 23 + i * 21, t, size=14.5) for i, t in enumerate(ls)]
    W = max(5, v * 220 / 읽음[0]); f.box(390, y + 8, W, 40, won(v) if W > 90 else '', tone=tone); (f.text(400 + W, y + 34, won(v), 16, tone, True) if W <= 90 else None); f.text(696, y + 34, f'{won(a)}건', 16, 'plain', True, 'end')
f.end(230)
f.save('DB-17_계산을_옮겨요')

# ── 17.1 양쪽에서 빼기 ────────────────────────────────────────
f = Fig('양쪽에서 빼서 둘 다 0이면 같은 답', 900, f'고치기 전 {답[0]}줄에서 고친 뒤를 빼면 {답[2]}줄, 고친 뒤 {답[1]}줄에서 고치기 전을 빼면 {답[3]}줄인 그림')
for y, a, b, v in ((68, f'고치기 전 {won(답[0])}줄', f'고친 뒤 {won(답[1])}줄', 답[2]), (124, f'고친 뒤 {won(답[1])}줄', f'고치기 전 {won(답[0])}줄', 답[3])):
    f.box(24, y, 180, 42, a, tone='main'); f.code(220, y + 27, 'EXCEPT ALL', size=15); f.box(326, y, 180, 42, b, tone='main'); f.arrow(512, y + 21, 560, y + 21, tone='good'); f.box(566, y, 130, 42, f'{v}줄 남음', tone='good')
f.end(184)
f.save('DB-17_양쪽에서_빼기')

# ── 17.3 숫자로 바뀌는 글자 ───────────────────────────────────
전 = 찾기(r'index scan on locker_log.*?rows=\d+\).*?rows=(\d+)', 계획('17-04', 'mysql', -2))[0]; 후 = 찾기(r'index lookup on locker_log.*?rows=\d+\).*?rows=(\d+)', 계획('17-04', 'mysql', -1))[0]
걸림 = [r[0] for r in 결과('17-05', 'mysql', 0)]
f = Fig('따옴표를 빼면 느리고, 답도 달라져요', 900, f"locker_no = 7은 글자마다 숫자로 바꿔 {전:.0f}줄을 읽고 '7', ' 7', '07', '7호'까지 걸리지만, locker_no = '7'은 {후:.0f}줄만 읽고 '7'만 걸리는 비교")
for y, c, r, vals, tone in ((68, 'locker_no = 7', f'{won(전)}줄 읽음', 걸림, 'bad'), (130, "locker_no = '7'", f'{won(후)}줄 읽음', [x[0] for x in 결과('17-05', 'mysql', 1)], 'good')):
    f.code(24, y + 28, c, size=16); f.text(190, y + 28, r, 16, tone, True)
    for i, v in enumerate(vals): f.box(346 + i * 88, y, 80, 44, f"'{v}'", tone=tone if (v != '7') else 'main', size=16)
f.end(192)
f.save('DB-17_숫자로_바뀌는_글자')

# ── 17.4 앞이 빈 검색어 ───────────────────────────────────────
a, b = [찾기(r'(?:range )?scan on rental using rental_rider.*?rows=\d+\).*?rows=(\d+)', 계획('17-07', 'mysql', n))[0] for n in (0, 1)]
f = Fig('시작은 모여 있고, 끝은 흩어져 있어요', 900, f'이용자 번호를 정렬하면 U25로 시작하는 값은 붙어 있어 {a:.0f}줄만 읽고, 25로 끝나는 값은 흩어져 있어 {b:.0f}줄을 읽는 비교')
값들 = sorted(['U125', 'U130', 'U225', 'U25', 'U250', 'U259', 'U325'])
for y, c, ok, v, tone in ((66, 'U25%', lambda s: s.startswith('U25'), a, 'good'), (124, '%25', lambda s: s.endswith('25'), b, 'bad')):
    f.code(24, y + 27, c, size=17)
    for i, s in enumerate(값들): f.box(96 + i * 68, y, 62, 42, s, tone=tone if ok(s) else 'plain', size=14.5)
    f.text(696, y + 27, f'{won(v)}줄', 17, tone, True, 'end')
f.end(186)
f.save('DB-17_시작과_끝')

# ── 17.5 통계가 없어서 가려진 이득 ────────────────────────────
t = [실행('17-10', n) for n in (-3, -2, -1)]; j, = 찾기(r'Timing:.*?Total ([\d.]+) ms', 계획('17-10', 'pg', -2))
f = Fig('잘 고쳤는데 통계가 없어 더 느렸어요', 900, f'PostgreSQL에서 열에 함수를 씌우면 {t[0]:.1f}ms, 구간으로 고쳤지만 통계가 없으면 기계어 번역 {j:.0f}ms가 끼어 {t[1]:.0f}ms, 통계를 만들면 {t[2]:.1f}ms인 비교')
S = 400 / t[1]
for i, (n, v, tone) in enumerate((('열에 함수', t[0], 'plain'), ('구간, 통계 없음', t[1], 'bad'), ('구간, 통계 있음', t[2], 'good'))):
    y = 66 + i * 46; f.text(24, y + 24, n, 15, 'plain', True); W = max(5, v * S)
    if i == 1: f.box(160, y, j * S, 34, 'JIT 번역', tone='bad'); f.box(160 + j * S, y, W - j * S, 34, '', tone='plain')
    else: f.box(160, y, W, 34, '', tone=tone)
    f.text(170 + W, y + 24, f'{v:.1f}ms' if v < 20 else f'{v:.0f}ms', 16, tone, True)
f.end(212)
f.save('DB-17_통계가_없으면')

# ── 17.6 OR ───────────────────────────────────────────────────
p, q = 찾기(r"over \(rider_id = 'U258'\).*?rows=\d+\).*?rows=(\d+).*?over \(started_utc.*?rows=\d+\).*?rows=(\d+)", 계획('17-11', 'mysql', 0)); r, = 찾기(r'Table scan on rental.*?rows=\d+\).*?rows=(\d+)', 계획('17-11', 'mysql', 1))
f = Fig('한 갈래만 막혀도 전체를 읽어요', 900, f'이용자와 시각에 모두 인덱스가 있으면 {p:.0f}줄과 {q:.0f}줄만 찾아 합치고, 요금에 인덱스가 없으면 {r:.0f}줄을 모두 읽는 비교')
f.box(24, 68, 150, 40, '이용자 U258', tone='good'); f.box(24, 114, 150, 40, '2월 1일 0시', tone='good'); f.line(176, 88, 214, 108, 'good'); f.line(176, 134, 214, 114, 'good'); f.box(216, 90, 116, 42, f'{won(p)} + {won(q)}줄', tone='good')
f.box(388, 68, 150, 40, '이용자 U258', tone='good'); f.box(388, 114, 150, 40, '요금 777원', tone='bad'); f.line(540, 88, 578, 108, 'bad'); f.line(540, 134, 578, 114, 'bad'); f.box(580, 90, 116, 42, f'{won(r)}줄', tone='bad')
f.text(24, 182, '두 열 모두 인덱스', 15, 'good', True); f.text(388, 182, '요금에는 인덱스 없음', 15, 'bad', True)
f.end(196)
f.save('DB-17_OR의_두_갈래')

# ── 17.6 OR을 나눌 때 ─────────────────────────────────────────
센 = {k: int(v) for k, v in 결과('17-12')}
줄 = (('빨강', '민지'), ('빨강', '민지'), ('빨강', '준호'), ('파랑', '민지'), ('NULL', '민지'))
몇 = {'OR': (1, 1, 1, 1, 1), 'UNION ALL': (2, 2, 1, 1, 1), 'UNION': (1, 0, 1, 1, 1), 'NOT으로 제외': (1, 1, 1, 1, 0), 'NULL까지 처리': (1, 1, 1, 1, 1)}
for k, v in 몇.items(): assert sum(v) == 센[k], k
f = Fig('OR을 나누면 몇 번씩 나올까', 900, '빨강 민지 두 줄, 빨강 준호, 파랑 민지, NULL 민지가 방법마다 몇 번 나오는지. UNION ALL은 겹친 줄이 두 번, UNION은 같은 줄이 합쳐지고, 단순히 제외하면 NULL 줄이 빠져요')
for i, (a, b) in enumerate(줄): f.text(230 + i * 84, 78, a, 14, 'plain', True, 'middle'); f.text(230 + i * 84, 96, b, 14, 'rest', False, 'middle')
for k, (n, v) in enumerate(몇.items()):
    y = 106 + k * 38; ok = 센[n] == 센['OR']; f.text(24, y + 21, n, 15, 'plain', True)
    for i, c in enumerate(v): f.box(194 + i * 84, y, 72, 30, str(c), tone='good' if c == 1 else 'bad', size=15, dashed=c == 0)
    f.text(696, y + 21, f'{센[n]}줄', 16, 'good' if ok else 'bad', True, 'end')
f.end(306)
f.save('DB-17_OR을_나누면')

# ── 17.7 먼저 묶기 ────────────────────────────────────────────
pg = [실행('17-13', n) for n in (0, 1)]; my = [맨위('17-13', n) for n in (0, 1)]
f = Fig('이름 붙이기는 4번으로, 시간은 제품마다', 900, f'먼저 묶으면 이름을 100,000번이 아니라 4번 붙이지만 PostgreSQL은 {pg[0]:.0f}ms에서 {pg[1]:.0f}ms로 줄고 MySQL은 {my[0]:.0f}ms에서 {my[1]:.0f}ms로 늘어난 비교')
for x, h in ((24, '순서'), (170, '이름 붙이기'), (330, 'PostgreSQL'), (520, 'MySQL')): f.text(x, 80, h, 14, 'rest', True)
S = 110 / max(pg + my)
for i, (n, c) in enumerate((('이름부터', '100,000번'), ('묶기부터', '4번'))):
    y = 92 + i * 48; f.text(24, y + 25, n, 15.5, 'plain', True); f.box(170, y, 120, 38, c, tone='good' if i else 'plain')
    for x, v in ((330, pg), (520, my)): W = max(6, v[i] * S); t2 = 'good' if v[i] == min(v) else 'bad'; f.box(x, y, W, 38, '', tone=t2); f.text(x + W + 8, y + 25, f'{v[i]:.0f}ms', 15.5, t2, True)
f.end(192)
f.save('DB-17_먼저_묶기')

# ── 17.8 열을 줄이면 ──────────────────────────────────────────
P = [계획('17-15', 'pg', n) for n in (0, 1)]; 쪽 = [찾기(r'shared hit=(\d+)', s)[0] for s in P]; 양 = [찾기(r'output=(\d+)kB', s)[0] for s in P]
f = Fig('읽는 쪽은 그대로, 보낼 양이 줄어요', 900, f'전체 열과 번호 한 열 모두 {쪽[0]:.0f}쪽을 읽지만 보낼 양은 {양[0]:.0f}kB에서 {양[1]:.0f}kB로 줄어든 비교')
f.text(210, 80, '읽은 쪽', 14, 'rest', True); f.text(400, 80, '보낼 양', 14, 'rest', True)
for i, n in enumerate(('SELECT *', 'SELECT rental_id')):
    y = 92 + i * 48; f.code(24, y + 25, n, size=15.5); f.box(210, y, 150, 38, f'{won(쪽[i])}쪽', tone='plain'); W = 양[i] * 200 / 양[0]; f.box(400, y, W, 38, '', tone='good' if i else 'bad'); f.text(410 + W, y + 25, f'{won(양[i])}kB', 16, 'good' if i else 'bad', True)
f.end(192)
f.save('DB-17_열을_줄이면')

# ── 17.9 답이 달라졌어요 ──────────────────────────────────────
o, w, k = [int(결과('17-17', 'mysql', n)[0][0]) for n in (0, 1, 2)]
f = Fig('NULL이 지나가던 길이 막혔어요', 900, f'요금이 NULL인 줄은 COALESCE로 0이 되어 통과해 {o}건이었지만, 함수를 벗기면 NULL 비교가 모름이 되어 {w}건이 된 그림')
for y, c, m, v, tone in ((68, 'COALESCE(fee_krw, 0) < 500', '0 < 500 참', o, 'good'), (122, 'fee_krw < 500', 'NULL < 500 모름', w, 'bad')):
    f.box(24, y, 70, 42, 'NULL', tone='rest'); f.arrow(98, y + 21, 126, y + 21, tone=tone); f.box(130, y, 258, 42, '', tone='plain'); f.code(142, y + 27, c, size=14.5); f.arrow(392, y + 21, 420, y + 21, tone=tone); f.box(424, y, 160, 42, m, tone=tone); f.text(696, y + 28, f'{won(v)}건', 18, tone, True, 'end')
f.end(182)
f.save('DB-17_답이_달라졌어요')
