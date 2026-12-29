"""22장의 그림. 값은 두 세션 대본의 결과(_실습/results/session_*)에서 읽어요"""
from 공통 import Fig, 세션
값 = lambda k, e, i: 세션(k, e)[i - 1][2]

# ── 대표: 줄과 고리 ───────────────────────────────────────────
f = Fig('줄은 풀리고, 고리는 안 풀려요', 900, '대기는 B가 A가 쥔 B17을 한 방향으로 기다리는 모양이고, 교착은 B17을 쥔 A가 B18을, B18을 쥔 B가 B17을 서로 기다리는 고리 모양인 비교')
f.text(24, 82, '대기', 16, 'good', True); f.text(384, 82, '교착', 16, 'bad', True)
f.box(24, 98, 112, 56, 'A', 'B17 쥠', tone='main', size=16); f.box(232, 98, 112, 56, 'B', tone='shared', size=16); f.arrow(228, 126, 140, 126, 'B17?', 'shared')
f.box(384, 98, 112, 56, 'A', 'B17 쥠', tone='main', size=16); f.box(584, 98, 112, 56, 'B', 'B18 쥠', tone='shared', size=16)
f.arrow(500, 112, 580, 112, 'B18?', 'bad'); f.arrow(580, 142, 500, 142, '', 'bad'); f.text(540, 162, 'B17?', 14, 'bad', anchor='middle')
f.text(24, 186, 'A가 끝나면 풀려요', 15, 'good', True); f.text(384, 186, '한쪽을 실패시켜야 풀려요', 15, 'bad', True)
f.end(202)
f.save('DB-22_줄과_고리')

# ── 22.2 언제 걸리고 언제 풀리나 ──────────────────────────────
assert 값('22-01', 'mysql', 3) == '7' == 값('22-01', 'pg', 3)
f = Fig('읽기는 바로, 바꾸기는 커밋까지', 900, 'A가 B17을 FOR UPDATE로 잠근 동안 B의 평범한 조회는 바로 7을 받고, UPDATE는 A가 커밋할 때까지 기다리는 시간표')
X = f.lane(74, '세션 A', [(0, 5, 'B17 잠금', 'main')], 7, 'main'); f.lane(128, '세션 B', [(.9, 1.3, '읽기: 7', 'good'), (2.6, 2.4, 'UPDATE 기다림', 'bad', 1), (5, 1.5, '바꿈', 'good')], 7, 'shared')
f.line(X(5), 66, X(5), 184, 'plain', width=2); f.text(X(5), 202, 'A의 COMMIT', 14.5, 'plain', True, 'middle')
f.end(216)
f.save('DB-22_커밋까지_잠겨요')

# ── 22.4 한도가 지난 뒤 ───────────────────────────────────────
r = 세션('22-04', 'mysql')[7][2]; assert r == 'B18, HELD' and '25P02' in 값('22-04', 'pg', 8), r
f = Fig('시간 초과 뒤에 남는 것이 달라요', 900, 'B18을 바꾼 뒤 B17을 1초 기다리다 실패하면, MySQL은 B18의 변경이 살아 있고 PostgreSQL은 트랜잭션이 중단되는 비교')
for i, (t, w, tone) in enumerate((('MySQL', 'B18은 HELD로 살아 있음', 'shared'), ('PostgreSQL', '중단, 되돌리기만 가능', 'bad'))):
    y = 74 + i * 56; f.text(24, y + 27, t, 15, 'plain', True); f.box(124, y, 100, 42, 'B18 바꿈', tone='good', size=14.5); f.empty(232, y, 130, 42, 'B17 기다림'); f.text(376, y + 27, '1초', 15, 'bad', True); f.arrow(412, y + 21, 450, y + 21, '', 'bad'); f.box(454, y, 242, 42, w, tone=tone, size=14.5)
f.end(186)
f.save('DB-22_한도가_지난_뒤')

# ── 22.4 안 기다리는 두 방법 ──────────────────────────────────
assert '3572' in 값('22-03', 'mysql', 3) and 값('22-03', 'mysql', 4) == 'B18' == 값('22-03', 'pg', 4)
f = Fig('B17이 잠겨 있을 때', 900, 'B17이 잠겨 있고 B18은 비어 있을 때, 그냥 잠그면 기다리고, NOWAIT는 바로 오류, SKIP LOCKED는 B18을 받는 비교')
f.box(24, 84, 100, 46, 'B17', '잠김', tone='bad', size=15); f.box(24, 142, 100, 46, 'B18', '비어 있음', tone='good', size=15)
for i, (c, r2, tone) in enumerate((('FOR UPDATE', '기다림', 'shared'), ('FOR UPDATE NOWAIT', '바로 오류', 'bad'), ('FOR UPDATE SKIP LOCKED', 'B18을 받음', 'good'))):
    y = 72 + i * 46; f.code(176, y + 24, c, size=15); f.arrow(424, y + 19, 480, y + 19); f.box(484, y, 212, 38, r2, tone=tone, size=15)
f.end(212)
f.save('DB-22_안_기다리는_법')

# ── 22.5 인덱스 없는 UPDATE ───────────────────────────────────
import json
from 공통 import ROOT
L = [x for x in json.loads((ROOT / '_실습/results/session_22-05.mysql.json').read_text())['steps'] if x['s'] == 'C'][0]['result'].split('<br>')[1:]
assert len(L) == 4 and 'supremum' in L[0], L
f = Fig('0행을 바꾼 문장이 모두를 막았어요', 900, '인덱스 없는 조건으로 0행을 바꾼 UPDATE가 MySQL에서는 A B17, A B18, B B17과 끝까지 네 곳을 모두 잠그고, PostgreSQL에서는 아무 줄도 잠그지 않는 비교')
for i, t in enumerate(('A · B17', 'A · B18', 'B · B17', '끝')): f.text(192 + i * 118, 82, t, 14, 'rest', True, 'middle')
for i, (t, lock) in enumerate((('MySQL', True), ('PostgreSQL', False))):
    y = 94 + i * 56
    f.text(24, y + 27, t, 15, 'plain', True)
    for k in range(4): f.box(138 + k * 118, y, 108, 42, '잠김' if lock else '', tone='bad' if lock else 'plain', size=15, dashed=k == 3)
    f.text(616, y + 27, 'B 막힘' if lock else 'B 바로 끝', 15, 'bad' if lock else 'good', True)
f.end(206)
f.save('DB-22_지나간_줄을_모두')

# ── 22.5 빈틈 ─────────────────────────────────────────────────
f = Fig('없는 줄을 잠그면 빈틈이 잠겨요', 900, '비어 있는 승인 테이블에서 A가 AP005를 FOR UPDATE로 찾으면 MySQL은 처음부터 끝까지의 빈틈을 잠가서 B의 AP001 INSERT가 기다리는 그림')
f.box(24, 74, 80, 44, '처음', size=14.5); f.empty(110, 74, 500, 44, 'AP005가 들어올 빈틈'); f.box(616, 74, 80, 44, '끝', size=14.5)
f.box(180, 150, 150, 40, 'AP001 넣기', tone='shared', size=15); f.arrow(255, 148, 255, 122, '', 'shared'); f.text(344, 175, 'B는 기다려요', 15, 'shared', True)
f.end(204)
f.save('DB-22_빈틈_잠금')

# ── 22.7 교착의 순간 ──────────────────────────────────────────
assert '1213' in 값('22-07', 'mysql', 7) and '40P01' in 값('22-07', 'pg', 7)
f = Fig('반대 순서로 잡으면 만나요', 900, 'A는 B17을 쥐고 B18을 기다리고, B는 B18을 쥔 채 B17을 요청해 고리가 되는 시간표. MySQL은 B를, PostgreSQL은 A를 되돌렸어요')
X = f.lane(74, '담당 A', [(0, 2.6, 'B17 쥠', 'main'), (2.6, 2.4, 'B18 기다림', 'bad', 1)], 7, 'main'); f.lane(128, '담당 B', [(1.2, 2.6, 'B18 쥠', 'shared'), (3.8, 1.2, 'B17?', 'bad', 1)], 7, 'shared')
f.line(X(5), 66, X(5), 176, 'bad', width=2.5); f.text(X(5) + 10, 99, 'MySQL은 B를', 14.5, 'plain', True); f.text(X(5) + 10, 124, 'PostgreSQL은 A를', 14.5, 'plain', True); f.text(X(5) + 10, 149, '되돌렸어요', 14.5, 'plain', True); f.text(X(5), 194, '고리', 15, 'bad', True, 'middle')
f.end(208)
f.save('DB-22_반대_순서')

# ── 22.8 같은 순서 ────────────────────────────────────────────
f = Fig('같은 순서로 잡으면 줄이 돼요', 900, '두 담당이 모두 B17부터 잡으면 B는 첫 문장에서 기다렸다가 A가 커밋한 뒤 B17과 B18을 차례로 처리하는 시간표')
X = f.lane(74, '담당 A', [(0, 2, 'B17 쥠', 'main'), (2, 1.9, 'B18 쥠', 'main')], 7, 'main'); f.lane(128, '담당 B', [(1, 2.9, 'B17 기다림', 'bad', 1), (3.9, 1.5, 'B17 쥠', 'good'), (5.4, 1.5, 'B18 쥠', 'good')], 7, 'shared')
f.line(X(3.9), 66, X(3.9), 184, 'plain', width=2); f.text(X(3.9), 202, 'A의 COMMIT', 14.5, 'plain', True, 'middle')
f.end(216)
f.save('DB-22_같은_순서')

# ── 22.8 외래키가 만든 교착 ───────────────────────────────────
assert '1213' in 값('22-12', 'mysql', 7) and 'UPDATE 1' in 값('22-12', 'pg', 8)
f = Fig('결제를 넣으면 대여도 잠겨요', 900, 'A와 B가 결제 P91과 P92를 넣으면서 부모인 대여 R91에 공유 잠금을 함께 쥐고, 둘 다 R91을 바꾸려고 서로의 공유 잠금이 풀리기를 기다리는 그림')
for y, who, p, tone in ((78, 'A', 'P91', 'main'), (158, 'B', 'P92', 'shared')):
    f.text(24, y + 29, who, 17, tone, True); f.box(52, y, 130, 46, f'결제 {p} 넣기', tone=tone, size=14.5); f.arrow(186, y + 23, 296, y + 23 + (28 if who == 'A' else -28), '', tone)
f.text(244, 146, '공유 잠금', 14.5, 'plain', True, 'middle'); f.box(300, 104, 130, 76, '대여 R91', tone='plain', size=16)
f.empty(520, 78, 176, 46, 'A: 요금 바꾸기'); f.empty(520, 158, 176, 46, 'B: 요금 바꾸기'); f.arrow(516, 101, 434, 128, '', 'bad'); f.arrow(516, 181, 434, 156, '', 'bad'); f.text(608, 147, '서로 기다림', 15, 'bad', True, 'middle')
f.end(220)
f.save('DB-22_외래키의_잠금')

# ── 22.9 버전 확인 ────────────────────────────────────────────
assert 값('22-09', 'mysql', 3).startswith('1 row') and 값('22-09', 'mysql', 4).startswith('0 rows')
f = Fig('늦은 쪽은 0행을 받아요', 900, 'A와 B가 모두 버전 7을 읽고, A가 version_no=7 조건으로 먼저 8로 바꾸면, B의 같은 조건은 0행이 되는 시간표')
f.lane(74, '세션 A', [(0, 1.3, '7 읽음', 'plain'), (2.8, 1.7, '7이면 8로', 'main')], 7, 'main'); X = f.lane(128, '세션 B', [(1.3, 1.3, '7 읽음', 'plain'), (4.5, 1.6, '7이면 8로', 'bad')], 7, 'shared')
f.text(X(4.6), 99, '1행', 16, 'good', True); f.text(X(6.2), 153, '0행', 16, 'bad', True)
f.end(184)
f.save('DB-22_버전_확인')

# ── 22.9 부모 줄을 문지기로 ───────────────────────────────────
assert 값('22-10', 'mysql', 3) == '0' and 값('22-10', 'mysql', 9) == '1000'
f = Fig('대여 줄이 문지기예요', 900, 'A가 대여 R91을 잠그고 결제 합계 0원을 확인한 뒤 1,000원을 결제하는 동안 B는 R91 앞에서 기다리고, 깨어나서 합계 1,000원을 보고 그만두는 시간표')
X = f.lane(74, '세션 A', [(0, 1.3, 'R91 잠금', 'main'), (1.3, 1.2, '합계 0원', 'plain'), (2.5, 1.5, '1,000원 결제', 'main')], 7, 'main'); f.lane(128, '세션 B', [(1.6, 2.4, 'R91 기다림', 'bad', 1), (4, 1.6, '합계 1,000원', 'good')], 7, 'shared')
f.line(X(4), 66, X(4), 184, 'plain', width=2); f.text(X(4), 202, 'A의 COMMIT', 14.5, 'plain', True, 'middle'); f.text(X(5.7), 153, '그만둠', 15.5, 'good', True)
f.end(216)
f.save('DB-22_문지기')

# ── 22.10 잠그기 전에 읽으면 ──────────────────────────────────
assert 값('22-11', 'mysql', 10) == '0' and 값('22-11', 'pg', 10) == '1000'
f = Fig('가볍게 읽은 순간 사진이 찍혔어요', 900, 'B가 잠그기 전에 상태를 한 번 읽어 사진이 찍히고, A가 1,000원을 결제한 뒤 깨어나서 합계를 물으면 옛 사진의 0원을 보고 또 결제하려는 시간표')
X = f.lane(74, '세션 A', [(0, 1.3, 'R91 잠금', 'main'), (2.5, 1.5, '1,000원 결제', 'main')], 7, 'main'); f.lane(128, '세션 B', [(1.2, 1.1, '읽기', 'shared'), (2.4, 1.6, 'R91 기다림', 'bad', 1), (4, 1.4, '합계 0원', 'bad')], 7, 'shared')
f.line(X(4), 66, X(4), 184, 'plain', width=2); f.text(X(4), 202, 'A의 COMMIT', 14.5, 'plain', True, 'middle'); f.text(X(1.75), 190, '여기서 사진', 14.5, 'shared', True, 'middle'); f.text(X(5.5), 153, '또 결제', 15.5, 'bad', True)
f.end(216)
f.save('DB-22_먼저_찍힌_사진')
