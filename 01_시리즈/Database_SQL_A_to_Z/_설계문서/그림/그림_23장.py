"""23장의 그림. 값은 두 세션 대본과 ApprovalLab의 결과(_실습/results)에서 읽어요"""
import re
from 공통 import Fig, ROOT, 세션, 결과
값 = lambda k, e, i: 세션(k, e)[i - 1][2]
읽기 = lambda n: (ROOT / '_실습/results' / n).read_text()

# ── 대표 ──────────────────────────────────────────────────────
f = Fig('늦게 온 요청에 답이 달라요', 900, '두 사람이 자전거 B17을 함께 요청하면 먼저 온 U1만 승인되고 U2는 이미 대여됨을 받고, U1이 같은 요청을 두 번 보내면 둘 다 같은 승인 AP001을 받는 비교')
for x, t in ((130, '먼저 온 요청'), (420, '늦게 온 요청')): f.text(x, 82, t, 14, 'rest', True)
for i, (t, w1, w2, r2, tone) in enumerate((('두 사람', 'U1', 'U2', '이미 대여됨', 'bad'), ('한 사람', 'U1', 'U1 또', '같은 AP001', 'good'))):
    y = 94 + i * 56; f.text(24, y + 27, t, 15.5, 'plain', True)
    f.box(130, y, 66, 42, w1, tone='main', size=15); f.arrow(200, y + 21, 236, y + 21); f.box(240, y, 140, 42, '승인 AP001', tone='good', size=15)
    f.box(420, y, 78, 42, w2, tone='shared' if i == 0 else 'main', size=15); f.arrow(502, y + 21, 538, y + 21); f.box(542, y, 154, 42, r2, tone=tone, size=15)
f.end(208)
f.save('DB-23_늦게_온_요청')

# ── 23.1 확인하고 바꾸기 ──────────────────────────────────────
assert 값('23-01', 'mysql', 12).startswith('AP002, U2') and 값('23-01', 'mysql', 9).endswith('1 row affected')
f = Fig('둘 다 확인했고, 둘 다 승인됐어요', 900, 'A와 B가 모두 AVAILABLE, 7을 확인한 뒤 A가 HELD로 바꾸고, 기다리던 B도 깨어나 조건 없이 바꿔서 한 대에 승인이 두 건 생기는 시간표')
X = f.lane(74, 'A(U1)', [(0, 1.3, '7 확인', 'plain'), (2.6, 1.8, '바꾸고 기록', 'main')], 7, 'main'); f.lane(128, 'B(U2)', [(1.3, 1.3, '7 확인', 'plain'), (3, 1.4, '기다림', 'bad', 1), (4.4, 1.6, '또 바꾸고 기록', 'bad')], 7, 'shared')
f.line(X(4.4), 66, X(4.4), 184, 'plain', width=2); f.text(X(4.4), 202, 'A의 COMMIT', 14.5, 'plain', True, 'middle'); f.text(X(6.08), 153, '승인 2건', 15.5, 'bad', True); f.text(X(1.95), 192, '이 확인이 낡았어요', 14.5, 'bad', True, 'middle')
f.end(216)
f.save('DB-23_둘_다_승인')

# ── 23.2 번호 세 개 ───────────────────────────────────────────
f = Fig('다시 보내도 바뀌지 않는 번호가 필요해요', 900, '첫 시도와 재전송에서 요청 ID는 REQ-a1f3에서 REQ-77c0으로 바뀌지만 멱등 키 k1과 승인 ID AP-1F64A2B9는 그대로인 비교')
for x, t in ((200, '요청 ID'), (372, '멱등 키'), (574, '승인 ID')): f.text(x, 82, t, 14, 'rest', True, 'middle')
for i, (t, rid, tone) in enumerate((('첫 시도', 'REQ-a1f3', 'plain'), ('재전송', 'REQ-77c0', 'bad'))):
    y = 94 + i * 52; f.text(24, y + 27, t, 15.5, 'plain', True); f.box(124, y, 152, 42, rid, tone=tone, size=15); f.box(312, y, 120, 42, 'k1', tone='good', size=15.5); f.box(468, y, 212, 42, 'AP-1F64A2B9', tone='good', size=15)
f.end(202)
f.save('DB-23_번호_세_개')

# ── 23.3 조건부 ───────────────────────────────────────────────
assert '0 rows' in 값('23-02', 'mysql', 9) and 값('23-02', 'pg', 9).endswith('UPDATE 0')
f = Fig('깨어난 B는 0행을 받아요', 900, 'A가 7이면 바꾸라는 조건으로 1행을 확보하고 커밋하면, 기다리던 B의 같은 조건은 HELD, 8에 맞지 않아 0행이 되어 승인이 한 건만 남는 시간표')
X = f.lane(74, 'A(U1)', [(0, 2, '7이면 바꾸기', 'main'), (2, 1.4, '기록', 'main')], 7, 'main'); f.lane(128, 'B(U2)', [(.8, 2.6, '7이면 바꾸기: 기다림', 'bad', 1), (3.4, 1.9, '0행, 되돌리기', 'shared')], 7, 'shared')
f.line(X(3.4), 66, X(3.4), 184, 'plain', width=2); f.text(X(3.4), 202, 'A의 COMMIT', 14.5, 'plain', True, 'middle'); f.text(X(3.5), 99, 'HELD, 8', 15.5, 'main', True); f.text(X(5.4), 153, '승인 1건', 15.5, 'good', True)
f.end(216)
f.save('DB-23_조건부_확보')

# ── 23.4 어디서 찾느냐 ────────────────────────────────────────
a, b, c, d = 값('23-03', 'mysql', 10), 값('23-03', 'pg', 10), 값('23-03', 'mysql', 12), 값('23-03', 'pg', 12)
assert a == '0행' and b == c == d == 'AP001, B17, 8', (a, b, c, d)
f = Fig('0행을 받은 뒤 내 키를 찾아보면', 900, '같은 트랜잭션에서 찾으면 MySQL은 없다고 하고 PostgreSQL은 AP001을 찾으며, 되돌리고 새 트랜잭션에서 찾으면 두 제품 모두 AP001을 찾는 비교')
f.text(330, 82, '같은 트랜잭션에서', 14, 'rest', True, 'middle'); f.text(566, 82, '되돌리고 새 트랜잭션에서', 14, 'rest', True, 'middle')
for i, (t, x1) in enumerate((('MySQL', a), ('PostgreSQL', b))):
    y = 94 + i * 52; f.text(24, y + 27, t, 15, 'plain', True); f.empty(240, y, 180, 42, '없음') if x1 == '0행' else f.box(240, y, 180, 42, 'AP001', tone='good', size=15.5); f.box(476, y, 180, 42, 'AP001', tone='good', size=15.5)
f.end(202)
f.save('DB-23_어디서_찾나')

# ── 23.5 같은 키, 다른 자전거 ─────────────────────────────────
assert '1062' in 값('23-04', 'mysql', 8)
f = Fig('마지막 문은 유니크 제약이에요', 900, 'A는 B17을, B는 B18을 확보해 줄 잠금에서는 만나지 않지만, 같은 키 k1로 기록하다가 B가 중복 오류를 받고 B18도 되돌아가는 시간표')
X = f.lane(74, 'A: B17', [(0, 1.3, '확보', 'main'), (1.8, 2, 'k1 기록', 'main')], 7, 'main'); f.lane(128, 'B: B18', [(.6, 1.3, '확보', 'shared'), (2.2, 1.6, 'k1 기다림', 'bad', 1), (3.8, 1.3, '중복 오류', 'bad'), (5.1, 1.8, 'B18 되돌리기', 'shared')], 7, 'shared')
f.line(X(3.8), 66, X(3.8), 184, 'plain', width=2); f.text(X(3.8), 202, 'A의 COMMIT', 14.5, 'plain', True, 'middle')
f.end(216)
f.save('DB-23_같은_키_다른_자전거')

# ── 23.6 어디서 끊겼나 ────────────────────────────────────────
f = Fig('COMMIT 앞이냐 뒤냐만 달라요', 900, '요청이 가다가 또는 처리하다가 끊기면 아무것도 저장되지 않아 다시 보낼 때 새로 승인되고, 커밋의 답이나 응답이 오다가 끊기면 저장돼 있어 다시 보낼 때 저장된 결과를 돌려주는 그림')
for x, w, t, tone in ((24, 150, '요청이 가다가', 'plain'), (182, 150, '처리하다가', 'plain'), (388, 150, '답이 오다가', 'main'), (546, 150, '응답이 오다가', 'main')): f.box(x, 74, w, 44, t, tone=tone, size=15)
f.line(360, 64, 360, 196, 'good', width=3); f.text(360, 214, 'COMMIT', 15, 'good', True, 'middle')
for x, t, u, tone in ((24, '저장된 것 없음', '다시 보내면 새로 승인', 'plain'), (388, '저장됨', '다시 보내면 저장된 결과', 'good')): f.box(x, 132, 308, 56, t, u, tone=tone, size=15.5)
f.end(228)
f.save('DB-23_어디서_끊겼나')

# ── 23.7 서비스의 흐름 ────────────────────────────────────────
f = Fig('묻는 순서와 끝나는 자리', 900, '권한 확인, 자전거 읽기, 키 찾기, 확보, 기록과 커밋의 차례이고, 권한이 없으면 403, 키가 있으면 처음 결과, 이미 대여됐으면 409로 끝나고, 0행이거나 중복이면 자전거 읽기부터 다시 하는 흐름')
W, G = 118, 20.5; xs = [24 + i * (W + G) for i in range(5)]
for i, (x, t) in enumerate(zip(xs, ('권한', '자전거 읽기', '키 찾기', '조건부 확보', '기록, COMMIT'))):
    f.box(x, 112, W, 46, t, tone='main' if i else 'plain', size=14.5)
    if i: f.arrow(x - G + 2, 135, x - 2, 135)
for i, t, tone in ((0, '403', 'bad'), (4, '201', 'good')): f.arrow(xs[i] + W / 2, 160, xs[i] + W / 2, 192, '', tone); f.box(xs[i], 196, W, 38, t, tone=tone, size=14.5)
for x, t, tone in ((170, '있으면 처음 결과', 'good'), (368, '없는데 HELD면 409', 'bad')): f.box(x, 196, 182, 38, t, tone=tone, size=14.5); f.arrow(360, 160, x + 91, 192, '', tone)
cx = xs[3] + W / 2; e = xs[4] + W / 2; b1 = xs[1] + W / 2; f.line(e, 112, e, 88, 'shared'); f.line(cx, 112, cx, 88, 'shared'); f.line(e, 88, b1, 88, 'shared'); f.arrow(b1, 88, b1, 110, '', 'shared'); f.text((b1 + cx) / 2, 80, '0행이나 중복이면 되돌리고 다시', 14, 'shared', True, 'middle')
f.end(248)
f.save('DB-23_승인의_흐름')

# ── 23.8 키를 먼저 읽으면 ─────────────────────────────────────
f = Fig('두 사진을 섞으면 없던 상태가 보여요', 900, '키를 먼저 읽어 없음을 보고, 그사이 같은 요청이 먼저 커밋된 뒤 자전거를 읽어 HELD를 보면 남이 가져갔다고 착각하고, 자전거를 먼저 읽으면 HELD를 본 뒤의 키 조회에서 AP001을 반드시 찾는 비교')
for i, (t, a1, b1_, r, tone) in enumerate((('키 먼저', '키: 없음', '자전거: HELD', '남이 가져갔네', 'bad'), ('자전거 먼저', '자전거: HELD', '키: AP001', '내 승인이네', 'good'))):
    y = 74 + i * 62; f.text(24, y + 27, t, 15, 'plain', True); f.box(134 if i == 0 else 262, y, 128, 42, a1, size=14.5); f.box(318 if i == 0 else 398, y, 128, 42, b1_, size=14.5)
    if i == 0: f.line(290, y - 8, 290, y + 50, 'main', width=3)
    else: f.line(224, y - 8, 224, y + 50, 'main', width=3)
    f.arrow(450 if i == 0 else 530, y + 21, 552, y + 21, '', tone); f.box(556, y, 140, 42, r, tone=tone, size=14.5)
f.text(257, 206, '같은 요청의 COMMIT', 14.5, 'main', True, 'middle')
f.end(220)
f.save('DB-23_섞인_두_사진')

# ── 23.9 0행 다음이 갈려요 ────────────────────────────────────
t3, t7 = 읽기('approval_show_T3.mysql.txt'), 읽기('approval_show_T7.pg.txt')
k3 = re.findall(r'키 조회 → (\S+)', t3)[-1]; k7 = re.findall(r'키 조회 → (\S+)', t7)[-1]
assert k3 == '없음' and k7.startswith('AP-') and '응답 409 BIKE_UNAVAILABLE' in t3 and k7 in re.findall(r'응답 201 HELD (\S+)', t7), (k3, k7)
f = Fig('0행까지는 똑같고, 키 조회에서 갈려요', 900, f'두 사람의 경쟁과 한 사람의 중복 모두 늦은 쪽이 0행을 받지만, 키 조회에서 없으면 409, {k7}을 찾으면 201로 같은 승인을 돌려주는 비교')
for i, (t, k, r, tone) in enumerate((('두 사람', '없음', '409', 'bad'), ('한 사람', k7, '201 같은 승인', 'good'))):
    y = 72 + i * 54; f.text(24, y + 27, t, 15, 'plain', True); f.box(112, y, 90, 42, '0행', tone='shared', size=15); f.arrow(206, y + 21, 282, y + 21, '키 조회'); f.box(286, y, 180, 42, k, tone='plain', size=15); f.arrow(470, y + 21, 522, y + 21, '', tone); f.box(526, y, 170, 42, r, tone=tone, size=15)
f.end(182)
f.save('DB-23_키_조회에서_갈려요')

# ── 23.10 버전은 오르기만 해요 ────────────────────────────────
r6 = 결과('23-06'); assert [x[:5] for x in r6] == [['AP001', 'U1', '8', 'HELD', '10'], ['AP002', 'U2', '10', 'HELD', '10']], r6
f = Fig('승인마다 자기 버전이 있어요', 900, 'B17이 버전 7 AVAILABLE에서 U1의 승인 AP001로 8 HELD, 반납으로 9 AVAILABLE, U2의 승인 AP002로 10 HELD가 되고, U1의 늦은 반납은 버전 8을 찾다가 0행이 되는 그림')
for i, (v, st, tone) in enumerate(((7, 'AVAILABLE', 'plain'), (8, 'HELD', 'main'), (9, 'AVAILABLE', 'plain'), (10, 'HELD', 'shared'))):
    x = 24 + i * 186; f.box(x, 84, 114, 54, str(v), st, tone=tone, size=17)
    if i < 3: f.arrow(x + 118, 111, x + 182, 111, ('승인', '반납', '승인')[i])
f.text(267, 160, 'AP001, U1', 14.5, 'main', True, 'middle'); f.text(639, 160, 'AP002, U2', 14.5, 'shared', True, 'middle')
f.box(24, 180, 330, 40, 'U1의 늦은 반납: 버전 8이면', tone='plain', size=14.5); f.arrow(358, 200, 418, 200, '', 'bad'); f.text(428, 206, '0행. U2의 대여는 그대로', 15, 'bad', True)
f.end(236)
f.save('DB-23_버전은_오르기만')

# ── 23.11 기한과 시도 번호 ────────────────────────────────────
r8 = 결과('23-08')[0]; assert r8 == ['DONE', '2', 'PAID:PG-20260518-77'], r8
f = Fig('기한이 지나야 이어받고, 옛 결과는 버려요', 900, '첫 서버가 10:00:30까지 처리하기로 적고 멈추면, 10:00:20의 재시도는 기한이 남아 0행, 10:00:40의 재시도는 이어받아 시도 2가 되고, 뒤늦게 깨어난 첫 서버의 시도 1 결과는 0행, 이어받은 서버의 결과만 저장되는 시간표')
T = lambda s: 130 + s * 7.2
f.text(24, 101, '첫 서버', 15, 'main', True); f.bar(T(0), 76, T(30) - T(0), 40, '시도 1, 기한까지', tone='main', size=14.5); f.box(T(56), 76, 696 - T(56), 40, '늦은 결과: 0행', tone='bad', size=14.5)
f.text(24, 157, '재시도', 15, 'shared', True); f.box(T(14), 132, 94, 40, '0행', tone='bad', size=14.5); f.box(T(40), 132, 112, 40, '시도 2', tone='shared', size=14.5); f.box(T(56), 132, 696 - T(56), 40, '저장됨', tone='good', size=14.5)
for s, t in ((20, '10:00:20'), (30, '10:00:30'), (40, '10:00:40')): f.line(T(s), 180, T(s), 188, 'rest'); f.text(T(s), 206, t, 14, 'rest', anchor='start' if s == 0 else 'middle')
f.line(T(0), 180, 696, 180, 'rest'); f.line(T(30), 66, T(30), 180, 'plain', dashed=True); f.text(T(30) + 8, 101, '기한', 14.5, 'plain', True)
f.end(220)
f.save('DB-23_기한과_시도')
