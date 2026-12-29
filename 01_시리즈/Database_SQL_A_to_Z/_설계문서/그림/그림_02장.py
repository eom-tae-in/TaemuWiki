"""02장의 그림. 값은 _실습/results/02.{mysql,pg}.json 에서 읽어요"""
from 공통 import Fig, 결과

# ── 대표: 반올림이 날짜를 바꿔요 ───────────────────────────────
f = Fig('0.4초를 올렸더니 날짜가 바뀌었어요', 900, '초까지만 담는 칸에 23시 59분 59.4초를 넣으면 5월 18일로 남지만 59.6초를 넣으면 반올림되어 5월 19일 0시가 되는 그림')
시 = lambda s: f'{(int(s[11:13]) + 9) % 24:02d}{s[13:]}'
f.text(28, 82, '빌린 시각 (한국)', 14, 'rest'); f.text(268, 82, '초까지만 담는 칸', 14, 'rest'); f.text(508, 82, '집계되는 날', 14, 'rest')
for i, (넣음, r) in enumerate(zip(('59.4', '59.6'), 결과('02-10'))):
    t, y, 날 = ('good', 'bad')[i], 94 + i * 62, '5월 19일' if r[1][11:13] == '15' else '5월 18일'
    f.box(24, y, 178, 48, f'23:59:{넣음}', size=16); f.arrow(202, y + 24, 262, y + 24, tone=t); f.box(264, y, 178, 48, 시(r[1]), tone=t, size=16); f.arrow(442, y + 24, 502, y + 24, tone=t); f.box(504, y, 192, 48, 날, tone=t, size=16)
f.end(212)
f.save('DB-02_반올림이_날짜를_바꿔요')

# ── 2.1 글자로 비교 ───────────────────────────────────────────
f = Fig('글자는 맨 앞 한 글자에서 승부가 나요', 900, '숫자로는 9가 10보다 작지만, 글자로는 첫 글자 9와 1을 비교해서 10이 먼저가 되고 뒤의 0은 보지 않는 그림')
f.head(24, 82, '숫자로'); f.box(24, 96, 70, 44, '9'); f.text(116, 124, '<', 20, 'good', True, 'middle'); f.box(138, 96, 70, 44, '10'); f.text(24, 172, '9가 작아요', 15, 'good', True)
f.head(330, 82, '글자로'); f.box(330, 96, 44, 44, '9', tone='main'); f.text(410, 124, '>', 20, 'bad', True, 'middle'); f.box(446, 96, 44, 44, '1', tone='main'); f.empty(494, 96, 44, 44, ''); f.text(516, 124, '0', 15, 'rest', True, 'middle')
f.text(330, 172, '10이 작아요', 15, 'bad', True); f.text(552, 124, '안 봐요', 14, 'rest')
f.end(182)
f.save('DB-02_글자로_비교하면')

# ── 2.2 십진수와 이진수 ───────────────────────────────────────
정, 근, 정판, 근판 = 결과('02-03')[0]
f = Fig('0.1 더하기 0.2가 0.3이 아닐 수 있어요', 900, f'DECIMAL은 {정}으로 정확히 같고 DOUBLE은 {근}이라 0.3과 다르다고 나오는 비교')
for y, n, s, v, p, t in ((68, 'DECIMAL', '십진수 그대로', 정, 정판, 'good'), (128, 'DOUBLE', '이진수로 비슷하게', 근, 근판, 'bad')):
    f.box(24, y, 178, 48, n, sub=s, size=14); f.arrow(202, y + 24, 248, y + 24, tone=t); f.box(250, y, 262, 48, str(v), tone=t, size=16); f.arrow(512, y + 24, 558, y + 24, tone=t); f.box(560, y, 136, 48, f'0.3과 {p}', tone=t, size=15)
f.end(182)
f.save('DB-02_십진수와_이진수')

# ── 2.3 글자와 바이트 ─────────────────────────────────────────
a, b, c, d = map(int, 결과('02-05')[0])
f = Fig('글자 수와 바이트 수는 달라요', 900, f'자전거 세 글자는 {b}바이트이고 자전거 이모지 한 글자는 {d}바이트인 칸 그림')
for i, g in enumerate('자전거'):
    x = 24 + i * 126; f.box(x, 72, 118, 38, g, tone='main'); [f.box(x + j * 40, 116, 38, 26, '', tone='rest') for j in range(b // a)]
f.text(24, 170, f'{a}글자  {b}바이트', 16, 'main', True)
f.box(480, 72, 158, 38, '이모지', tone='shared'); [f.box(480 + j * 40, 116, 38, 26, '', tone='rest') for j in range(d)]
f.text(480, 170, f'{c}글자  {d}바이트', 16, 'shared', True)
f.end(180)
f.save('DB-02_글자와_바이트')

# ── 2.3 같은 글자인지 ─────────────────────────────────────────
f = Fig('같은 글자인지는 제품마다 다르게 봐요', 900, 'Bike와 bike, café와 cafe를 MySQL은 같다고 하고 PostgreSQL은 다르다고 하며, 끝에 빈칸이 붙은 bike는 둘 다 다르다고 하는 비교')
f.text(420, 82, 'MySQL', 15, 'plain', True, 'middle'); f.text(606, 82, 'PostgreSQL', 15, 'plain', True, 'middle')
for i, ((x, y_), m, p) in enumerate(zip((('Bike', 'bike'), ('café', 'cafe'), ('bike', 'bike␣')), 결과('02-06')[0], 결과('02-06', 'pg')[0])):
    y = 94 + i * 46; f.box(24, y, 126, 38, x); f.box(166, y, 126, 38, y_)
    for cx, v in ((336, m), (522, p)): f.box(cx, y, 168, 38, v, tone='shared' if v == '같다' else 'rest')
f.end(234)
f.save('DB-02_같은_글자인지')

# ── 2.4 0원과 NULL ───────────────────────────────────────────
R = {r[0]: r for r in 결과('02-08')}
f = Fig('0원은 정해진 것, NULL은 모르는 것', 900, 'R05의 0은 공짜로 확정된 값이고 R06의 NULL은 타는 중이라 아직 모르는 값인데, NULL 자리에 0을 넣으면 둘이 똑같아져 구분할 수 없는 그림')
f.text(28, 82, '대여', 13, 'rest'); f.text(258, 82, '뜻', 13, 'rest'); f.text(494, 82, 'NULL을 0으로 바꾸면', 13, 'rest')
for y, r, t in ((92, R['R05'], 'good'), (142, R['R06'], 'shared')):
    f.row(24, y, (60, 90), (r[0], 'NULL' if r[2] is None else f'{r[2]}원'), h=38, size=15, bold=True); f.arrow(174, y + 19, 252, y + 19, tone=t); f.box(254, y, 170, 38, r[3], tone=t); f.arrow(424, y + 19, 490, y + 19); f.row(492, y, (60, 90), (r[0], '0원'), tone='bad', h=38, size=15, bold=True)
f.text(656, 142, '똑같음', 14, 'bad', True)
f.end(190)
f.save('DB-02_공짜와_아직_모름')

# ── 2.4 기본값이 쓰이는 때 ────────────────────────────────────
f = Fig('기본값은 안 적었을 때만 쓰여요', 900, 'priority를 안 적으면 기본값 0이 저장되고, NULL을 직접 적으면 거절되며, 기본값이 없는 rider_id를 안 적어도 거절되는 세 경우')
f.cols(80, '한 일', 'INSERT', '결과')
y = f.duo(90, '안 적음', "(memo_id, rider_id)\nVALUES (1, 'U1')", '0 저장', sub='priority')
y = f.duo(y, 'NULL을 적음', "(memo_id, rider_id, priority)\nVALUES (2, 'U1', NULL)", '거절', 'bad', sub='priority')
y = f.duo(y, '기본값 없는 칸', '(memo_id)\nVALUES (3)', '거절', 'bad', sub='rider_id')
f.end(y - 6)
f.save('DB-02_기본값이_쓰이는_때')

# ── 2.5 벽시계와 순간 ─────────────────────────────────────────
u, s = 결과('02-11', n=0)[0], 결과('02-11', n=1)[0]
f = Fig('순간은 읽는 곳의 시계로 바뀌어 보여요', 900, 'UTC로 5월 18일 0시를 넣고 서울에서 읽으면, 벽시계 값은 그대로 0시이고 순간은 9시로 보이는 그림')
f.text(308, 82, 'UTC로 접속해 읽기', 14, 'rest', anchor='middle'); f.text(570, 82, '서울로 접속해 읽기', 14, 'rest', anchor='middle')
for y, n, i, t in ((94, '벽시계 값', 1, 'plain'), (154, '순간', 2, 'main')):
    f.box(24, y, 150, 48, n, tone=t, size=16)
    for x, r in ((190, u), (452, s)): f.box(x, y, 236, 48, f'5/18 {r[i][11:16]}', tone='shared' if r is s and i == 2 else t, size=17)
f.end(210)
f.save('DB-02_벽시계와_순간')

# ── 2.6 JSON ──────────────────────────────────────────────────
j, b = 결과('02-14', 'pg')[0]; m = 결과('02-13')[0][0]; assert m == b
f = Fig('정리해서 담으면 같은 키는 하나만 남아요', 900, 'bell이 두 번 나오는 JSON을 json에 넣으면 그대로 남고, jsonb와 MySQL의 JSON에 넣으면 마지막 bell만 남는 그림')
for y, n, s, v, t in ((68, 'PostgreSQL json', '받은 글자 그대로', j, 'plain'), (128, 'jsonb, MySQL JSON', '해석해서 정리', b, 'main')):
    f.box(24, y, 190, 48, n, sub=s, tone=t, size=14); f.arrow(214, y + 24, 254, y + 24, tone=t); f.box(256, y, 440, 48, ''); f.code(272, y + 29, v, size=14, room=410)
f.end(182)
f.save('DB-02_JSON을_담는_법')

# ── 2.7 숫자로 찾으면 ─────────────────────────────────────────
rows = [r[0] for r in 결과('02-15')]
f = Fig('7을 하나 찾으려다 셋을 찾았어요', 900, '글자 칸의 7과 07과 7번을 숫자 7과 비교하면 MySQL은 셋 다 숫자 7로 바꿔 모두 찾고, PostgreSQL은 비교할 수 없다며 멈추는 그림')
f.text(28, 82, '저장된 글자', 14, 'rest'); f.text(238, 82, 'MySQL이 바꾼 값', 14, 'rest'); f.text(476, 82, 'locker_no = 7', 14, 'rest')
for i, v in enumerate(sorted(rows, key=lambda v: ('7', '07', '7번').index(v))):
    y = 94 + i * 44; f.box(24, y, 140, 36, f"'{v}'"); f.arrow(164, y + 18, 232, y + 18); f.box(234, y, 140, 36, '7', tone='shared'); f.arrow(374, y + 18, 470, y + 18, tone='bad'); f.box(472, y, 140, 36, '찾음', tone='good' if v == '7' else 'bad')
f.text(24, 250, 'PostgreSQL은 오류를 내고 멈춰요', 15, 'main', True)
f.end(258)
f.save('DB-02_숫자로_찾으면')
