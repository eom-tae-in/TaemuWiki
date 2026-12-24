"""2부(04~07장)의 그림. 값은 _실습/기록/cli/04-*~07-*와 probe/의 기록에서 옮겼어요."""
import math
import re

from rd_fig import ROOT, TONES, Figure, figure, flow, hbars, keyspace, lane, matrix, race, ruler, state, steps, table

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')

# ---- 04장 ----
@figure('rd-04-1_한_덩어리와_서랍')
def f():
    f = Figure('한 덩어리로 담거나, 칸을 나눠 담거나', 300, 'JSON 문자열은 통째로 바꾸고 Hash는 필드 하나만 바꾸는 비교')
    f.panel(24, 62, 326, 214, '문자열 한 덩어리 (JSON)', 'main')
    f.box(40, 100, 294, 92, 'name, available, capacity', sub='한 값 안에 모두', tone='bad', size=14)
    f.text(40, 222, '수량만 바꿔도 통째로 다시 써요', 14, 'bad', True); f.text(40, 246, '대신 한 번에 읽으면 늘 한 시점이에요', 13, 'rest')
    f.panel(370, 62, 326, 214, 'Hash', 'shared')
    for i, (k, v, t) in enumerate((('name', 'Station-1', 'plain'), ('available', '2 → 1', 'good'), ('capacity', '15', 'plain'))):
        f.text(386, 121 + i * 32, k, 14, 'plain', code=True); f.box(490, 102 + i * 32, 190, 28, v, tone=t, size=14)
    f.text(386, 222, '한 칸만 바꿔요', 14, 'good', True); f.text(386, 246, '대신 나눠 쓰면 중간이 보일 수 있어요', 13, 'rest')
    return f

@figure('rd-04-2_서로_덮은_두_서버')
def f():
    return race('통째로 다시 쓰면 남의 변경을 지워요', [
        lane('가 서버', (0, '통째로 읽음', '', 'main', 'r'), (2, '수량 1로 저장', '', 'good', 'w')),
        state('JSON', (0, 2, '2대, 공지 없음', 'rest'), (2, 3, '1대, 공지 없음', 'good'), (3, 4, '2대, 공사 중', 'bad')),
        lane('나 서버', (1, '통째로 읽음', '', 'main', 'r^'), (3, '공지 바꿔 저장', '', 'bad', 'w^'))],
        4, '', '두 서버가 같은 JSON을 읽고 서로 다른 항목을 고쳐 통째로 저장해 수량 변경이 사라지는 시간표', now=3)

@figure('rd-04-3_찢어진_스냅샷')
def f():
    n = re.findall(r'읽기: (\d+)번', log('probe/TwoEditors'))
    f = Figure('나눠 쓰는 사이에 읽으면 합이 안 맞아요', 330, '자전거 수와 빈 자리를 두 명령으로 나눠 쓰는 사이에 읽으면 합이 15가 아닌 값이 보이는 그림과 세 가지 방법의 횟수')
    for i, (b, d, t, s) in enumerate((('5대', '빈 자리 10', 'good', '합 15'), ('4대', '빈 자리 10', 'bad', '합 14'), ('4대', '빈 자리 11', 'good', '합 15'))):
        x = 24 + i * 232
        f.box(x, 64, 74, 40, b, tone=t, size=14); f.box(x + 80, 64, 128, 40, d, tone=t, size=14); f.text(x + 104, 126, s, 14, t, True, 'middle')
        if i < 2: f.arrow(x + 208, 84, x + 232, 84, tone='main')
    f.text(24, 164, '5,000번 읽어서 합이 틀린 횟수', 14, 'plain', True)
    for i, (w, r, v) in enumerate((('명령 둘로 쓰기', '한 번에 읽기', n[0]), ('명령 하나로 쓰기', '한 번에 읽기', n[1]), ('명령 하나로 쓰기', '나눠 읽기', n[2]))):
        y = 178 + i * 48; t = 'good' if v == '0' else 'bad'
        f.box(24, y, 190, 40, w, size=14, bold=False); f.box(226, y, 190, 40, r, size=14, bold=False); f.arrow(416, y + 20, 456, y + 20, tone=t); f.box(456, y, 240, 40, f'{int(v):,}번', tone=t, size=15)
    return f

# ---- 05장 ----
@figure('rd-05-1_같은_입력_세_모양')
def f():
    f = Figure('S1, S2, S1을 넣으면 이렇게 남아요', 268, '같은 입력을 List와 Set과 Sorted Set에 넣었을 때 남는 모양')
    for i, (n, s, cells, t) in enumerate((('List', '넣은 순서, 중복 그대로', ['S1', 'S2', 'S1'], 'main'), ('Set', '중복 없음, 순서 없음', ['S1', 'S2'], 'shared'), ('Sorted Set', '중복 없음, 점수 순서', ['S2 · 90', 'S1 · 120'], 'good'))):
        y = 60 + i * 66
        f.text(24, y + 24, n, 15, t, True); f.text(24, y + 45, s, 13, 'rest')
        x = 212
        for c in cells: w = 86 if len(c) < 4 else 120; f.box(x, y + 6, w, 42, c, tone=t, size=14); x += w + 10
        f.text(696, y + 32, ('최근 본 곳', '즐겨찾기', '마일리지 순위')[i], 14, 'plain', True, 'end')
    return f

@figure('rd-05-2_동점의_순서')
def f():
    f = Figure('점수가 같으면 이름의 글자 순서예요', 290, '동점일 때 글자 순서로 줄 서는 결과와 도달 시각을 섞은 점수로 줄 선 결과')
    f.panel(24, 62, 326, 204, '점수 90만 넣었을 때', 'bad'); f.panel(370, 62, 326, 204, '먼저 온 시각을 섞었을 때', 'good')
    for i, (u, w) in enumerate((('U10', '글자 "1"이 "2"보다 앞'), ('U2', '글자 "2"가 "9"보다 앞'), ('U9', '10보다 작은 수인데 끝'))):
        f.box(40, 100 + i * 52, 76, 42, u, tone='bad', size=14); f.text(128, 126 + i * 52, w, 13, 'rest')
    for i, (u, w) in enumerate((('U9', '10:00:00에 도달'), ('U10', '10:01:40에 도달'), ('U2', '10:06:40에 도달'))):
        f.box(386, 100 + i * 52, 76, 42, u, tone='good', size=14); f.text(474, 126 + i * 52, w, 13, 'rest')
    return f

@figure('rd-05-3_수가_늘_때_걸리는_시간')
def f():
    rows = []
    for line, name, sub in (('LPOS', 'List에서 찾기', 'LPOS'), ('SISMEMBER', 'Set에 있는지', 'SISMEMBER'), ('ZRANK', '몇 등인지', 'ZRANK'), ('ZRANGE', '앞의 10명', 'ZRANGE')):
        l = next(x for x in log('probe/GrowingN').splitlines() if x.startswith(line))
        v = [float(a) for a in re.findall(r'([\d.]+)µs', l)]
        rows.append(((name, sub), [(f'{a:,.0f}µs', 'bad' if a > 1000 else 'now' if a > 10 else 'good') for a in v]))
    return matrix('든 것이 천 배가 되면 얼마나 느려질까', '든 것의 수', ('1천', '1만', '10만', '100만'), rows,
        'List에서 찾기만 든 것에 비례해 느려져요.', '네 명령의 실행 시간을 원소 천 개에서 백만 개까지 견준 표', h=46, first=170)

# ---- 06장 ----
@figure('rd-06-1_가까운_곳과_빌릴_곳')
def f():
    f = Figure('가장 가까운 곳에 자전거가 없을 수 있어요', 310, '중심에서 반경 150미터 안에 0대인 S1과 1대인 S2가 있고 S3는 밖에 있는 지도')
    f.shapes.append('<circle cx="170" cy="184" r="112" fill="#E7F0FF" stroke="#4C6EF5" stroke-width="1.5" stroke-dasharray="6 5"/>')
    f.text(170, 92, '반경 150m', 13, 'main', True, 'middle')
    f.shapes.append('<circle cx="170" cy="184" r="5" fill="#212529"/>'); f.text(170, 212, '나', 13, 'rest', anchor='middle')
    f.box(70, 164, 84, 40, 'S1 · 0대', tone='bad', size=14); f.box(192, 124, 84, 40, 'S2 · 1대', tone='good', size=14); f.box(312, 164, 84, 40, 'S3 · 7대', tone='rest', size=14)
    for i, (q, a, t) in enumerate((('가장 가까운 곳', 'S1 (바로 앞, 0대)', 'main'), ('빌릴 수 있는 곳', 'S2 (88m, 1대)', 'good'))):
        y = 92 + i * 96; f.text(436, y, q, 14, 'plain', True); f.box(436, y + 12, 260, 46, a, tone=t, size=14)
    return f

@figure('rd-06-2_좌표를_한_줄로')
def f():
    f = Figure('좌표 둘을 섞어 점수 하나로 만들어요', 262, '경도와 위도를 비트로 바꿔 번갈아 섞은 뒤 Sorted Set의 점수로 쓰는 그림')
    for i, (n, bits, t) in enumerate((('경도 127.001', '1 1 0 1 …', 'main'), ('위도 37.500', '1 0 1 1 …', 'good'))):
        f.box(24, 64 + i * 58, 140, 46, n, tone=t, size=14); f.arrow(164, 87 + i * 58, 196, 87 + i * 58, tone=t); f.box(196, 64 + i * 58, 130, 46, bits, tone=t, code=True, size=14)
    f.arrow(326, 87, 366, 108, tone='main'); f.arrow(326, 145, 366, 124, tone='good')
    f.box(366, 90, 150, 52, '11 01 10 11 …', sub='번갈아 섞기', tone='plan', size=14); f.arrow(516, 116, 552, 116, tone='plan')
    f.box(552, 90, 144, 52, '점수 하나', sub='52비트 정수', tone='shared', size=14)
    f.note('가까운 곳은 점수도 대개 비슷해서, 점수 범위로 후보를 찾은 뒤 거리를 재요.', 194)
    return f

@figure('rd-06-3_먼저_자르면_놓쳐요')
def f():
    f = Figure('둘만 고르고 거르면 아무것도 안 남아요', 258, '가까운 두 곳을 먼저 자르면 모두 0대라 빈 답이 되고, 더 넓게 다시 찾으면 S3를 찾는 비교')
    for i, (n, cells, out, t) in enumerate((('2곳만 보기', (('S1 0대', 'bad'), ('S2 0대', 'bad'), None), '답이 없음', 'bad'), ('모자라면 4곳까지', (('S1 0대', 'bad'), ('S2 0대', 'bad'), ('S3 7대', 'good')), 'S3, 883m', 'good'))):
        y = 70 + i * 92
        f.text(24, y + 34, n, 14, 'plain', True)
        for k, c in enumerate(cells):
            if c: f.box(176 + k * 104, y + 6, 96, 46, c[0], tone=c[1], size=14)
            else: f.empty(176 + k * 104, y + 6, 96, 46, '안 봄')
        f.arrow(488, y + 29, 536, y + 29, tone=t); f.box(536, y + 6, 160, 46, out, tone=t, size=14)
    return f

# ---- 07장 ----
VISIT = log('probe/CountVisitors')
@figure('rd-07-1_같은_방문자_네_그릇')
def f():
    row = next(l for l in VISIT.splitlines() if '1,000,000명' in l); a, b, c = re.findall(r'([\d.]+[KM]?B)', row)
    kb = lambda s: float(s[:-2]) * (1024 if s.endswith('MB') else 1)
    err = re.search(r'\(([+-][\d.]+%)\)', row)[1]
    return hbars('방문자 100만 명을 세는 데 든 메모리', [('Set', kb(a), 'bad', f'{a}, 정확'), ('Bitmap', kb(b), 'good', f'{b}, 정확'), ('HyperLogLog', kb(c), 'plan', f'{c}, 이번 오차 {err}')],
        'Set과 Bitmap과 HyperLogLog의 메모리를 막대로 견준 그림', '번호가 1부터 빽빽할 때예요. 띄엄띄엄이면 Bitmap이 커져요.', right=210, left=140)

@figure('rd-07-2_비트맵의_자리')
def f():
    f = Figure('비트맵은 번호가 곧 자리예요', 268, '비트 1번과 5번이 켜진 줄과, 번호 8억인 한 사람 때문에 빈 자리가 100MB 생기는 줄')
    f.text(24, 74, '빽빽한 번호', 14, 'plain', True)
    for i in range(8):
        on = i in (1, 5); f.box(140 + i * 56, 82, 50, 40, '1' if on else '0', tone='good' if on else 'rest', size=15); f.text(165 + i * 56, 140, str(i), 13, 'rest', anchor='middle')
    f.text(612, 108, '방문 2명', 14, 'good', True)
    f.text(24, 176, '번호가 8억인 한 사람', 14, 'plain', True)
    f.box(140, 186, 50, 40, '0', tone='rest', size=15); f.empty(196, 186, 330, 40, '모두 0, 그래도 자리를 차지함'); f.box(532, 186, 50, 40, '1', tone='bad', size=15)
    f.text(612, 212, '100MB', 15, 'bad', True); f.text(557, 246, '800,000,000', 13, 'rest', anchor='middle')
    return f

@figure('rd-07-3_HLL이_수를_어림하는_법')
def f():
    f = Figure('가장 드문 흔적으로 사람 수를 어림해요', 268, '이름을 해시로 바꿔 통을 고르고, 앞의 0이 이어진 가장 긴 길이만 통에 남기는 그림')
    for i, (t, s, tone) in enumerate((('U1', '방문자', 'plain'), ('무작위 비트', '해시 함수', 'main'), ('통 고르기', '16,384개 중 하나', 'plan'), ('가장 긴 0의 줄', '통마다 하나만', 'good'))):
        x = 24 + i * 172; f.box(x, 64, 148, 56, t, sub=s, tone=tone, size=14)
        if i < 3: f.arrow(x + 148, 92, x + 172, 92, tone='main')
    for i, (z, n) in enumerate((('0…', '둘 중 하나'), ('000…', '여덟 중 하나'), ('0000000000…', '천 중 하나쯤'))):
        y = 140 + i * 38; f.box(24, y, 190, 32, z, tone='rest', code=True, size=14); f.text(230, y + 21, n, 14, 'plain', True)
    f.text(390, 161, '0이 열 번 이어진 흔적이 있다면', 14); f.text(390, 185, '천 명쯤은 다녀간 거예요', 14, 'good', True); f.text(390, 224, '이름은 남기지 않아서', 14); f.text(390, 248, '누가 왔는지는 몰라요', 14, 'bad', True)
    return f

@figure('rd-07-4_블룸의_두_대답')
def f():
    r = re.findall(r'목표 오류율 ([\d.]+): 메모리 ([\d.]+KB), .*? (\d+)번, .*? (\d+)번', VISIT)
    return steps('Bloom 필터의 "없다"는 믿어도 돼요', ('물어본 사람', '필터의 답', '틀린 횟수(10만 번 중)'), [
        ('온 적 있는 사람', '늘 "있을지도 몰라요"', f'{r[0][2]}번', 'good'), ('온 적 없는 사람', '대개 "없어요"\n가끔 "있을지도 몰라요"', f'{int(r[0][3]):,}번\n목표 오류율 1%', 'bad')],
        '', '블룸 필터가 온 사람을 못 알아본 횟수와 안 온 사람을 왔다고 한 횟수', widths=(160, 270, 170))
