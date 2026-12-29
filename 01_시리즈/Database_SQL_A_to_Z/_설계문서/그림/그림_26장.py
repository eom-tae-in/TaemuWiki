"""26장의 그림. 값은 _실습/results/replica_*.txt 와 본문의 26-01~26-08 결과에서 읽어요"""
import re
from 공통 import Fig, ROOT, 값, 결과
읽기 = lambda n: (ROOT / '_실습/results' / n).read_text()
MISS = 값('replica_readback.mysql.txt', r'못 찾음 (\d+)번'); LATE = float(값('replica_readback.mysql.txt', r'중앙값 ([\d.]+)ms'))

# ── 대표 그림 ────────────────────────────────────────────────
f = Fig('복사본은 원본보다 조금 늦게 바뀌어요', 900, '원본과 복제 서버의 B17이 승인하기 전에는 모두 AVAILABLE 7이고, 승인 직후에는 원본만 HELD 8이고 복제는 옛 값이며, 약 1ms 뒤에는 둘 다 HELD 8이 되는 세 장면')
X = (120, 320, 520); W = 176
for x, t in zip(X, ('승인하기 전', '승인 직후', '약 1ms 뒤')): f.text(x + W / 2, 82, t, 14.5, 'rest', True, 'middle')
for y, name, vals in ((94, '원본', (('AVAILABLE, 7', 'plain'), ('HELD, 8', 'main'), ('HELD, 8', 'main'))), (150, '복제', (('AVAILABLE, 7', 'plain'), ('AVAILABLE, 7', 'bad'), ('HELD, 8', 'main')))):
    f.text(24, y + 28, name, 15.5, 'plain', True)
    for x, (v, tone) in zip(X, vals): f.box(x, y, W, 44, v, tone=tone, size=15, dashed=tone == 'bad')
f.text(X[1] + W / 2, 216, '아직 옛 값', 14.5, 'bad', True, 'middle')
f.end(230)
f.save('DB-26_복사본은_조금_늦어요')

# ── 26.1 로그를 받아 다시 해요 ─────────────────────────────
f = Fig('복제를 기다리지 않고 답해요', 900, '앱이 원본에 쓰면 원본은 복제가 받았는지 묻지 않고 성공이라고 답하고, 복제는 받은 로그로 같은 변경을 다시 하는 그림')
f.box(24, 84, 80, 96, '앱', tone='plain', size=15.5)
f.box(236, 84, 160, 42, '원본: 버전 8', tone='main', size=15); f.box(236, 138, 160, 42, '로그: 7 → 8', tone='shared', size=15)
f.box(526, 84, 170, 42, '복제: 버전 8', tone='good', size=15); f.box(526, 138, 170, 42, '받은 로그: 7 → 8', tone='shared', size=15)
f.arrow(108, 98, 232, 98, '쓰기', 'main'); f.arrow(232, 128, 108, 128, '성공', 'good'); f.arrow(400, 159, 522, 159, '보냄', 'shared'); f.arrow(611, 138, 611, 128, '', 'good')
f.end(196)
f.save('DB-26_로그를_받아_다시_해요')

# ── 26.2 번호표 ───────────────────────────────────────────
assert MISS == '994' and re.search(r'따라온 뒤 읽기 1000번: 못 찾음 0번', 읽기('replica_readback.mysql.txt'))
f = Fig('번호표를 들고 가면 옛 값을 읽지 않아요', 900, f'쓰고 바로 읽으면 복제가 따라오기 전이라 버전 7을 보고, 번호표를 들고 {LATE}ms쯤 기다렸다 읽으면 버전 8을 보는 시간표')
T0, MS = 130, 200
f.text(24, 98, '복제 서버', 15, 'plain', True); f.bar(T0, 74, LATE * MS, 36, '아직 버전 7', 'rest', 14.5); f.bar(T0 + LATE * MS, 74, 696 - T0 - LATE * MS, 36, '버전 8', 'good', 14.5)
f.text(24, 146, '그냥 읽기', 15, 'bad', True); f.box(T0 + 20, 122, 96, 36, '읽기: 7', tone='bad', size=14.5)
f.text(24, 194, '번호표', 15, 'good', True); f.bar(T0 + 20, 170, LATE * MS - 20, 36, '기다림', wait=True, size=14.5); f.box(T0 + LATE * MS + 4, 170, 96, 36, '읽기: 8', tone='good', size=14.5)
for k in range(3): f.tick(T0 + k * MS, 214, 222, f'{k}ms')
f.text(696, 146, f'1,000번 중 {MISS}번 옛 값', 14.5, 'bad', True, 'end'); f.text(696, 194, '0번', 14.5, 'good', True, 'end')
f.end(252)
f.save('DB-26_번호표를_들고_읽어요')

# ── 26.3 큰 변경 하나가 복제를 세워요 ────────────────────
m, p = 읽기('replica_big.mysql.txt'), 읽기('replica_big.pg.txt'); 수 = lambda t, r: int(re.search(r, t)[1].replace(',', ''))
ms, md, ps, pd = 수(m, r'걸린 시간: ([\d,]+)ms'), 수(m, r'끝난 뒤 복제가 밀린 시간: 최대 ([\d,]+)ms'), 수(p, r'걸린 시간: ([\d,]+)ms'), 수(p, r'그동안 복제가 밀린 시간: 최대 ([\d,]+)ms')
f = Fig('MySQL은 커밋한 뒤에야 보내기 시작해요', 900, f'30만 줄을 한 번에 바꾸면 MySQL 복제는 원본이 {ms:,}ms 만에 커밋한 뒤 시작해 최대 {md:,}ms 밀리고, PostgreSQL 복제는 바꾸는 대로 받아 최대 {pd}ms 밀리는 시간표')
T0, S = 180, 0.18
for y, n, a, b in ((74, 'MySQL', ms, None), (164, 'PostgreSQL', ps, pd)):
    f.text(24, y + 22, n, 15, 'plain', True); f.text(136, y + 22, '원본', 14, 'rest'); f.text(136, y + 60, '복제', 14, 'rest'); f.bar(T0, y, a * S, 32, f'{a:,}ms', 'main', 14.5)
    if b is None: f.bar(T0 + a * S, y + 38, md * S, 32, f'최대 {md:,}ms 밀림', wait=True, size=14.5)
    else: f.bar(T0 + b * S, y + 38, a * S, 32, '나란히', 'good', 14.5); f.text(T0 + (a + b) * S + 12, y + 60, f'최대 {b}ms 밀림', 14.5, 'good', True)
f.end(250)
f.save('DB-26_큰_변경이_복제를_세워요')

# ── 26.4 복제의 긴 조회 ──────────────────────────────────
c = 읽기('replica_conflict.pg.txt'); assert '3.1초 만에 끊김' in c and '6.0초 만에 성공' in c and '20000개' in c
f = Fig('조회를 살리면 원본에 죽은 줄이 쌓여요', 900, 'hot_standby_feedback을 끄면 복제의 6초짜리 조회가 3.1초에 끊기고 원본은 청소되며, 켜면 조회는 성공하지만 원본에 죽은 줄 20,000개가 남는 비교')
f.text(120, 82, '복제의 6초짜리 조회', 14, 'rest', True); f.text(478, 82, '원본의 죽은 줄', 14, 'rest', True)
f.text(24, 120, '끔(기본)', 15, 'plain', True); f.bar(120, 98, 165, 34, '3.1초에 끊김', 'bad', 14.5); f.empty(285, 98, 155, 34); f.box(478, 98, 218, 34, '치워짐', tone='good', size=15)
f.text(24, 166, '켬', 15, 'plain', True); f.bar(120, 144, 320, 34, '6.0초, 성공', 'good', 14.5); f.box(478, 144, 218, 34, '20,000개 남음', tone='bad', size=15)
f.end(196)
f.save('DB-26_복제의_긴_조회')

# ── 26.5 원본이 죽으면 ───────────────────────────────────
f = Fig('답까지 받은 결제 네 건이 새 원본에는 없어요', 900, '통신이 끊긴 채 결제 2~5번을 받고 원본이 죽으면, 기본 설정과 MySQL 반동기는 네 건을 잃고 PostgreSQL 동기 복제는 답을 하지 않아 잃은 것이 없는 비교')
assert 읽기('replica_failover.mysql.txt').count('사라진 결제 4건') == 2 and '사라진 결제 0건' in 읽기('replica_failover.pg.txt')
C = [184 + i * 78 for i in range(5)]
for i, x in enumerate(C): f.text(x + 36, 82, f'{i + 1}번', 14, 'rest', True, 'middle')
for i, (t, cell, tail, tone) in enumerate((('기본 설정', 'lost', '4건 잃음', 'bad'), ('MySQL 반동기', 'lost', '4건 잃음', 'bad'), ('PostgreSQL 동기', 'none', '멈춤', 'shared'))):
    y = 94 + i * 48; f.text(24, y + 26, t, 15, 'plain', True); f.box(C[0], y, 72, 40, '남음', tone='good', size=14.5)
    for x in C[1:]: f.empty(x, y, 72, 40, '사라짐') if cell == 'lost' else f.box(x, y, 72, 40, '답 없음', tone='rest', size=14.5, dashed=True)
    f.text(696, y + 26, tail, 15, tone, True, 'end')
f.end(248)
f.save('DB-26_원본이_죽으면')

# ── 26.5 원본이 둘 ───────────────────────────────────────
assert "옛 원본: [('2', '옛 원본'), ('6', '옛 원본')]" in 읽기('replica_failover.mysql.txt') and "새 원본: [('2', '새 원본')]" in 읽기('replica_failover.mysql.txt')
f = Fig('옛 원본이 다시 켜지면 원본이 둘이에요', 900, '죽었던 옛 원본이 다시 켜져 쓰기를 받아서, 결제 2번의 내용이 옛 원본과 새 원본에서 서로 다르고 6번은 옛 원본에만 있는 그림')
f.text(300, 82, '결제 2번', 14, 'rest', True, 'middle'); f.text(560, 82, '결제 6번', 14, 'rest', True, 'middle')
for i, (t, a, b) in enumerate((('옛 원본', '옛 원본이 받은 것', '있음'), ('새 원본', '새 원본이 받은 것', ''))):
    y = 94 + i * 50; f.text(24, y + 26, t, 15, ('bad', 'good')[i], True); f.box(180, y, 240, 40, a, tone=('bad', 'good')[i], size=15); f.box(460, y, 200, 40, b, tone='bad', size=15) if b else f.empty(460, y, 200, 40, '없음')
f.end(200)
f.save('DB-26_원본이_둘')

# ── 26.6 화면마다 다른 길 ────────────────────────────────
f = Fig('화면마다 읽는 서버가 달라요', 900, '지도와 지난달 통계는 복제에서 읽고, 대여 승인과 결제, 방금 한 내 대여는 원본에서 읽는 그림')
for y, t, a, b, tone in ((74, '복제', '지도', '지난달 통계', 'plain'), (132, '원본', '대여 승인, 결제', '방금 한 내 대여', 'main')):
    f.box(24, y, 200, 44, a, tone=tone, size=15); f.box(236, y, 200, 44, b, tone=tone, size=15); f.arrow(440, y + 22, 526, y + 22, '', tone); f.box(530, y, 166, 44, t + ' 서버', tone='shared' if tone == 'main' else 'rest', size=15.5)
f.end(192)
f.save('DB-26_화면마다_읽는_서버')

# ── 26.7 파티션 ─────────────────────────────────────────
r2 = [결과('26-02', 'mysql', n)[0][3] for n in (-2, -1)]; assert r2 == ['p03', 'p01,p02,p03,p04'], r2
P = [('1월', 31000), ('2월', 28000), ('3월', 31000), ('4월', 10000)]; K = 0.0053
f = Fig('기간을 그대로 비교하면 3월만 읽어요', 900, '대여 10만 건을 달마다 나눈 네 조각 가운데, 시작 시각을 그대로 비교하면 3월 조각 하나만 읽고 함수로 감싸면 네 조각을 모두 읽는 비교')
for y, t, hit, tone in ((74, '열을 그대로', (0, 0, 1, 0), 'good'), (126, '함수로 감쌈', (1, 1, 1, 1), 'bad')):
    f.text(24, y + 26, t, 15, tone, True); x = 150
    for (n, c_), h in zip(P, hit): w = c_ * K; f.bar(x, y, w - 4, 40, n, tone if h else 'rest', 15); x += w
f.end(182)
f.save('DB-26_필요한_조각만_읽어요')

# ── 26.7 조각째 버리기 ───────────────────────────────────
a, b = 결과('26-04', 'mysql', 0), 결과('26-04', 'mysql', 1); left = int(결과('26-04', 'mysql', 2)[0][0]); assert len(a) == 4 and len(b) == 3 and left == 69000
f = Fig('조각째 버리면 파일도 바로 사라져요', 900, f'1월 조각 {int(a[0][1]) // 1048576}MB를 DROP PARTITION으로 버리면 파일이 통째로 사라지고 2월, 3월, 4월 조각 {left:,}줄만 남는 그림')
S = 14; x = 100; 
for i, (y, t, rows) in enumerate(((74, '전', a), (126, '후', a))):
    f.text(24, y + 26, t, 15, 'plain', True); x = 80
    for j, (n, v) in enumerate(rows):
        w = int(v) / 1048576 * 17; lab = f'{j + 1}월 {int(v) // 1048576}MB'
        f.empty(x, y, w - 4, 40, '사라짐') if i and j == 0 else f.bar(x, y, max(w - 4, 34), 40, lab if w > 80 else '', 'main', 15); x += w
f.text(x + 6, 100, '4월 2MB', 14.5, 'main', True); f.text(x + 6, 152, '4월 2MB', 14.5, 'main', True)
f.end(182)
f.save('DB-26_조각째_버리기')

# ── 26.8 샤딩의 기준 ────────────────────────────────────
g = {int(k): int(v) for k, v in 결과('26-07', 'mysql', 0)}; u = {int(k): int(v) for k, v in 결과('26-07', 'mysql', 1)}
f = Fig('지역으로 나누면 한 대에 80%가 몰려요', 900, f'대여 10만 건을 서버 네 대에 지역으로 나누면 {g[1]:,}줄과 {g[3]:,}줄로 두 대에만 몰리고, 이용자로 나누면 약 25,000줄씩 고르게 나뉘는 막대그래프')
f.text(100, 82, '지역으로', 14.5, 'plain', True); f.text(420, 82, '이용자로', 14.5, 'plain', True); S = 200 / 80000
for i in range(4):
    y = 94 + i * 36; f.text(24, y + 20, f'서버 {i}', 14.5, 'rest'); v = g.get(i, 0)
    if v: f.bar(100, y, v * S, 28, tone='bad' if v > 50000 else 'main')
    f.text(100 + v * S + 8, y + 20, f'{v:,}', 14.5, 'rest' if not v else 'bad' if v > 50000 else 'main', True); f.bar(420, y, u[i] * S, 28, tone='good'); f.text(420 + u[i] * S + 8, y + 20, f'{u[i]:,}', 14.5, 'good', True)
f.end(250)
f.save('DB-26_무엇으로_나누느냐')

# ── 26.9 리밸런싱 ───────────────────────────────────────
n1, n2 = int(결과('26-08', 'mysql', 0)[0][1]), int(결과('26-08', 'mysql', 1)[0][1])
f = Fig('서버를 4대에서 5대로 늘릴 때 옮길 줄', 900, f'A 지역 대여 80,000줄 가운데 번호를 서버 수로 나눈 나머지로 정하면 {n1:,}줄, 칸을 먼저 나눠 두면 {n2:,}줄만 옮기는 막대그래프')
for i, (t, n, tone) in enumerate((('나머지로 정하기', n1, 'bad'), ('칸 먼저 나누기', n2, 'good'))):
    y = 72 + i * 48; W = 520; w = n / 80000 * W; f.text(24, y + 25, t, 15, 'plain', True); f.bar(166, y, W, 38, '', 'plain'); f.bar(166, y, w, 38, '', tone); f.text(166 + (12 if i == 0 else w + 12), y + 25, f'{n:,}줄', 15.5, tone, True)
f.end(178)
f.save('DB-26_옮길_줄')

# ── 26.10 복제에서 확인하고 승인 ──────────────────────────
s = 읽기('replica_stale.mysql.txt'); assert "['U2', 'U3'], B17의 버전 9" in s and "['U2'], B17의 버전 8" in s and 's' and s.count('복제에서 본 상태 AVAILABLE') == 4
f = Fig('복제는 두 사람 모두에게 비었다고 답했어요', 900, '복제에서 U2와 U3가 모두 AVAILABLE을 봤을 때, 원본에 조건 없이 UPDATE하면 둘 다 승인되고, 조건을 걸면 U3는 바뀐 줄이 0이라 거절되는 비교')
f.text(300, 82, '복제에서 본 값', 14, 'rest', True, 'middle'); f.text(484, 82, '조건 없이', 14, 'bad', True, 'middle'); f.text(626, 82, '조건을 걸고', 14, 'good', True, 'middle')
for i, (n, r, t) in enumerate((('U2', '승인', 'good'), ('U3', '거절', 'plain'))):
    y = 94 + i * 50; f.box(24, y, 90, 40, n, tone=('main', 'shared')[i], size=15.5); f.arrow(118, y + 20, 206, y + 20, '확인'); f.box(210, y, 180, 40, 'AVAILABLE', tone='rest', size=15); f.box(420, y, 128, 40, '승인', tone='good' if i == 0 else 'bad', size=15.5); f.box(562, y, 128, 40, r, tone=t, size=15.5)
f.end(200)
f.save('DB-26_복제에서_확인하면')

# ── 26.11 살펴보는 순서 ──────────────────────────────────
f = Fig('무엇이 벅찬지에 따라 답이 달라요', 900, '먼저 쿼리와 인덱스를 고치고, 그래도 벅차면 읽기는 캐시와 복제로, 오래된 데이터는 파티션으로, 무거운 통계는 분석용 저장소로, 쓰기는 더 큰 서버와 샤딩으로 푸는 갈림길')
f.box(24, 136, 150, 56, '쿼리와 인덱스', '맨 먼저', tone='shared', size=15.5)
for i, (a, b) in enumerate((('읽기', '캐시, 복제 서버'), ('오래된 데이터', '파티션, 보관소'), ('무거운 통계', '분석용 저장소'), ('쓰기', '더 큰 서버, 그다음 샤딩'))):
    y = 68 + i * 50; f.arrow(178, 164, 236, y + 20); f.box(240, y, 170, 40, a, tone='plain', size=15); f.arrow(414, y + 20, 462, y + 20); f.box(466, y, 230, 40, b, tone='main', size=15)
f.end(276)
f.save('DB-26_살펴보는_순서')
