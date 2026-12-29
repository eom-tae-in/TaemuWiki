"""04장의 그림. 값은 _실습/results/04.{mysql,pg}.json 에서 읽어요"""
from 공통 import Fig, 결과

# ── 대표: 동률의 순서 ─────────────────────────────────────────
r = 결과('04-08'); assert r[1][1] == r[2][1]; 시 = {k: f'{v[8:10]}일 {int(v[11:13])}시' for k, v in r}; 늘 = [k for k, _ in r]
f = Fig('시작 시각이 같은 두 줄은 순서가 없어요', 900, '시작 시각만으로 정렬하면 R03과 R04의 순서가 실행마다 바뀔 수 있고, 대여 번호까지 정렬하면 늘 R05, R04, R03, R02 순서인 비교')
f.head(24, 80, '시각만으로 정렬', tone='bad'); f.head(452, 80, '대여 번호까지 정렬', tone='good')
바 = [늘[0], 늘[2], 늘[1], 늘[3]]
for x, rs, t, h in ((24, 늘, 'bad', '한 번은'), (228, 바, 'bad', '다음에는'), (452, 늘, 'good', '늘')):
    f.text(x + 4, 102, h, 13, 'rest'); [f.row(x, 110 + i * 34, (70, 110), (k, 시[k]), tone=t if k in ('R03', 'R04') else 'plain') for i, k in enumerate(rs)]
f.end(248)
f.save('DB-04_동률의_순서')

# ── 4.1 읽는 차례 ─────────────────────────────────────────────
f = Fig('적을 때는 SELECT부터, 읽을 때는 FROM부터', 900, 'FROM에서 대여표 8줄을 놓고, WHERE로 4줄만 남기고, SELECT로 칸 둘을 고르고, ORDER BY로 세우고, LIMIT 2로 두 줄을 자르는 차례')
n8, n4 = len(결과('00-01')), len(결과('00-04'))
for i, (c, a, b, t) in enumerate((('FROM', '어느 표', f'{n8}줄', 'plain'), ('WHERE', '어떤 줄', f'{n4}줄', 'main'), ('SELECT', '어떤 칸', '2칸', 'main'), ('ORDER BY', '어떤 순서', '세움', 'main'), ('LIMIT 2', '몇 줄', '2줄', 'good'))):
    x = 24 + i * 138; f.box(x, 72, 112, 56, c, sub=a, tone=t, size=15); f.text(x + 56, 156, b, 17, t if t != 'plain' else 'plain', True, 'middle')
    if i < 4: f.arrow(x + 112, 100, x + 137, 100)
f.end(166)
f.save('DB-04_읽는_차례')

# ── 4.2 CASE ──────────────────────────────────────────────────
f = Fig('CASE는 처음 참인 줄에서 멈춰요', 900, '요금 0원인 R05가 0이면 무료라는 첫 조건에서 참이 되어 멈추고, 둘째 조건 1000 미만도 참이지만 보지 않는 그림')
f.box(24, 120, 110, 44, 'R05', sub='0원')
for i, (c, v, t) in enumerate((("WHEN fee_krw = 0", '무료', 'good'), ("WHEN fee_krw < 1000", '1,000원 미만', 'rest'), ('ELSE', '1,000원 이상', 'rest'))):
    y = 72 + i * 50
    f.box(200, y, 240, 40, c, code=True, size=14, tone='good' if i == 0 else 'plain'); f.arrow(440, y + 20, 500, y + 20, tone=t); f.box(502, y, 194, 40, v, tone=t)
f.arrow(134, 142, 198, 94, tone='good'); f.text(330, 236, '여기부터는 안 봐요', 14, 'rest', anchor='middle')
f.end(246)
f.save('DB-04_처음_참에서_멈춰요')

# ── 4.3 괄호 ──────────────────────────────────────────────────
f = Fig('AND가 먼저 묶여서 지역 조건이 빠졌어요', 900, '괄호가 없으면 A 지역이고 반납했고 S2인 줄 또는 S1이면 아무 줄로 읽혀 B 지역 R02가 섞이고, IN으로 묶으면 A 지역 여섯 줄만 나오는 비교')
a, b = 결과('04-03'), 결과('04-04'); 새 = [x for x in a if x not in b][0]
f.head(24, 80, '괄호 없음', tone='bad'); f.box(24, 92, 250, 44, 'A 지역, 반납, S2', tone='main'); f.text(296, 120, '또는', 15, 'bad', True, 'middle'); f.box(318, 92, 130, 44, 'S1', tone='bad'); f.arrow(448, 114, 492, 114, tone='bad'); f.box(494, 92, 202, 44, f'{len(a)}줄', sub=f'{새[0]} 지역 {새[1]}까지', tone='bad')
f.head(24, 170, '묶음', tone='good'); f.box(24, 182, 170, 44, 'A 지역, 반납', tone='main'); f.text(218, 210, '그리고', 15, 'good', True, 'middle'); f.box(242, 182, 206, 44, 'S1 또는 S2', tone='good'); f.arrow(448, 204, 492, 204, tone='good'); f.box(494, 182, 202, 44, f'{len(b)}줄', sub='A 지역만', tone='good')
f.end(236)
f.save('DB-04_괄호가_없으면')

# ── 4.3 끝을 포함하면 ─────────────────────────────────────────
r = [k for k, _ in 결과('04-05')]; assert r[-1] == 'R07'
f = Fig('BETWEEN은 다음 날 0시까지 넣어요', 900, '한국의 5월 18일을 BETWEEN으로 적으면 5월 19일 0시 정각인 R07이 들어오고, 시작 이상 끝 미만으로 적으면 빠지는 시간표')
f.text(190, 82, '5/18 0시', 14, 'plain', True, 'middle'); f.text(560, 82, '5/19 0시', 14, 'plain', True, 'middle')
for x in (190, 560): f.line(x, 90, x, 226, 'rest', dashed=True, width=1.5)
f.text(24, 126, 'BETWEEN', 14, 'bad', True); f.bar(190, 102, 370, 36, '', tone='bad'); f.box(530, 98, 60, 44, 'R07', tone='bad', size=14); f.text(604, 126, '들어옴', 14, 'bad', True)
f.text(24, 186, '이상, 미만', 14, 'good', True); f.bar(190, 162, 366, 36, '', tone='good'); f.box(566, 158, 60, 44, 'R07', tone='rest', size=14); f.text(640, 186, '빠짐', 14, 'good', True)
f.end(232)
f.save('DB-04_끝을_포함하면')

# ── 4.4 DISTINCT ──────────────────────────────────────────────
one, two = 결과('04-07', n=0), 결과('04-07', n=1)
전 = [('U1', 'S1'), ('U1', 'S1'), ('U2', 'S1'), ('U1', 'S2'), ('U3', 'S2'), ('U4', 'S3'), ('U1', 'S1')]; assert sorted(set(전)) == [tuple(x) for x in two]
f = Fig('나가는 줄 전체가 같아야 하나로 줄어요', 900, '대여 일곱 줄에서 이용자만 고르면 네 줄, 이용자와 대여소를 함께 고르면 다섯 줄이 남는 비교')
f.head(24, 80, '대여 7줄'); [f.row(24, 90 + i * 30, (60, 60), x, h=26, tone='main' if x[0] == 'U1' else 'plain') for i, x in enumerate(전)]
f.arrow(150, 150, 230, 150); f.head(250, 80, 'DISTINCT 이용자'); [f.row(250, 90 + i * 30, (120,), x, h=26, tone='main' if x[0] == 'U1' else 'plain') for i, x in enumerate(one)]; f.text(388, 156, f'{len(one)}줄', 20, 'main', True)
f.head(474, 80, 'DISTINCT 이용자, 대여소'); [f.row(474, 90 + i * 30, (60, 60), x, h=26, tone='main' if x[0] == 'U1' else 'plain') for i, x in enumerate(two)]; f.text(612, 170, f'{len(two)}줄', 20, 'main', True)
f.end(302)
f.save('DB-04_줄_전체가_같아야')

# ── 4.5 NULL의 자리 ───────────────────────────────────────────
f = Fig('요금을 모르는 줄은 제품마다 자리가 달라요', 900, '요금순으로 세우면 MySQL은 NULL인 R06이 맨 앞, PostgreSQL은 맨 뒤에 오는 비교')
for x, h, e in ((24, 'MySQL', 'mysql'), (380, 'PostgreSQL', 'pg')):
    f.head(x, 80, h)
    for i, (k, v) in enumerate(결과('04-09', e)): f.box(x + i * 106, 92, 96, 50, 'NULL' if v is None else str(v), sub=k, tone='shared' if v is None else 'plain')
f.end(152)
f.save('DB-04_NULL의_자리')

# ── 4.6 날짜만 떼면 ───────────────────────────────────────────
k, u, d = 결과('04-10')[0]
f = Fig('날짜를 떼기 전에 어느 시계인지 정해요', 900, 'R02의 시작 시각 UTC 5월 17일 15시에서 날짜만 떼면 5월 17일이지만, 한국 시각으로 바꾼 뒤 떼면 5월 18일인 그림')
f.box(24, 100, 170, 50, k, sub=f'UTC {u[5:16]}')
f.arrow(194, 116, 300, 92, tone='bad'); f.box(302, 66, 190, 46, '그대로 떼기'); f.arrow(492, 89, 540, 89, tone='bad'); f.box(542, 66, 154, 46, d[5:], tone='bad', size=17)
f.arrow(194, 134, 300, 160, tone='good'); f.box(302, 138, 190, 46, '9시간 더하고 떼기'); f.arrow(492, 161, 540, 161, tone='good'); f.box(542, 138, 154, 46, '05-18', tone='good', size=17)
f.end(192)
f.save('DB-04_날짜만_떼면')
