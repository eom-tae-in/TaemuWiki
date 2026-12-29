"""29장의 그림. 값은 _실습/results/index_*.{mysql,pg}.txt 에서 읽어요. 다시 재면 그림도 따라 바뀌어요"""
import re
from 공통 import Fig, ROOT

def 읽기(name): return (ROOT / '_실습/results' / name).read_text()
def 시간(e):
    """{조회: {후보: (중앙값, p95, 최소, 최대)}}"""
    d, q = {}, None
    for L in 읽기(f'index_latency.{e}.txt').splitlines()[3:]:
        m = re.match(r'(.*?)\s*(그대로|후보 A|후보 B)\s+([\d.]+)\s+([\d.]+)\s+([\d.]+)\s+([\d.]+)$', L)
        q = m[1] or q; d.setdefault(q, {})[m[2]] = tuple(float(x) for x in m.groups()[2:])
    return d
def 양(e):
    """{조회: [(읽은 양, 고른 인덱스)]}"""
    d = {}
    for L in 읽기(f'index_plans.{e}.txt').splitlines()[3:8]:
        m = re.match(r'(.*?)\s+((?:[\d,]+ \([^)]*\)\s*){3})$', L); d[m[1]] = re.findall(r'([\d,]+) \(([^)]*)\)', m[2])
    return d
def 쓰기(e):
    t = 읽기(f'index_writes.{e}.txt'); d = {}
    for k, v, ms, p, kb in re.findall(r'(저장|반납)\s+(그대로|후보 A|후보 B)\s+([\d.]+)\s+([\d.]+)\s+(\d+)', t): d[k, v] = (float(ms), float(p), int(kb))
    for v, mb in re.findall(r'(그대로|후보 A|후보 B)\s+([\d.]+)   ', t.split('■')[1]): d['공간', v] = float(mb)
    return d
M, P, MQ, PQ, MW, PW = 시간('mysql'), 시간('pg'), 양('mysql'), 양('pg'), 쓰기('mysql'), 쓰기('pg')
T = '대여소의 최근 반납 20건'; V = ('그대로', '후보 A', '후보 B')

# ── 대표 그림 ────────────────────────────────────────────────
f = Fig('인덱스 하나로 얻은 것과 낸 것', 900, 'MySQL에서 후보 A를 더하자 조회가 짧아지고, 반납 저장은 길어지고, 디스크는 조금 늘고, 지울 때는 순서가 필요한 그림')
f.text(196, 76, 'MySQL. 위는 인덱스가 없을 때, 아래는 있을 때', 13, 'rest')
rows = [('느린 조회 한 번', '최근 반납 20건', M[T]['그대로'][0], M[T]['후보 A'][0], 'ms', 'good', '얻었어요'),
        ('반납 1,000건 저장', '낸 것: 시간', MW['반납', '그대로'][0], MW['반납', '후보 A'][0], 'ms', 'bad', '느려졌어요'),
        ('디스크', '낸 것: 공간', MW['공간', '그대로'], MW['공간', '후보 A'], 'MB', 'shared', '조금 늘었어요')]
y = 88
for n, s, a, b, u, t, r in rows:
    k = 330 / max(a, b)
    f.text(24, y + 22, n, 15, 'plain', True); f.text(24, y + 42, s, 13, 'rest')
    for i, (v, tone) in enumerate(((a, 'rest'), (b, t))):
        f.bar(196, y + 2 + i * 27, max(v * k, 6), 23, '', tone); f.text(196 + max(v * k, 6) + 8, y + 19 + i * 27, f'{v:.1f}{u}' if v >= 1 else f'{v:.2f}{u}', 14, 'plain' if tone == 'rest' else t, tone != 'rest')
    f.text(696, y + 32, r, 14, t, True, 'end'); y += 70
f.text(24, y + 22, '되돌리기', 15, 'plain', True); f.text(24, y + 42, '낸 것: 순서', 13, 'rest')
f.box(196, y + 6, 500, 40, '바로 못 지워요. 외래키용 인덱스가 먼저예요', tone='shared', size=14, bold=False)
f.end(y + 50)
f.save('DB-29_얻은_것과_낸_것')

# ── 29.1 스무 줄 ─────────────────────────────────────────────
f = Fig('2분마다 두 건씩, 10의 배수 번호는 이용 중이에요', 900, '12시 38분부터 12시 18분까지 2분마다 두 건씩 스물두 건이 있고, 이용 중인 R037750과 R037740을 빼면 스무 건이 남는 그림')
y = 60
for n in (37758, 37756, 0, 37750, 0, 37740, 37738):
    if not n: f.text(196, y + 12, '⋮', 16, 'rest', True, 'middle'); y += 22; continue
    m = (n % 1000 // 2) * 2
    f.text(118, y + 21, f'{m // 60:02d}:{m % 60:02d}', 15, 'rest')
    for k, r in enumerate((n + 1, n)):
        빠짐 = r % 10 == 0
        f.box(186 + k * 212, y, 200, 32, f'R{r:06d}' + (' 이용 중' if 빠짐 else ''), tone='rest' if 빠짐 else 'main', size=14, dashed=빠짐, bold=not 빠짐)
    y += 38
f.text(118, y + 16, '번호 22개 − 이용 중 2개 = 20줄', 14, 'plain', True)
f.end(y + 22)
f.save('DB-29_스무_줄의_모양')

# ── 29.2 이미 있는 인덱스 ────────────────────────────────────
f = Fig('아무것도 안 만들었는데 MySQL에는 하나가 더 있어요', 900, 'MySQL에는 기본 키와 외래키용 인덱스가, PostgreSQL에는 기본 키만 있는 비교')
for x, n in ((24, 'MySQL'), (372, 'PostgreSQL')):
    f.panel(x, 58, 324, 176, n)
    f.box(x + 14, 94, 296, 54, 'tenant_id, rental_id', sub='기본 키가 만든 것', tone='plan', code=True, size=13)
f.box(38, 162, 296, 54, 'tenant_id, station_id', sub='외래키 때문에 저절로 생긴 것', tone='shared', code=True, size=13)
f.box(386, 162, 296, 54, '없음', sub='외래키가 인덱스를 만들지 않아요', tone='rest', dashed=True, size=14)
f.end(236)
f.save('DB-29_이미_있는_인덱스')

# ── 29.3 줄 순서 ─────────────────────────────────────────────
f = Fig('마지막 20줄을 찾으려고 몇 줄을 지나갈까요?', 900, '후보 A는 원하는 줄만 붙어 있어 20줄을 읽고, 후보 B는 같은 시각대의 다른 대여소 40줄과 이용 중 2줄을 지나 62줄을 읽는 그림')
k = 9.6
f.head(24, 78, '후보 A', '지역, 대여소, 상태, 시각, 번호 순서', 'main'); f.bar(24, 108, 20 * k, 40, '찾는 20줄', 'good'); f.text(24 + 20 * k + 12, 133, '원하는 줄만 붙어 있어요', 14, 'good')
f.head(24, 184, '후보 B', '지역, 시각, 대여소, 상태, 번호 순서', 'main'); f.bar(24, 214, 40 * k, 40, '같은 날 더 늦게 출발한 S2의 40줄', 'rest'); f.bar(24 + 40 * k + 3, 214, 22 * k, 40, '찾는 20줄과 이용 중 2줄', 'good', size=13)
f.text(24, 278, '왼쪽이 가장 늦은 시각이에요', 13, 'rest')
f.end(284)
f.save('DB-29_후보의_줄_순서')

# ── 29.5 읽은 양 ─────────────────────────────────────────────
f = Fig('후보마다 도와주는 조회가 달라요', 900, 'MySQL에서 다섯 조회가 살펴본 줄 수를 그대로, 후보 A, 후보 B로 나란히 놓은 표. 크게 줄어든 칸만 초록')
X = (276, 418, 560)
for x, n in zip(X, V): f.text(x + 66, 74, n, 15, 'plain', True, 'middle')
y = 86
for q in MQ:
    f.text(24, y + 24, q, 15, 'plain', q == T); first = int(MQ[q][0][0].replace(',', ''))
    for x, (n, how) in zip(X, MQ[q]):
        v = int(n.replace(',', '')); good = v * 4 < first
        f.box(x, y, 132, 36, n + '줄', tone='good' if good else 'rest', size=15, bold=good)
    y += 44
f.end(y - 4)
f.save('DB-29_살펴본_양')

f = Fig('같은 후보 B인데 정렬하는 양이 달라요', 900, '지역 전체의 최근 20건을 찾을 때 MySQL은 일주일치 5,600줄을 모두 읽고 정렬하고, PostgreSQL은 시각이 같은 줄끼리만 정렬해 21줄에서 멈추는 계획')
f.cols(74, '제품', '계획에서 볼 곳', '읽은 줄')
y = f.duo(84, 'MySQL', '[[Sort]]: rental.started_utc DESC, …\n… index range scan … using idx_b …', '5,600줄\n모두 읽고 정렬', 'shared')
y = f.duo(y, 'PostgreSQL', '[[Incremental Sort]]\nPresorted Key: started_utc', '21줄\n20줄이 차면 멈춤', 'good')
f.end(y)
f.save('DB-29_남은_정렬')

# ── 29.6 번갈아 재기 ─────────────────────────────────────────
f = Fig('바쁜 순간이 한쪽에만 쏠리지 않게 섞어요', 900, '몰아서 재면 컴퓨터가 바쁜 순간이 후보 B에만 걸리고, 섞어서 재면 셋이 나눠 겪는 비교')
f.bar(503, 62, 146, 196, '', 'bad'); f.text(576, 80, '컴퓨터가 바쁜 순간', 13, 'bad', True, 'middle')
f.text(24, 118, '몰아서 재기', 14, 'plain', True); f.text(24, 202, '섞어서 재기', 14, 'plain', True)
C = {'그': 'rest', 'A': 'main', 'B': 'shared'}
for y, s in ((96, '그그그그AAAABBBB'), (180, '그A BB그AA그B B그A'.replace(' ', ''))):
    for i, c in enumerate(s): f.bar(130 + i * 47, y, 44, 34, '그대로' if c == '그' else c, C[c], size=13)
f.text(130, 150, 'B만 느리게 나와요', 13, 'bad'); f.text(130, 234, '셋이 나눠 겪어서 비교는 공정해요', 13, 'good')
f.end(262)
f.save('DB-29_번갈아_재기')

f = Fig('A와 B의 차이는 흔들림보다 작아요', 900, '느린 조회의 중앙값과 p95를 막대로 그려, 그대로보다 두 후보가 훨씬 짧고 두 후보끼리는 거의 같은 그래프')
y = 66
for e, D in (('MySQL', M), ('PostgreSQL', P)):
    k = 430 / D[T]['그대로'][1]; f.text(24, y + 14, e, 15, 'plain', True); y += 24
    for v, t in zip(V, ('rest', 'main', 'shared')):
        md, p, lo, hi = D[T][v]; f.text(24, y + 18, v, 14, 'rest'); f.bar(92, y + 2, max(md * k, 5), 22, '', t); f.line(92 + md * k, y + 13, 92 + p * k, y + 13, t); f.line(92 + p * k, y + 6, 92 + p * k, y + 20, t)
        f.text(92 + p * k + 10, y + 18, f'{md:.1f}ms, p95 {p:.1f}ms' if md >= 1 else f'{md:.2f}ms, p95 {p:.2f}ms', 13, 'plain', v == '그대로'); y += 30
    y += 8
f.text(24, y + 14, '막대는 중앙값, 가는 선 끝은 p95', 13, 'rest')
f.end(y + 20)
f.save('DB-29_잰_시간')

# ── 29.6 한 번만 재면 ────────────────────────────────────────
a, b = M[T]['그대로'], M[T]['후보 A']; lo, mid, hi = a[2] / b[3], a[0] / b[0], a[3] / b[2]
f = Fig('한 번씩만 쟀다면 몇 배라고 썼을까요?', 900, '200번 가운데 가장 불리한 값끼리 고르면 약 6배, 중앙값끼리는 약 15배, 가장 유리한 값끼리는 약 43배가 되는 막대')
y = 64
for n, x, s, t in (('불리한 값끼리', lo, f'{a[2]:.1f}ms ÷ {b[3]:.1f}ms', 'rest'), ('중앙값끼리', mid, f'{a[0]:.1f}ms ÷ {b[0]:.1f}ms', 'good'), ('유리한 값끼리', hi, f'{a[3]:.1f}ms ÷ {b[2]:.1f}ms', 'bad')):
    f.text(24, y + 20, n, 14, 'plain', True); f.bar(130, y + 2, x / hi * 330, 28, '', t); f.text(130 + x / hi * 330 + 10, y + 21, f'{x:.0f}배', 15, t if t != 'rest' else 'plain', True); f.text(696, y + 21, s, 13, 'rest', anchor='end'); y += 40
f.end(y)
f.save('DB-29_한_번만_재면')

# ── 29.7 쓰기 ────────────────────────────────────────────────
f = Fig('반납할 때 인덱스의 줄도 자리를 옮겨요', 900, '대여 1,000건을 저장하고 반납으로 바꿀 때 생긴 로그의 양을 그대로, 후보 A, 후보 B로 비교한 막대')
y = 66; k = 330 / max(v[2] for d in (MW, PW) for x, v in d.items() if x[0] != '공간')
for e, D in (('MySQL', MW), ('PostgreSQL', PW)):
    f.text(24, y + 14, e, 15, 'plain', True); y += 22
    for job, tag in (('저장', '저장 1,000건'), ('반납', '반납 1,000건')):
        f.text(24, y + 38, tag, 14, 'rest')
        for v, t in zip(V, ('rest', 'main', 'shared')):
            kb = D[job, v][2]; f.text(130, y + 15, v, 13, 'rest'); f.bar(190, y + 1, kb * k, 18, '', t); f.text(190 + kb * k + 8, y + 15, f'{kb}KB', 13, 'plain'); y += 22
        y += 8
    y += 4
f.end(y)
f.save('DB-29_쓰기의_값')

# ── 29.8 기간 ────────────────────────────────────────────────
f = Fig('기간을 넓히면 이득이 줄다가 사라져요', 900, '1일, 7일, 30일, 100일로 기간을 넓혔을 때 그대로와 후보 A의 중앙값 막대. MySQL은 30일부터 인덱스를 고르지 않음')
R = re.findall(r'(\d+)일\s+([\d,]+)\s+([\d.]+) \(([^)]*)\)\s+([\d.]+) \(([^)]*)\)', 읽기('index_width.mysql.txt')); k = 300 / max(float(r[2]) for r in R); y = 66
f.text(170, y + 8, 'MySQL의 중앙값. 회색은 그대로, 파랑은 후보 A', 13, 'rest'); f.text(696, y + 8, '고른 인덱스', 13, 'rest', anchor='end'); y += 16
for d, n, a, ka, b, kb in R:
    f.text(24, y + 20, f'{d}일', 15, 'plain', True); f.text(24, y + 38, f'{n}줄', 13, 'rest')
    for i, (v, t) in enumerate(((a, 'rest'), (b, 'main'))): f.bar(170, y + 3 + i * 21, float(v) * k, 18, '', t); f.text(170 + float(v) * k + 8, y + 17 + i * 21, f'{v}ms', 13, 'plain')
    f.text(696, y + 28, 'idx_a' if kb == 'idx_a' else '기본 키', 14, 'good' if kb == 'idx_a' else 'shared', True, 'end'); y += 52
f.end(y)
f.save('DB-29_기간이_넓어지면')

# ── 29.9 되돌리기 ────────────────────────────────────────────
f = Fig('MySQL에서 후보 A를 되돌리는 세 단계', 900, '바로 지우면 외래키 때문에 거절되고, 숨기면 계획만 예전으로 돌아가고, 외래키용 인덱스를 만든 뒤에는 지울 수 있는 SQL과 결과')
f.cols(74, '한 일', '실행한 SQL', '결과')
y = f.duo(84, '바로 지우기', '[[DROP INDEX idx_a]] ON rental', '거절\nERROR 1553', 'bad')
y = f.duo(y, '먼저 숨기기', 'ALTER TABLE rental\n  ALTER INDEX idx_a [[INVISIBLE]]', '예전 계획\n조회만 원래대로', 'shared')
y = f.duo(y, '대신 만들고 지우기', '[[CREATE INDEX fk_station]] ON rental (…)\nDROP INDEX idx_a ON rental', '성공\n외래키도 그대로', 'good')
f.end(y)
f.save('DB-29_되돌리는_길')
