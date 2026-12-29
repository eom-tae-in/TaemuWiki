"""09장의 그림. 값은 _실습/results/09.*.json 에서 읽어요"""
from 공통 import Fig, 결과

# ── 대표: 같은 0건, 다른 이유 ─────────────────────────────────
까닭 = {r[0]: r[2] for r in 결과('09-05')}; assert 까닭 == {'S3': '이용 중 있음', 'S4': '이력 없음'}
f = Fig('통계는 둘 다 0건, 물어보면 달라요', 900, '통계로는 S3 시청과 S4 공원이 모두 0건이지만 대여가 있는지 물으면 S3에는 이용 중인 R06이 있고 S4에는 아무 대여도 없는 그림')
for x, h in ((24, '대여소'), (190, '그날 통계'), (356, '대여가 있나?'), (556, '까닭')): f.head(x, 80, h)
for i, (s, n) in enumerate((('S3', '시청'), ('S4', '공원'))):
    y = 94 + i * 58; f.box(24, y, 120, 44, f'{s}  {n}'); f.box(190, y, 110, 44, '0건', tone='rest')
    f.box(356, y, 140, 44, 'R06  이용 중', tone='shared') if s == 'S3' else f.empty(356, y, 140, 44, '없음')
    f.box(556, y, 140, 44, 까닭[s], tone='good' if s == 'S3' else 'bad')
    f.arrow(500, y + 22, 552, y + 22)
f.end(214)
f.save('DB-09_같은_0건_다른_까닭')

# ── 9.2 바깥 한 줄마다 ────────────────────────────────────────
f = Fig('바깥 한 줄마다 그 대여소만 봐요', 900, '대여소 네 줄이 각각 자기 대여만 보고 마지막 시각 하나를 받아 와 네 줄 그대로인 그림')
for x, h in ((24, '바깥 줄'), (176, '안쪽이 보는 대여'), (520, '돌아온 값')): f.head(x, 80, h)
본 = {'S1': ('R01', 'R02', 'R03', 'R07'), 'S2': ('R04', 'R05'), 'S3': ('R06',), 'S4': ()}; 끝 = {'S1': 'R07', 'S2': 'R05', 'S3': 'R06'}
for i, r in enumerate(결과('09-03')):
    y = 92 + i * 44; s = r[0]; f.box(24, y, 100, 34, s, tone='main'); f.arrow(126, y + 17, 172, y + 17)
    for j, k in enumerate(본[s]): f.box(176 + j * 66, y, 60, 34, k, tone='good' if k == 끝[s] else 'plain', size=14)
    if not 본[s]: f.empty(176, y, 126, 34, '없음')
    f.arrow(446, y + 17, 516, y + 17); f.text(522, y + 23, r[2][5:] if r[2] else 'NULL', 15, 'good' if r[2] else 'rest', True)
f.end(276)
f.save('DB-09_바깥_줄마다_한_번')

# ── 9.3 JOIN과 EXISTS ─────────────────────────────────────────
f = Fig('JOIN은 짝마다, EXISTS는 있으면 한 번', 900, '성공한 결제가 둘인 R02는 JOIN에서 두 줄, EXISTS에서 한 줄이고, 결제가 없는 R05는 둘 다 나오지 않는 비교')
assert [r[0] for r in 결과('09-04')] == ['R02', 'R03', 'R04']
for x, h, t in ((24, '대여', 'plain'), (130, '성공한 결제', 'plain'), (330, 'JOIN', 'bad'), (540, 'EXISTS', 'good')): f.head(x, 80, h)
for i, (k, ps) in enumerate((('R02', ('P02', 'P03')), ('R03', ('P04',)), ('R04', ('P05',)), ('R05', ()))):
    y = 92 + i * 42; f.box(24, y, 76, 34, k, size=14)
    for j, p in enumerate(ps): f.box(130 + j * 72, y, 66, 34, p, tone='shared', size=14); f.box(330 + j * 82, y, 76, 34, k, tone='bad' if len(ps) > 1 else 'plain', size=14)
    if ps: f.box(540, y, 76, 34, k, tone='good', size=14)
    else: f.empty(130, y, 138, 34, '없음')
f.text(330, 282, '4줄', 16, 'bad', True); f.text(540, 282, '3줄', 16, 'good', True)
f.end(294)
f.save('DB-09_JOIN과_EXISTS')

# ── 9.4 집합 연산 ─────────────────────────────────────────────
n = {r[0]: r[1] for r in 결과('09-06')}
f = Fig('같은 두 목록, 네 가지 합치기', 900, f"S1의 이용자 U1 U1 U2 U1과 S2의 이용자 U1 U3를 UNION ALL은 {n['UNION ALL']}줄, UNION은 {n['UNION']}줄, INTERSECT는 {n['INTERSECT']}줄, EXCEPT는 {n['EXCEPT']}줄로 만드는 그림")
def chips(x, y, us, tone): [f.box(x + i * 52, y, 46, 32, u, tone=tone(u, i), size=14) for i, u in enumerate(us)]
f.text(24, 88, 'S1', 15, 'main', True); chips(60, 68, ('U1', 'U1', 'U2', 'U1'), lambda u, i: 'main'); f.text(330, 88, 'S2', 15, 'shared', True); chips(366, 68, ('U1', 'U3'), lambda u, i: 'shared')
f.line(24, 116, 696, 116, 'rest', width=1)
rows = (('UNION ALL', ('U1', 'U1', 'U2', 'U1', 'U1', 'U3'), '그대로 쌓기'), ('UNION', ('U1', 'U2', 'U3'), '중복 지우기'), ('INTERSECT', ('U1',), '양쪽에 다'), ('EXCEPT', ('U2',), 'S1에만'))
for i, (k, us, t) in enumerate(rows):
    assert int(n[k]) == len(us); y = 128 + i * 42; f.text(24, y + 21, k, 14, 'plain', True); f.text(560, y + 21, t, 14, 'rest')
    chips(150, y, us, (lambda u, i: 'main' if i < 4 else 'shared') if k == 'UNION ALL' else (lambda u, i: 'good')); f.text(500, y + 21, f'{len(us)}줄', 15, 'good', True)
f.end(302)
f.save('DB-09_네_가지_합치기')

# ── 9.5 단계 ──────────────────────────────────────────────────
f = Fig('단계마다 줄 수를 확인할 수 있어요', 900, 'target은 대상 대여 4줄, paid는 결제가 있는 대여 3줄, 마지막 조회는 대여소 4줄인 단계 그림')
for i, (k, s, m) in enumerate((('target', '대상 대여', 4), ('paid', '결제가 있는 대여', 3), ('마지막 조회', '대여소', 4))):
    x = 24 + i * 236; f.box(x, 72, 180, 58, k, sub=s, tone='good' if i == 2 else 'main')
    for j in range(m): f.box(x + 30 + j * 32, 142, 26, 16, '', tone='good' if i == 2 else 'main')
    f.text(x + 90, 184, f'{m}줄', 16, 'good' if i == 2 else 'main', True, 'middle')
    if i < 2: f.arrow(x + 184, 101, x + 232, 101)
f.end(196)
f.save('DB-09_단계마다_줄_수')

# ── 9.5 양방향 비교 ───────────────────────────────────────────
f = Fig('한쪽만 빼 보면 빠진 줄을 놓쳐요', 900, 'INNER JOIN 결과 S1 S2에서 LEFT JOIN 결과 S1부터 S4를 빼면 0줄이지만, 반대로 빼면 S3과 S4 두 줄이 남는 그림')
def bag(x, y, us, tone): [f.box(x + i * 48, y, 42, 34, u, tone=tone, size=14) for i, u in enumerate(us)]
ㄱ, ㄴ = ('S1', 'S2'), ('S1', 'S2', 'S3', 'S4')
for i, (a, b, ta, tb) in enumerate(((ㄱ, ㄴ, 'main', 'shared'), (ㄴ, ㄱ, 'shared', 'main'))):
    y = 98 + i * 52; bag(24, y, a, ta); f.text(238, y + 22, 'EXCEPT', 14, 'rest', True); bag(316, y, b, tb); f.arrow(514, y + 17, 558, y + 17)
    f.text(566, y + 23, '0줄', 17, 'rest', True) if i == 0 else bag(566, y, ('S3', 'S4'), 'bad')
f.box(24, 70, 14, 14, '', tone='main'); f.text(44, 82, 'INNER JOIN 결과', 13, 'main', True); f.box(176, 70, 14, 14, '', tone='shared'); f.text(196, 82, 'LEFT JOIN 결과', 13, 'shared', True)
f.end(198)
f.save('DB-09_양쪽으로_빼_보기')

# ── 9.6 재귀 ──────────────────────────────────────────────────
f = Fig('방금 만든 줄로 다음 줄을 만들어요', 900, '시작 줄 1에서 하나씩 더해 5까지 만들고, 5는 조건에 안 맞아 새 줄이 없어 멈추는 그림')
for i, r in enumerate(결과('09-09')):
    x = 24 + i * 112; f.box(x, 72, 66, 48, str(r[0]), tone='main' if i == 0 else 'good', size=18); f.arrow(x + 68, 96, x + 108, 96, tone='bad' if i == 4 else 'rest')
    f.text(x + 33, 142, '시작' if i == 0 else '+1', 14, 'main' if i == 0 else 'rest', True, 'middle')
f.empty(586, 72, 110, 48, '5 < 5 거짓'); f.text(641, 142, '멈춤', 15, 'bad', True, 'middle')
f.end(156)
f.save('DB-09_줄이_줄을_만들어요')

f = Fig('한 번 돌 때마다 한 단계 내려가요', 900, '가람시 Z0에서 시작해 동부 Z1과 서부 Z2, 그다음 역 앞 Z3을 차례로 찾는 그림')
z = {r[0]: (r[1], r[2]) for r in 결과('09-10')}; 자리 = {'Z0': (330, 66), 'Z1': (210, 130), 'Z2': (450, 130), 'Z3': (210, 194)}
for a, b in (('Z0', 'Z1'), ('Z0', 'Z2'), ('Z1', 'Z3')): f.line(자리[a][0] + 70, 자리[a][1] + 42, 자리[b][0] + 70, 자리[b][1], 'rest')
for k, (x, y) in 자리.items(): f.box(x, y, 140, 42, f'{k}  {z[k][0]}', tone='main' if k == 'Z0' else 'good')
for d in (1, 2, 3): f.text(24, 92 + (d - 1) * 64, f'depth {d}', 15, 'rest', True)
f.end(248)
f.save('DB-09_단계를_따라_내려가기')

# ── 9.8 조용히 지나간 오타 ────────────────────────────────────
f = Fig('안쪽에 없으면 바깥 표에서 찾아요', 900, f"안쪽 station에 rental_id가 없어서 바깥 rental의 rental_id를 쓰게 되고, 조건이 늘 참이 되어 {결과('09-12')[0][0]}건이 모두 나오는 그림")
f.box(24, 74, 200, 54, 'rental_id', sub='안쪽에 적은 이름', tone='main'); f.arrow(228, 101, 284, 101)
f.empty(288, 74, 170, 54, 'station에 없음'); f.arrow(462, 101, 518, 101, tone='bad'); f.box(522, 74, 174, 54, 'rental에 있음', sub='바깥 표', tone='bad')
f.arrow(609, 130, 609, 154, tone='bad'); f.box(522, 158, 174, 44, 'R01 = R01', sub='늘 참', tone='bad'); f.arrow(518, 180, 462, 180, tone='bad')
f.box(288, 158, 170, 44, f"{결과('09-12')[0][0]}건 모두", tone='bad', size=17)
f.end(212)
f.save('DB-09_바깥에서_찾은_이름')
