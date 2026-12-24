"""8부(28~31장)의 그림. 값은 _실습/기록/app/events-*.txt에서 읽어요."""
from cc_fig import Figure, bar, figure, lane, mark, pairs, race, record, state, table

import re

def app(name): return record('app/events-' + name)
def first(name): return app(name).split('[PostgreSQL 17')[0]

# ---- 28장 ----
@figure('cc-28-1_그_사이에_꺼지면')
def f():
    t = first('PublishWhen'); assert '커밋 직전에 꺼짐: DB 타는 중, 토픽 1건' in t and '커밋 뒤에 보냄, 커밋 직후에 꺼짐: DB 반납됨, 토픽 0건, 안 보낸 기록 0건' in t and '함께 적어 둠, 커밋 직후에 꺼짐: DB 반납됨, 토픽 0건, 안 보낸 기록 1건' in t
    f = Figure('반납을 저장하고 알리는 사이에 꺼졌어요', 262, '커밋 전에 보내면 DB에는 반납이 없는데 소식은 나갔고, 커밋 뒤에 보내면 반납은 됐는데 소식이 없고, 보낼 소식을 DB에 함께 적으면 반납과 보낼 소식이 모두 남아 나중에 보낼 수 있는 비교')
    for x, n in ((226, 'DB의 반납'), (384, '나간 소식')): f.text(x + 64, 70, n, 14, 'rest', True, 'middle')
    for i, (n, a, b, end, tone) in enumerate((('커밋 전에 보냄', False, True, '없는 반납을 알림', 'bad'), ('커밋 뒤에 보냄', True, False, '아무도 모름', 'bad'), ('DB에 함께 적음', True, None, '다시 켜면 보냄', 'good'))):
        y = 82 + i * 58; f.text(24, y + 29, n, 15, 'plain', True)
        for x, ok in ((226, a), (384, b)):
            if ok is None: f.box(x, y, 128, 46, '적혀 있음', tone='plan', size=14)
            else: f.box(x, y, 128, 46, '✓ 있음' if ok else '✕ 없음', tone='good' if ok else 'plain', size=14)
        f.arrow(512, y + 23, 548, y + 23, tone=tone); f.box(548, y, 148, 46, end, tone=tone, size=14)
    f.h = 256
    return f

@figure('cc-28-2_보낼_편지함')
def f():
    f = Figure('보낼 소식도 DB에 함께 적어요', 216, '반납 트랜잭션 하나가 대여 행과 보낼 편지함 행을 함께 커밋하고, 릴레이가 편지함을 읽어 Kafka로 보내고, 소비자가 보상을 지급하는 흐름')
    f.panel(24, 58, 216, 134, '한 트랜잭션', 'good'); f.box(38, 94, 188, 38, '대여 · 반납됨', tone='good', size=14); f.box(38, 142, 188, 38, '편지함 · 안 보냄', tone='plan', size=14)
    f.arrow(240, 161, 288, 161); f.box(288, 136, 110, 50, '릴레이', sub='따로 돎', tone='main'); f.arrow(398, 161, 444, 161); f.box(444, 136, 104, 50, 'Kafka', tone='shared'); f.arrow(548, 161, 592, 161); f.box(592, 136, 104, 50, '소비자', sub='보상 지급', tone='rest')
    f.h = 210
    return f

@figure('cc-28-3_보냈는데_적기_전에')
def f():
    t = first('RelayCrash'); assert '토픽 2건, 서로 다른 이벤트 번호 1개' in t
    return race('보낸 줄 모르고 또 보내요', slots=5, now=3, times=[''] * 5, desc='릴레이가 E1을 보낸 직후 꺼져 편지함에는 안 보냄으로 남고, 다시 켜진 릴레이가 E1을 또 보내 Kafka에 E1이 두 건이 되는 시간표',
        rows=[state('편지함', (0, 4, 'E1 · 안 보냄', 'plan'), (4, 5, 'E1 · 보냄', 'good')),
              lane('릴레이', (0, 'E1 보냄', '', 'main', 'w'), (1, '꺼짐', '적기 전', 'bad', ''), (3, 'E1 또 보냄', '안 보냄이라서', 'bad', 'w'), (4, '보냄 표시', '', 'good', 'w^')),
              state('Kafka', (0, 3, 'E1', 'shared'), (3, 5, 'E1, E1', 'bad'))])

@figure('cc-28-4_앞질러_간_이벤트')
def f():
    t = first('TwoRelays'); assert '차례 [9, 8, 10]' in t and '차례 [8, 9, 10]' in t
    return race('릴레이를 둘로 늘렸더니 9번이 먼저 갔어요', slots=4, now=1, times=[''] * 4, desc='릴레이 하나가 8번을 잡고 느린 사이 다른 릴레이가 9번을 먼저 보내 Kafka에 9, 8 차례로 쌓이는 시간표',
        rows=[lane('릴레이 1', (0, '8번 잡음', '', 'main', ''), (1, '느림', '', None, ''), (2, '8번 보냄', '', 'bad', 'w')),
              state('Kafka', (0, 1, '비었음', 'plain'), (1, 2, '9', 'bad'), (2, 4, '9, 8', 'bad')),
              lane('릴레이 2', (0, '9번 잡음', '8번은 잠김', 'plan', ''), (1, '9번 보냄', '', 'bad', 'w^'))])

@figure('cc-28-5_번호로_이어_읽으면')
def f():
    t = first('LateRow'); assert '보낸 것 [R2], 놓친 것 [R1]' in t
    return race('"2번까지 읽었어요." 그 뒤에 1번이 나타났어요', slots=5, now=3, times=[''] * 5, desc='거래 하나가 번호 1을 받고 커밋이 늦어지는 사이 번호 2가 먼저 커밋되고, 릴레이가 2번까지 읽었다고 적은 뒤 1번이 커밋되어 영영 읽히지 않는 시간표',
        rows=[lane('거래 R1', (0, '번호 1 받음', '커밋 전', 'main', ''), (1, '느림', '', None, '', 2), (3, '커밋', '1번이 나타남', 'bad', 'w')),
              state('편지함', (0, 1, '비었음', 'plain'), (1, 3, '2번', 'shared'), (3, 5, '1번, 2번', 'bad')),
              lane('릴레이', (2, '2번 보냄', '여기까지 읽음', 'plan', 'r^'), (4, '3번부터 찾음', '1번은 안 봄', 'bad', 'r^'))])

# ---- 29장 ----
@figure('cc-29-1_네_번의_배달')
def f():
    v = re.findall(r'^  (E\d), R1, (\d+)점: (\w+), 수신 기록 (\d), 지급 (\d), 잔액 ([\d,]+)', first('Deliveries'), re.M); assert [r[2] for r in v][:4] == ['APPLIED', 'REPLAY', 'SAME_GRANT', 'CONFLICT']
    f = Figure('네 번 배달됐고, 200점은 한 번 들어갔어요', 258, '이벤트 E1의 200점은 처음이라 지급하고, E1이 또 오면 이미 받은 소식, E2가 같은 대여의 200점이면 이미 준 보상, E1이 900점으로 오면 충돌이며 잔액은 계속 1,200점인 표')
    table(f, 24, 62, (('온 것', 150), ('판정', 276), ('잔액', 246)), [(f'{e} · {p}점', {'APPLIED': '지급', 'REPLAY': '이미 받은 소식', 'SAME_GRANT': '이미 준 보상', 'CONFLICT': '충돌, 멈춤'}[r], b + '점') for e, p, r, _, _, b in v[:4]], h=38, tones={(0, 1): 'good', (1, 1): 'rest', (2, 1): 'rest', (3, 1): 'bad'}, size=15)
    f.h = 252
    return f

@figure('cc-29-2_꺼진_자리마다')
def f():
    t = first('CrashPoints'); assert '새 소비자: 판정 APPLIED, 잔액 1,200' in t and '새 소비자: 판정 REPLAY, 잔액 1,200' in t and '아무것도 오지 않음, 잔액 1,000' in t
    f = Figure('소비자가 꺼졌고, 새 소비자가 이어받았어요', 250, 'DB를 먼저 커밋하면 커밋 전에 꺼지든 커밋 뒤에 꺼지든 다시 배달되어 1,200점이 되고, 읽은 위치를 먼저 적고 꺼지면 다시 오지 않아 1,000점에 머무는 비교')
    for i, (done, left, end, sub, tone) in enumerate(((None, ('DB 커밋', '위치 적기'), '1,200점', '다시 와서 지급', 'good'), ('DB 커밋', ('위치 적기',), '1,200점', '다시 왔지만 이미 받음', 'good'), ('위치 적기', ('DB 커밋',), '1,000점', '다시 안 옴', 'bad'))):
        y = 62 + i * 60; x = 24
        if done: f.box(x, y, 124, 46, done, tone='main', size=15); x += 124
        f.text(x + 34, y + 29, '✕ 꺼짐', 14, 'bad', True, 'middle'); x += 68
        for n in left: f.empty(x, y, 124, 46, n); x += 136
        f.arrow(x + 4, y + 23, 484, y + 23, tone=tone); f.box(484, y, 212, 46, end, sub=sub, tone=tone, size=15)
    f.h = 246
    return f

@figure('cc-29-3_두_가지_질문')
def f():
    f = Figure('이벤트가 오면 두 번 물어요', 214, '이 이벤트를 받았는지는 소비자와 이벤트 번호로, 이 대여에 이 보상을 줬는지는 대여와 규칙으로 물어 각각 유일 키로 지키는 비교')
    for i, (q, k, s, tone) in enumerate((('이 소식을 받았나요?', 'rewards · E1', '같은 소식의 재배달', 'main'), ('이 보상을 줬나요?', 'R1 · RETURN', '새 번호로 온 같은 일', 'shared'))):
        y = 60 + i * 72; f.box(24, y, 200, 54, q, tone='plain', size=15); f.arrow(224, y + 27, 266, y + 27); f.box(266, y, 190, 54, k, tone=tone, size=15, code=True); f.arrow(456, y + 27, 498, y + 27); f.box(498, y, 198, 54, s, sub='막음', tone='good', size=14)
    f.h = 206
    return f

@figure('cc-29-4_정확히_한_번의_울타리')
def f():
    t = first('KafkaTx'); assert 'Kafka 트랜잭션을 취소한 뒤: 잔액 1,200' in t and '커밋된 것만 읽으면 0건' in t
    f = Figure('Kafka의 "정확히 한 번"은 Kafka 안에서만', 224, 'Kafka 트랜잭션 울타리 안에는 토픽에 쓴 것과 읽은 위치가 있고, 울타리 밖에는 DB의 200점과 자물쇠, 문자가 있어 취소해도 되돌아가지 않는 그림')
    f.panel(24, 58, 390, 142, 'Kafka 트랜잭션', 'good'); f.box(44, 100, 162, 50, '토픽에 쓴 것', tone='good', size=15); f.box(228, 100, 162, 50, '읽은 위치', tone='good', size=15); mark(f, 44, 182, True, '취소하면 함께 없던 일')
    for i, n in enumerate(('DB의 200점', '문자, 자물쇠')): f.box(470, 62 + i * 54, 226, 44, n, tone='bad', size=15)
    mark(f, 470, 186, False, '취소해도 그대로')
    f.h = 214
    return f

@figure('cc-29-5_오래_걸린_소비자')
def f():
    t = first('SlowConsumer'); assert 'B도 같은 이벤트를 받음: APPLIED' in t and '늦게 끝낸 A: REPLAY, 위치 적기 실패' in t
    return race('A가 느리자 Kafka가 B에게도 줬어요', slots=5, now=4, times=[''] * 5, desc='A가 E1을 받고 오래 걸리자 Kafka가 A를 뺀 뒤 B에게 E1을 주어 B가 지급하고, 늦게 끝낸 A는 수신 기록에 막혀 다시 지급하지 않는 시간표',
        rows=[lane('A', (0, 'E1 받음', '', 'main', ''), (1, '오래 걸림', '', None, '', 3), (4, '이미 받은 소식', '더하지 않음', 'plan', 'r')),
              state('잔액', (0, 3, '1,000점', 'plain'), (3, 5, '1,200점', 'good')),
              lane('B', (2, 'E1 받음', 'A가 빠진 뒤', 'plan', ''), (3, '지급', '', 'good', 'w^'))])

@figure('cc-29-6_키가_자리를_정해요')
def f():
    v = [int(n) for n in re.findall(r'흩어진 것 (\d+)건', app('KeyOrder'))]; assert v == [100, 0]
    f = Figure('순서는 파티션 하나 안에서만 지켜져요', 232, '키 없이 보내면 R1의 1번, 2번, 3번이 여러 파티션에 흩어지고, 대여 번호를 키로 보내면 한 파티션에 차례로 쌓이는 비교')
    for x, n, rows, tone in ((24, '키 없이', (('R1·1', 'R1·3'), ('R1·2',), ()), 'bad'), (372, '키 = R1', ((), ('R1·1', 'R1·2', 'R1·3'), ()), 'good')):
        f.panel(x, 58, 324, 156, n, tone)
        for i, r in enumerate(rows):
            y = 92 + i * 38; f.text(x + 14, y + 20, f'파티션 {i}', 13, 'rest', True); f.line(x + 84, y + 16, x + 310, y + 16, 'rest', width=1.5)
            for j, t in enumerate(r): f.box(x + 92 + j * 72, y, 64, 32, t, tone=tone, size=13)
    f.h = 226
    return f

@figure('cc-29-7_합계는_맞는데')
def f():
    t = first('Reconcile'); assert '합계: 줘야 할 것 600점, 준 것 600점' in t and 'R1: 줘야 할 것 200점, 준 것 400점, 2번' in t and 'R9: 줘야 할 것 0점, 준 것 200점, 1번' in t
    f = Figure('합계는 같은데 네 건이 틀렸어요', 262, '줘야 할 점수와 준 점수의 합계는 600점으로 같지만 대여별로 보면 R1은 두 번 주고 R2와 R3은 빠지고 R9는 반납 기록 없이 준 표')
    y = table(f, 24, 62, (('대여', 120), ('줘야 할 것', 150), ('준 것', 150), ('뜻', 252)), (('R1', '200점', '400점', '두 번 줌'), ('R2, R3', '200점씩', '0점', '빠짐'), ('R9', '0점', '200점', '반납 기록이 없음'), ('합계', '600점', '600점', '같아 보임')), h=38, tones={(0, 3): 'bad', (1, 3): 'bad', (2, 3): 'bad', 3: 'rest'}, size=15)
    f.h = 252
    return f

# ---- 30장 ----
@figure('cc-30-1_버려도_되는_8번')
def f():
    t = first('Versions'); assert '10번 APPLY, 8번 IGNORE, 10번 IGNORE. 화면 HELD·10' in t and '최신 번호만 남기기: 버전 9, 950점' in t and '버전 9, 1,150점' in t
    f = Figure('늦게 온 8번. 버릴까요?', 262, '전체 상태를 담은 이벤트는 10번이 있으면 8번을 버려도 되고, 변화량을 담은 이벤트는 8번의 플러스 200점을 버리면 잔액이 950점으로 틀리고 더하면 1,150점으로 맞는 비교')
    f.panel(24, 58, 324, 186, '전체 상태', 'good'); f.box(40, 96, 136, 44, '10 · 대여 중', tone='main', size=15); f.box(192, 96, 140, 44, '8 · 대여 중', tone='rest', size=15)
    f.arrow(262, 140, 262, 166, tone='rest'); f.box(192, 166, 140, 40, '버려요', tone='good', size=15); f.text(40, 226, '10번에 모두 들어 있음', 14, 'good', True)
    f.panel(372, 58, 324, 186, '변화량', 'bad'); f.box(388, 96, 136, 44, '9 · −50점', tone='main', size=15); f.box(540, 96, 140, 44, '8 · +200점', tone='plan', size=15)
    f.arrow(610, 140, 610, 166, tone='rest'); f.box(540, 166, 140, 40, '더해요', tone='good', size=15); f.text(388, 226, '버리면 950점, 더하면 1,150점', 14, 'bad', True)
    f.h = 256
    return f

@figure('cc-30-2_9번은_기다려요')
def f():
    t = first('Versions'); assert '9번이 먼저 오면: HOLD, 버전 7, 1,000점, 기다리는 것 1개' in t and '[HOLD, APPLY, IGNORE], 버전 9, 1,150점' in t
    return race('9번이 먼저 오면 받아만 둬요', slots=4, now=None, times=[''] * 4, desc='9번이 먼저 오면 받은 변화에 적어 두고 잔액은 그대로 두었다가, 8번이 오면 8번과 9번을 차례로 더해 1,150점이 되고, 다시 온 9번은 버리는 시간표',
        rows=[lane('도착', (0, '9 · −50', '8이 없음', 'plan', ''), (1, '8 · +200', '', 'main', 'w'), (3, '9 · −50', '이미 더함', 'rest', '')),
              state('잔액', (0, 1, '1,000 · 7번까지', 'plain'), (1, 4, '1,150 · 9번까지', 'good')),
              state('기다림', (0, 1, '9번', 'plan'), (1, 4, '없음', 'plain'))])

@figure('cc-30-3_끝내_안_오는_8번')
def f():
    t = first('MissingEight'); assert '받아들임 true, 지금 버전 10, 1,180점' in t and '늦게 온 8번: IGNORE' in t
    f = Figure('8번이 끝내 안 와요', 226, '9번과 10번이 기다리다가 한도를 넘기면 알리고, 원본에서 9번까지의 잔액 1,150점을 다시 받고, 남은 10번을 더해 1,180점이 되고, 뒤늦게 온 8번은 버리는 흐름')
    for i, (a, b, tone) in enumerate((('9, 10번 대기', '잔액 1,000', 'plan'), ('한도 넘김', '알림', 'bad'), ('원본에서 다시', '9번까지 1,150', 'main'), ('10번 더함', '1,180', 'good'))):
        f.box(24 + i * 174, 76, 150, 58, a, sub=b, tone=tone, size=15)
        if i: f.arrow(i * 174, 105, 24 + i * 174, 105)
    f.box(546, 158, 150, 42, '늦은 8번', tone='rest', size=14); f.text(530, 184, '이미 들어 있으니 버림', 14, 'rest', True, 'end')
    f.h = 214
    return f

@figure('cc-30-4_받았다고_먼저_적으면')
def f():
    assert '받았다고 먼저 적고 메모리에 뒀다가 다시 켜지면: 버전 8, 1,200점' in first('Versions')
    return race('받았다고 적었는데 더한 적은 없어요', slots=5, now=4, times=[''] * 5, desc='9번을 받았다고 적고 메모리에만 두었다가 서버가 다시 켜져 메모리가 사라지고, 다시 온 9번을 이미 받았다며 버려 마이너스 50점이 영영 빠지는 시간표',
        rows=[lane('소비자', (0, '9번 받음', '수신 기록', 'main', 'w'), (2, '다시 켜짐', '메모리 비움', 'bad', ''), (3, '8번 더함', '', 'main', ''), (4, '9번 버림', '받은 적 있음', 'bad', 'r')),
              state('수신 기록', (0, 5, '9번 받음', 'shared')),
              state('메모리', (0, 2, '9번 대기', 'plan'), (2, 5, '없음', 'bad'))])

@figure('cc-30-5_못_읽는_이벤트')
def f():
    t = app('Poison'); assert '계속 다시 함: 처리한 대여 [R1], 격리 [], 남은 것 4건' in t and '처리한 대여 [R1, R3, R4], 격리 [R2, R2]' in t
    f = Figure('둘째 이벤트를 읽을 수 없어요', 250, '계속 다시 하면 뒤의 네 건이 모두 막히고, 그것만 격리하면 같은 대여의 뒤 이벤트가 앞질러 처리되고, 같은 대여까지 함께 격리하면 나머지만 처리되는 비교')
    items = ('R1', 'R2', 'R3', 'R2', 'R4')
    for i, (n, tones, end, tone) in enumerate((('계속 다시 함', ('good', 'bad', 'plain', 'plain', 'plain'), '모두 막힘', 'bad'), ('그것만 격리', ('good', 'plan', 'good', 'bad', 'good'), 'R2가 앞지름', 'bad'), ('R2를 모두 격리', ('good', 'plan', 'good', 'plan', 'good'), '나머지는 계속', 'good'))):
        y = 62 + i * 58; f.text(24, y + 27, n, 14, 'plain', True)
        for j, (k, c) in enumerate(zip(items, tones)): f.box(166 + j * 78, y, 66, 42, ('✕ ' if c == 'bad' and j == 1 else '') + k, tone=c, size=14)
        f.text(566, y + 27, end, 14, tone, True)
    f.h = 244
    return f

# ---- 31장 ----
@figure('cc-31-1_지운_뒤에_들어온_옛값')
def f():
    assert '지우는 방법: 원본 8:HELD, 캐시 7:AVAILABLE' in first('StaleCache')
    return race('지운 다음에 옛값이 들어왔어요', slots=5, now=4, times=[''] * 5, desc='A가 원본에서 7번 빌릴 수 있음을 읽고 멈춘 사이 B가 8번 빌림을 커밋하고 캐시를 지우고, A가 늦게 7번을 캐시에 넣어 옛값이 남는 시간표',
        rows=[lane('조회 A', (0, '원본 읽음', '가능·7', 'main', ''), (1, '멈춤', '', None, '', 3), (4, '캐시에 넣음', '가능·7', 'bad', 'w')),
              state('캐시', (0, 4, '비었음', 'plain'), (4, 5, '가능·7', 'bad')),
              lane('대여 B', (2, '대여 커밋', '대여 중·8', 'good', ''), (3, '캐시 지움', '', 'plan', 'w^'))])

@figure('cc-31-2_번호를_견주는_캐시')
def f():
    assert '번호를 견주는 방법: 원본 8:HELD, 캐시 8:HELD' in first('StaleCache')
    return race('지우지 않고 8번을 넣어 둬요', slots=5, now=4, refused='거절', times=[''] * 5, desc='B가 캐시를 지우는 대신 8번을 넣어 두어, 늦게 온 A의 7번이 더 작은 번호라 거절되는 시간표',
        rows=[lane('조회 A', (0, '원본 읽음', '가능·7', 'main', ''), (1, '멈춤', '', None, '', 3), (4, '캐시에 넣음', '7 > 8?', 'bad', 'x')),
              state('캐시', (0, 3, '비었음', 'plain'), (3, 5, '대여 중·8', 'good')),
              lane('대여 B', (2, '대여 커밋', '대여 중·8', 'good', ''), (3, '캐시에 넣음', '대여 중·8', 'good', 'w^'))])

@figure('cc-31-3_방송을_놓친_서버')
def f():
    assert '방송을 들은 서버 1대, A가 보는 값 8:HELD, C가 보는 값 7:AVAILABLE' in first('LostNotice')
    f = Figure('"지워 주세요" 방송을 놓쳤어요', 220, 'Redis 방송을 들은 서버 A는 새 값 빌림을 보여 주고, 연결이 끊긴 서버 C는 방송을 못 들어 옛값을 보여 주는 그림')
    f.box(24, 100, 150, 56, 'Redis 방송', sub='B17이 바뀜', tone='shared'); f.arrow(174, 116, 292, 92, tone='good'); f.line(174, 142, 280, 166, 'bad', dashed=True, width=2); f.text(228, 160, '✕', 20, 'bad', True, 'middle')
    f.box(292, 64, 180, 52, '서버 A', sub='캐시를 지움', tone='good'); f.box(292, 142, 180, 52, '서버 C', sub='연결이 끊겨 있었음', tone='bad')
    f.arrow(472, 90, 528, 90, tone='good'); f.arrow(472, 168, 528, 168, tone='bad'); f.box(528, 64, 168, 52, '대여 중·8', tone='good', size=16); f.box(528, 142, 168, 52, '가능·7', tone='bad', size=16)
    f.h = 214
    return f

@figure('cc-31-4_한꺼번에_원본으로')
def f():
    v = re.findall(r'^(.+): 원본을 읽은 수 (\d+)번', app('Stampede'), re.M); assert [n for _, n in v] == ['200', '1', '3', '1']
    f = Figure('캐시가 빈 순간 200명이 봤어요', 238, '저마다 읽으면 원본을 200번 읽고, 서버 안에서 하나만 읽게 하면 한 번, 서버가 셋이면 세 번, Redis 락까지 쓰면 다시 한 번인 막대')
    for i, ((n, c), name) in enumerate(zip(v, ('저마다 읽기', '서버 안에서 하나만', '서버 셋, 저마다 하나', '서버 셋, 모두 합쳐 하나'))):
        y = 64 + i * 42; w = max(int(c) / 200 * 400, 5); tone = 'bad' if int(c) > 10 else 'good'
        f.text(24, y + 20, name, 14, 'plain', True); f.box(212, y, w, 28, '', tone=tone); f.text(222 + w, y + 20, c + '번', 15, tone, True)
    f.h = 234
    return f

@figure('cc-31-5_보여_주는_길과_정하는_길')
def f():
    t = first('StaleButSafe'); assert 'U2의 지도: 7:AVAILABLE' in t and '409 BIKE_UNAVAILABLE, 승인 1건' in t
    f = Figure('지도는 늦어도 되고, 승인은 안 돼요', 214, '지도는 캐시를 읽어 옛값인 빌릴 수 있음을 보여 줄 수 있지만, 대여 버튼은 캐시를 거치지 않고 원본 DB의 조건으로 판정해 이미 나간 자전거를 거절하는 두 길')
    for y, who, via, sub, end, t1, t2 in ((62, '지도', '캐시', '몇 초 늦을 수 있음', '빌릴 수 있어요', 'plan', 'plan'), (136, '대여 버튼', '원본 DB', '조건부 UPDATE', '이미 나갔어요', 'good', 'good')):
        f.box(24, y, 140, 54, who, tone='main', size=16); f.arrow(164, y + 27, 230, y + 27); f.box(230, y, 220, 54, via, sub=sub, tone=t1, size=15); f.arrow(450, y + 27, 516, y + 27); f.box(516, y, 180, 54, end, tone=t2, size=15)
    f.h = 208
    return f
