"""06장의 그림. 줄 수와 값은 _실습/results/06.{mysql,pg}.json 에서 읽어요"""
from 공통 import Fig, 결과, 글

# ── 대표: 바뀐 줄 수 ──────────────────────────────────────────
t = 글('06-07'); assert '1 row affected' in t and '0 rows affected' in t and 'UPDATE 0' in 글('06-07', 'pg')
f = Fig('둘 다 성공인데 바뀐 줄 수가 달라요', 900, '있는 자전거 B17을 고치면 1줄이 바뀌고, 없는 자전거 B99를 고치면 오류 없이 0줄이 바뀌는 비교')
f.cols(80, '한 일', '보낸 SQL', '바뀐 줄')
y = f.duo(90, 'B17 고치기', "UPDATE … SET condition_v = 'FIXING'\nWHERE bike_no = '[[B17]]'", '1줄', 'good', sub='있는 자전거')
y = f.duo(y, 'B99 고치기', "UPDATE … SET condition_v = 'FIXING'\nWHERE bike_no = '[[B99]]'", '0줄', 'bad', sub='없는 자전거')
f.end(y - 6)
f.save('DB-06_바뀐_줄_수')

# ── 6.2 하나가 걸리면 ─────────────────────────────────────────
n = 결과('06-04')[0][0]
f = Fig('한 문장은 전부 들어가거나 하나도 안 들어가요', 900, f'B21, B17, B22를 한 문장으로 넣으면 이미 있는 B17 때문에 셋 다 취소되고 표는 {n}줄 그대로인 그림')
for i, (b, s, tone) in enumerate((('B21', '멀쩡함', 'good'), ('B17', '이미 있음', 'bad'), ('B22', '멀쩡함', 'good'))): f.box(24 + i * 108, 72, 100, 50, b, sub=s, tone=tone)
f.arrow(340, 97, 400, 97, tone='bad'); f.box(402, 72, 130, 50, '셋 다 취소', tone='bad'); f.arrow(532, 97, 566, 97); f.box(568, 72, 128, 50, f'{n}줄 그대로')
f.end(132)
f.save('DB-06_하나가_걸리면')

# ── 6.2 번호의 구멍 ───────────────────────────────────────────
m, p = int(결과('06-05')[0][0]), int(결과('06-06', 'pg')[0][0])
f = Fig('실패한 시도도 번호를 써 버려요', 900, f'앞의 네 줄이 1부터 4를 쓴 뒤 실패한 INSERT가 MySQL에서는 5, 6, 7을, PostgreSQL에서는 5, 6을 써서 B23이 각각 {m}번과 {p}번이 되는 그림')
for y, h, new in ((72, 'MySQL', m), (124, 'PostgreSQL', p)):
    f.text(24, y + 26, h, 15, 'plain', True)
    for k in range(1, new + 1):
        x = 130 + (k - 1) * 68
        if k <= 4: f.box(x, y, 60, 40, str(k))
        elif k < new: f.empty(x, y, 60, 40, str(k))
        else: f.box(x, y, 60, 40, str(k), tone='good')
f.text(262, 190, '들어간 네 줄', 14, 'rest', anchor='middle'); f.text(470, 190, '실패한 INSERT', 14, 'bad', True, 'middle'); f.text(620, 190, 'B23', 14, 'good', True, 'middle')
f.end(200)
f.save('DB-06_번호의_구멍')

# ── 6.3 조건부 갱신 ───────────────────────────────────────────
t = 글('06-08').split('\n'); assert '1 row' in 글('06-08') and '0 rows' in 글('06-08')
f = Fig('같은 문장을 두 번 보내면 두 번째는 0줄이에요', 900, '수리 중일 때만 완료로 바꾸는 문장이 B18을 한 번은 FIXING에서 DONE으로 바꾸고, 다시 보내면 이미 DONE이라 0줄인 그림')
f.box(24, 72, 130, 50, 'FIXING', sub='B18', tone='shared'); f.arrow(154, 97, 292, 97, '1줄', tone='good'); f.box(294, 72, 130, 50, 'DONE', sub='B18', tone='good'); f.arrow(424, 97, 562, 97, '0줄', tone='bad'); f.box(564, 72, 130, 50, 'DONE', sub='그대로', tone='rest')
f.text(223, 122, '내가 바꿨다', 14, 'good', True, 'middle'); f.text(493, 122, '조건에 안 맞음', 14, 'bad', True, 'middle')
f.end(136)
f.save('DB-06_조건부_갱신')

# ── 6.3 맞은 줄과 달라진 줄 ───────────────────────────────────
assert 'matched: 1  Changed: 0' in 글('06-09')
f = Fig('이미 DONE인 줄을 DONE으로 바꾸면 몇 줄일까요?', 900, '맞은 줄은 1이고 값이 달라진 줄은 0인데, MySQL 터미널은 0을, 자바 드라이버와 PostgreSQL은 1을 알려 주는 비교')
f.box(24, 80, 190, 50, '맞은 줄 1', tone='main'); f.box(24, 146, 190, 50, '달라진 줄 0', tone='shared')
for y, s, d, tone in ((68, 'PostgreSQL', '1', 'main'), (112, '자바의 MySQL 드라이버', '1', 'main'), (156, 'MySQL 터미널', '0', 'shared')):
    f.arrow(214, 105 if tone == 'main' else 171, 330, y + 18, tone=tone); f.box(332, y, 250, 36, s, tone=tone); f.text(620, y + 25, d, 20, tone, True, 'middle')
f.end(204)
f.save('DB-06_맞은_줄과_달라진_줄')

# ── 6.3 맞바꾸기 ──────────────────────────────────────────────
pg, my = 결과('06-10', 'pg')[0], 결과('06-10')[0]
f = Fig('두 칸을 맞바꾸면 MySQL은 20만 남아요', 900, f'a가 10, b가 20일 때 PostgreSQL은 바꾸기 전 값으로 계산해 {pg[0]}, {pg[1]}이 되고, MySQL은 왼쪽부터 처리해 {my[0]}, {my[1]}이 되는 비교')
for y, h, s, v, t in ((68, 'PostgreSQL', '모두 바꾸기 전 값', pg, 'good'), (128, 'MySQL', '왼쪽부터 차례로', my, 'bad')):
    f.box(24, y, 180, 48, h, sub=s); f.row(236, y + 4, (80, 80), ('a 10', 'b 20'), h=40, size=16); f.arrow(396, y + 24, 480, y + 24, tone=t); f.row(484, y + 4, (80, 80), (f'a {v[0]}', f'b {v[1]}'), tone=t, h=40, size=16, bold=True)
f.end(184)
f.save('DB-06_두_칸_맞바꾸기')

# ── 6.5 다섯 단계 ─────────────────────────────────────────────
n3 = len(결과('06-11')); assert '2 rows affected' in 글('06-12')
f = Fig('조회하고, 고치고, 다시 보고, 확정해요', 900, f'같은 조건으로 조회해 {n3}줄을 보고 조건을 고친 뒤, BEGIN, UPDATE 2줄, 다시 SELECT, COMMIT 또는 ROLLBACK으로 끝내는 다섯 단계')
for i, (c, s, b, t) in enumerate((('SELECT', '같은 조건', f'{n3}줄, 조건 고침', 'main'), ('BEGIN', '확정 미룸', '', 'plain'), ('UPDATE', '줄 수 확인', '2줄, 예상대로', 'shared'), ('SELECT', '내용 확인', 'B19, B23', 'main'), ('COMMIT', '또는 ROLLBACK', '확정', 'good'))):
    x = 24 + i * 138; f.box(x, 72, 114, 56, c, sub=s, tone=t, size=15); f.text(x + 57, 152, b, 14, t, True, 'middle')
    if i < 4: f.arrow(x + 114, 100, x + 137, 100)
f.end(162)
f.save('DB-06_고치는_다섯_단계')

# ── 6.6 확인과 수정 사이 ──────────────────────────────────────
f = Fig('확인하고 고치는 사이에 다른 사람이 들어와요', 900, '두 기사가 모두 WAITING을 읽고 둘 다 고쳐서 둘 다 맡았다고 생각하지만, 조건을 UPDATE에 넣으면 한 명은 1줄, 다른 한 명은 0줄을 받는 비교')
f.head(24, 80, '읽고 나서 고치기', tone='bad'); f.head(24, 206, '조건을 UPDATE에 넣기', tone='good')
for i, n in enumerate(('기사 1', '기사 2')):
    y = 92 + i * 44; f.text(24, y + 24, n, 14, 'plain', True); f.bar(100 + i * 60, y, 150, 36, 'WAITING 읽음', tone='main'); f.bar(330 + i * 60, y, 120, 36, '고침', tone='bad'); f.text(596, y + 24, '맡았다', 14, 'bad', True)
    y = 218 + i * 44; f.text(24, y + 24, n, 14, 'plain', True); f.bar(100 + i * 160, y, 150, 36, 'UPDATE', tone='good'); f.text(596, y + 24, ('1줄, 맡았다', '0줄, 늦었다')[i], 14, 'good' if i == 0 else 'shared', True)
f.end(308)
f.save('DB-06_확인과_수정_사이')
