"""11장의 그림. 값은 _실습/results/11.*.json 에서 읽어요"""
from 공통 import Fig, 결과
일 = lambda d: f'{int(d[8:])}일'
날 = 결과('11-06'); 있는날 = 결과('11-02')

# ── 대표: 빠진 하루 ───────────────────────────────────────────
f = Fig('0건인 20일은 줄이 없어서 안 보여요', 900, '있는 줄만 묶으면 17, 18, 19, 21, 22, 23일만 나오고 달력을 왼쪽에 두면 20일이 0건으로 나오는 막대그래프 비교')
def bars(x0, rows, h, tone):
    f.text(x0, 84, h, 15, tone, True); f.line(x0, 206, x0 + 306, 206, 'rest', width=1.5)
    for i, r in enumerate(rows):
        x = x0 + 4 + i * 43; n = int(r[1]); c = x + 17
        if n: f.box(x, 206 - n * 32, 34, n * 32, '', tone='main')
        f.text(c, 200 - n * 32, str(n), 15, 'bad' if not n else 'main', True, 'middle'); f.text(c, 226, 일(r[0]), 13, 'bad' if not n else 'rest', not n, 'middle')
assert [r[0] for r in 있는날] == [r[0] for r in 날 if int(r[1])]
bars(24, 있는날, '있는 줄만 묶기', 'bad'); bars(384, 날, '달력을 왼쪽에 두기', 'good')
f.end(242)
f.save('DB-11_사라진_하루')

# ── 11.2 두 시계 ──────────────────────────────────────────────
f = Fig('같은 순간인데 날짜가 달라요', 900, '7번 대여는 UTC로는 5월 20일 23시, 한국 시각으로는 5월 21일 8시라서 날짜가 갈리는 두 줄 시간표')
px = lambda h: 110 + h * 11.6          # 0시 = UTC 5월 20일 0시, 48시간
f.text(24, 113, 'UTC', 15, 'plain', True); f.text(24, 175, '한국', 15, 'plain', True)
f.box(px(0), 90, 24 * 11.6 - 3, 36, '20일', tone='main'); f.box(px(24), 90, 24 * 11.6 - 3, 36, '21일', tone='plain')
f.box(px(0), 152, 15 * 11.6 - 3, 36, '20일', tone='plain'); f.box(px(15), 152, 24 * 11.6 - 3, 36, '21일', tone='good'); f.box(px(39), 152, 9 * 11.6 - 3, 36, '22일', tone='plain')
f.line(px(23), 74, px(23), 200, 'bad', width=2.5); f.text(px(23), 68, '7번 대여', 14, 'bad', True, 'middle')
f.text(px(23) - 8, 143, '23:00', 14, 'main', True, 'end'); f.text(px(23) + 8, 206, '08:00', 14, 'good', True)
f.end(218)
f.save('DB-11_두_시계의_날짜')

# ── 11.3 그날의 시작과 끝 ─────────────────────────────────────
r = 결과('11-04')[1]
f = Fig('한국의 5월 18일에 들어오는 대여는 세 건이에요', 900, '한국 5월 18일은 UTC로 17일 15:00:00부터 18일 15:00:00 전까지라, 1번은 1초 앞이라 밖이고 2, 3, 4번이 안이며 5번은 끝 시각이라 밖인 그림')
f.box(196, 116, 328, 46, '5월 18일', tone='good', size=17)
f.text(196, 188, r[1][5:], 14, 'good', True, 'middle'); f.text(524, 188, r[2][5:], 14, 'good', True, 'middle')
f.text(196, 208, '이상', 13, 'rest', False, 'middle'); f.text(524, 208, '미만', 13, 'rest', False, 'middle')
for x, k, t, ok in ((130, '1번', '14:59:59', False), (216, '2번', '15:00:00', True), (360, '3번', '03:00:00', True), (490, '4번', '14:59:59', True), (590, '5번', '15:00:00', False)):
    f.text(x, 82, k, 14, 'good' if ok else 'bad', True, 'middle'); f.text(x, 102, t, 13, 'rest', False, 'middle')
f.end(222)
f.save('DB-11_하루의_시작과_끝')

# ── 11.4 앞줄이 어제인가 ─────────────────────────────────────
d = {x[0]: x for x in 결과('11-07')}; 어제 = d['2026-05-21']
f = Fig('21일의 앞줄은 어제일까요?', 900, '달력이 없으면 21일의 앞줄이 19일 2건이라 0%라고 나오고, 달력이 있으면 앞줄이 20일 0건이라 두 건 늘었다고 나오는 비교')
for y, t, ks, res, tone in ((78, '달력 없이', (('19일', 2), None, ('21일', 2)), '0%', 'bad'), (142, '달력 있게', (('19일', 2), ('20일', 0), ('21일', 2)), f'+{어제[3]}건', 'good')):
    f.text(24, y + 27, t, 15, tone, True)
    for i, k in enumerate(ks):
        x = 140 + i * 136
        if k: f.box(x, y, 106, 44, k[0], sub=f'{k[1]}건', tone='main' if i == 2 else tone if (i == 1 or (i == 0 and ks[1] is None)) else 'plain')
    f.line(248, y + 22, 410, y + 22, 'bad') if ks[1] is None else f.line(384, y + 22, 410, y + 22, 'good')
    f.arrow(522, y + 22, 580, y + 22, tone=tone); f.text(590, y + 28, res, 18, tone, True)
f.end(202)
f.save('DB-11_앞줄이_어제인가')

# ── 11.5 이동평균 ─────────────────────────────────────────────
m = {x[0]: x for x in 결과('11-08')}['2026-05-21']; n = {일(x[0]): int(x[1]) for x in 날}
f = Fig('앞의 두 줄은 앞의 이틀이 아닐 수 있어요', 900, f'21일의 3일 평균은 19일 2건, 20일 0건, 21일 2건으로 {m[2]}인데 0건인 날을 빼면 18일이 들어와 {m[4]}이 되는 비교')
for y, t, ks, v, tone in ((84, '0건인 날도 줄로', ('19일', '20일', '21일'), m[2], 'good'), (142, '0건인 날을 빼면', ('18일', '19일', '21일'), m[4], 'bad')):
    f.text(24, y + 27, t, 15, tone, True)
    for i, k in enumerate(('18일', '19일', '20일', '21일')):
        x = 176 + i * 96
        if k in ks: f.box(x, y, 86, 44, f'{n[k]}건', sub=k, tone=tone)
        else: f.box(x, y, 86, 44, f'{n[k]}건', sub=k, tone='rest', dashed=True)
    f.arrow(562, y + 22, 606, y + 22, tone=tone); f.text(616, y + 28, v, 19, tone, True)
f.end(202)
f.save('DB-11_세_줄_평균')

# ── 11.6 한 달 더하기 ─────────────────────────────────────────
a = 결과('11-09')[0]; md = lambda s: f'{int(s[5:7])}월 {int(s[8:])}일'
f = Fig('두 번 나눠 더하면 말일을 잃어요', 900, f'1월 31일에 한 달씩 두 번 더하면 {md(a[0])}을 거쳐 {md(a[3])}, 두 달을 한 번에 더하면 {md(a[4])}이 되는 비교')
f.box(24, 104, 130, 46, '1월 31일', tone='main')
f.arrow(158, 118, 250, 92, tone='bad'); f.box(254, 68, 130, 46, md(a[0])); f.arrow(388, 91, 560, 91, '+1개월', 'bad'); f.box(564, 68, 130, 46, md(a[3]), tone='bad')
f.text(196, 88, '+1개월', 14, 'bad', False, 'middle')
f.arrow(158, 138, 560, 166, '', 'good'); f.text(330, 178, '+2개월', 14, 'good', True, 'middle'); f.box(564, 144, 130, 46, md(a[4]), tone='good')
f.end(204)
f.save('DB-11_한_달_더하기')

# ── 11.7 누가 언제 왔나 ───────────────────────────────────────
V = {'U1': (17, 18, 19, 21), 'U2': (18, 19), 'U3': (18, 22), 'U4': (21, 22), 'U5': (23,)}
for r in 결과('11-10'):
    k = int(r[0][8:]); 온 = [u for u in V if k in V[u]]; assert len(온) == int(r[1]) and sum(k + 1 in V[u] for u in 온) == int(r[2]), r
f = Fig('18일의 세 명 중 두 명이 19일에 다시 왔어요', 900, '이용자 U1부터 U5가 17일부터 23일까지 이용한 날을 칠한 표. 18일에 온 U1, U2, U3 가운데 U1과 U2가 19일에도 왔다')
for i, k in enumerate(range(17, 24)): f.text(140 + i * 84, 84, f'{k}일', 14, 'main' if k in (18, 19) else 'rest', k in (18, 19), 'middle')
for j, u in enumerate(V):
    y = 94 + j * 36; f.text(24, y + 21, u, 15, 'plain', True)
    for i, k in enumerate(range(17, 24)):
        on = k in V[u]; f.box(102 + i * 84, y, 76, 28, '', tone='good' if on and k in (18, 19) else 'main' if on else 'rest', dashed=not on)
f.end(286)
f.save('DB-11_누가_언제_왔나')
