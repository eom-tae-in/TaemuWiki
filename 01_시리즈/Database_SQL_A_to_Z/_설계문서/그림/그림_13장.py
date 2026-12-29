"""13장의 그림. 값은 _실습/results/13.*.json 에서 읽어요 (변동 값은 저장된 실행 결과)"""
import re
from 공통 import Fig, 결과

쪽, 쪽수 = [int(x) for x in 결과('13-01', 'pg', 0)[0]], int(결과('13-02', 'pg')[0][0])
줄수, 짧은, 긴 = (int(x) for x in 결과('13-01', 'pg', 1)[0])
계획 = lambda k, n: ' '.join(r[0] for r in 결과(k, 'pg', n))

# ── 대표: 한 줄을 읽으려고 한 쪽을 옮겨요 ────────────────────
f = Fig('한 줄이 필요해도 한 쪽을 통째로 옮겨요', 900, f'디스크의 페이지 {쪽수}쪽 가운데 하나를 8,192바이트째 메모리로 옮긴 뒤 그 안의 한 줄 60바이트 남짓을 쓰는 그림')
f.head(24, 80, f'디스크  {쪽수}쪽'); f.head(314, 80, '메모리'); f.head(600, 80, '필요한 줄')
for i in range(18): f.box(24 + (i % 6) * 36, 92 + (i // 6) * 42, 30, 36, '', tone='main' if i == 8 else 'plain')
f.arrow(244, 153, 306, 153, tone='main'); f.panel(314, 92, 190, 130, '한 쪽 8,192B', 'main')
for i in range(20): f.box(328 + (i % 4) * 41, 126 + (i // 4) * 18, 37, 14, '', tone='good' if i == 9 else 'plain')
f.arrow(508, 153, 594, 153, tone='good'); f.box(600, 130, 96, 46, '약 60B', tone='good')
f.end(236)
f.save('DB-13_한_쪽을_통째로')

# ── 13.2 페이지 안 ────────────────────────────────────────────
lower, upper, _, size = 쪽
f = Fig('목록은 앞에서, 내용은 뒤에서 자라요', 900, f'0번 페이지 8,192바이트가 머리말 24바이트, 줄 목록 4바이트씩 {줄수}개, 빈 곳 {upper - lower}바이트, 뒤에서부터 채운 줄 내용으로 나뉜 그림')
f.box(24, 78, 70, 60, '머리말', sub='24B', tone='rest', size=14); f.box(98, 78, 150, 60, f'줄 목록 {줄수}개', sub='4B씩', tone='main'); f.empty(252, 78, 74, 60, '빈 곳'); f.text(289, 160, f'{upper - lower}B', 14, 'bad', True, 'middle')
f.box(330, 78, 366, 60, f'줄 내용 {줄수}개', sub=f'{짧은}~{긴}B씩', tone='shared')
f.arrow(120, 160, 226, 160, tone='main'); f.arrow(676, 160, 400, 160, tone='shared')
f.end(182)
f.save('DB-13_페이지_안의_모양')

# ── 13.3 read와 hit ───────────────────────────────────────────
r1, r2 = 계획('13-03', 1), 계획('13-03', 2); n1 = re.search(r'shared read=(\d+)', r1)[1]; n2 = re.search(r'shared hit=(\d+)', r2)[1]
f = Fig('두 번째는 메모리에 있던 것을 써요', 900, f'처음 읽을 때는 {n1}쪽을 아래에서 가져와 read, 두 번째는 같은 {n2}쪽이 버퍼에 있어 hit인 비교')
for x, h in ((130, '그 아래'), (330, '공유 버퍼'), (510, '조회')): f.head(x, 80, h)
for y, t, k, n, tone in ((92, '처음', 'read', n1, 'bad'), (148, '두 번째', 'hit', n2, 'good')):
    f.text(24, y + 27, t, 15, 'plain', True)
    if k == 'read': f.box(130, y, 140, 42, f'{n}쪽', tone=tone); f.arrow(274, y + 21, 326, y + 21, tone=tone)
    else: f.box(130, y, 140, 42, '안 감', tone='rest', dashed=True)
    f.box(330, y, 120, 42, f'{n}쪽', tone='main'); f.arrow(454, y + 21, 506, y + 21, tone='main'); f.text(514, y + 27, f'{k}={n}', 17, tone, True)
f.end(206)
f.save('DB-13_처음과_두_번째')

# ── 13.4 더티 페이지 ──────────────────────────────────────────
더 = int(dict(결과('13-04', 'pg', 0))['t']); assert [r[0] for r in 결과('13-04', 'pg', 1)] == ['f']
f = Fig('메모리가 먼저 바뀌고 디스크는 나중이에요', 900, f'UPDATE 뒤에는 메모리의 페이지 {더}쪽만 바뀌어 있고, CHECKPOINT 뒤에는 디스크에도 써서 다른 페이지가 0쪽이 되는 그림')
for x, h in ((180, '메모리'), (370, '디스크'), (560, '더티 페이지')): f.head(x, 80, h)
for y, t, m, d, n, tone in ((94, 'UPDATE 뒤', '1,100원', '1,000원', f'{더}쪽', 'bad'), (150, 'CHECKPOINT 뒤', '1,100원', '1,100원', '0쪽', 'good')):
    f.text(24, y + 27, t, 15, 'plain', True); f.box(180, y, 140, 42, m, tone='main'); f.box(370, y, 140, 42, d, tone='main' if m == d else 'plain'); f.text(560, y + 28, n, 17, tone, True)
f.end(206)
f.save('DB-13_나중에_쓰기')

# ── 13.5 순차와 무작위 ────────────────────────────────────────
f = Fig('3분의 1만 골라 읽어도 더 비쌀 수 있어요', 900, f'300쪽을 골라 읽으면 300 곱하기 4로 1,200, {쪽수}쪽을 차례로 읽으면 {쪽수}인 비용 막대')
for y, t, v, e, tone in ((72, '300쪽 골라 읽기', 1200, '300 × 4', 'bad'), (120, f'{쪽수}쪽 차례로 읽기', 쪽수, f'{쪽수} × 1', 'good')):
    f.text(24, y + 23, t, 15, 'plain', True); f.bar(196, y, v * .34, 34, e, tone=tone); f.text(204 + v * .34, y + 24, f'{v:,}', 17, tone, True)
f.end(170)
f.save('DB-13_골라_읽기와_차례로')

# ── 13.6 클러스터드와 힙 ─────────────────────────────────────
my = 결과('13-05'); h = 결과('13-06', 'pg', 0)
f = Fig('5, 2, 9, 1을 넣으면 놓이는 자리가 달라요', 900, 'InnoDB는 기본키 순서 1, 2, 5, 9로, PostgreSQL은 넣은 순서 5, 2, 9, 1로 놓이고 수정한 2는 새 자리에 놓이는 비교')
f.text(24, 98, 'InnoDB', 15, 'main', True); f.text(24, 118, '기본키 순서', 13, 'rest'); f.text(24, 170, 'PostgreSQL', 15, 'shared', True); f.text(24, 190, '넣은 순서', 13, 'rest')
for i, r in enumerate(my): f.box(150 + i * 104, 78, 92, 44, str(r[0]), sub=r[1], tone='main', size=17)
for i, r in enumerate(h): f.box(150 + i * 104, 150, 92, 44, str(r[1]), sub=r[2], tone='rest' if str(r[1]) == '2' else 'shared', size=17, dashed=str(r[1]) == '2')
f.box(150 + 4 * 104, 150, 92, 44, '2', sub='changed', tone='good', size=17); f.text(612, 216, '고치면 새 자리', 13.5, 'good', True, 'middle')
f.end(230)
f.save('DB-13_놓이는_자리')

f = Fig('보조 인덱스가 들고 있는 것이 달라요', 900, 'InnoDB의 보조 인덱스는 기본키를 들고 있어 기본키 나무를 한 번 더 내려가고, PostgreSQL의 보조 인덱스는 주소를 들고 있어 힙을 바로 펴는 비교')
for y, t, a, b, c, tone in ((74, 'InnoDB', 'R037759', '기본키 나무', '줄 전체', 'main'), (138, 'PostgreSQL', '줄의 주소', '힙', '줄 전체', 'shared')):
    f.text(24, y + 30, t, 15, tone, True); f.box(140, y, 120, 48, 'U258', sub='보조 인덱스'); f.arrow(264, y + 24, 392, y + 24, a, tone); f.box(396, y, 130, 48, b, tone=tone); f.arrow(530, y + 24, 584, y + 24, tone=tone); f.box(588, y, 108, 48, c, tone='good')
f.end(202)
f.save('DB-13_보조_인덱스의_화살표')

# ── 13.7 몇 쪽 읽었나 ─────────────────────────────────────────
수 = {k: int(float(결과('13-07', 'mysql', n)[0][0])) for k, n in (('한 건', 1), ('세기만', 3), ('요금 합계', 5))}
f = Fig('같은 101건인데 요금이 필요하면 스무 배', 900, f"MySQL에서 기본키 한 건은 {수['한 건']}쪽, 101건을 세기만 하면 {수['세기만']}쪽, 요금을 더하면 {수['요금 합계']}쪽을 요청한 막대")
for i, (t, k, tone) in enumerate((('기본키로 한 건', '한 건', 'good'), ('101건 세기만', '세기만', 'good'), ('101건 요금 합계', '요금 합계', 'bad'))):
    y = 70 + i * 44; f.text(24, y + 23, t, 15, 'plain', True); w = max(4, 수[k] * 1.36); f.box(176, y, w, 34, '', tone=tone); f.text(184 + w, y + 24, f'{수[k]}쪽', 16, tone, True)
f.end(210)
f.save('DB-13_읽은_쪽수')

# ── 13.8 행과 열 ──────────────────────────────────────────────
f = Fig('요금만 더하려고 무엇을 지나가나', 900, '행 지향은 번호와 대여소까지 줄 전체를 지나가고 열 지향은 요금 칸만 읽는 비교')
for x0, t, tone in ((24, '줄로 모으기', 'bad'), (384, '열로 모으기', 'good')): f.head(x0, 80, t)
rows = (('R01', 'S1', '900'), ('R02', 'S1', '1,000'), ('R03', 'S1', '1,000'))
for i, r in enumerate(rows):
    for j, v in enumerate(r):
        f.box(24 + j * 100, 92 + i * 38, 100 - (4 if j == 2 else 0), 32, v, tone='bad', size=14); f.box(384 + i * 100, 92 + j * 38, 96, 32, v, tone='good' if j == 2 else 'rest', size=14, dashed=j < 2)
f.text(24, 230, '약 7.6MB', 17, 'bad', True); f.text(384, 230, '약 0.4MB', 17, 'good', True)
f.end(242)
f.save('DB-13_줄과_열')

# ── 13.9 결과 줄 수와 읽은 쪽수 ──────────────────────────────
p0, p1 = 계획('13-09', 0), 계획('13-09', 1); a0, a1 = (re.search(r'shared hit=(\d+)', p)[1] for p in (p0, p1))
f = Fig('0줄을 얻으려고 전부 읽기도 해요', 900, f'요금이 777원인 줄을 찾으면 결과 0줄에 {a0}쪽, 아무 100줄이면 {a1}쪽을 읽는 비교')
f.text(300, 82, '결과', 14, 'rest', False, 'middle'); f.text(400, 82, '읽은 쪽', 14, 'rest')
for y, t, n, p, tone in ((92, '777원인 대여 찾기', '0줄', a0, 'bad'), (140, '아무 대여나 100줄', '100줄', a1, 'good')):
    f.text(24, y + 23, t, 15, 'plain', True); f.text(300, y + 24, n, 16, 'main', True, 'middle'); w = max(4, int(p) * .24); f.box(400, y, w, 34, '', tone=tone); f.text(408 + w, y + 24, f'{p}', 16, tone, True)
f.end(190)
f.save('DB-13_0줄인데_전부')
