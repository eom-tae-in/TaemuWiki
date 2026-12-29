"""18장의 그림. 값은 _실습/results/18.*.json 에서 읽어요 (변동 값은 저장된 실행 결과)"""
import re
from 공통 import Fig, 결과
계획 = lambda k, e='pg', n=-1: '\n'.join(r[0] for r in 결과(k, e, n))
won = lambda v: f'{float(v):,.0f}'
def 찾기(p, s): return [float(x) for x in re.search(p, s, re.S).groups()]
ms = lambda v: f'{v:.0f}ms' if v >= 10 else f'{v:.1f}ms' if v >= .1 else f'{v:.2f}ms'
위 = lambda k, e, n=-1: (찾기(r'Execution Time: ([\d.]+)', 계획(k, e, n)) if e == 'pg' else 찾기(r'actual time=[\d.]+\.\.([\d.]+)', 계획(k, e, n)))[0]
def 읽은(k, e, n=-1):
    s = 계획(k, e, n)
    if e == 'mysql': return 찾기(r'ndex range scan on rental.*?rows=\d+\) \(actual time=\S+ rows=(\d+)', s)[0]
    m = re.search(r'Removed by Filter: (\d+)', s); return 찾기(r'Index (?:Only )?Scan.*?actual time=\S+ rows=(\d+)', s)[0] + (float(m[1]) if m else 0)

# ── 대표: 읽고 버리기 ─────────────────────────────────────────
o, c = 읽은('18-01', 'mysql', 1), 읽은('18-06', 'mysql'); to, tc = 위('18-01', 'mysql', 1), 위('18-06', 'mysql')
f = Fig('같은 20줄인데 읽은 줄은 2,000배', 900, f'2,001번째 페이지를 OFFSET으로 열면 {o:.0f}줄을 읽어 40,000줄을 버리고, 마지막에 본 줄 다음부터 찾으면 {c:.0f}줄만 읽는 비교')
f.text(24, 84, '건너뛰라고 하면', 15.5, 'bad', True); f.box(24, 96, 540, 44, '40,000줄 읽고 버림', tone='bad'); f.box(568, 96, 40, 44, '20', tone='good'); f.text(696, 124, ms(to), 18, 'bad', True, 'end')
f.text(24, 176, '이 줄 다음을 물으면', 15.5, 'good', True); f.box(24, 188, 540, 44, '안 읽음', tone='rest', dashed=True); f.box(568, 188, 40, 44, '20', tone='good'); f.text(696, 216, ms(tc), 18, 'good', True, 'end')
f.end(252)
f.save('DB-18_읽고_버려요')

# ── 18.2 동률 ─────────────────────────────────────────────────
P = [[r[0] for r in 결과('18-02', 'mysql', n)] for n in (0, 1, 2)]; Q = [[r[0] for r in 결과('18-03', 'mysql', n)] for n in (0, 1, 2)]
본 = sum(P, []); 빠짐 = [i for i in range(1, 13) if str(i) not in 본]
f = Fig('시각이 모두 같으면 두 번 나오는 줄이 생겨요', 900, f'같은 시각의 12줄을 네 개씩 넘기면 7, 8, 9, 10이 두 번 나오고 {빠짐}이 한 번도 안 나오지만, 번호까지 정렬하면 12부터 1까지 한 번씩 나오는 비교')
for j in range(3): f.text(140 + j * 188 + 86, 78, f'{j + 1}페이지', 14, 'rest', True, 'middle')
for y, t, pages, s in ((90, '시각만', P, '1, 2, 3, 4 빠짐'), (146, '시각과 번호', Q, '모두 한 번씩')):
    bad = pages is P; f.text(24, y + 26, t, 15, 'bad' if bad else 'good', True)
    for j, pg in enumerate(pages):
        for i, v in enumerate(pg): f.box(140 + j * 188 + i * 44, y, 40, 40, v, tone='bad' if 본.count(v) > 1 and bad else 'good' if not bad else 'plain', size=15)
f.text(140, 214, '빨강은 두 번 나온 줄. 1, 2, 3, 4는 안 나옴', 14.5, 'bad', True)
assert 빠짐 == [1, 2, 3, 4]
f.end(232)
f.save('DB-18_자리를_바꾸는_줄')

# ── 18.3 이 줄 다음 ───────────────────────────────────────────
가, 나, 다 = (결과('18-10', 'mysql', n) for n in (0, 1, 2)); hm = lambda s: s[11:16]
f = Fig('책갈피는 시각과 번호 두 값', 900, '첫 페이지의 마지막 줄 R037739 12시 18분을 책갈피로 두면, 시각이 같고 번호가 작은 R037738과 더 이른 R037737부터가 다음 페이지인 그림')
f.text(24 + 104, 80, '본 줄', 14, 'rest', True, 'middle'); f.text(464, 80, '다음 페이지', 14, 'good', True, 'middle')
줄 = [(r, 'rest') for r in 가] + [(r, 'good') for r in 다]
for i, (r, t) in enumerate(줄): f.box(24 + i * 104 + (0 if i < 2 else 128), 92, 98, 50, r[0], sub=hm(r[1]), tone=t, size=14.5)
f.box(246, 96, 90, 42, '책갈피', tone='shared'); f.line(228, 117, 246, 117, 'shared')
f.text(364, 172, '시각은 같고', 14, 'good'); f.text(364, 190, '번호가 작음', 14, 'good'); f.text(466, 172, '시각이 더 이름', 14, 'good')
f.line(364, 148, 454, 148, 'good', width=3); f.line(466, 148, 660, 148, 'good', width=3)
f.end(206)
f.save('DB-18_이_줄_다음')

# ── 18.3 세 가지 꼴 ───────────────────────────────────────────
f = Fig('뜻은 같은데 읽은 줄이 달라요', 900, '묶음 비교는 MySQL이 40,020줄, PostgreSQL이 20줄을 읽고, OR로 풀면 반대이며, 구간을 먼저 자르면 둘 다 20줄 안팎만 읽는 비교')
f.text(420, 78, 'MySQL', 14, 'rest', True); f.text(570, 78, 'PostgreSQL', 14, 'rest', True)
for i, (t, code, a, b) in enumerate((('묶음 비교', '(a, b) < (?, ?)', ('18-04', 'mysql', 0), ('18-05', 'pg', 0)), ('OR로 풀기', 'a < ? OR (a = ? AND b < ?)', ('18-04', 'mysql', 1), ('18-05', 'pg', 1)), ('구간 먼저', 'a <= ? AND (a < ? OR b < ?)', ('18-06', 'mysql', -1), ('18-06', 'pg', -1)))):
    y = 90 + i * 50; f.text(24, y + 26, t, 15.5, 'plain', True); f.code(128, y + 26, code, size=14.5)
    for x, k in ((420, a), (570, b)): v = 읽은(*k); f.box(x, y, 126, 40, f'{won(v)}줄', tone='bad' if v > 1000 else 'good')
f.end(248)
f.save('DB-18_세_가지_꼴')

# ── 18.4 밀리고 당겨지고 ──────────────────────────────────────
f = Fig('줄이 끼어들면 겹치고, 지워지면 빠져요', 900, '9, 8, 7을 본 뒤 10이 들어오면 두 번째 페이지가 7, 6, 5가 되어 7이 겹치고, 9가 지워지면 5, 4, 3이 되어 6이 빠지는 그림')
for x, t in ((130, '1페이지'), (300, '사이에'), (450, '2페이지')): f.text(x, 78, t, 14, 'rest', True)
for y, h, ev, pg, dup, msg in ((90, '새 줄', '10 들어옴', (7, 6, 5), 7, '7이 또 나옴'), (144, '지움', '9 지워짐', (5, 4, 3), None, '6을 못 봄')):
    f.text(24, y + 26, h, 15.5, 'plain', True)
    for i, v in enumerate((9, 8, 7)): f.box(130 + i * 46, y, 42, 40, str(v), tone='main')
    f.box(300, y, 124, 40, ev, tone='shared')
    for i, v in enumerate(pg): f.box(450 + i * 46, y, 42, 40, str(v), tone='bad' if v == dup else 'main')
    f.text(604, y + 26, msg, 15.5, 'bad', True)
f.end(204)
f.save('DB-18_밀리고_당겨져요')

# ── 18.5 이전 페이지 ──────────────────────────────────────────
r7 = [r[0] for r in 결과('18-07')]
f = Fig('뒤집어 고르고, 다시 뒤집어 보여 줘요', 900, '지금 페이지의 첫 줄 R037737에서 오래된 순으로 가까운 다섯 줄을 고른 뒤 최근 순으로 되돌리는 그림')
for y, t, rs, tone in ((68, '안쪽: 가까운 것부터', r7[::-1], 'shared'), (128, '바깥: 최근 것부터', r7, 'good')):
    f.text(24, y + 26, t, 15, tone, True); [f.box(190 + i * 101, y, 95, 40, v, tone=tone, size=14.5) for i, v in enumerate(rs)]
f.end(188)
f.save('DB-18_이전_페이지')

# ── 18.6 세는 값 ──────────────────────────────────────────────
항목 = (('목록 20줄만', '18-01', 0), ('건수를 따로', '18-08', 0), ('목록에 건수 붙이기', '18-08', 1), ('1,001개까지만', '18-08', 2))
V = [[위(k, e, n) for _, k, n in 항목] for e in ('mysql', 'pg')]
f = Fig('총 건수가 목록보다 비싸요', 900, 'MySQL과 PostgreSQL에서 목록 20줄, 건수 따로 세기, 목록에 건수 붙이기, 1,001개까지만 세기의 시간 비교. ' + ', '.join(f'{t} {ms(a)} / {ms(b)}' for (t, _, _), a, b in zip(항목, *V)))
f.text(200, 78, 'MySQL', 14, 'rest', True); f.text(470, 78, 'PostgreSQL', 14, 'rest', True); S = 170 / max(V[0] + V[1])
for i, (t, _, n) in enumerate(항목):
    y = 90 + i * 42; f.text(24, y + 21, t, 15, 'plain', True)
    for x, vs in ((200, V[0]), (470, V[1])): tone = 'good' if i in (0, 3) else 'bad'; W = max(4, vs[i] * S); f.box(x, y, W, 30, '', tone=tone); f.text(x + W + 8, y + 21, ms(vs[i]), 15, tone, True)
f.end(264)
f.save('DB-18_세는_값')

# ── 18.7 번호만 먼저 ──────────────────────────────────────────
t9 = 위('18-09', 'mysql')
f = Fig('버릴 줄은 표까지 가지 않게', 900, f'바로 OFFSET을 쓰면 40,020번 표에 다녀와 {to:.0f}ms, 번호만 먼저 찾으면 표에는 20번만 다녀와 {t9:.0f}ms인 비교')
for y, t, b, v, tone in ((70, '바로 읽기', '40,020번', to, 'bad'), (124, '번호만 먼저', '20번', t9, 'good')):
    f.text(24, y + 27, t, 15.5, tone, True); f.box(130, y, 210, 42, '인덱스 40,020줄', tone='main'); f.arrow(344, y + 21, 396, y + 21, tone=tone); f.box(402, y, 170, 42, f'표에 {b}', tone=tone); f.text(696, y + 28, ms(v), 18, tone, True, 'end')
f.end(184)
f.save('DB-18_번호만_먼저')

# ── 18.8 시각만 책갈피로 ──────────────────────────────────────
f = Fig('같은 12:18의 한 줄을 건너뛰었어요', 900, '첫 페이지가 R037739에서 끝났을 때 시각만 비교하면 같은 12시 18분의 R037738을 건너뛰어 R037737부터 나오고, 번호까지 비교하면 R037738부터 나오는 비교')
f.text(130, 78, '첫 페이지 끝', 14, 'rest', True); f.text(300, 78, '다음 페이지', 14, 'rest', True)
for y, t, rs, tone in ((90, '시각만', 나, 'bad'), (152, '시각과 번호', 다, 'good')):
    f.text(24, y + 30, t, 15, tone, True); f.box(130, y, 110, 48, 가[1][0], sub=hm(가[1][1]), tone='rest', size=14.5); f.arrow(244, y + 24, 292, y + 24, tone=tone)
    xs = [r for r in rs][:2] if tone == 'bad' else rs
    if tone == 'bad': f.empty(300, y, 126, 48, f'{다[0][0]} 빠짐')
    for i, r in enumerate(xs): f.box(300 + (i + (1 if tone == 'bad' else 0)) * 134, y, 126, 48, r[0], sub=hm(r[1]), tone='plain' if tone == 'bad' else 'good', size=14.5)
f.end(218)
f.save('DB-18_시각만_쓰면')
