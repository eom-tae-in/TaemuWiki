"""10장의 그림. 값은 _실습/results/10.*.json 과 07.*.json 에서 읽어요"""
from 공통 import Fig, 결과
won = lambda v: f'{int(v):,}'

# ── 대표: 묶기와 붙이기 ───────────────────────────────────────
a = 결과('10-01'); g = 결과('07-02')
f = Fig('묶으면 두 줄, 옆에 붙이면 네 줄 그대로', 900, '대여 네 줄을 GROUP BY로 묶으면 대여소 두 줄만 남지만, 윈도 함수는 네 줄을 그대로 두고 옆 칸에 대여소 합계를 적는 비교')
f.head(24, 80, 'GROUP BY'); f.head(330, 80, 'OVER (PARTITION BY …)')
tone = {'S1': 'main', 'S2': 'shared'}
for r, y in zip(g, (112, 194)): f.row(24, y, (70, 120), (r[0], won(r[3])), tone=tone[r[0]], h=40, ends=(1,), bold=True)
for i, r in enumerate(a):
    y = 92 + i * 41; f.row(330, y, (60, 60, 80), (r[0], r[1], won(r[2])), tone='plain', h=34, ends=(2,)); f.row(540, y, (120,), (won(r[3]),), tone=tone[r[1]], h=34, ends=(0,), bold=True)
f.text(600, 82, '대여소 합계', 13, 'rest', False, 'middle')
f.end(266)
f.save('DB-10_줄을_남기고_붙이기')

# ── 10.2 순위 셋 ──────────────────────────────────────────────
r = 결과('10-02')
f = Fig('1,000원이 둘일 때 다음 번호가 달라요', 900, '요금 1,000 1,000 500 0에 ROW_NUMBER는 1 2 3 4, RANK는 1 1 3 4, DENSE_RANK는 1 1 2 3을 주는 비교')
for j, x in enumerate(r): f.box(210 + j * 118, 68, 108, 44, x[0], sub=f'{won(x[1])}원', tone='shared' if j < 2 else 'plain')
for i, k in enumerate(('ROW_NUMBER', 'RANK', 'DENSE_RANK')):
    y = 126 + i * 44; f.text(24, y + 23, k, 14.5, 'plain', True)
    for j, x in enumerate(r): f.box(210 + j * 118, y, 108, 34, str(x[2 + i]), tone='main' if j < 2 else ('good' if (i, j) in ((0, 2), (1, 2), (2, 2)) else 'plain'), size=17)
f.end(266)
f.save('DB-10_순위_세_가지')

# ── 10.3 묶음마다 최신 한 건 ─────────────────────────────────
최신 = {x[0]: x[1] for x in 결과('10-03')}
f = Fig('최근 순으로 번호를 매기고 1번만 남겨요', 900, '대여소마다 최근 순으로 번호를 매겨 S1은 R07, S2는 R05, S3은 R06이 1번으로 남는 그림')
for i, (s, ks) in enumerate((('S1', ('R07', 'R03', 'R02', 'R01')), ('S2', ('R05', 'R04')), ('S3', ('R06',)))):
    assert 최신[s] == ks[0]; y = 92 + i * 50; f.text(24, y + 26, s, 16, 'plain', True)
    for j, k in enumerate(ks): f.box(90 + j * 130, y, 116, 40, k, tone='good' if j == 0 else 'rest')
for j in range(4): f.text(148 + j * 130, 82, f'{j + 1}번', 14, 'good' if j == 0 else 'rest', True, 'middle')
f.end(246)
f.save('DB-10_1번만_남기기')

# ── 10.4 프레임 ───────────────────────────────────────────────
r = 결과('10-04')
f = Fig('시각이 같은 R03과 R04가 한꺼번에 들어와요', 900, 'R03 줄에서 RANGE는 시각이 같은 R04까지 더해 2,500원, ROWS는 R03까지만 더해 2,000원이 되는 막대')
def stack(x0, y, ks):
    x = x0
    for k in ks:
        v = {'R02': 1000, 'R03': 1000, 'R04': 500}[k]; w = v * .078; f.box(x, y, w - 3, 32, k, tone='shared' if k != 'R02' else 'plain', size=13); x += w
for x, h, t in ((100, 'RANGE (기본값)', 'bad'), (416, 'ROWS', 'good')): f.head(x, 80, h)
R = {'R02': ('R02',), 'R03': ('R02', 'R03', 'R04'), 'R04': ('R02', 'R03', 'R04')}; W = {'R02': ('R02',), 'R03': ('R02', 'R03'), 'R04': ('R02', 'R03', 'R04')}
for i, x in enumerate(r[:3]):
    y = 92 + i * 46; k = x[0]; f.text(24, y + 22, k, 15, 'plain', True); stack(100, y, R[k]); stack(416, y, W[k])
    f.text(356, y + 22, won(x[3]), 16, 'bad' if k == 'R03' else 'plain', True, 'end'); f.text(690, y + 22, won(x[4]), 16, 'good' if k == 'R03' else 'plain', True, 'end')
f.end(240)
f.save('DB-10_RANGE와_ROWS')

# ── 10.5 앞줄 보기 ────────────────────────────────────────────
r = 결과('10-06'); 시각 = {x[1]: x[2][5:] for x in 결과('10-05') if x[0] == 'U1'}
f = Fig('앞줄을 봐야 간격을 알 수 있어요', 900, 'U1의 대여 R01, R02, R04, R07에서 앞줄과의 간격이 0분, 540분, 900분이고 첫 줄은 앞줄이 없어 NULL인 그림')
for i, (k, m) in enumerate(r):
    x = 24 + i * 176; f.box(x, 76, 144, 50, k, sub=시각[k], tone='main'); f.text(x + 72, 172, 'NULL' if m is None else f'{m}분', 17, 'rest' if m is None else 'good', True, 'middle')
    if i: f.arrow(x - 2, 101, x - 30, 101)
f.text(96, 150, '앞줄 없음', 13, 'rest', False, 'middle')
f.end(186)
f.save('DB-10_앞줄과의_간격')

# ── 10.6 LAST_VALUE ───────────────────────────────────────────
r = [x for x in 결과('10-08') if x[0] == 'S1']; 지금 = r[1]
f = Fig('R03 줄에서 본 마지막 값', 900, f'S1의 요금 1,000 1,000 900 700에서 기본 프레임은 R03까지라 마지막이 {won(지금[4])}이고, 끝까지 열면 {won(지금[5])}인 비교')
for i, x in enumerate(r): f.text(258 + i * 100, 84, x[1], 14, 'main' if i == 1 else 'rest', True, 'middle')
for y, t, n, v, tone in ((96, '지금 줄까지', 2, 지금[4], 'bad'), (148, '구획 끝까지', 4, 지금[5], 'good')):
    f.text(24, y + 25, t, 15, tone, True)
    for i, x in enumerate(r):
        f.box(212 + i * 100, y, 92, 38, won(x[2]), tone=tone if i == n - 1 else 'main' if i < n else 'rest', dashed=i >= n)
    f.arrow(610, y + 19, 638, y + 19, tone=tone); f.text(694, y + 25, won(v), 17, tone, True, 'end')
f.end(202)
f.save('DB-10_마지막_값의_범위')
