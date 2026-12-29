"""21장의 그림. 값은 두 세션 대본의 결과(_실습/results/session_*)에서 읽어요"""
import re
from 공통 import Fig, ROOT, 세션
값 = lambda k, e, i: 세션(k, e)[i - 1][2]           # i번째 단계의 결과
수 = lambda s: f'{int(s):,}원'

# ── 대표: 같은 줄을 두 번 ─────────────────────────────────────
c1, c2, r1, r2 = 값('21-02', 'mysql', 2), 값('21-02', 'mysql', 4), 값('21-03', 'pg', 2), 값('21-03', 'pg', 4)
assert (c1, c2, r1, r2) == ('AVAILABLE, 7', 'HELD, 8', 'AVAILABLE, 7', 'AVAILABLE, 7')
f = Fig('그사이에 남이 바꾸고 저장했어요', 900, f'B가 자전거 B17을 두 번 읽는 사이에 A가 HELD, 8로 바꿔 커밋하면, 문장마다 새로 보는 설정은 {c1} 다음에 {c2}, 처음 본 것을 계속 보는 설정은 두 번 다 {r1}인 시간표')
f.text(300, 82, '첫 번째 읽기', 14, 'rest', True, 'middle'); f.text(596, 82, '두 번째 읽기', 14, 'rest', True, 'middle')
for i, (t, u, a, b, tone) in enumerate((('그때그때 봐요', 'READ COMMITTED', c1, c2, 'shared'), ('처음 것을 봐요', 'REPEATABLE READ', r1, r2, 'good'))):
    y = 96 + i * 64; f.text(24, y + 20, t, 15, 'plain', True); f.text(24, y + 40, u, 13.5, 'rest'); f.box(220, y, 160, 48, a, tone='plain', size=15); f.box(516, y, 160, 48, b, tone=tone, size=15)
f.line(448, 92, 448, 212, 'main', width=2.5); f.text(448, 232, 'A가 HELD, 8로 바꾸고 저장', 14.5, 'main', True, 'middle')
f.end(246)
f.save('DB-21_두_번_읽기')

# ── 21.1 정산 화면 ────────────────────────────────────────────
f = Fig('PostgreSQL의 화면만 시점이 섞였어요', 900, '청구 합계를 구한 뒤 다른 사람이 1,500원 대여와 결제를 저장하면, MySQL의 화면은 4,100원과 2,200원으로 미수금 1,900원, PostgreSQL의 화면은 4,100원과 3,700원으로 미수금 400원이 나오는 시간표')
f.text(212, 82, '청구 합계', 14, 'rest', True, 'middle'); f.text(436, 82, '결제 합계', 14, 'rest', True, 'middle'); f.text(622, 82, '빼면', 14, 'rest', True, 'middle')
for i, (t, e) in enumerate((('MySQL', 'mysql'), ('PostgreSQL', 'pg'))):
    y = 94 + i * 54; a, b = int(값('21-13', e, 2)), int(값('21-13', e, 7)); ok = a - b == 1900; f.text(24, y + 27, t, 15, 'plain', True)
    f.box(142, y, 140, 42, f'{a:,}원', size=15.5); f.box(366, y, 140, 42, f'{b:,}원', tone='plain' if ok else 'bad', size=15.5); f.box(552, y, 144, 42, f'{a - b:,}원' + ('' if ok else ' ✕'), tone='good' if ok else 'bad', size=15.5)
f.line(324, 88, 324, 200, 'main', width=2.5); f.text(324, 220, '1,500원 반납과 결제를 저장', 14.5, 'main', True, 'middle')
f.end(234)
f.save('DB-21_정산_화면')

# ── 21.4 더티 리드 ────────────────────────────────────────────
m, p = 값('21-01', 'mysql', 3), 값('21-01', 'pg', 3); assert (m, p) == ('HELD, 8', 'AVAILABLE, 7')
f = Fig('저장도 안 한 값을 보고 돌아섰어요', 900, f'A가 HELD, 8로 바꾸고 저장하지 않은 동안 B가 읽으면 MySQL의 READ UNCOMMITTED는 {m}, PostgreSQL은 {p}을 보여 주고, A는 되돌려서 없던 일이 되는 시간표')
X = f.lane(74, '세션 A', [(.4, 4.6, 'HELD, 8 (저장 전)', 'main')], 7, 'main', 150); f.line(X(5), 66, X(5), 214, 'plain', width=2); f.text(X(5) + 8, 99, 'ROLLBACK', 14.5, 'plain', True)
f.lane(126, 'B: MySQL', [(1.6, 2, m, 'bad')], 7, 'plain', 150); f.lane(174, 'B: PostgreSQL', [(1.6, 2, p, 'good')], 7, 'plain', 150); f.text(X(5) + 8, 151, '없던 일을 믿었어요', 14.5, 'bad', True)
f.end(226)
f.save('DB-21_더티_리드')

# ── 21.5 사진은 첫 읽기에 ─────────────────────────────────────
v = 값('21-04', 'mysql', 3); assert v == 'HELD, 8' == 값('21-04', 'pg', 3)
f = Fig('사진은 BEGIN이 아니라 첫 읽기에 찍혀요', 900, f'REPEATABLE READ에서 B가 BEGIN을 하고 A가 HELD, 8로 바꿔 저장한 뒤 B가 처음 읽으면 {v}이 보이는 시간표')
X = f.lane(78, '세션 A', [(2, 2, 'HELD, 8 저장', 'main')], 7, 'main'); f.lane(134, '세션 B', [(0, 1.2, 'BEGIN', 'plain'), (4.6, 2.2, f'읽기: {v}', 'good')], 7, 'shared')
f.line(X(4.45), 70, X(4.45), 190, 'good', width=2.5); f.text(X(4.45), 208, '여기서 사진', 14.5, 'good', True, 'middle')
f.end(222)
f.save('DB-21_사진은_첫_읽기에')

# ── 21.6 PostgreSQL: 두 버전이 나란히 ─────────────────────────
옛 = 값('21-05', 'pg', 5).split('), '); 새 = 값('21-05', 'pg', 4).split('), ')
o = [옛[0] + ')'] + 옛[1].split(', '); n = [새[0] + ')'] + 새[1].split(', ')           # ctid, xmin, xmax, state, version
assert o[2] == n[1] and o[3:] == ['AVAILABLE', '7'] and n[3:] == ['HELD', '8'], (o, n)
f = Fig('같은 순간, 서로 다른 버전을 봐요', 900, f'PostgreSQL 테이블 안에 옛 버전 {o[0]} AVAILABLE 7과 새 버전 {n[0]} HELD 8이 나란히 있고, 저장 전에 A는 새 버전, B는 옛 버전을 읽는 그림')
f.panel(150, 66, 420, 150); W = (96, 82, 82, 140)
f.table(160, 74, W, ('ctid', 'xmin', 'xmax', ''), [(o[0], o[1], o[2], f'{o[3]}, {o[4]}'), (n[0], n[1], n[2], f'{n[3]}, {n[4]}')], ('shared', 'main'), h=44, gap=10)
f.text(24, 121, '세션 B', 15, 'shared', True); f.arrow(82, 116, 154, 116, '', 'shared'); f.text(24, 175, '세션 A', 15, 'main', True); f.arrow(82, 170, 154, 170, '', 'main')
f.text(584, 121, '옛 버전', 14.5, 'shared', True); f.text(584, 175, '새 버전', 14.5, 'main', True)
f.end(228)
f.save('DB-21_나란한_두_버전')

# ── 21.6 InnoDB: 현재 줄과 undo ───────────────────────────────
f = Fig('InnoDB는 옛 값을 따로 적어 둬요', 900, '테이블에는 최신 줄 HELD, 8만 있어서 A는 그대로 읽고, B는 되돌리기 포인터를 따라 undo 로그로 가서 AVAILABLE, 7로 되돌린 모습을 읽는 그림')
f.box(140, 74, 180, 78, 'HELD, 8', '테이블의 현재 줄', tone='main', size=16); f.arrow(324, 130, 458, 130, '되돌리기 포인터', 'shared'); f.box(462, 92, 234, 70, 'AVAILABLE, 7로 되돌리기', 'undo 로그', tone='shared', size=15.5)
f.text(24, 101, '세션 A', 15, 'main', True); f.arrow(82, 96, 136, 96, '', 'main'); f.text(24, 135, '세션 B', 15, 'shared', True); f.arrow(82, 130, 136, 130, '', 'shared')
f.end(176)
f.save('DB-21_되돌리기_정보')

# ── 21.7 팬텀 ─────────────────────────────────────────────────
f = Fig('MySQL은 잠그며 읽을 때만 새 줄이 보여요', 900, '승인을 세는 사이 AP001이 저장되면 두 제품 모두 평범한 조회는 0건 그대로이고, FOR UPDATE 조회에서는 MySQL만 AP001을 보여 주는 비교')
for x, t in ((186, '세기'), (346, '다시 세기'), (484, 'FOR UPDATE'), (624, '또 세기')): f.text(x, 82, t, 14, 'rest', True, 'middle')
for i, (t, e) in enumerate((('MySQL', 'mysql'), ('PostgreSQL', 'pg'))):
    y = 94 + i * 54; f.text(24, y + 27, t, 15, 'plain', True); L = [값('21-06', e, k) for k in (2, 4, 5, 6)]; assert L == ['0', '0', 'AP001' if i == 0 else '0행', '0'], L
    for x, w, v2 in zip((142, 296, 420, 574), (88, 100, 128, 100), (L[0] + '건', L[1] + '건', L[2] if i == 0 else '없음', L[3] + '건')): f.box(x, y, w, 42, v2, tone='bad' if v2 == 'AP001' else 'plain', size=15.5)
f.line(263, 88, 263, 200, 'main', width=2.5); f.text(263, 220, '남이 AP001을 저장', 14.5, 'main', True, 'middle')
f.end(234)
f.save('DB-21_팬텀')

# ── 21.8 갱신 유실 ────────────────────────────────────────────
assert 값('21-07', 'pg', 2) == '10' == 값('21-07', 'pg', 4) and 값('21-07', 'pg', 10) == '7'
f = Fig('10 − 1 − 3은 6인데 7이 남았어요', 900, 'A가 쿠폰 10장을 읽고 9로 저장하는 동안 B도 10을 읽고 기다렸다가 7로 덮어써서, 6장이어야 할 쿠폰이 7장 남는 시간표')
X = f.lane(74, 'A: 1장', [(0, 1.3, '10 읽음', 'plain'), (2.6, 1.9, '9로 바꿈', 'main')], 7, 'main'); f.lane(128, 'B: 3장', [(1.3, 1.3, '10 읽음', 'plain'), (3.1, 1.4, '기다림', 'bad', 1), (4.5, 1.3, '7로 바꿈', 'bad')], 7, 'shared')
f.line(X(4.5), 66, X(4.5), 184, 'plain', width=2); f.text(X(4.5), 202, 'A의 COMMIT', 14.5, 'plain', True, 'middle'); f.text(X(5.9), 153, '7장', 19, 'bad', True); f.text(X(4.6), 99, '9장', 17, 'main', True)
f.end(216)
f.save('DB-21_갱신_유실')

# ── 21.8 세 가지 결말 ─────────────────────────────────────────
a8, b8, c9 = 값('21-08', 'mysql', 10), 값('21-08', 'pg', 10), 값('21-09', 'mysql', 8); assert (a8, b8, c9) == ('7', '9', '6') and '40001' in 값('21-08', 'pg', 8), (a8, b8, c9)
f = Fig('기다리던 B가 깨어나면', 900, f'REPEATABLE READ에서 B가 7로 바꾸라고 하면 MySQL은 덮어써 {a8}장, PostgreSQL은 40001로 거절해 {b8}장, 지금 값에서 3을 빼라고 하면 두 제품 모두 {c9}장인 비교')
for i, (who, code, what, left, tone) in enumerate((('MySQL', 'remaining = 7', '덮어씀', a8, 'bad'), ('PostgreSQL', 'remaining = 7', '거절 40001', b8, 'shared'), ('두 제품', 'remaining = remaining - 3', '9에서 뺌', c9, 'good'))):
    y = 70 + i * 48; f.text(24, y + 25, who, 15, 'plain', True); f.code(124, y + 25, code, size=14.5); f.arrow(362, y + 20, 408, y + 20); f.box(412, y, 140, 40, what, tone=tone, size=15); f.text(572, y + 26, f'{left}장 남음', 16, tone, True)
f.end(220)
f.save('DB-21_깨어난_뒤')

# ── 21.9 쓰기 편향 ────────────────────────────────────────────
assert [값('21-10', 'mysql', k) for k in (2, 4, 9)] == ['2', '2', '0'] and 값('21-10', 'pg', 9) == '0'
f = Fig('각자는 옳았는데 한 대도 안 남았어요', 900, '두 담당자가 모두 빌릴 수 있는 자전거 2대를 세고, A는 B17을, B는 B18을 빼서 0대가 되는 시간표')
X = f.lane(74, '담당 A', [(0, 1.4, '2대 확인', 'plain'), (2.8, 1.6, 'B17 빼기', 'main')], 7, 'main'); f.lane(128, '담당 B', [(1.4, 1.4, '2대 확인', 'plain'), (3.6, 1.6, 'B18 빼기', 'shared')], 7, 'shared')
f.empty(X(5.5), 92, 696 - X(5.5), 58, '0대 남음')
f.end(186)
f.save('DB-21_쓰기_편향')

# ── 21.9 SERIALIZABLE의 두 방식 ───────────────────────────────
assert '1213' in 값('21-11', 'mysql', 7) and '40001' in 값('21-11', 'pg', 8) and 값('21-11', 'mysql', 10) == '1' == 값('21-11', 'pg', 9)
f = Fig('먼저 막거나, 끝에서 검사하거나', 900, 'SERIALIZABLE에서 MySQL은 세면서 잠가 두 사람이 서로를 기다리다 B가 교착 오류를 받고, PostgreSQL은 끝까지 가게 둔 뒤 B의 COMMIT을 거절해 둘 다 1대가 남는 비교')
for i, (t, A, B, C, D) in enumerate((('MySQL', '세면서 잠금', '서로 기다림', 'B 교착 오류', '1대'), ('PostgreSQL', '세면서 적어 둠', '둘 다 바꿈', 'B 커밋 거절', '1대'))):
    y = 74 + i * 58; f.text(24, y + 27, t, 15, 'plain', True); x = 124
    for k, (w, v3) in enumerate(((132, A), (124, B), (128, C), (64, D))):
        if k: f.arrow(x - 26, y + 21, x - 4, y + 21)
        f.box(x, y, w, 42, v3, tone=('plain', 'shared' if i == 0 else 'plain', 'bad', 'good')[k], size=14.5); x += w + 30
f.end(190)
f.save('DB-21_막는_두_방식')

# ── 21.10 직접 돌린 표 ────────────────────────────────────────
글 = (ROOT / '_실습/results/isolation_matrix.txt').read_text(); 표 = {}
for part, name in zip(re.split(r'\n\s*\n', 글.strip()), ('MySQL', 'PostgreSQL')):
    표[name] = [(re.split(r'\s{2,}', L.strip())[0], [c.startswith('나타남') for c in re.split(r'\s{2,}', L.strip())[1:]]) for L in part.split('\n')[2:]]
assert [sum(sum(c) for _, c in v) for v in 표.values()] == [11, 9], 표
f = Fig('빨간 칸에서 이상한 일이 나타났어요', 900, '; '.join(f'{k}: ' + ', '.join(f'{lv}에서 {sum(c)}가지' for lv, c in v) for k, v in 표.items()) + '가 나타난 표')
for i, t in enumerate(('더티', '반복', '팬텀', '유실', '편향')):
    for x0 in (216, 466): f.text(x0 + i * 46 + 21, 104, t, 13.5, 'rest', True, 'middle')
f.text(216, 82, 'MySQL', 15, 'plain', True); f.text(466, 82, 'PostgreSQL', 15, 'plain', True)
for r, (lv, _) in enumerate(표['MySQL']):
    y = 114 + r * 38; f.text(24, y + 22, lv, 14, 'plain', True)
    for x0, k in ((216, 'MySQL'), (466, 'PostgreSQL')):
        for i, hit in enumerate(표[k][r][1]): f.box(x0 + i * 46, y, 42, 32, '✕' if hit else '', tone='bad' if hit else 'good', size=15)
f.end(278)
f.save('DB-21_직접_돌린_표')

# ── 21.11 쓰는 자리 ───────────────────────────────────────────
f = Fig('SET을 쓰는 자리가 정반대예요', 900, 'MySQL은 SET을 BEGIN 앞에 쓰고, PostgreSQL은 BEGIN 바로 뒤에 써야 하는 비교. PostgreSQL에서 앞에 쓰면 경고만 나오고 효과가 없어요')
for i, (t, a, b, tone, 말) in enumerate((('MySQL', 'SET', 'BEGIN', 'good', '적용'), ('PostgreSQL', 'BEGIN', 'SET', 'good', '적용'), ('PostgreSQL', 'SET', 'BEGIN', 'bad', '경고만 나오고 그대로'))):
    y = 70 + i * 48; f.text(24, y + 26, t, 15, 'plain', True); f.box(134, y, 110, 40, a, tone='main' if a == 'SET' else 'plain', size=15); f.arrow(248, y + 20, 284, y + 20); f.box(288, y, 110, 40, b, tone='main' if b == 'SET' else 'plain', size=15); f.arrow(402, y + 20, 438, y + 20); f.text(448, y + 26, 말, 15, tone, True)
f.end(220)
f.save('DB-21_쓰는_자리')

# ── 21.12 조회는 7, UPDATE는 0행 ──────────────────────────────
assert 값('21-12', 'mysql', 4) == 'AVAILABLE, 7' == 값('21-12', 'mysql', 6) and 값('21-12', 'mysql', 5).startswith('0 rows')
f = Fig('SELECT와 UPDATE가 보는 것이 달라요', 900, 'B의 SELECT는 처음 찍은 사진의 버전 7을 보고, UPDATE의 version_no=7 조건은 지금 있는 진짜 줄의 버전 8과 맞춰서 0행이 되는 그림')
for i, (cmd, a, b, res, tone) in enumerate((('SELECT', '처음 찍은 사진', '버전 7', '7이에요', 'plain'), ('UPDATE', '진짜 줄', '버전 8', '0행', 'bad'))):
    y = 74 + i * 62; f.box(24, y, 110, 46, cmd, tone='main', size=15); f.arrow(138, y + 23, 236, y + 23, '본다'); f.box(240, y, 200, 46, a, b, tone='shared', size=15); f.arrow(444, y + 23, 520, y + 23); f.box(524, y, 172, 46, res, tone=tone, size=16)
f.text(79, 198, 'version_no=7', 14, 'rest', False, 'middle')
f.end(212)
f.save('DB-21_사진과_진짜_줄')
