"""24장의 그림. 값은 두 세션 대본, 실행 결과, backfill_*.txt(_실습/results)에서 읽어요"""
import re
from 공통 import Fig, ROOT, 결과, 글, 세션
값 = lambda k, e, i: 세션(k, e)[i - 1][2]
읽기 = lambda n: (ROOT / '_실습/results' / n).read_text()

# ── 대표 ──────────────────────────────────────────────────────
f = Fig('새 자리를 더하고, 옮기고, 나중에 지워요', 900, '요금 열 fee_krw 1000만 있던 표에 빈 새 열을 더하고, 값을 채우고, 마지막에 옛 열을 지우며, 앞의 세 때는 옛 앱도 일하고 마지막 때는 새 앱만 일하는 네 단계')
옛, 새 = ('fee_krw', '1000', 'main'), ('fee_amount', '1000', 'good')
for i, (t, old, new, app, tone) in enumerate((('지금', 1, None, '옛 앱', 'main'), ('넓히기', 1, '', '옛 앱', 'main'), ('채우기', 1, '1000 KRW', '옛 앱, 새 앱', 'good'), ('좁히기', 0, '1000 KRW', '새 앱', 'good'))):
    x = 24 + i * 172; f.text(x, 84, t, 15.5, 'plain', True)
    if old: f.box(x, 96, 142, 44, '1000', 'fee_krw', tone='main', size=15)
    if new == '': f.box(x, 146, 142, 44, '비어 있음', 'fee_amount', tone='plain', size=14.5, dashed=True)
    elif new: f.box(x, 146, 142, 44, new, 'fee_amount', tone='good', size=15)
    if i < 3: f.arrow(x + 146, 143, x + 168, 143)
    f.text(x, 214, app, 14.5, tone, True)
f.end(230)
f.save('DB-24_넓히고_옮기고_좁히기')

# ── 24.1 줄이 막혀요 ──────────────────────────────────────────
assert 값('24-01', 'mysql', 7).startswith('대기 끝: **3') and 값('24-01', 'pg', 7).startswith('대기 끝: **3')
f = Fig('시작도 못 한 ALTER가 문을 막아요', 900, '통계 화면 A가 조회하고 끝내지 않은 사이 B의 ALTER가 기다리고, 그 뒤에 온 손님 C의 조회까지 A가 커밋할 때까지 기다리는 시간표')
X = f.lane(74, 'A 통계', [(0, .9, '조회: 3', 'main'), (.9, 3.6, '안 끝낸 트랜잭션', 'plain')], 7, 'main'); f.lane(126, 'B ALTER', [(1.3, 3.2, '기다림', 'bad', 1), (4.5, 1, '끝', 'shared')], 7, 'shared'); f.lane(178, 'C 손님', [(2, 3.5, '기다림', 'bad', 1), (5.5, 1.2, '조회: 3', 'plain')], 7, 'plain')
f.line(X(4.5), 66, X(4.5), 232, 'plain', width=2); f.text(X(4.5), 250, 'A의 COMMIT', 14.5, 'plain', True, 'middle')
f.end(264)
f.save('DB-24_ALTER가_막은_문')

# ── 24.1 한도 ─────────────────────────────────────────────────
assert '1205' in 값('24-02', 'mysql', 6) and 값('24-02', 'mysql', 7).startswith('대기 끝: **3')
f = Fig('1초만 기다리면 손님도 1초만 기다려요', 900, 'B가 기다리는 한도를 1초로 두자 1초 뒤 포기하고, A가 아직 끝나지 않았는데도 C의 조회가 바로 풀려나는 시간표')
X = f.lane(74, 'A 통계', [(0, .9, '조회: 3', 'main'), (.9, 6, '안 끝낸 트랜잭션', 'plain')], 7, 'main'); f.lane(126, 'B ALTER', [(1.3, 2, '기다림 1초', 'bad', 1), (3.3, 1.1, '포기', 'shared')], 7, 'shared'); f.lane(178, 'C 손님', [(2, 1.3, '기다림', 'bad', 1), (3.3, 1.2, '조회: 3', 'good')], 7, 'plain')
f.end(236)
f.save('DB-24_기다리는_한도')

# ── 24.2 표시만 바꾸기와 다시 쓰기 ────────────────────────────
a, b, c = 결과('24-04', 'mysql', 0)[0][0], 결과('24-04', 'mysql', 1)[0][0], 결과('24-06', 'mysql', 0)[0][0]
p, q, r = 결과('24-05', 'pg', 0)[0][0], 결과('24-05', 'pg', 1)[0][0], 결과('24-07', 'pg')[0][0]
assert a == b != c and p == q != r
f = Fig('파일 번호가 그대로면 가벼운 변경이에요', 900, f'열을 더하면 파일 번호가 MySQL {a}, PostgreSQL {p} 그대로이고, 타입을 바꾸면 {c}과 {r}로 바뀌어 십만 줄을 새 파일에 다시 쓴 비교')
for x, t in ((128, '처음'), (320, '열 더하기'), (520, '타입 바꾸기')): f.text(x + 75, 82, t, 14, 'rest', True, 'middle')
for i, (t, v) in enumerate((('MySQL', (a, b, c)), ('PostgreSQL', (p, q, r)))):
    y = 94 + i * 52; f.text(24, y + 27, t, 15, 'plain', True)
    for j, x in enumerate((128, 320, 520)): f.box(x, y, 150, 42, v[j], tone=('plain', 'good', 'bad')[j], size=15.5)
    f.arrow(282, y + 21, 316, y + 21, '', 'good'); f.arrow(474, y + 21, 516, y + 21, '', 'bad')
f.text(395, 212, '표시만 바꿈', 14.5, 'good', True, 'middle'); f.text(595, 212, '100,000줄 다시 씀', 14.5, 'bad', True, 'middle')
f.end(226)
f.save('DB-24_파일_번호')

# ── 24.2 인덱스 만들기 ────────────────────────────────────────
assert 값('24-03', 'pg', 3) == '3' and '대기' in 값('24-03', 'pg', 4)
f = Fig('보통 CREATE INDEX는 쓰기를 세워요', 900, 'PostgreSQL에서 A가 CREATE INDEX를 하고 끝내지 않은 동안 B의 조회는 3을 바로 받지만 UPDATE는 A가 끝날 때까지 기다리는 시간표')
X = f.lane(74, 'A 인덱스', [(0, 4.6, 'CREATE INDEX', 'main')], 7, 'main'); f.lane(126, 'B 손님', [(.7, 1.2, '조회: 3', 'good'), (2.1, 2.5, 'UPDATE 기다림', 'bad', 1), (4.6, 1.3, '1행 바꿈', 'plain')], 7, 'shared')
f.line(X(4.6), 66, X(4.6), 182, 'plain', width=2); f.text(X(4.6), 200, 'A가 끝남', 14.5, 'plain', True, 'middle')
f.end(214)
f.save('DB-24_인덱스_만들기')

# ── 24.3 옆 버전끼리 ──────────────────────────────────────────
f = Fig('옆 버전끼리는 언제나 맞아요', 900, '앱 버전 v1은 옛 열을 읽고 쓰고, v2는 옛 열을 읽고 둘 다 쓰고, v3은 새 열을 읽고 둘 다 쓰고, v4는 새 열만 읽고 쓰는 표')
f.text(24, 129, 'fee_krw', 15, 'main', True); f.text(24, 179, 'fee_amount', 15, 'good', True)
for i, (v, o, n) in enumerate((('v1', '읽기, 쓰기', ''), ('v2', '읽기, 쓰기', '쓰기'), ('v3', '쓰기', '읽기, 쓰기'), ('v4', '', '읽기, 쓰기'))):
    x = 132 + i * 142; f.text(x + 66, 86, v, 15.5, 'plain', True, 'middle')
    f.box(x, 104, 132, 40, o or '안 씀', tone='main' if o else 'rest', size=14.5, dashed=not o); f.box(x, 154, 132, 40, n or '안 씀', tone='good' if n else 'rest', size=14.5, dashed=not n)
f.end(210)
f.save('DB-24_앱_버전_넷')

# ── 24.4 옛 앱의 INSERT ───────────────────────────────────────
ids = [[x[0] for x in 결과('24-09', e)] for e in ('mysql', 'pg')]; assert ids == [['R900001'], ['R900001', 'R900002']], ids
f = Fig('열 이름을 적은 INSERT만 살아남아요', 900, '새 열을 더한 뒤 열 이름을 적은 INSERT는 두 제품에서 저장되지만, 이름을 적지 않은 INSERT는 MySQL에서 오류 1136이 나고 PostgreSQL에서는 새 열이 빈 채 저장되는 비교')
f.text(400, 82, 'MySQL', 14, 'rest', True, 'middle'); f.text(600, 82, 'PostgreSQL', 14, 'rest', True, 'middle')
for i, (t, m, p_) in enumerate((('이름을 적은 INSERT', ('저장됨', 'good'), ('저장됨', 'good')), ('이름을 안 적은 INSERT', ('오류 1136', 'bad'), ('빈 열로 저장됨', 'shared')))):
    y = 94 + i * 52; f.text(24, y + 27, t, 15, 'plain', True); f.box(312, y, 176, 42, m[0], tone=m[1], size=15); f.box(512, y, 176, 42, p_[0], tone=p_[1], size=15)
f.end(202)
f.save('DB-24_옛_앱의_INSERT')

# ── 24.5 트리거 ───────────────────────────────────────────────
t0, t1 = 결과('24-13', 'mysql', 0)[0], 결과('24-13', 'mysql', 1)[0]; assert t0[2:] == [None] * 3 and t1[2:] == ['1500', '1500', 'KRW']
f = Fig('앱은 하나만 썼는데 둘이 채워져요', 900, '옛 앱이 fee_krw에 1500만 쓰면, 줄이 저장되기 직전 트리거가 fee_amount 1500과 currency_code KRW를 채우는 그림')
f.box(24, 84, 150, 54, '1500', 'fee_krw', tone='main', size=16); f.text(99, 160, '옛 앱이 쓴 값', 14.5, 'main', True, 'middle'); f.arrow(178, 111, 230, 111); f.box(234, 84, 116, 54, '트리거', tone='shared', size=15.5); f.arrow(354, 111, 406, 111)
f.box(410, 84, 90, 54, '1500', 'fee_krw', tone='main', size=15.5); f.box(506, 84, 94, 54, '1500', 'fee_amount', tone='good', size=15.5); f.box(606, 84, 90, 54, 'KRW', '통화', tone='good', size=15.5); f.text(553, 160, '저장된 줄', 14.5, 'good', True, 'middle')
f.end(176)
f.save('DB-24_트리거가_채워요')

# ── 24.6 손님이 기다린 시간 ───────────────────────────────────
row = re.findall(r'(\d+) ms\s+(\d+)번\s+(\d+) ms', 읽기('backfill_compare.mysql.txt')); (T1, n1, w1), (T2, n2, w2) = [tuple(map(int, x)) for x in row]; assert w1 > 40 * w2 and T2 > T1
f = Fig('전체는 길어져도 손님은 덜 기다려요', 900, f'MySQL에서 한 번에 채우면 전체 {T1:,}ms에 손님이 가장 오래 {w1:,}ms 기다리고, 2,000줄씩 나누면 전체 {T2:,}ms에 {w2}ms만 기다리는 막대 비교')
S = 430 / T2
for i, (h, vals) in enumerate((('전체 시간', (T1, T2)), ('손님의 가장 긴 대기', (w1, w2)))):
    y = 88 + i * 104; f.text(24, y, h, 15, 'plain', True)
    for j, v in enumerate(vals):
        yy = y + 12 + j * 36; f.text(40, yy + 20, ('한 번에', '나눠서')[j], 14.5, 'rest'); f.bar(120, yy, max(3, v * S), 28, tone='main' if i == 0 else ('bad', 'good')[j]); f.text(120 + max(3, v * S) + 10, yy + 20, f'{v:,}ms', 15, 'plain' if i == 0 else ('bad', 'good')[j], True)
f.end(282)
f.save('DB-24_손님이_기다린_시간')

# ── 24.6 이어서 하기 ──────────────────────────────────────────
b = re.findall(r'묶음 (\d+)개.*?남은 줄 (\d+)', 읽기('backfill_resume.mysql.txt')); assert [x[0] for x in b] == ['12', '12', '50', '50'] and [x[1] for x in b] == ['68400', '68400', '0', '0']
f = Fig('기록이 있으면 멈춘 곳에서 이어요', 900, '12묶음 뒤에 멈추고, 다음 묶음 도중에 죽어도 기록은 12묶음 그대로이며, 이어서 하면 50묶음까지 끝나고, 한 번 더 돌려도 할 일이 없는 진행 막대')
for i, (t, n, note, tone) in enumerate((('멈춤', 12, '12묶음', 'main'), ('도중에 죽음', 12, '12묶음 그대로', 'bad'), ('이어서', 50, '50묶음, 끝', 'good'), ('한 번 더', 50, '할 일 없음', 'good'))):
    y = 72 + i * 40; W = 400; f.text(24, y + 20, t, 15, 'plain', True); f.box(134, y, W, 28, '', tone='rest'); f.bar(134, y, W * n / 50, 28, tone='main' if n == 12 else 'good')
    if i == 2: f.bar(134, y, W * 12 / 50, 28, tone='main')
    f.text(134 + W + 14, y + 20, note, 15, tone, True)
f.end(240)
f.save('DB-24_이어서_하기')

# ── 24.7 확인하기 ─────────────────────────────────────────────
al, em, sa = map(int, 결과('24-14', 'mysql', 0)[0]); assert em + sa == al and 결과('24-14', 'mysql', 1) == [['0']]
f = Fig('모든 줄이 두 칸 중 하나에 들어가요', 900, f'{al:,}줄이 둘 다 빈 {em:,}줄과 두 값이 같은 {sa:,}줄로 나뉘고 어긋난 줄은 0인 비례 막대')
W = 672; w = W * em / al; f.bar(24, 76, w, 46, '', tone='rest'); f.bar(24 + w, 76, W - w, 46, f'두 값이 같음 {sa:,}', tone='good', size=15.5); f.text(24, 146, f'둘 다 비어 있음 {em:,}', 15, 'rest', True); f.text(696, 146, '어긋난 줄 0', 15.5, 'good', True, 'end')
f.end(162)
f.save('DB-24_어긋난_줄')

# ── 24.7 제약 걸기 ────────────────────────────────────────────
v0, v1 = dict(결과('24-15', 'pg', 0)), dict(결과('24-15', 'pg', 1)); assert (v0['rental_mig_fee_ck'], v1['rental_mig_fee_ck']) == ('f', 't')
f = Fig('PostgreSQL은 제약을 두 번에 나눠 걸어요', 900, 'NOT VALID로 걸면 새로 들어오는 줄만 바로 검사하고, 그다음 VALIDATE가 이미 있는 줄을 확인하며, 그동안 읽기와 쓰기는 계속되는 두 단계')
for i, (t, o, n) in enumerate((('NOT VALID', '아직 안 봄', '검사'), ('VALIDATE', '확인함', '검사'))):
    y = 94 + i * 52; f.code(24, y + 27, t, 'plain', size=15); f.box(176, y, 330, 42, o, tone='good' if i else 'rest', size=15, dashed=not i); f.box(514, y, 182, 42, n, tone='good', size=15)
f.text(341, 82, '있던 줄', 14, 'rest', True, 'middle'); f.text(605, 82, '새로 오는 줄', 14, 'rest', True, 'middle')
f.end(202)
f.save('DB-24_제약을_나눠_걸기')

# ── 24.8 열을 지울 때 ─────────────────────────────────────────
assert 결과('24-17', 'mysql')[0] == ['rental_mig_chk_1'] and '3959' in 글('24-17', 'mysql') and ['rental_check'] in 결과('24-18', 'pg', 0) and ['rental_check'] not in 결과('24-18', 'pg', 1)
f = Fig('옛 열을 지우면 규칙은 어떻게 될까요?', 900, 'fee_krw를 지우려 하면 MySQL은 그 열을 쓰는 CHECK가 있다며 오류 3959로 거절해 열과 규칙이 남고, PostgreSQL은 열과 함께 CHECK rental_check도 조용히 지우는 비교')
for x, t in ((230, '명령의 결과'), (424, '옛 열'), (590, '옛 CHECK')): f.text(x, 82, t, 14, 'rest', True, 'middle')
for i, (t, r_, tone) in enumerate((('MySQL', '오류 3959', 'bad'), ('PostgreSQL', '성공', 'good'))):
    y = 94 + i * 52; f.text(24, y + 27, t, 15, 'plain', True); f.box(150, y, 160, 42, r_, tone=tone, size=15)
    for x, w in ((352, 144), (518, 144)): f.box(x, y, w, 42, '남음', tone='main', size=15) if i == 0 else f.empty(x, y, w, 42, '사라짐')
f.end(202)
f.save('DB-24_열과_함께_사라진_규칙')

# ── 24.9 업서트 ───────────────────────────────────────────────
m3 = re.findall(r'Query OK, (\d) row', 글('24-20', 'mysql'))[1:4]; p3 = re.findall(r'INSERT 0 (\d)', 글('24-21', 'pg')); assert m3 == ['1', '2', '0'] and p3 == ['1', '1', '1']
f = Fig('없으면 넣고, 있으면 바꿔요', 900, '같은 날짜의 집계 5, 6, 6을 차례로 업서트하면 줄은 늘 하나이고 값은 5, 6, 6이 되며, MySQL은 바뀐 줄 수를 1, 2, 0으로 PostgreSQL은 1, 1, 1로 알려 주는 표')
for x, t in ((236, '표에 남은 줄'), (440, 'MySQL의 답'), (610, 'PostgreSQL의 답')): f.text(x, 82, t, 14, 'rest', True, 'middle')
for i, (t, v, m, p_) in enumerate((('5를 넣기', '5', '1', '1'), ('6을 넣기', '6', '2', '1'), ('6을 또 넣기', '6', '0', '1'))):
    y = 94 + i * 46; f.text(24, y + 25, t, 15, 'plain', True); f.box(146, y, 180, 38, f'5월 18일: {v}', tone='main' if i != 1 else 'shared', size=15); f.box(390, y, 100, 38, m, tone='plain', size=15.5); f.box(560, y, 100, 38, p_, tone='plain', size=15.5)
f.end(242)
f.save('DB-24_업서트')

# ── 24.9 INSERT IGNORE ────────────────────────────────────────
assert 결과('24-22', 'mysql') == [['0']]
f = Fig('잘못된 값도 조용히 넘어가요', 900, '없는 대여 R99의 결제와 정해지지 않은 상태 DONE을 넣으면, MySQL의 INSERT IGNORE는 경고만 남기고 저장하지 않고 PostgreSQL의 DO NOTHING은 오류를 내는 비교')
f.text(410, 82, 'MySQL IGNORE', 14, 'rest', True, 'middle'); f.text(604, 82, 'PostgreSQL DO NOTHING', 14, 'rest', True, 'middle')
for i, t in enumerate(('없는 대여 R99의 결제', '없는 상태값 DONE')):
    y = 94 + i * 52; f.text(24, y + 27, t, 15, 'plain', True); f.box(314, y, 192, 42, '경고만, 저장 안 됨', tone='bad', size=15); f.box(518, y, 172, 42, '오류', tone='good', size=15)
f.end(202)
f.save('DB-24_IGNORE가_넘긴_것')
