"""16장의 그림. 값은 _실습/results/16.*.json 에서 읽어요 (변동 값은 저장된 실행 결과)"""
import re
from 공통 import Fig, 결과
계획 = lambda k, e='pg', n=-1: '\n'.join(r[0] for r in 결과(k, e, n))
won = lambda v: f'{float(v):,.0f}'
def 찾기(p, s): return [float(x) for x in re.search(p, s, re.S).groups()]
실제줄 = r'.*?actual time=\S+ rows=(\d+)'

# ── 대표: 안쪽부터 읽기 ───────────────────────────────────────
P = 계획('16-01'); 남김, = 찾기(r'Seq Scan on rental' + 실제줄, P); 버림, = 찾기(r'Rows Removed by Filter: (\d+)', P); 정렬, = 찾기(r'Sort ' + 실제줄, P)
assert 남김 + 버림 == 100000
f = Fig('가장 안쪽 줄부터, 읽은 줄과 남긴 줄', 900, f'계획의 가장 안쪽인 Seq Scan이 100,000줄을 읽어 {남김:.0f}줄을 남기고, Sort가 20줄, Limit이 20줄을 위로 넘기는 그림')
f.text(24, 78, '계획 글자', 14, 'rest', True); f.text(330, 78, '일어난 일', 14, 'rest', True)
for i, (ind, t, tone) in enumerate(((0, 'Limit', 'plain'), (1, '-> Sort', 'plain'), (2, '-> Seq Scan', 'bad'))): f.code(40 + ind * 34, 114 + i * 56, t, tone=tone, size=16)
f.arrow(306, 236, 306, 92, tone='good')
f.box(330, 88, 60, 40, won(20), tone='good'); f.text(402, 114, '돌려줌', 15, 'plain')
f.box(330, 144, 60, 40, won(정렬), tone='good'); f.text(402, 170, f'{won(남김)}줄 중 최근 20', 15, 'plain')
f.box(330, 200, 76, 40, won(남김), tone='good'); f.box(410, 200, 286, 40, f'{won(버림)}줄 버림', tone='bad')
f.end(262)
f.save('DB-16_안쪽부터_읽기')

# ── 16.2 한 줄의 두 괄호 ──────────────────────────────────────
c1, 추정줄 = 찾기(r'Seq Scan on rental\s+\(cost=[\d.]+\.\.([\d.]+) rows=(\d+)', P); t0, t1 = 찾기(r'Seq Scan on rental.*?actual time=([\d.]+)\.\.([\d.]+) ', P)
f = Fig('앞 괄호는 추정, 뒤 괄호는 실제', 900, f'Seq Scan 줄의 앞 괄호에는 추정 비용 {c1}과 추정 {추정줄:.0f}줄, 뒤 괄호에는 실제 {t1}ms와 실제 {남김:.0f}줄, 반복 1번이 적힌 모습')
f.code(24, 92, 'Seq Scan on rental', size=16)
for x, W, h, tone, items in ((24, 280, '추정', 'shared', ((f'cost=0.00..{c1:.2f}', '비용 점수'), (f'rows={추정줄:.0f}', '내보낼 줄'))), (316, 380, '실제', 'good', ((f'time={t0:.3f}..{t1:.3f}', '밀리초'), (f'rows={남김:.0f}', '내보낸 줄'), ('loops=1', '반복')))):
    f.box(x, 110, W, 104, '', tone=tone); f.text(x + 14, 134, h, 15, tone, True); ws = (0, 170) if len(items) == 2 else (0, 172, 280)
    for i, (a, b) in enumerate(items): f.code(x + 14 + ws[i], 166, a, size=14); f.text(x + 14 + ws[i], 194, b, 14, 'rest')
f.end(232)
f.save('DB-16_두_괄호')

# ── 16.3 rows의 뜻 ────────────────────────────────────────────
m = 결과('16-02')[0]; mrows, filt = float(m[9]), float(m[10])
f = Fig('같은 rows인데 뜻이 달라요', 900, f'PostgreSQL의 rows {추정줄:.0f}은 내보낼 줄의 추정이고, MySQL 표의 rows {mrows:.0f}은 읽을 줄의 추정이라 filtered {filt}%를 곱해야 {mrows * filt / 100:.0f}줄이 되는 비교. 실제는 {남김:.0f}줄')
f.text(24, 82, 'PostgreSQL', 15.5, 'main', True); f.code(150, 82, f'rows={추정줄:.0f}', size=15.5); f.text(290, 82, '내보낼 줄', 15, 'rest')
f.box(24, 96, max(8, 추정줄 * .0067), 32, '', tone='main'); f.text(56, 118, f'{won(추정줄)}줄', 15, 'main', True)
f.text(24, 168, 'MySQL', 15.5, 'shared', True); f.code(150, 168, f'rows: {mrows:.0f}', size=15.5); f.text(290, 168, '읽을 줄', 15, 'rest'); f.code(400, 168, f'filtered: {filt:.2f}', size=15.5)
f.box(24, 182, mrows * .0067, 32, won(mrows), tone='shared'); f.arrow(24 + mrows * .0067 + 6, 198, 24 + mrows * .0067 + 70, 198, tone='shared'); f.text(24 + mrows * .0067 + 80, 204, f'{mrows * filt / 100:.0f}줄 남을 추정', 15.5, 'bad', True)
f.end(232)
f.save('DB-16_rows의_뜻')

# ── 16.4 조건의 자리 ──────────────────────────────────────────
Q = 계획('16-05'); q버림, = 찾기(r'Rows Removed by Filter: (\d+)', Q); q남김, = 찾기(r'Index Scan Backward' + 실제줄, Q)
f = Fig('구간을 좁힌 조건과 읽고 버린 조건', 900, f'시각 조건은 Index Cond라 93,000줄을 아예 읽지 않고, 대여소와 상태 조건은 Filter라 읽은 {q버림 + q남김:.0f}줄 중 {q버림:.0f}줄을 버린 비교')
for y, k, c, tone, r in ((66, 'Index Cond', '시작 시각', 'good', '93,000줄을 아예 안 읽음'), (126, 'Filter', '지역, 대여소, 상태', 'bad', f'{won(q버림 + q남김)}줄 읽고 {won(q버림)}줄 버림')):
    f.code(24, y + 28, k, tone=tone, size=16); f.box(150, y, 190, 44, c, tone='main'); f.arrow(344, y + 22, 390, y + 22, tone=tone); f.box(396, y, 300, 44, r, tone=tone)
f.end(188)
f.save('DB-16_조건의_자리')

# ── 16.5 반복 ─────────────────────────────────────────────────
L = 계획('16-06', 'mysql'); a, = 찾기(r'Index range scan on r.*?actual time=[\d.]+\.\.([\d.]+)', L); b, bl = 찾기(r'Aggregate.*?actual time=[\d.]+\.\.([\d.]+) rows=\S+ loops=(\d+)', L)
f = Fig(f'{b:.1f}ms짜리도 1,000번이면 {b * bl:.0f}ms', 900, f'바깥 읽기는 {a:g}ms를 1번, 안쪽 세기는 {b:g}ms를 {bl:.0f}번 실행해 안쪽이 {b * bl:.0f}ms로 훨씬 큰 비교')
f.text(170, 80, '한 번', 14, 'rest', True); f.text(260, 80, 'loops', 14, 'rest', True); f.text(370, 80, '곱한 시간', 14, 'rest', True)
for i, (t, v, n, tone) in enumerate((('바깥 읽기', a, 1, 'good'), ('안쪽 세기', b, bl, 'bad'))):
    y = 92 + i * 50; W = max(5, v * n * 220 / (b * bl)); f.text(24, y + 26, t, 15.5, 'plain', True); f.text(170, y + 26, f'{v:.1f}ms', 15.5, 'plain'); f.text(260, y + 26, f'× {won(n)}', 15.5, 'plain'); f.box(370, y, W, 38, '', tone=tone); f.text(380 + W, y + 26, f'{v * n:.0f}ms', 17, tone, True)
f.end(196)
f.save('DB-16_반복을_곱해요')

# ── 16.6 일찍 멈춤 ────────────────────────────────────────────
M = 계획('16-05', 'mysql'); 예상, 읽음 = 찾기(r'Index range scan.*?cost=\S+ rows=(\d+)\).*?rows=(\d+)', M)
f = Fig('20줄이 차서 일찍 멈췄어요', 900, f'끝까지 읽으면 {예상:.0f}줄이라고 추정했지만 위의 Limit이 20줄을 채워 {읽음:.0f}줄만 읽고 멈춘 그림')
f.text(24, 88, '끝까지 읽으면', 15, 'plain', True); f.box(150, 66, 440, 34, '', tone='rest', dashed=True); f.text(600, 88, f'{won(예상)}줄', 16, 'rest', True)
f.text(24, 134, '실제로 읽은 줄', 15, 'plain', True); f.box(150, 112, 6, 34, '', tone='good'); f.text(168, 134, f'{won(읽음)}줄, Limit이 멈춤', 16, 'good', True)
f.end(164)
f.save('DB-16_일찍_멈춤')

# ── 16.7 정말로 실행해요 ──────────────────────────────────────
전, 뒤 = int(결과('16-09', 'pg', 0)[0][0]), int(결과('16-09', 'pg', -1)[0][0]); 되돌림 = int(결과('16-10', 'pg', -1)[0][0]); my = int(결과('16-11', 'mysql', -1)[0][0])
f = Fig(f'계획만 보려다 {전 - 뒤}줄이 사라졌어요', 900, f'PostgreSQL에서 EXPLAIN ANALYZE DELETE를 실행하면 {전}줄이 {뒤}줄이 되고, 트랜잭션으로 감싸 되돌리면 {되돌림}줄 그대로인 비교')
for y, t, x0, x1, tone in ((72, '그냥 실행', 전, 뒤, 'bad'), (126, 'ROLLBACK', 뒤, 되돌림, 'good')):
    f.text(24, y + 26, t, 15.5, tone, True); f.box(130, y, 100, 40, f'{won(x0)}줄', tone='plain'); f.arrow(234, y + 20, 276, y + 20, tone=tone); f.box(282, y, 290, 40, '', tone='rest'); f.code(296, y + 25, 'EXPLAIN ANALYZE DELETE …', size=14.5); f.arrow(576, y + 20, 612, y + 20, tone=tone); f.box(616, y, 80, 40, f'{won(x1)}줄', tone=tone)
f.end(184)
f.save('DB-16_정말로_실행해요')

# ── 16.9 비용과 시간 ──────────────────────────────────────────
비 = [찾기(r'Limit\s+\(cost=[\d.]+\.\.([\d.]+)', s)[0] for s in (P, Q)]; 시 = [찾기(r'Execution Time: ([\d.]+)', s)[0] for s in (P, Q)]; 줄 = (100000, q버림 + q남김)
r = [비[0] / 비[1], 줄[0] / 줄[1], 시[0] / 시[1]]
f = Fig('비용이 준 만큼 빨라지지 않아요', 900, f'인덱스를 만든 뒤 비용 점수는 약 {r[0]:.0f}분의 1, 읽은 줄은 약 {r[1]:.0f}분의 1, 실행 시간은 약 {r[2]:.0f}분의 1이 된 비교')
for i, (t, a, b, v, tone) in enumerate((('비용 점수', won(비[0]), f'{비[1]:.2f}', r[0], 'shared'), ('읽은 줄', won(줄[0]), won(줄[1]), r[1], 'plain'), ('실행 시간', f'{시[0]:.1f}ms', f'{시[1]:.2f}ms', r[2], 'good'))):
    y = 66 + i * 46; f.text(24, y + 24, t, 15.5, 'plain', True); f.text(130, y + 24, f'{a} → {b}', 15, 'plain'); W = v * 250 / r[0]; f.box(320, y, W, 34, '', tone=tone); f.text(330 + W, y + 24, f'1/{v:.0f}', 16, tone, True)
f.end(214)
f.save('DB-16_비용은_시간이_아니에요')
