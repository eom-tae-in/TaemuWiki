"""08장의 그림. 값은 _실습/results/08.*.json 과 00.*.json 에서 읽어요"""
from 공통 import Fig, 결과

결제 = [('P02', 'R02', 600), ('P03', 'R02', 400), ('P04', 'R03', 1000), ('P05', 'R04', 200)]
접음 = {r[1]: int(r[3]) for r in 결과('08-08')}
for k, v in 접음.items(): assert v == sum(a for _, r, a in 결제 if r == k)
won = lambda v: f'{int(v):,}'

# ── 대표: 짝이 몇 개인가 ──────────────────────────────────────
f = Fig('왼쪽 한 줄이 짝의 수만큼 나와요', 900, '대여소 S4는 대여 짝이 없어 사라지고, 대여 R03은 결제 짝이 하나라 한 줄, 대여 R02는 결제 짝이 둘이라 두 줄이 되는 그림')
for x, h in ((24, '왼쪽 한 줄'), (250, '오른쪽 짝'), (510, '조인 결과')): f.head(x, 80, h)
f.box(24, 92, 150, 40, 'S4 대여소'); f.empty(250, 92, 170, 40, '대여 없음'); f.arrow(424, 112, 506, 112, tone='bad'); f.text(512, 118, '0줄, 사라짐', 16, 'bad', True)
f.box(24, 148, 150, 40, 'R03 1,000원'); f.box(250, 148, 170, 40, 'P04 1,000원', tone='shared'); f.arrow(424, 168, 506, 168, tone='good'); f.text(512, 174, '1줄', 16, 'good', True)
f.box(24, 226, 150, 40, 'R02 1,000원'); f.box(250, 204, 170, 40, 'P02 600원', tone='shared'); f.box(250, 250, 170, 40, 'P03 400원', tone='shared'); f.arrow(424, 247, 506, 247, tone='bad'); f.text(512, 253, '2줄, 1,000원이 두 번', 16, 'bad', True)
f.line(174, 168, 248, 168); f.line(174, 246, 248, 226); f.line(174, 246, 248, 268)
f.end(302)
f.save('DB-08_짝의_수만큼')

# ── 8.1 모든 짝에서 조건에 맞는 짝만 ──────────────────────────
짝 = {(r[0], r[2]) for r in 결과('08-02')}
f = Fig('모든 짝 16개 중 맞는 짝 4개만 남아요', 900, '대여소 S1부터 S4, 대여 R02부터 R05를 모두 짝지은 16칸 중 대여소가 같은 네 칸만 남고 S3과 S4에는 남는 칸이 없는 그림')
R = ('R02', 'R03', 'R04', 'R05'); 곳 = {r[2]: r[0] for r in 결과('08-02')}
for j, r in enumerate(R): f.text(172 + j * 104, 84, f'{r} ({곳[r]})', 14, 'plain', True, 'middle')
for i, s in enumerate(('S1', 'S2', 'S3', 'S4')):
    y = 96 + i * 44; f.text(80, y + 24, s, 15, 'plain', True, 'middle')
    for j, r in enumerate(R):
        ok = (s, r) in 짝; f.box(124 + j * 104, y, 96, 36, '짝' if ok else '', tone='good' if ok else 'rest', dashed=not ok)
    n = sum((s, r) in 짝 for r in R); f.text(560, y + 24, f'{n}줄', 16, 'good' if n else 'bad', True)
f.end(280)
f.save('DB-08_모든_짝에서_고르기')

# ── 8.2 짝이 없던 줄 ─────────────────────────────────────────
s4 = 결과('08-04')[3]
f = Fig('S4의 줄은 대여가 아니라 대여소예요', 900, f'LEFT JOIN으로 남은 S4 공원 줄의 대여 칸은 NULL이라 COUNT(*)는 {s4[1]}, COUNT(rental_id)는 {s4[2]}, SUM은 NULL인 그림')
f.text(28, 84, '대여소', 14, 'main', True); f.text(236, 84, '대여', 14, 'rest', True)
f.row(24, 94, (60, 130), ('S4', '공원'), tone='main', h=42, bold=True, size=15); f.row(224, 94, (110, 90), ('NULL', 'NULL'), tone='rest', h=42, size=15)
for i, (c, v, t) in enumerate((('COUNT(*)', s4[1], 'bad'), ('COUNT(m.rental_id)', s4[2], 'good'), ('SUM(m.fee_krw)', 'NULL', 'rest'))):
    y = 78 + i * 40; f.code(470, y + 18, c, size=13.5, room=170); f.text(690, y + 18, str(v), 17, t, True, 'end')
f.end(198)
f.save('DB-08_남은_줄은_대여소')

# ── 8.3 ON과 WHERE ────────────────────────────────────────────
f = Fig('WHERE는 NULL을 채운 다음에 걸러요', 900, "'CLOSED' 조건을 ON에 두면 S3과 S4가 NULL로 채워져 남고, WHERE에 두면 S3은 OPEN이라서 S4는 NULL이라서 버려지는 비교")
assert [r[0] for r in 결과('08-05')] == ['S2', 'S2', 'S3', 'S4'] and [r[0] for r in 결과('08-06')] == ['S2', 'S2']
for x, h in ((150, '짝 찾기'), (330, '빈칸 채우기'), (530, 'WHERE 뒤')): f.head(x, 80, h)
def lane(y, name, tone, rows):
    f.text(24, y + 44, name, 15, tone, True)
    for i, (a, at, b, bt, c, ct) in enumerate(rows):
        yy = y + i * 40
        f.box(150, yy, 150, 32, a, tone=at, size=13.5); f.box(330, yy, 150, 32, b, tone=bt, size=13.5)
        (f.box(530, yy, 150, 32, c, tone=ct, size=13.5) if ct != 'bad' else f.empty(530, yy, 150, 32, c))
lane(92, 'ON에 두면', 'good', (('S3 짝 없음', 'rest', 'S3 NULL', 'rest', 'S3 남음', 'good'), ('S4 짝 없음', 'rest', 'S4 NULL', 'rest', 'S4 남음', 'good')))
f.line(24, 180, 696, 180, 'rest', width=1)
lane(192, 'WHERE에 두면', 'bad', (('S3 R06 OPEN', 'shared', 'S3 R06 OPEN', 'shared', 'S3 버림', 'bad'), ('S4 짝 없음', 'rest', 'S4 NULL', 'rest', 'S4 버림', 'bad')))
f.end(278)
f.save('DB-08_ON과_WHERE')

# ── 8.4 열 하나를 빠뜨리면 ────────────────────────────────────
f = Fig('대여 쪽 지역은 아무도 묻지 않았어요', 900, 'A 지역 S1에 station_id만으로 이으면 A의 대여 R01, R02, R03, R07과 함께 B 지역의 R02 8,000원이 붙는 그림')
f.box(24, 140, 140, 48, 'A  S1', sub='가람역', tone='main')
for i, r in enumerate(결과('08-07')):
    y = 70 + i * 40; b = r[2] == 'B'; f.line(164, 164, 318, y + 16, 'bad' if b else 'rest', width=2 if b else 1.4)
    f.row(320, y, (50, 90, 90), (r[2], r[3], won(r[4])), tone='bad' if b else 'plain', h=32, ends=(2,), bold=b)
f.text(566, 252, '다른 지역', 15, 'bad', True)
f.end(280)
f.save('DB-08_다른_지역이_붙어요')

# ── 8.5 접어서 붙이기 ─────────────────────────────────────────
f = Fig('먼저 접으면 붙여도 네 줄이에요', 900, 'R02의 결제 600원과 400원을 1,000원 한 줄로 접은 뒤 대여에 붙여 네 줄이 그대로이고 R04만 300원 미수인 그림')
for x, h in ((24, '결제 네 줄'), (276, '대여마다 접음'), (474, '대여에 붙임')): f.head(x, 80, h)
for i, (p, r, a) in enumerate(결제): f.row(24, 108 + i * 38, (50, 54, 66), (p, r, won(a)), tone='shared', h=32, ends=(2,))
for k, y in (('R02', 127), ('R03', 184), ('R04', 222)):
    f.row(276, y, (54, 70), (k, won(접음[k])), tone='shared', h=32, ends=(1,), bold=True)
for a, b in ((124, 143), (162, 143), (200, 200), (238, 238)): f.line(194, a, 274, b, 'shared', width=1.5)
f.table(474, 108, (50, 58, 58, 56), ('', '요금', '결제', '미수'), [(r[0], won(r[1]), won(r[2]), won(r[3])) for r in 결과('08-09')], tones=('plain', 'plain', 'bad', 'plain'), h=32, gap=6, ends=(1, 2, 3))
f.arrow(404, 184, 470, 184)
f.end(286)
f.save('DB-08_접어서_붙이기')

# ── 8.5 줄 수의 흐름 ──────────────────────────────────────────
n1 = len(결과('08-03')); n2 = len(결과('08-10'))
f = Fig('줄이 늘어도 되는 곳은 한 군데예요', 900, f'대여소 4줄에 대여를 붙이면 {n1}줄, 접은 결제를 붙여도 {n1}줄, 대여소로 묶으면 {n2}줄인 막대')
for i, (t, n, tone) in enumerate((('대여소', 4, 'plain'), ('+ 대여', n1, 'main'), ('+ 접은 결제', n1, 'good'), ('대여소로 묶음', n2, 'good'))):
    y = 70 + i * 42; f.text(24, y + 21, t, 15, 'plain', True); f.bar(170, y, n * 70, 30, f'{n}줄', tone=tone)
f.end(244)
f.save('DB-08_줄_수의_흐름')

# ── 8.6 딸린 표 둘 ────────────────────────────────────────────
n = 결과('08-11')[0]
f = Fig('결제와 신고가 서로 짝지어졌어요', 900, f'R02의 결제 두 건과 신고 세 건이 곱해져 {n[1]}줄이 되고 결제 합계는 {won(n[2])}원, 신고는 {n[3]}건이 되는 그림')
for j, k in enumerate(('N1', 'N2', 'N3')): f.text(196 + j * 100, 84, k, 15, 'main', True, 'middle')
for i, (p, a) in enumerate((('P02', 600), ('P03', 400))):
    y = 96 + i * 50; f.text(24, y + 26, f'{p}  {a}원', 15, 'shared', True)
    for j in range(3): f.box(150 + j * 100, y, 92, 42, str(a), tone='bad')
f.text(480, 112, '줄', 14, 'rest'); f.text(690, 112, f'2 × 3 = {n[1]}', 16, 'bad', True, 'end')
f.text(480, 146, '결제', 14, 'rest'); f.text(690, 146, f'1,000 → {won(n[2])}', 16, 'bad', True, 'end')
f.text(480, 180, '신고', 14, 'rest'); f.text(690, 180, f'3 → {n[3]}', 16, 'bad', True, 'end')
f.end(204)
f.save('DB-08_딸린_표_둘')

# ── 8.7 FULL JOIN ─────────────────────────────────────────────
f = Fig('양쪽 목록을 맞대면 다른 것만 보여요', 900, '우리 기록과 결제사 명세를 맞대어 P02는 같고 P03은 400과 450으로 다르고 P04와 P05는 우리에게만, P77은 결제사에만 있는 그림')
f.text(256, 84, '우리 기록', 14, 'main', True, 'middle'); f.text(436, 84, '결제사 명세', 14, 'shared', True, 'middle')
rows = [('P02', '600', '600')] + [tuple(r) for r in 결과('08-13', 'pg')]
for i, (k, a, b) in enumerate(rows):
    y = 94 + i * 38; f.text(60, y + 21, k, 15, 'plain', True)
    f.box(186, y, 140, 30, won(a), tone='main', size=14) if a else f.empty(186, y, 140, 30, '없음')
    f.box(366, y, 140, 30, won(b), tone='shared', size=14) if b else f.empty(366, y, 140, 30, '없음')
    t = '같음' if a == b else '다름' if a and b else '우리만' if a else '결제사만'
    f.text(536, y + 21, t, 15, 'good' if a == b else 'bad', True)
f.end(290)
f.save('DB-08_양쪽을_맞대기')
