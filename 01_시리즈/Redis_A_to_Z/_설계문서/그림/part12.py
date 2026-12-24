"""12부(44~47장)의 그림. 값은 _실습/기록/spring/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, Figure, figure, hbars, lane, matrix, obj, race, state, steps

def log(name): return (ROOT / '_실습' / '기록' / 'spring' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N, W = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest'), lambda t: (t, 'now')

# ---- 44장 ----
@figure('rd-44-1_속도가_다르면_따로_담아요')
def f():
    return matrix('지도 화면 하나에 속도가 셋이에요', '', ('바뀌는 때', '늦어도 되는 시간', '담는 키'), [
        ('대여소 위치', [N('몇 달에 한 번'), G('하루'), G('조각마다 위치')]),
        ('남은 자전거', [X('1초에 30번'), W('5초'), W('조각마다 수량')]),
        ('지역 상태', [N('하루에 몇 번'), W('몇 초'), G('지역에 하나')]),
        ('빌려도 되나', [X('지금'), X('0초'), X('담지 않아요')])],
        '함께 보이는 값이라고 함께 담지 않아요.', '위치와 남은 자전거와 지역 상태는 바뀌는 때와 늦어도 되는 시간이 달라 다른 키에 담고, 승인 판단은 담지 않는 모습', first=130, h=40)

@figure('rd-44-2_조각을_얼마나_크게_자를까')
def f():
    rows = re.findall(r'한 칸 ([\d.]+)도\s+화면당 키\s+([\d.]+)개\s+받은 대여소\s+([\d.]+)곳.*?원본에 가는 화면\s+([\d.]+)%', log('TileSize'))
    f = Figure('조각이 크면 키가 줄고, 안 볼 것까지 와요', 330, '화면 하나를 작은 조각, 가운데 조각, 큰 조각으로 덮었을 때 키 수와 함께 오는 대여소 수가 어떻게 달라지는지')
    pick = [(rows[0], 11.7, 14.8, 7, 7, '잘게', 'bad'), (rows[2], 47, 59, 3, 2, '고른 크기', 'good'), (rows[3], 94, 119, 2, 1, '크게', 'now')]   # 화면 80칸이 3km. 조각의 가로와 세로는 실제 비율이에요
    for i, (r, w, h, nx, ny, name, tone) in enumerate(pick):
        x = 24 + i * 232; f.text(x + 104, 70, f'{name}, 한 칸 {float(r[0]):g}도', 14, tone, True, 'middle')
        cx, cy, half = x + 104, 146, 40; x0 = cx - nx * w / 2; y0 = cy - ny * h / 2
        for a in range(nx):
            for b in range(ny): f.shapes.append(f'<rect x="{x0 + a * w:g}" y="{y0 + b * h:g}" width="{w - 1:g}" height="{h - 1:g}" rx="1.5" fill="#E7F5FF" stroke="#74C0FC" stroke-width="1"/>')
        f.shapes.append(f'<rect x="{cx - half}" y="{cy - half}" width="{half * 2}" height="{half * 2}" fill="none" stroke="#343A40" stroke-width="3"/>')
        f.text(cx, 226, f'키 {float(r[1]):.0f}개, 대여소 {float(r[2]):.0f}곳', 14, 'plain', True, 'middle'); f.text(cx, 248, f'화면의 {float(r[3]):.0f}%가 원본에 가요', 14, tone, True, 'middle')
    f.note('검은 네모가 화면이에요. 숫자는 평균이고, 화면 안의 대여소는 56곳이에요.', 266)
    return f

@figure('rd-44-3_옆으로_밀_때_오는_글자')
def f():
    n = [int(x.replace(',', '')) for x in re.findall(r'밀 때.*?([\d,]+)바이트', log('OneMove'))]
    return hbars('지도를 옆으로 조금 밀면 Redis가 보내는 양', [('대여소마다 키 하나', n[0], 'now', f'{n[0]:,}바이트'), ('조각에 모두 함께', n[1], 'bad', f'{n[1]:,}바이트'), ('위치와 수량을 나눔', n[2], 'good', f'{n[2]:,}바이트')],
        '지도를 옆으로 밀 때 담는 모양 세 가지마다 Redis가 보내는 바이트', '이미 본 조각의 위치는 다시 받지 않아요.', left=180, right=120)

@figure('rd-44-4_언제_새로_읽을까')
def f():
    s = re.findall(r'원본 1초에\s+([\d.]+)번\s+옛값 섞인 화면\s+([\d.]+)%.*?가장 긴 옛값 ([\d.]+)초', log('HowFresh'))
    c = lambda i: f'{float(s[i][0]):.0f}번'; old = lambda i: f'{float(s[i][2]):.1f}초'
    return matrix('자전거가 바뀌는 빠르기에 따라 답이 달라요', '', ('원본 조회(30대)', '가장 옛값(30대)', '원본 조회(300대)', '가장 옛값(300대)'), [
        ('3초마다 새로', [G(c(0)), W(old(0)), G(c(3)), W(old(3))]), ('바뀌면 지우기', [G(c(1)), G(old(1)), X(c(4)), X(old(4))]), ('둘 다', [W(c(2)), G(old(2)), X(c(5)), W(old(5))])],
        '30대와 300대는 1초에 바뀌는 자전거 수예요.', '3초마다 새로 읽기와 바뀌면 지우기와 둘 다를, 변경이 적을 때와 많을 때 원본 조회 수와 옛값의 길이로 견주는 표', first=120, h=42)

@figure('rd-44-5_서버를_늘리면_원본은')
def f():
    s = re.findall(r'앱 서버\s+(\d+)대.*?원본 1초\s+([\d.]+)번.*?원본 1초\s+([\d.]+)번', log('EightServers'))
    f = Figure('앱 서버를 늘리면 원본이 받는 조회', 326, '서버 안 캐시만 쓰면 앱 서버가 늘수록 원본 조회가 늘고 Redis를 함께 쓰면 그대로인 막대 그림')
    f.text(24, 72, '앱 서버', 13, 'rest'); f.text(110, 72, '서버 안 캐시만', 14, 'bad', True); f.text(520, 72, 'Redis를 함께', 14, 'good', True)
    for i, (n, a, b) in enumerate(s):
        y = 84 + i * 36; f.text(24, y + 20, f'{n}대', 14, 'plain', True); a, b = float(a), float(b)
        f.box(110, y, a * 1.9, 28, '', tone='bad'); f.text(118 + a * 1.9, y + 20, f'{a:.0f}번', 14, 'bad', True)
        f.box(520, y, b * 1.9, 28, '', tone='good'); f.text(528 + b * 1.9, y + 20, f'{b:.0f}번', 14, 'good', True)
    f.note('서버마다 따로 배워요. 함께 쓰는 층이 있으면 한 번만 배워요.', 268)
    return f

# ---- 45장 ----
@figure('rd-45-1_보는_길과_빌리는_길')
def f():
    f = Figure('보는 길과 빌리는 길은 따로예요', 300, '조회는 서버 안과 Redis와 원본을 차례로 보고, 승인은 권한을 확인한 뒤 원본의 조건으로만 정하는 두 길')
    f.text(24, 84, '보기', 15, 'main', True); f.text(24, 104, '늦을 수 있어요', 13, 'rest')
    for i, (t, s, tone) in enumerate((('서버 안', '1초', 'main'), ('Redis', '3초', 'shared'), ('원본', '자리 4개', 'plain'))):
        x = 140 + i * 190; f.box(x, 66, 130, 50, t, sub=s, tone=tone, size=14)
        if i < 2: f.arrow(x + 130, 91, x + 190, 91, '없으면', tone='main')
    f.text(24, 180, '빌리기', 15, 'good', True); f.text(24, 200, '지금 것만', 13, 'rest')
    for i, (t, s, tone) in enumerate((('권한', '이 지역 사람?', 'good'), ('같은 요청?', '첫 답 그대로', 'good'), ('원본의 조건', '빌릴 수 있을 때만', 'good'))):
        x = 140 + i * 190; f.box(x, 162, 130, 50, t, sub=s, tone=tone, size=14)
        if i < 2: f.arrow(x + 130, 187, x + 190, 187, tone='good')
    f.note('빌리는 길에는 캐시가 없어요. 그래서 화면이 늦어도 둘이 빌리지 못해요.', 236)
    return f

@figure('rd-45-2_자전거_한_대의_아침')
def f():
    return race('늦은 화면과 다시 보내기가 겹쳐도 승인은 하나', [
        lane('조회 X', (0, '7을 읽음', '', 'main'), (1, '멈춤', '', None, '', 3), (4, '7 저장?', '거절', 'bad')),
        lane('U1', (1, 'k1 승인', '답은 사라짐', 'good', '', 1), (5, 'k1 다시', '같은 답 R1', 'good')),
        lane('U2', (1, 'k2 승인', '기다림', None), (2, '409', '못 빌림', 'bad')),
        state('화면', (0, 3, '7, 빌릴 수 있음', 'now'), (3, 6, '8, 나가 있음', 'shared')),
        state('원본', (0, 1, '7', 'rest'), (1, 6, '8, U1이 빌림', 'good'))],
        6, '화면이 늦은 동안에도 원본은 한 명만 받아요.', '조회 X가 옛값을 들고 멈춘 사이 U1과 U2가 겹쳐 승인을 요청하고, U1의 답이 사라져 다시 보내도 승인이 하나인 시간표', left=92, box_h=48, gap=20)

@figure('rd-45-3_답이_사라지는_두_자리')
def f():
    f = Figure('앱이 받은 것은 똑같이 "모름"이에요', 316, '원본의 답이 커밋 전에 사라지면 바뀐 것이 없고 커밋의 답이 사라지면 이미 바뀌었는데 앱은 둘을 구분하지 못하는 모습')
    for i, (t, sub, tone, truth, n) in enumerate((('승인을 적는 문장', '답이 사라짐', 'now', '되돌려짐, 승인 0건', '0'), ('COMMIT', '답이 사라짐', 'now', '이미 됨, 승인 1건', '1'))):
        y = 66 + i * 84; f.box(24, y, 150, 56, t, sub=sub, tone=tone, size=14); f.arrow(174, y + 28, 236, y + 28, tone='bad', dashed=True)
        f.box(236, y, 150, 56, '504 UNKNOWN', sub='앱이 아는 것', tone='bad', size=14); f.box(420, y, 276, 56, truth, sub='원본의 진짜', tone='good' if i else 'rest', size=14)
    f.note('그래서 "안 됐어요"라고 말하지 않아요. 같은 번호로 다시 물으면 둘 다 승인 하나로 끝나요.', 246)
    return f

@figure('rd-45-4_무엇이_멈췄나에_따라')
def f():
    return matrix('무엇이 멈췄나에 따라 되는 것이 달라요', '', ('지도 수량', '자전거 보기', '빌리기'), [
        ('둘 다 됨', [G('보여 줌'), G('보여 줌'), G('됨')]), ('Redis가 멈춤', [G('원본에서'), G('원본에서'), G('됨')]),
        ('원본이 멈춤', [W('6초 전 값'), W('늦을 수 있음'), X('안 됨')]), ('둘 다 멈춤', [X('확인 중'), X('잠시 뒤'), X('안 됨')])],
        '원본이 멈춘 줄이 이 장의 질문이에요. 볼 수는 있는데 빌릴 수는 없어요.', 'Redis와 원본이 저마다 되거나 멈춘 네 경우에 지도와 자전거 보기와 빌리기가 무엇을 답하는지', first=130, h=40)

# ---- 46장 ----
@figure('rd-46-1_세_기록을_견줘요')
def f():
    f = Figure('반납, 지급, 잔액을 서로 견줘요', 306, '반납 기록과 지급 원장과 잔액을 둘씩 견주면 못 준 것과 까닭 없이 준 것과 두 번 준 것이 드러나는 모습')
    for x, t, s, tone in ((24, '반납', '무슨 일이 있었나', 'main'), (280, '지급 원장', '무엇을 주었나', 'shared'), (536, '잔액', '지금 얼마인가', 'good')): f.box(x, 74, 160, 58, t, sub=s, tone=tone, size=15)
    f.arrow(184, 92, 280, 92, tone='main'); f.arrow(280, 116, 184, 116, tone='main'); f.arrow(440, 92, 536, 92, tone='main'); f.arrow(536, 116, 440, 116, tone='main')
    f.box(110, 158, 244, 32, '반납만 있음: 못 준 것', tone='bad', size=14); f.box(110, 196, 244, 32, '지급만 있음: 까닭 없이 준 것', tone='bad', size=14)
    f.box(366, 158, 244, 32, '합이 다름: 두 번 준 것', tone='bad', size=14)
    f.note('Redis의 목록이 비었다는 말은 셋 가운데 어느 것도 증명하지 않아요.', 242)
    return f

@figure('rd-46-2_두_대가_함께_정산하면')
def f():
    s = [f'{int(x.replace(",", "")):,}점' for x in re.findall(r'잔액 합 ([\d,]+)점', log('TwoSchedulers'))]
    tone = lambda t: G(t) if t == '20,000점' else X(t)
    return matrix('반납 100건, 20,000점이 맞아요', '', ('둘이 함께 시작', '절반에서 죽고 다시'), [
        ('그냥 실행', [tone(s[0]), tone(s[1])]), ('실행 기록만', [tone(s[2]), tone(s[3])]), ('맡기 + 지급 원장', [tone(s[4]), tone(s[5])])],
        '실행을 한 번으로 막으면, 죽었을 때 절반이 사라져요.', '정산을 실행하는 방법 세 가지마다 두 대가 함께 시작할 때와 절반에서 죽고 다시 할 때 지급한 점수', first=160, h=42)

@figure('rd-46-3_맡은_서버가_죽으면')
def f():
    return race('맡은 서버가 죽으면 기한 뒤에 이어받아요', [
        lane('서버 1', (0, '맡기', '30초 기한', 'good', 'w'), (1, '50건 지급', '', 'good', 'w'), (2, '죽음', '', 'bad')),
        state('정산 기록', (0, 3, '서버 1이 맡음', 'shared'), (3, 4, '기한 지남', 'now'), (4, 6, '서버 2가 맡음', 'shared')),
        lane('서버 2', (2, '맡기?', '아직', 'bad', 'x^'), (4, '맡기', '', 'good', 'w^'), (5, '남은 50건', '', 'good', 'w^'))],
        6, '앞의 50건은 지급 원장에 있어서 남은 것만 나와요.', '서버 1이 정산을 맡아 절반을 주고 죽은 뒤, 서버 2가 기한이 지나기를 기다렸다가 남은 절반을 주는 시간표', left=104)

@figure('rd-46-4_사고_셋이_남긴_자국')
def f():
    return matrix('사고 셋이 남긴 자국', '', ('Streams의 목록', '건수만 세면', '하나씩 견주면'), [
        ('소식이 지워짐', [X('남은 일 0'), W('5건과 섞임'), G('못 준 100건')]), ('잔액에 또 더함', [X('안 보임'), X('안 보임'), G('20명, 4,000점')]), ('시험용 지급', [X('안 보임'), W('100건과 섞임'), G('5건')])],
        '1,000건 가운데 905줄이 있으면 95건이 빠졌다고 읽기 쉬워요. 진짜는 100건이에요.', '사고 셋마다 Streams의 목록과 건수와 하나씩 견주기 가운데 무엇이 찾아내는지', first=130, h=42)

@figure('rd-46-5_작업자를_늘리면')
def f():
    s = re.findall(r'작업자 (\d)명.*?실제:\s+([\d.]+)초', log('CatchUp'))
    return hbars('밀린 400건을 다 따라잡는 데 걸린 시간', [(f'작업자 {n}명', float(t), 'bad' if n == '1' else 'now' if n == '2' else 'good', f'{t}초') for n, t in s],
        '작업자를 한 명, 두 명, 네 명으로 늘렸을 때 밀린 사백 건을 따라잡는 데 걸린 초', '두 배로 늘렸는데 네 배쯤 빨라요. 새로 오는 몫은 한 번만 빼니까요.', left=130, right=80)

# ---- 47장 ----
def breaks():
    out, name = {}, ''
    for l in log('WhereItBreaks').split('\n'):
        m = re.search(r'화면\s+([\d,]+)개.*?p99\s+([\d.]+)ms.*(지킴|넘음)$', l)
        if m: out.setdefault(name, []).append((int(m[1].replace(',', '')), float(m[2]), m[3]))
        elif l.strip(): name = l.strip()
    return out

@figure('rd-47-1_어디까지_버티나')
def f():
    b = breaks(); t = lambda v: f'{v / 1000:.1f}초' if v >= 1000 else f'{v:.0f}ms'
    def row(name):
        got = {n: (p, ok) for n, p, ok in b[name]}
        return [((G if got[n][1] == '지킴' else X)(t(got[n][0])) if n in got else N('-')) for n in (100, 400, 800, 1600)]
    first = b['원본만, 색인 없음'][0]
    return matrix('목표는 100명 중 99명이 50ms 안', '1초의 화면 수', ('100개', '400개', '800개', '1,600개'), [
        ('원본, 색인 없음', [X(f'25개에도 {t(first[1])}'), N('재지 않음'), N('재지 않음'), N('재지 않음')]), ('원본, 색인 있음', row('원본만, 색인 있음')), ('Redis 하나', row('Redis 하나')), ('서버 안과 Redis', row('서버 안과 Redis'))],
        '색인 하나로 400개까지 와요. Redis는 그다음이에요.', '설계 네 가지가 1초의 화면 수를 네 배까지 늘릴 때 목표 50ms를 지키는지', first=140, h=40)

@figure('rd-47-2_지도가_승인을_밀어내요')
def f():
    s = re.findall(r'지도 p99\s+([\d.]+)ms.*?원본 1초에\s+([\d,]+)번\s+승인 p99\s+([\d.]+)ms', log('ManyServers').split('8대')[1])
    f = Figure('앱 서버 8대, 1초에 화면 1,600개와 승인 200건', 262, '서버 안 캐시만 쓸 때와 Redis를 함께 쓸 때 지도가 원본에 보낸 조회와 옆에서 도는 승인의 p99를 견준 막대')
    f.text(176, 70, '지도가 원본에 물은 수', 14, 'plain', True); f.text(470, 70, '승인의 p99', 14, 'plain', True)
    for i, (n, tone) in enumerate((('서버 안 캐시만', 'bad'), ('서버 안과 Redis', 'good'))):
        y = 84 + i * 50; q, a = int(s[i][1].replace(',', '')), float(s[i][2])
        f.text(24, y + 23, n, 14, 'plain', True); f.box(176, y, q * .28, 36, '', tone=tone); f.text(184 + q * .28, y + 23, f'{q}번', 14, tone, True)
        f.box(470, y, a * 3, 36, '', tone=tone); f.text(478 + a * 3, y + 23, f'{a:.0f}ms', 14, tone, True)
    f.note('지도는 둘 다 목표를 지켜요. 달라지는 것은 옆에서 기다리는 승인이에요.', 198)
    return f

@figure('rd-47-3_Redis가_죽은_동안')
def f():
    s = re.findall(r'Redis가 죽음.*?빈칸\s+([\d.]+)%.*?원본 1초에\s+([\d,]+)번', log('WhenItDies'))
    f = Figure('1초에 화면 1,600개, Redis가 죽은 동안', 262, 'Redis 하나만 쓰는 설계와 서버 안 캐시를 더한 설계가 Redis가 죽은 동안 원본에 보낸 조회와 화면의 빈칸을 견준 막대')
    f.text(176, 70, '원본이 받은 조회', 14, 'plain', True); f.text(500, 70, '화면의 빈칸', 14, 'plain', True)
    for i, (n, tone) in enumerate((('Redis 하나', 'bad'), ('서버 안과 Redis', 'good'))):
        y = 84 + i * 50; hole, q = float(s[i][0]), int(s[i][1].replace(',', ''))
        f.text(24, y + 23, n, 14, 'plain', True); f.box(176, y, q * .2, 36, '', tone=tone); f.text(184 + q * .2, y + 23, f'{q}번', 14, tone, True)
        f.box(500, y, max(4, hole * 4), 36, '', tone=tone); f.text(508 + hole * 4, y + 23, f'{hole:.1f}%', 14, tone, True)
    f.note('서버 안의 1초가 평소보다 이때 더 값져요.', 198)
    return f

@figure('rd-47-4_나누면_명령도_나뉘어요')
def f():
    s = re.findall(r'MGET ([\d.]+)번\s+노드마다 받은 몫 \[(\d+)%, (\d+)%, (\d+)%\]', log('SplitMap'))
    f = Figure('노드 셋에 나누면 화면 하나도 나뉘어요', 300, '조각을 노드 셋에 흩으면 화면 하나가 여섯 번 넘게 묻고, 지역으로 묶으면 한 번 묻지만 한 노드로 몰리는 모습')
    for i, (r, name, tone) in enumerate(((s[0], '조각마다 흩어짐', 'now'), (s[1], '지역으로 묶음', 'bad'))):
        x = 24 + i * 348; f.panel(x, 58, 324, 160, name, tone); f.text(x + 162, 112, f'화면 하나에 {float(r[0]):.1f}번', 16, 'good' if i else 'bad', True, 'middle')
        for k in range(3):
            v = int(r[1 + k]); f.box(x + 16 + k * 98, 132, 92, 66, f'노드 {k + 1}', sub=f'일의 {v}%', tone='bad' if v > 60 else 'rest' if v == 0 else 'main', size=14)
    f.note('나눈다고 공짜로 빨라지지 않아요. 이 지도에는 아직 필요 없어요.', 236)
    return f

@figure('rd-47-5_빼는_순서도_미리_정해요')
def f():
    return steps('Redis를 빼는 날의 순서', ('단계', '하는 일', '되돌릴 신호'), [
        ('조회 10%', '열에 하나는 Redis 없이 원본으로', 'p99가 50ms를 넘음', 'now'), ('조회 100%', '모두 원본으로. Redis는 켜 둔 채 하루', '승인 p99가 20ms를 넘음', 'now'), ('쓰기 끄기', '알림 옮기기를 멈춤', '밀린 줄이 없음을 확인', 'main'), ('서버 내리기', '키의 이름과 주인을 다시 확인한 뒤', '못 되돌려요', 'bad')],
        '승인은 Redis를 모르니 바뀌는 것이 없어요.', 'Redis를 빼는 네 단계와 단계마다 되돌릴 신호', widths=(116, 330, 176))
