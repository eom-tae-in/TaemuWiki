"""14장의 그림. 값은 _실습/results/14.*.json 에서 읽어요 (변동 값은 저장된 실행 결과)"""
import re
from 공통 import Fig, 결과
계획 = lambda k, n, e='pg': ' '.join(r[0] for r in 결과(k, e, n))
won = lambda v: f'{int(v):,}'

# ── 대표: 두 순서로 늘어놓은 일곱 줄 ──────────────────────────
가, 나 = 결과('14-02', 'mysql', 0), 결과('14-02', 'mysql', 1)
f = Fig('찾는 두 줄이 붙어 있나, 흩어져 있나', 900, 'A 지역의 대여 일곱 줄을 대여소부터 늘어놓으면 찾는 R02와 R03이 붙어 있어 두 줄만 읽고, 시각부터 늘어놓으면 18일 하루의 다섯 줄을 읽어야 하는 비교')
def lineup(y, h, tone, rows, sta, rid, span, n):
    f.text(24, y - 12, h, 15, tone, True); i0, i1 = span
    f.box(24 + i0 * 96 - 5, y - 5, (i1 - i0 + 1) * 96 + 4, 54, '', tone=tone)
    for i, r in enumerate(rows): f.box(24 + i * 96, y, 90, 44, r[rid], sub=r[sta], tone='main' if r[4] == 'hit' else 'plain')
    f.text(24 + (i0 + i1 + 1) * 48, y + 70, f'{n}줄 읽음', 15, tone, True, 'middle')
ha = [i for i, r in enumerate(가) if r[4] == 'hit']; hb = [i for i, r in enumerate(나) if '2026-05-17 15' <= r[0] < '2026-05-18 15']
lineup(100, '대여소, 상태, 시각 순서', 'good', 가, 0, 3, (ha[0], ha[-1]), len(ha)); lineup(222, '시각, 대여소, 상태 순서', 'bad', 나, 1, 3, (hb[0], hb[-1]), len(hb))
f.end(306)
f.save('DB-14_붙어_있나_흩어졌나')

# ── 14.1 나무 ─────────────────────────────────────────────────
f = Fig('R015를 찾아 세 쪽만 읽어요', 900, '뿌리에서 R033까지인 왼쪽 가지를 고르고, 가지에서 R011부터인 두 번째 잎을 골라 R015에 닿는 나무 그림')
f.box(250, 68, 220, 40, '~R033   ~R066   ~끝', tone='main')
for x, t, on in ((130, 'R000   R011   R023', True), (420, 'R034   R046   R058', False)): f.box(x, 138, 200, 40, t, tone='main' if on else 'plain'); f.line(360, 108, x + 100, 138, 'main' if on else 'rest', width=2.5 if on else 1.4)
for i, (t, on) in enumerate((('R000~R010', False), ('R011~R022', True), ('R023~R033', False), ('R034~R045', False), ('R046~R057', False))):
    x = 24 + i * 136; f.box(x, 208, 124, 40, t, tone='good' if on else 'plain', size=14); p = 230 if i < 3 else 520; f.line(p, 178, x + 62, 208, 'good' if on else 'rest', width=2.5 if on else 1.4); (f.line(x + 124, 228, x + 136, 228, 'rest') if i < 4 else None)
for y, t in ((93, '뿌리'), (163, '가지')): f.text(24, y, t, 15, 'rest', True)
f.text(24, 268, '잎', 15, 'rest', True)
f.end(280)
f.save('DB-14_나무를_내려가기')

# ── 14.4 어느 열까지 구간을 좁히나 ────────────────────────────
def 쪽(n):
    m = re.search(r'shared hit=(\d+)(?: read=(\d+))?', 계획('14-04', n)); return int(m[1]) + int(m[2] or 0)
쪽수 = [쪽(i) for i in range(3)]
f = Fig('가운데 조건이 빠지면 뒤의 열은 못 좁혀요', 900, f'지역, 대여소, 상태, 시각 네 조건이면 {쪽수[0]}쪽, 상태가 빠지면 {쪽수[1]}쪽, 지역이 빠지면 {쪽수[2]}쪽을 읽는 막대')
열 = ('지역', '대여소', '상태', '시각')
for i, (t, use, miss, tone) in enumerate((('네 조건 모두', (0, 1, 2, 3), None, 'good'), ('상태가 빠짐', (0, 1), 2, 'bad'), ('지역이 빠짐', (), 0, 'bad'))):
    y = 74 + i * 50; f.text(24, y + 24, t, 15, 'plain', True)
    for j, c in enumerate(열): (f.empty(136 + j * 62, y, 56, 36, '') if j == miss else f.box(136 + j * 62, y, 56, 36, c, tone='main' if j in use else 'rest', size=13.5))
    w = max(4, 쪽수[i] * .25); f.box(400, y, w, 36, '', tone=tone); f.text(408 + w, y + 25, f'{쪽수[i]}쪽', 16, tone, True)
f.end(232)
f.save('DB-14_어디까지_좁히나')

# ── 14.5 선택도 ───────────────────────────────────────────────
s = 결과('14-05')[0]
f = Fig('같은 상태 열인데 값에 따라 달라요', 900, 'CLOSED는 90%, A 지역은 80%, S1은 60%, OPEN은 10%, U258은 0.1%가 통과하는 막대')
for i, (t, v) in enumerate((('CLOSED', s[2]), ('A 지역', s[0]), ('S1 대여소', s[1]), ('OPEN', s[3]), ('U258', s[4]))):
    y = 66 + i * 36; v = float(v); tone = 'bad' if t == 'CLOSED' else 'good' if v <= .1 else 'plain'; f.text(24, y + 20, t, 15, 'plain', True); w = max(4, v * 480); f.box(130, y, w, 28, '', tone=tone); f.text(138 + w, y + 20, f'{v * 100:g}%', 15, tone if tone != 'plain' else 'rest', True)
f.end(254)
f.save('DB-14_통과하는_비율')

# ── 14.6 커버링 ───────────────────────────────────────────────
f = Fig('요금 하나 때문에 표까지 가요', 900, '번호와 시각만 필요하면 인덱스에서 끝나지만, 요금이 필요하면 인덱스에 없어서 줄마다 표에 다녀오는 비교')
for y, t, tone in ((72, '번호, 시각', 'good'), (136, '번호, 시각, 요금', 'bad')):
    f.text(24, y + 28, t, 15, tone, True); f.panel(166, y - 6, 326, 54, '', 'plain')
    for j, c in enumerate(('지역', '대여소', '상태', '시각', '번호')): f.box(174 + j * 63, y + 3, 57, 36, c, tone='main' if j > 2 else 'plain', size=13.5)
    if tone == 'good': f.arrow(498, y + 21, 560, y + 21, tone=tone); f.text(570, y + 27, '끝', 17, tone, True)
    else: f.arrow(498, y + 21, 560, y + 21, tone=tone); f.box(564, y - 1, 132, 44, '표에서 요금', sub='3,024줄마다', tone=tone)
f.end(202)
f.save('DB-14_표까지_가나')

# ── 14.7 쓰기의 값 ────────────────────────────────────────────
def 삽입(n):
    p = 계획('14-08', n); return int(re.search(r'bytes=(\d+)', p)[1]) / 1e6, float(re.search(r'Execution Time: ([\d.]+)', p)[1])
(w0, t0), (w5, t5) = 삽입(0), 삽입(1)
f = Fig('인덱스 다섯 개가 붙으면 넣는 일이 늘어요', 900, f'100,000건을 넣을 때 기록량은 {w0:.0f}MB에서 {w5:.0f}MB로, 시간은 {t0:.0f}ms에서 {t5:,.0f}ms로 늘어난 막대')
for i, (g, a, b, u) in enumerate((('기록량', w0, w5, 'MB'), ('시간', t0, t5, 'ms'))):
    y = 70 + i * 84; f.text(24, y + 40, g, 15, 'plain', True)
    for j, (k, v, tone) in enumerate((('없음', a, 'good'), ('5개', b, 'bad'))):
        yy = y + j * 36; w = max(4, v / b * 380); f.text(150, yy + 21, k, 14, 'rest', False, 'end'); f.box(166, yy, w, 30, '', tone=tone); f.text(174 + w, yy + 21, f'{v:,.0f}{u}', 15, tone, True)
f.end(232)
f.save('DB-14_쓰기의_값')

m = {r[0]: int(r[1]) for r in 결과('14-09')}; p = {r[0]: int(r[2]) for r in 결과('14-10', 'pg')}
f = Fig('꽉 찬 잎에 끼워 넣으면 둘로 나뉘어요', 900, f"10, 20, 30, 40이 찬 잎에 25를 넣으면 두 잎으로 나뉘어 빈자리가 생기고, 100,000건을 무작위 키로 넣으면 잎이 {m['key_seq']}쪽에서 {m['key_rnd']}쪽으로 느는 그림")
def leaf(x, y, vs, new=None):
    f.panel(x, y, 188, 50, '', 'plain')
    for i in range(4): (f.box(x + 8 + i * 44, y + 8, 40, 34, str(vs[i]), tone='bad' if vs[i] == new else 'main', size=14) if i < len(vs) else f.box(x + 8 + i * 44, y + 8, 40, 34, '', tone='rest', dashed=True))
leaf(24, 80, (10, 20, 30, 40)); f.arrow(216, 105, 288, 105, '+25', 'bad'); leaf(296, 80, (10, 20, 25), 25); leaf(500, 80, (30, 40))
f.text(24, 172, '키의 순서', 14, 'rest'); f.text(200, 172, 'MySQL 잎', 14, 'rest'); f.text(400, 172, 'PostgreSQL 잎', 14, 'rest')
for y, t, k, tone in ((198, '차례대로', 'key_seq', 'good'), (226, '뒤죽박죽', 'key_rnd', 'bad')): f.text(24, y, t, 15, 'plain', True); f.text(200, y, f'{m[k]}쪽', 17, tone, True); f.text(400, y, f'{p[k]}쪽', 17, tone, True)
f.end(242)
f.save('DB-14_잎이_나뉘어요')

# ── 14.8 말없이 바뀐 인덱스 ───────────────────────────────────
f = Fig('외래키를 떠받치는 인덱스가 바뀌었어요', 900, '외래키를 걸면 ride_fk_station 인덱스가 자동으로 생기고, idx_wide를 만들면 그것이 사라져 이제 idx_wide를 지울 수 없는 그림')
for i, h in enumerate(('외래키를 걸면', 'idx_wide를 만들면', 'idx_wide를 지우면')): f.head(24 + i * 236, 80, h)
f.box(24, 94, 196, 44, 'ride_fk_station', sub='저절로 생김', tone='main'); f.arrow(224, 116, 256, 116)
f.empty(260, 94, 196, 44, 'ride_fk_station'); f.box(260, 146, 196, 44, 'idx_wide', sub='외래키를 떠받침', tone='shared'); f.arrow(460, 168, 492, 168, tone='bad')
f.box(496, 146, 196, 44, '거절', sub='오류 1553', tone='bad')
f.end(206)
f.save('DB-14_말없이_바뀐_인덱스')

# ── 14.9 부분 인덱스, 글자 조각 ──────────────────────────────
q = {r[0]: int(r[1]) for r in 결과('14-13', 'pg', 0)}
f = Fig('타는 중인 10%만 담으면 작아요', 900, f"모든 대여를 담은 인덱스는 {q['rental_all_time']}쪽, 타는 중인 대여만 담은 부분 인덱스는 {q['rental_open_time']}쪽인 막대")
for y, t, k, tone in ((68, '모든 대여', 'rental_all_time', 'plain'), (112, 'OPEN만', 'rental_open_time', 'good')): f.text(24, y + 22, t, 15, 'plain', True); w = q[k] * 1.5; f.box(130, y, w, 32, '', tone=tone); f.text(138 + w, y + 23, f'{q[k]}쪽', 16, tone if tone == 'good' else 'rest', True)
f.end(158)
f.save('DB-14_일부만_담기')
f = Fig('조각보다 짧은 낱말은 못 찾아요', 900, '중앙도서관을 세 글자씩 자르면 도서관은 조각과 맞지만 서관은 조각이 안 되고, 두 글자씩 자르면 서관도 맞는 비교')
for y, t, ks, a, tone in ((74, '세 글자씩', ('중앙도', '앙도서', '도서관'), '도서관은 찾고 서관은 못 찾음', 'bad'), (126, '두 글자씩', ('중앙', '앙도', '도서', '서관'), '도서관도 서관도 찾음', 'good')):
    f.text(24, y + 25, t, 15, 'plain', True); [f.box(116 + i * 78, y, 70, 38, k, tone='main' if k in ('도서관', '서관', '도서') else 'plain', size=14) for i, k in enumerate(ks)]; f.text(444, y + 25, a, 15, tone, True)
f.end(180)
f.save('DB-14_글자_조각')

# ── 14.10 열마다 하나씩 ───────────────────────────────────────
a, b = 계획('14-17', -2, 'mysql'), 계획('14-17', -1, 'mysql'); 읽음 = int(re.findall(r'actual time=\S+ rows=(\d+)', a)[-1]); 남음 = int(re.findall(r'actual time=\S+ rows=(\d+)', b)[-1]); assert (읽음, 남음) == (5600, 3024)
f = Fig('세 개를 만들어도 하나만 썼어요', 900, f'대여소, 상태, 시각에 하나씩 만들면 시각 하나만 써서 {won(읽음)}줄을 읽고 {won(읽음 - 남음)}줄을 버리지만, 복합 인덱스는 {won(남음)}줄만 읽는 막대')
f.text(24, 91, '한 열짜리 셋', 15, 'bad', True); f.box(150, 68, 남음 * .074, 36, won(남음), tone='main'); f.box(150 + 남음 * .074 + 4, 68, (읽음 - 남음) * .074, 36, f'{won(읽음 - 남음)} 버림', tone='bad'); f.text(690, 92, f'{won(읽음)}줄', 16, 'bad', True, 'end')
f.text(24, 141, '복합 하나', 15, 'good', True); f.box(150, 118, 남음 * .074, 36, won(남음), tone='main'); f.text(690, 142, f'{won(남음)}줄', 16, 'good', True, 'end')
f.end(170)
f.save('DB-14_셋보다_하나')
