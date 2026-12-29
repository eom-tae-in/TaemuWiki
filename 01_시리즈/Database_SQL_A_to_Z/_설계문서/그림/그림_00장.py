"""00장, 로드맵, 실습 안내의 그림. 00장의 값은 _실습/results/00.mysql.json 에서 읽어요"""
import json
from 공통 import Fig, ROOT
_R = json.loads((ROOT / '_실습/results/00.mysql.json').read_text())['results']
결과 = lambda k: [r for r in _R[k] if r['kind'] == 'rows'][-1]['rows']
원 = lambda v: '' if v is None else f'{int(v):,}'
대여 = [(r[0], 원(r[3])) for r in 결과('00-04')]; 짝 = [(r[0], 원(r[1]), 원(r[3])) for r in 결과('00-06')]
_, 건, 부푼, 겹친 = (원(v) for v in 결과('00-07')[0]); 정답 = 원(결과('00-05')[0][1])

# ── 00장 대표: 한 건이 두 줄 ───────────────────────────────────
f = Fig('요금은 그대로, 줄만 늘었어요', 900, f'대여 네 줄의 요금 합계는 {정답}원인데, 결제를 붙이자 R02가 두 줄이 되어 합계가 {부푼}원이 된 전과 후')
f.head(24, 78, '대여만'); y = f.table(24, 86, (90, 110), ('대여', '요금'), 대여, ends=(1,)); f.text(214, 262, f'합계 {정답}', 18, 'good', True, 'end')
f.arrow(244, 160, 330, 160, '결제를 붙임')
f.head(352, 78, '대여와 결제'); f.table(352, 86, (90, 110, 130), ('대여', '요금', '결제'), 짝, tones=['bad' if r[0] == 'R02' else '' for r in 짝], ends=(1, 2)); f.text(552, 296, f'합계 {부푼}', 18, 'bad', True, 'end')
f.end(304)
f.save('DB-00_한_건이_두_줄')

# ── 0.2 중복을 지우면 ─────────────────────────────────────────
f = Fig('이번에는 다른 대여까지 지워졌어요', 900, f'다섯 줄의 요금에서 같은 금액을 지우면 1,000과 500과 0만 남아 합계가 {겹친}원이 되는 그림. R03은 다른 대여인데 금액이 같아서 사라짐')
for i, (r, v, _) in enumerate(짝):
    y = 72 + i * 36; f.row(24, y, (90, 110), (r, v), tone='rest' if i in (1, 2) else 'plain', ends=(1,))
    if i in (1, 2): f.text(240, y + 19, '같은 1,000이라 지움', 14, 'bad', True)
    else: f.arrow(228, y + 14, 446, y + 14); f.row(452, y, (110,), (v,), tone='main', ends=(0,))
f.text(562, 274, f'합계 {겹친}', 18, 'bad', True, 'end')
f.end(282)
f.save('DB-00_다른_대여까지_지움')

# ── 0.3 접고 붙이기 ───────────────────────────────────────────
f = Fig('결제를 먼저 대여마다 한 줄로 접어요', 900, 'R02의 결제 600원과 400원을 1,000원 한 줄로 접은 다음 대여에 붙이면 네 줄 그대로이고 요금 합계 2,500원, 결제 합계 2,200원이 되는 그림')
f.head(24, 78, '결제'); 접힘 = {}
rows = [(r, p) for r, _, p in 짝 if p]
for i, (r, p) in enumerate(rows): f.row(24, 90 + i * 34, (60, 80), (r, p), tone='shared' if r == 'R02' else 'plain', ends=(1,)); 접힘[r] = 접힘.get(r, 0) + int(p.replace(',', ''))
f.arrow(170, 150, 226, 150, '접기')
f.head(234, 78, '대여마다 한 줄')
for i, (r, p) in enumerate(접힘.items()): f.row(234, 90 + i * 34, (60, 90), (r, 원(p)), tone='shared' if r == 'R02' else 'plain', ends=(1,))
f.arrow(390, 150, 446, 150, '붙이기')
f.head(454, 78, '대여, 요금, 낸 돈')
for i, (r, v) in enumerate(대여): f.row(454, 90 + i * 34, (60, 90, 90), (r, v, 원(접힘.get(r, 0))), tone='good', ends=(1, 2))
f.text(604, 252, 정답, 17, 'good', True, 'end'); f.text(694, 252, 원(sum(접힘.values())), 17, 'good', True, 'end'); f.text(464, 252, '합계', 15, 'plain', True)
f.end(260)
f.save('DB-00_접고_붙이기')

# ── 0.5 거름망 셋 ─────────────────────────────────────────────
f = Fig('거름망 셋을 지나면 네 줄이 남아요', 900, '대여 여덟 줄에서 지역 조건이 B의 R02를, 반납 조건이 R06을, 날짜 조건이 R01과 R07을 걸러서 R02, R03, R04, R05 네 줄이 남는 그림')
전 = [(r[0], r[1], r[6]) for r in 결과('00-01')]; 갑 = {r[0] for r in 결과('00-02')}; 을 = {r[0] for r in 결과('00-03')}; 병 = {r[0] for r in 결과('00-04')}
for x, h in ((24, '대여표'), (206, 'A 지역만'), (376, '반납한 것만'), (546, '5월 18일만')): f.text(x + 4, 82, h, 15, 'plain', True)
for i, (t, r, v) in enumerate(전):
    y = 94 + i * 33; f.row(24, y, (34, 56, 62), (t, r, 원(v) or 'NULL'), ends=(2,), h=26)
    ok = [t == 'A', t == 'A' and r in 을, t == 'A' and r in 병]
    for j, x in enumerate((206, 376, 546)):
        if j and not ok[j - 1]: break
        if ok[j]: f.bar(x, y, 150, 26, r, tone='good' if j == 2 else 'main', size=14)
        else: f.empty(x, y, 150, 26, r)
f.end(364)
f.save('DB-00_거름망_셋')

# ── 0.5 하루의 경계 ───────────────────────────────────────────
f = Fig('한국의 5월 18일은 UTC로 전날 15시에 시작해요', 900, '한국 시각 5월 18일 0시부터 24시까지가 UTC로는 5월 17일 15시부터 5월 18일 15시까지이고, R01은 1초 전, R02는 시작 시각, R05는 끝나기 1초 전, R07은 다음 날 0시인 시간표')
a, b = 190, 530
f.bar(a, 116, b - a, 44, '한국의 5월 18일', tone='good')
for x, k, u in ((a, '5/18 0시', '5/17 15시'), (b, '5/19 0시', '5/18 15시')):
    f.line(x, 96, x, 184, 'plain'); f.text(x, 88, k, 14, 'good', True, 'middle'); f.text(x, 202, u, 14, 'main', True, 'middle')
f.text(24, 88, '한국 시각', 14, 'good', True); f.text(24, 202, 'UTC(저장된 값)', 14, 'main', True)
for x, n, s, t in ((a - 62, 'R01', '1초 전', 'rest'), (a + 48, 'R02', '정각', 'good'), (b - 48, 'R05', '1초 전', 'good'), (b + 62, 'R07', '정각', 'rest')): f.box(x - 40, 220, 80, 46, n, sub=s, tone=t, size=14)
f.end(272)
f.save('DB-00_하루의_경계')

# ── 0.7 누구와 이야기 ─────────────────────────────────────────
f = Fig('접속 하나가 대화 하나예요', 900, 'mysql 창 두 개와 자바 서버가 각각 다른 세션으로 MySQL 서버에 접속하고, 서버 안의 데이터베이스 dblab에 표 세 개가 있는 그림')
f.text(100, 82, '클라이언트', 14, 'rest', anchor='middle'); f.text(290, 82, '세션', 14, 'rest', anchor='middle')
for i, (n, t) in enumerate((('터미널 1', 'main'), ('터미널 2', 'shared'), ('자바 서버', 'plain'))):
    y = 94 + i * 58; f.box(24, y, 150, 44, n, tone=t, size=14); f.arrow(174, y + 22, 398, y + 22, f'{211 + i}번', tone=t)
f.panel(400, 70, 296, 190, 'DBMS  MySQL 서버', 'plain'); f.panel(418, 106, 260, 140, '데이터베이스  dblab', 'good')
for i, n in enumerate(('station', 'rental', 'payment_attempt')): f.box(434, 138 + i * 34, 228, 28, n, size=13)
f.end(266)
f.save('DB-00_접속은_대화')

# ── 세 갈래 길 ───────────────────────────────────────────────
f = Fig('어디서 시작해도 길은 이어져요', 900, '1부부터 8부까지의 지도. 첫 입문은 00장에서 11장까지, SQL 문제 풀이는 04장에서 11장과 18장, 서버 개발은 12장에서 31장까지 읽는 세 갈래 길')
X = lambda p: 134 + (p - 1) * 70
for p, w in enumerate(('한 줄의 뜻', '기본기', '여러 표', '속', '느린 쿼리', '동시성', '운영', '증명'), 1):
    f.text(X(p) + 32, 82, f'{p}부', 15, 'plain', True, 'middle'); f.text(X(p) + 32, 101, w, 13, 'rest', anchor='middle')
for i, (n, a, b, t, s, e) in enumerate((('첫 입문', 1, 3, 'good', '00장', '11장'), ('문제 풀이', 2, 3, 'main', '04장', '11장'), ('서버 개발', 4, 8, 'shared', '12장', '31장'))):
    y = 118 + i * 48
    f.text(24, y + 23, n, 15, t, True)
    f.bar(X(a), y, X(b) + 64 - X(a), 34, tone=t)
    f.text(X(a) + 10, y + 22, s + '부터', 14, t, True); f.text(X(b) + 54, y + 22, e, 14, t, True, 'end')
f.bar(X(5), 118 + 48, 64, 34, '18장', tone='main', size=14)
f.end(262)
f.save('DB-00_세_갈래_길')

# ── 실습 DB 다섯 ─────────────────────────────────────────────
줄 = lambda p, k: re.search(p, k)
f = Fig('서버 둘에 똑같은 DB가 다섯씩', 900, 'MySQL 8.4와 PostgreSQL 17 서버에 dblab, dbbike, dbperf, dbdrill, dbdrillv가 똑같이 들어 있는 그림')
for y, n, port, t in ((64, 'MySQL 8.4', '13306', 'main'), (166, 'PostgreSQL 17', '15432', 'shared')):
    f.panel(24, y, 672, 92, f'{n}   포트 {port}', t)
    for i, (d, u) in enumerate((('dblab', '대여 8건'), ('dbbike', '자전거 3대'), ('dbperf', '대여 10만 건'), ('dbdrill', '연습문제'), ('dbdrillv', '변형 데이터'))):
        f.box(38 + i * 130, y + 34, 122, 46, d, sub=u, size=14, tone='good' if i == 0 else 'plain')
f.end(264)
f.save('DB-00_실습_DB_다섯')
