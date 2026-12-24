"""4부(12~15장)의 그림. 값은 _실습/기록의 java/WhoGets, MoreHands, KeySpread, GrowPartitions, TwoServers, HotRegion, Moves, Leaving, Idle, Share에서 옮겼어요."""
import re

from kf_fig import G, N, X, Figure, bar, figure, hbars, lane, log, matrix, plog, race, state, steps

# ---- 12장 ----
@figure('kf-12-1_나누기와_모두_받기')
def f():
    f = Figure('같은 이름이면 나누고, 다른 이름이면 모두 받아요', 330, '반납 12건이 파티션 셋에 있고, 보상 그룹의 두 명은 8건과 4건을 나눠 받고 통계 그룹의 한 명은 12건을 모두 받는 그림')
    for i in range(3): f.box(24, 92 + i * 66, 132, 48, f'파티션 {i}', sub='반납 4건', tone='shared', size=14)
    f.panel(300, 62, 396, 142, '보상 그룹', 'main'); f.panel(300, 218, 396, 92, '통계 그룹', 'good')
    f.box(330, 96, 180, 42, '보상1', sub='파티션 0, 1', tone='main', size=14); f.box(330, 148, 180, 42, '보상2', sub='파티션 2', tone='main', size=14)
    f.text(530, 122, '8건', 15, 'main', True); f.text(530, 174, '4건', 15, 'main', True); f.text(596, 150, '더해서 12건', 14, 'main', True)
    f.box(330, 254, 180, 42, '통계1', sub='파티션 0, 1, 2', tone='good', size=14); f.text(530, 280, '12건', 15, 'good', True)
    for y0, y1 in ((112, 112), (178, 124), (244, 168)): f.arrow(156, y0, 330, y1, tone='main')
    for y0 in (122, 188, 254): f.arrow(156, y0, 330, 276, tone='good')
    return f

@figure('kf-12-2_늘려도_그대로일_때')
def f():
    v = [float(x) for x in re.findall(r'→ ([\d.]+)초', log('java/MoreHands'))]
    return hbars('한 건에 10ms 걸리는 일 300건', [('파티션 3, 1명', v[0], 'rest', f'{v[0]}초'), ('파티션 3, 3명', v[1], 'good', f'{v[1]}초'), ('파티션 3, 6명', v[2], 'now', f'{v[2]}초: 셋은 쉬어요'), ('파티션 6, 6명', v[3], 'good', f'{v[3]}초'), ('파티션 6, 6명, 한 문', v[4], 'bad', f'{v[4]}초')],
                 '소비자를 1, 3, 6명으로 늘린 시간과, 모두가 같은 잠금을 기다릴 때 다시 3초대로 돌아가는 막대 그래프', left=170, right=150)

# ---- 13장 ----
@figure('kf-13-1_키가_자리를_정해요')
def f():
    f = Figure('키의 바이트가 같으면 같은 파티션이에요', 262, 'A:B17 키의 세 사건은 모두 파티션 2로 가서 순서가 지켜지고, B:B17은 다른 키라 파티션 1로 가는 그림')
    for i, (k, v, tone) in enumerate((('A:B17', '8, 9, 10', 'main'), ('B:B17', '3, 4', 'plan'))):
        y = 78 + i * 92; f.box(24, y, 120, 54, k, sub=v, tone=tone, size=15); f.arrow(144, y + 27, 214, y + 27, tone=tone)
    f.box(214, 78, 150, 146, '바이트를 섞어', sub='파티션 수로 나눈 나머지', tone='rest', size=14)
    for p, cells, y in ((0, [], 74), (1, [('3', 'plan'), ('4', 'plan')], 134), (2, [('8', 'main'), ('9', 'main'), ('10', 'main')], 194)):
        f.text(420, y + 24, f'파티션 {p}', 14, 'shared', True)
        for k, (t, tone) in enumerate(cells): f.box(500 + k * 62, y, 56, 38, t, tone=tone, size=14)
        if not cells: f.empty(500, y, 180, 38)
    f.arrow(364, 105, 414, 206, tone='main'); f.arrow(364, 197, 414, 160, tone='plan'); return f

@figure('kf-13-2_키마다_퍼지는_모양')
def f():
    rows = []
    for name, nums in re.findall(r'^(.*?) → \[(.*?)\]$', log('java/KeySpread'), re.M):
        n = [int(x) for x in nums.split(', ')]; kind, *ex = name.split()
        label = {'대여': ('대여 번호', 'A:R1'), '자전거': ('지역:자전거', 'A:B17'), '지역': ('지역', 'A, B'), '키': ('키 없음', '')}[kind]
        rows.append((label if label[1] else label[0], [(f'{x:,}', 'bad' if x > 400 else 'rest' if x == 0 else 'good' if max(n) < 240 else 'now') for x in n]))
    return matrix('반납 1,000건이 파티션 여섯에 퍼진 모양', '무엇을 키로', [f'{i}번' for i in range(6)], rows, '', '키를 대여 번호, 자전거, 지역, 없음으로 바꿨을 때 파티션 여섯 개에 들어간 건수', first=130, h=44)

@figure('kf-13-3_늘리면_갈라져요')
def f():
    f = Figure('파티션을 늘리면 같은 자전거가 두 줄로 갈라져요', 262, '파티션 3개일 때 A:B17의 8번 상태는 파티션 2에 있고, 6개로 늘린 뒤 9번 상태는 파티션 5로 가는 그림')
    f.text(24, 76, '늘리기 전(3개)', 14, 'plain', True); f.text(372, 76, '늘린 뒤(6개)', 14, 'plain', True)
    f.box(24, 88, 300, 44, '파티션 2', tone='shared', size=14); f.box(230, 93, 84, 34, '8 대여', tone='main', size=14)
    f.box(372, 88, 324, 44, '파티션 2', tone='shared', size=14); f.box(596, 93, 90, 34, '8 대여', tone='main', size=14)
    f.box(372, 148, 324, 44, '파티션 5', tone='shared', size=14); f.box(596, 153, 90, 34, '9 반납', tone='bad', size=14)
    f.arrow(324, 110, 372, 110, tone='rest'); f.text(24, 176, '먼저 온 것은 안 옮겨요', 14, 'rest')
    f.text(372, 226, '5번을 먼저 읽으면 9 다음에 8이에요', 14, 'bad', True); return f

@figure('kf-13-4_뜨거운_파티션')
def f():
    t = log('java/HotRegion'); late = [[int(x) for x in m.split(', ')] for m in re.findall(r'1초 뒤 밀린 건수 \[(.*?)\]', t)]; done = re.findall(r'다 끝난 때 ([\d.]+)초', t)
    f = Figure('1초 뒤에 밀려 있는 반납', 268, '지역을 키로 하면 한 파티션에만 밀리고 끝나는 데 5초, 자전거를 키로 하면 셋에 고르게 밀리고 1.8초')
    for x, name, ls, d, tone in ((24, '키가 지역일 때', late[0], done[0], 'bad'), (372, '키가 지역:자전거일 때', late[1], done[1], 'good')):
        f.panel(x, 62, 324, 188, name, 'plain')
        for i, v in enumerate(ls):
            y = 104 + i * 36; f.text(x + 14, y + 18, f'소비자{i + 1}', 13, 'rest'); w = max(3, 170 * v / max(late[0]))
            c = {'bad': ('#FFE3E3', '#E03131'), 'good': ('#D3F9D8', '#2F9E44')}[tone]
            f.shapes.append(f'<rect x="{x + 74}" y="{y}" width="{w:g}" height="26" rx="5" fill="{c[0]}" stroke="{c[1]}" stroke-width="1.5"/>'); f.text(x + 82 + w, y + 18, f'{v}', 14, tone if v else 'rest', True)
        f.text(x + 14, 234, f'모두 끝날 때까지 {d}초', 15, tone, True)
    return f

@figure('kf-13-5_도착한_순서')
def f():
    return race('같은 키라도 서버가 둘이면 도착한 순서로 적혀요', [
        lane('서버 1', (0, '8 대여', '먼저 일어남', 'main'), (1, '멈칫', '', None), (2, '8을 보냄', '', 'bad', 'w')),
        state('파티션 2', (0, 1, '비어 있음', 'rest'), (1, 2, '9', 'shared'), (2, 4, '9, 8', 'bad')),
        lane('서버 2', (1, '9 반납', '바로 보냄', 'good', 'w^'))],
        4, '', '먼저 일어난 8번 상태를 가진 서버가 멈칫한 사이 나중에 일어난 9번이 먼저 적히는 시간표', left=112, now=2)

# ---- 14장 ----
@figure('kf-14-1_누가_나누나')
def f():
    f = Figure('그룹마다 담당 브로커가 하나 있어요', 300, 'classic은 소비자 중 한 명이 표를 만들고 consumer 프로토콜은 담당 브로커가 표를 만드는 비교')
    for x, t, who, a, b, tone in ((24, 'classic', '소비자 A(반장)', '표를 받아 전달', '표를 만듦', 'now'), (372, 'consumer', '소비자 A', '표를 만들고 전달', '받은 것만 앎', 'good')):
        f.panel(x, 62, 324, 220, t, tone)
        f.box(x + 72, 100, 180, 54, '코디네이터(브로커)', sub=a, tone=tone if t == 'consumer' else 'shared', size=14)
        f.box(x + 14, 206, 142, 54, who, sub=b, tone=tone if t == 'classic' else 'main', size=14); f.box(x + 168, 206, 142, 54, '소비자 B', sub='받은 것만 앎', tone='main', size=14)
        f.arrow(x + 120, 154, x + 86, 206, tone='main'); f.arrow(x + 204, 154, x + 238, 206, tone='main')
        f.text(x + 162, 186, '나눈 결과', 13, 'rest', anchor='middle')
    return f

@figure('kf-14-2_멈춘_파티션')
def f():
    t = log('java/Moves'); f = Figure('한 명이 더 왔을 때 손을 놓은 파티션', 234, '파티션 여섯 가운데 classic range는 여섯 모두, cooperative와 consumer는 두 개만 멈춘 그림')
    for i, (name, block) in enumerate(zip(('classic, range', 'classic, cooperative', 'consumer'), re.split(r'^\S.*→ 원래.*$', t, flags=re.M)[1:])):
        put = {int(x) for m in re.findall(r'내려놓음 \[(.*?)\]', block) for x in m.split(', ')}; y = 66 + i * 54
        f.text(24, y + 26, name, 14, 'plain', True)
        for p in range(6): f.box(196 + p * 60, y, 54, 40, f'{p}번', tone='bad' if p in put else 'good', size=14)
        f.text(566, y + 26, f'{len(put)}개 멈춤', 14, 'bad' if len(put) == 6 else 'good', True)
    return f

@figure('kf-14-3_떠나는_방법')
def f():
    v = [float(x) for x in re.findall(r'까지 ([\d.]+)초', log('java/Leaving'))]
    return steps('어떻게 떠났느냐에 따라 빈자리가 달라요', ('B가 떠난 방법', '코디네이터가 아는 것', '빈자리'), [
        ('인사하고 나감', '"나가요"를 들었어요\n곧바로 다시 나눠요', f'{v[0]}초', 'good'),
        ('인사 없이 사라짐', '세션 시간이 다 돼서야 알아요\n(여기서는 6초로 줄임)', f'{v[1]}초', 'bad'),
        ('고정 이름으로\n다시 시작', '같은 이름이 돌아올 줄 알고\n자리를 비워 둬요', '2초쯤\nA는 그대로', 'now')],
        '', '정상 종료, 갑작스러운 종료, 고정 이름으로 다시 시작할 때 파티션이 비는 시간 비교', widths=(130, 340, 130))

# ---- 15장 ----
@figure('kf-15-1_넷째는_쉬어요')
def f():
    f = Figure('파티션이 셋이면 일하는 사람도 셋이에요', 254, '파티션 셋을 소비자 셋이 하나씩 맡고 넷째 소비자는 쉬다가 소비자1이 나가면 파티션 0을 이어받는 그림')
    for i in range(3):
        y = 72 + i * 56; f.box(24, y, 130, 42, f'파티션 {i}', tone='shared', size=14); f.arrow(154, y + 21, 232, y + 21, tone='main')
        f.box(232, y, 130, 42, f'소비자{i + 1}', tone='main', size=14)
    f.box(470, 72, 200, 42, '소비자4', sub='맡은 것 없음', tone='rest', size=14, dashed=True)
    f.arrow(470, 93, 362, 93, tone='good', dashed=True); f.text(400, 140, '소비자1이 나가면 이어받아요', 14, 'good', True); return f

@figure('kf-15-2_줄을_맡나_한_건을_맡나')
def f():
    f = Figure('줄을 통째로 맡느냐, 한 건씩 맡느냐', 300, '일반 그룹은 파티션 하나를 한 소비자가 차례로 읽고 Share Group은 세 소비자가 한 건씩 나눠 맡는 비교')
    for x, t, tone in ((24, '일반 소비자 그룹', 'main'), (372, 'Share Group', 'plan')):
        f.panel(x, 62, 324, 220, t, tone)
        for k in range(5): f.box(x + 16 + k * 59, 104, 54, 40, f'E{k + 1}', tone='main' if tone == 'main' else ('good', 'now', 'plan', 'good', 'now')[k], size=14)
    f.box(40, 206, 90, 42, '소비자1', tone='main', size=14); f.box(140, 206, 90, 42, '쉼', tone='rest', size=14, dashed=True); f.box(240, 206, 90, 42, '쉼', tone='rest', size=14, dashed=True); f.arrow(85, 144, 85, 206, tone='main')
    f.text(40, 270, '앞에서부터 차례로', 14, 'main', True)
    for k, (n, tone) in enumerate((('일꾼1', 'good'), ('일꾼2', 'now'), ('일꾼3', 'plan'))): f.box(388 + k * 100, 206, 90, 42, n, tone=tone, size=14)
    for k, to, tone in ((0, 0, 'good'), (1, 1, 'now'), (2, 2, 'plan'), (3, 0, 'good'), (4, 1, 'now')): f.arrow(415 + k * 59, 144, 433 + to * 100, 206, tone=tone)
    f.text(388, 270, '끝나는 순서는 제각각', 14, 'plan', True); return f

@figure('kf-15-3_맡은_채_멈추면')
def f():
    return race('맡은 채 멈추면 잠금이 풀려 다른 사람에게 가요', [
        lane('일꾼1', (0, 'E1을 맡음', '', 'main', 'w'), (1, '멈칫', '', None), (3, '완료를 알림', '이미 늦음', 'bad', 'x')),
        state('E1', (0, 1, '일꾼1이 맡음', 'main'), (1, 2, '2초 지남: 풀림', 'rest'), (2, 4, '일꾼2가 맡음(2번째 전달)', 'good')),
        lane('일꾼2', (2, 'E1을 맡음', '', 'good', 'w^'))],
        4, '', '잠금 시간 2초가 지나 E1이 다른 일꾼에게 가고, 첫 일꾼의 늦은 완료는 거절되는 시간표', left=100, now=3)
