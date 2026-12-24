"""3부(08~11장)의 그림. 값은 _실습/기록/의 실행 결과에서 옮겼어요."""
from cc_fig import Figure, bar, figure, lane, mark, obj, pairs, race, record, state

import re

def num(name, pattern, i=1):
    """기록에서 숫자 하나를 읽어요."""
    return re.search(pattern, record(name))[i]

# ---- 08장 ----
@figure('cc-08-1_안전한_지도의_틈')
def f():
    return race('한 줄씩은 안전한데, 줄과 줄 사이가 비었어요', slots=4, now=3, desc='두 요청이 ConcurrentHashMap에서 B17이 없다는 답을 차례로 받고 각자 자기 이름을 넣어 둘 다 성공으로 알게 되는 시간표',
        rows=[lane('요청 A', (0, 'containsKey', '없음', 'main', 'r'), (2, 'put(A)', '성공', 'main', 'w')),
              state('지도의 B17', (0, 2, '없음', 'plain'), (2, 3, 'A', 'plain'), (3, 4, 'B (A가 사라짐)', 'bad')),
              lane('요청 B', (1, 'containsKey', '없음', 'main', 'r^'), (3, 'put(B)', '성공', 'bad', 'w^'))])

@figure('cc-08-2_한_줄로_합치기')
def f():
    p = r'두 명 성공 ([\d,]+)번'
    a, b = re.findall(p, record('java/MapSteps'))
    c, d = re.search(r'put ([\d,]+) / merge ([\d,]+)', record('java/MapSteps')).groups()
    return pairs('확인과 변경을 메서드 하나에 맡겨요', ('하려는 일', '코드', '결과'), [
        ('없으면 넣기', 'if (!m.[[containsKey]](b)) m.[[put]](b, me);', f'둘 다 성공\n{a}번', 'bad'),
        ('없으면 넣기', 'm.[[putIfAbsent]](b, me) == null', f'둘 다 성공\n{b}번', 'good'),
        ('1 더하기', 'm.[[put]](s, m.[[get]](s) + 1);', f'{c}', 'bad'),
        ('1 더하기', 'm.[[merge]](s, 1, Integer::sum);', f'{d}', 'good')], '확인하고 넣기를 두 줄로 쓰면 천 번 모두 두 명이 성공하고 putIfAbsent는 0번, 10만 번 더하기는 get과 put이면 모자라고 merge는 정확한 결과')

@figure('cc-08-3_지도_안의_값')
def f():
    lost = num('java/MapSteps', r'넣어 ([\d,]+)개 남음')
    f = Figure('지도가 지키는 것은 "어떤 객체를 가리키나"까지예요', 262, '지도 칸이 ArrayList를 가리키고 두 스레드가 그 목록을 직접 바꾸면 지도가 지켜 주지 못하고, 불변 목록을 새것으로 갈아 끼우면 지켜지는 비교')
    for x, title, tone in ((24, '목록을 직접 고침', 'bad'), (372, '새 목록으로 갈아 끼움', 'good')): f.panel(x, 58, 324, 180, title, tone)
    f.box(40, 100, 116, 44, 'B17', tone='plan'); f.arrow(156, 122, 196, 122); f.box(196, 100, 136, 44, 'ArrayList', tone='bad')
    f.box(196, 180, 62, 38, 'A', tone='main'); f.box(270, 180, 62, 38, 'B', tone='main'); f.arrow(227, 180, 240, 144, tone='bad'); f.arrow(301, 180, 288, 144, tone='bad')
    f.text(40, 176, '20,000개 중', 14, 'rest'); f.text(40, 198, f'{lost}개 남음', 14, 'bad', True)
    f.box(388, 100, 116, 44, 'B17', tone='plan'); f.arrow(504, 116, 548, 116, tone='good'); f.box(548, 92, 132, 34, '새 목록', tone='good', size=14); f.box(548, 134, 132, 34, '옛 목록', tone='rest', size=14, bold=False, dashed=True)
    f.box(388, 180, 292, 38, 'compute가 한 번에 하나씩', tone='good', size=14)
    f.note()
    f.h = 250
    return f

@figure('cc-08-4_계산하는_동안의_기다림')
def f():
    f = Figure('compute 안이 길면 같은 키는 줄을 서요', 200, 'A가 compute 안에서 300밀리초를 쓰는 동안 같은 키를 바꾸려는 B가 기다렸다가 이어서 바꾸는 시간표')
    x0, k = 150, 1.55
    for i, n in enumerate(('A: B17', 'B: B17')): f.text(24, 84 + i * 44, n, 14, 'plain', True)
    bar(f, x0, x0 + 300 * k, 64, 'compute 안에서 300ms', 'main'); bar(f, x0, x0 + 300 * k, 108, '기다림', None); bar(f, x0 + 300 * k, x0 + 340 * k, 108, 'merge', 'good', size=13)
    f.h = 158
    return f

@figure('cc-08-5_한_명만_만지기')
def f():
    f = Figure('지도를 만지는 스레드가 하나면 락이 필요 없어요', 246, '여러 요청이 제한된 줄에 부탁을 넣고 대여소 스레드 하나가 순서대로 꺼내 보통 HashMap을 바꾸는 구조')
    for i, n in enumerate(('요청 A', '요청 B', '요청 C')): f.box(24, 62 + i * 54, 104, 40, n, tone='main'); f.arrow(128, 82 + i * 54, 172, 136)
    f.panel(172, 96, 186, 80, '줄 (100자리)', 'plan')
    for i, n in enumerate('CBA'): f.box(184 + i * 56, 130, 50, 34, n, tone='main', size=14)
    f.arrow(358, 136, 402, 136); f.box(402, 112, 130, 50, '대여소 스레드', tone='good'); f.arrow(532, 136, 576, 136, tone='good'); f.box(576, 112, 120, 50, 'HashMap', tone='shared')
    f.h = 232
    return f

# ---- 09장 ----
@figure('cc-09-1_작업이_가는_곳')
def f():
    f = Figure('줄이 꽉 차야 스레드가 늘어요', 278, '기본 2개, 최대 4개, 줄 2자리인 풀에 작업 8개가 도착하면 1과 2는 기본 스레드, 3과 4는 줄, 5와 6은 늘어난 스레드, 7과 8은 거절되는 그림')
    for i, (who, tone, sub) in enumerate((('기본 스레드 2개', 'main', '바로 시작'), ('줄 2자리', 'plan', '기다림'), ('늘린 스레드 2개', 'good', '줄보다 먼저 시작'), ('자리 없음', 'bad', '거절'))):
        x = 24 + i * 171
        f.panel(x, 58, 159, 150, who, tone); f.text(x + 14, 106, sub, 14, 'rest')
        for j in range(2): f.box(x + 14 + j * 68, 122, 60, 60, f'작업 {i * 2 + j + 1}', tone=tone, size=14)
        if i < 3: f.arrow(x + 159, 152, x + 171, 152)
    f.h = 226
    return f

def queues(): return [int(n) for n in re.findall(r'줄에 선 요청 (\d+)건', record('java/EndlessQueue'))]
def worst(): return [int(n.replace(',', '')) for n in re.findall(r'기다린 시간 ([\d,]+)ms', record('java/EndlessQueue'))]

@figure('cc-09-2_끝없이_길어지는_줄')
def f():
    q, w = queues(), worst()
    f = Figure('들어오는 양이 두 배면 줄은 계속 자라요', 300, '처리량의 두 배로 요청이 올 때 끝없는 줄은 20, 40, 60건으로 자라고 5자리 줄은 5건에서 멈추며 시작까지의 최대 대기는 약 1.2초와 0.1초인 비교')
    for x, title, tone, vals, wait, end in ((24, '끝없는 줄', 'bad', q[0:3], w[0], '거절 0건'), (372, '5자리 줄', 'good', q[3:6], w[1], '거절 ' + num('java/EndlessQueue', r'거절 (5\d|[1-9]\d)건') + '건')):
        f.panel(x, 58, 324, 220, title, tone)
        for i, v in enumerate(vals):
            y = 98 + i * 36
            f.text(x + 16, y + 18, f'{(i + 1) * 0.4:.1f}초', 14, 'rest'); f.box(x + 68, y, max(6, v * 3.1), 26, '', tone=tone); f.text(x + 76 + v * 3.1, y + 18, f'{v}건', 14, tone, True)
        f.text(x + 16, 232, '시작까지 최대', 14, 'rest'); f.text(x + 122, 232, f'{wait / 1000:.1f}초', 16, tone, True)
        f.text(x + 16, 258, end, 14, 'rest')
    f.h = 290
    return f

@figure('cc-09-3_자기_줄을_기다리는_작업')
def f():
    f = Figure('일할 사람이 모두 "그 일이 끝나기"를 기다려요', 262, '스레드 두 개짜리 풀에서 대여 작업 두 개가 요금 계산을 같은 풀에 맡기고 기다리지만 요금 계산은 줄에서 시작하지 못하는 고리')
    f.panel(24, 58, 300, 176, '풀의 스레드 2개', 'bad'); f.panel(420, 58, 276, 176, '같은 풀의 줄', 'plan')
    for i, n in enumerate('AB'):
        y = 98 + i * 64
        f.box(40, y, 268, 48, f'대여 {n}', sub='요금을 기다림', tone='bad'); f.box(436, y, 244, 48, f'요금 계산 {n}', sub='스레드를 기다림', tone='plan')
        f.arrow(308, y + 17, 436, y + 17, tone='bad'); f.arrow(436, y + 33, 308, y + 33, tone='plan')
    f.h = 250
    return f

@figure('cc-09-4_늘려도_빨라지지_않는_때')
def f():
    rows = [[int(v) for v in l.split()] for l in record('java/PoolSize').splitlines()[2:]]
    f = Figure('스레드를 늘리면 1초에 몇 개를 끝내나요?', 290, '스레드 1, 4, 10, 40, 160개일 때 계산만 하는 일은 4개에서, 연결 10개를 쓰는 일은 10개에서 처리량이 멈추고 기다리기만 하는 일은 계속 늘어나는 비교')
    stop = {1: 4, 3: 10}
    for c, (title, tone) in enumerate((('계산만 함', 'bad'), ('20ms 기다림', 'good'), ('기다림, DB 연결 10개', 'bad')), 1):
        x = 24 + (c - 1) * 228
        f.panel(x, 58, 216, 214, title, tone); top = max(r[c] for r in rows)
        for i, r in enumerate(rows):
            y = 96 + i * 34; sat = c in stop and r[0] >= stop[c]
            f.text(x + 46, y + 18, f'{r[0]}개', 14, 'rest', False, 'end'); w = max(4, r[c] / top * 96)
            f.box(x + 54, y, w, 24, '', tone='rest' if sat else 'main'); f.text(x + 60 + w, y + 17, f'{r[c]:,}', 13, 'rest' if sat else 'main', True)
    f.h = 284
    return f

@figure('cc-09-5_가장_좁은_곳에서_거꾸로')
def f():
    f = Figure('가장 좁은 곳에서 거꾸로 한도를 정해요', 232, '손님 요청이 스레드 풀과 DB 연결을 지나는데, DB 연결 10개가 1초에 처리하는 500건이 앞쪽의 줄 길이와 거절 기준을 정하는 그림')
    for i, (n, sub, tone, h) in enumerate((('요청', '1초에 800건', 'bad', 96), ('줄', '50자리', 'plan', 74), ('스레드', '10개', 'main', 52), ('DB 연결', '10개', 'shared', 52))):
        x = 24 + i * 178; f.box(x, 112 - h / 2, 138, h, n, sub=sub, tone=tone)
        if i < 3: f.arrow(x + 138, 112, x + 178, 112)
    f.arrow(648, 172, 120, 172, '20ms짜리 일 → 1초에 500건까지. 넘치면 앞에서 거절', 'good', above=False)
    f.h = 208
    return f

# ---- 10장 ----
@figure('cc-10-1_실패라고_했는데_결제됨')
def f():
    f = Figure('손님은 실패로 알고, 결제는 됐어요', 236, '요청이 0.1초 만에 시간 초과로 실패를 답했지만 작업 스레드는 계속 일해 1초 뒤 결제 장부에 적는 시간표')
    for y, n in ((78, '손님'), (128, '결제 스레드'), (178, '결제 장부')): f.text(24, y + 20, n, 14, 'shared' if y == 178 else 'plain', True)
    bar(f, 130, 200, 78, '0.1초', None, size=13); f.box(204, 78, 150, 30, '"결제 실패"', tone='bad', size=14)
    bar(f, 130, 590, 128, '결제사 응답을 기다림 (1초)', 'main'); f.box(594, 128, 102, 30, '적기', tone='main', size=14)
    f.box(130, 178, 460, 30, '비어 있음', tone='plain', size=14, bold=False); f.box(594, 178, 102, 30, '결제됨', tone='bad', size=14); f.arrow(645, 158, 645, 178, tone='bad')
    f.h = 226
    return f

@figure('cc-10-2_포기하는_방법과_장부')
def f():
    return pairs('0.1초 만에 포기했어요. 1.5초 뒤 장부에는?', ('맡긴 방법', '포기한 코드', '결제가'), [
        ('submit', 'a.[[get]](100, MILLISECONDS)', '됐어요', 'bad'),
        ('submit', 'b.[[cancel(true)]]', '안 됐어요', 'good'),
        ('submit', '[[catch]] (InterruptedException e) { }\n// 신호를 삼킨 작업에 cancel(true)', '됐어요', 'bad'),
        ('CompletableFuture', 'c.[[cancel(true)]]', '됐어요', 'bad'),
        ('CompletableFuture', '[[orTimeout]](100, MILLISECONDS)', '됐어요', 'bad')], 'Future의 cancel(true)와 인터럽트를 지키는 작업만 결제가 멈추고, get 시간 초과와 CompletableFuture의 취소와 orTimeout은 결제가 된 결과', widths=(170, 336, 118))

@figure('cc-10-3_이어진_일은_누가')
def f():
    return pairs('다음 일을 실행한 스레드', ('붙인 때', '코드', '실행한 스레드'), [
        ('끝나기 전', 'order.[[thenApply]](다음)', '주문 풀', 'rest'),
        ('끝난 뒤', 'order.[[thenApply]](다음)', 'main', 'bad', dict(miss='붙인 스레드가 직접 해요')),
        ('언제든', 'order.[[thenApplyAsync]](다음)', '공용 풀', 'bad'),
        ('언제든', 'order.thenApplyAsync(다음, [[알림풀]])', '알림 풀', 'good')], 'thenApply는 붙인 때에 따라 실행 스레드가 달라지고, Async에 실행기를 주면 늘 그 풀에서 실행되는 결과')

@figure('cc-10-4_실패를_언제_아나')
def f():
    f = Figure('자전거 조회가 0.05초에 실패했어요', 330, 'allOf는 가장 느린 요금 조회가 끝나는 0.4초에야 실패를 알고, 끝난 순서대로 꺼내면 0.05초에 알아서 나머지를 취소하는 시간표')
    x0, k = 130, 1.32
    for top, title, tone, cut in ((62, 'allOf().join()', 'bad', None), (190, '끝난 순서대로 꺼내기', 'good', 50)):
        f.text(24, top + 14, title, 14, tone, True)
        for i, (n, ms, bad) in enumerate((('회원', 100, 0), ('자전거', 50, 1), ('요금', 400, 0))):
            y = top + 24 + i * 28; f.text(24, y + 17, n, 14)
            if cut and not bad: bar(f, x0, x0 + cut * k, y, '', 'main', h=23); f.text(x0 + cut * k + 8, y + 17, '취소', 13, 'rest')
            else: bar(f, x0, x0 + ms * k, y, '', 'bad' if bad else 'main', h=23)
        at = x0 + (cut or 400) * k
        f.line(at, top + 20, at, top + 108, tone, dashed=True); f.text(at + (52 if cut else -8), top + (18 if cut else 46), '여기서 알아요', 13, tone, True, 'start' if cut else 'end')
    f.h = 312
    return f

@figure('cc-10-5_시간_예산')
def f():
    f = Figure('손님은 1초를 기다려요', 232, '호출마다 1초씩 허용하면 0.7초짜리 셋이 2.1초가 되고, 전체 예산 1초를 나눠 쓰면 두 번째에서 멈추는 시간표')
    x0, k = 150, 0.25
    f.text(24, 92, '호출마다 1초', 14, 'bad', True); f.text(24, 152, '모두 합쳐 1초', 14, 'good', True)
    for i in range(3): bar(f, x0 + i * 700 * k + 1, x0 + (i + 1) * 700 * k - 1, 72, ('회원', '자전거', '요금')[i], 'main')
    bar(f, x0 + 1, x0 + 700 * k - 1, 132, '회원', 'main'); bar(f, x0 + 700 * k + 1, x0 + 1000 * k - 1, 132, '자전거', 'main', size=13); f.text(x0 + 1000 * k + 10, 152, '여기서 그만, "잠시 뒤 다시"', 14, 'good', True)
    f.line(x0 + 1000 * k, 58, x0 + 1000 * k, 178, 'bad', dashed=True); f.text(x0 + 1000 * k, 194, '1초', 13, 'bad', True, 'middle'); f.text(x0 + 2100 * k - 4, 122, '2.1초', 14, 'bad', True, 'end')
    f.h = 208
    return f

@figure('cc-10-6_떼지_않은_이름표')
def f():
    f = Figure('스레드는 돌려 써요. 이름표도 함께요', 214, '스레드가 회원 A의 요청을 처리하고 이름표를 떼지 않아 다음에 온 로그인하지 않은 요청이 회원 A로 처리되는 그림')
    f.text(24, 88, '요청', 14, 'plain', True); f.text(24, 142, '스레드 1', 14, 'plain', True)
    f.box(120, 66, 170, 36, '회원 A', tone='main'); f.box(420, 66, 200, 36, '로그인 안 한 손님', tone='main')
    f.box(120, 122, 170, 36, '이름표: A', tone='plan'); f.box(420, 122, 200, 36, '이름표: A', tone='bad'); f.arrow(290, 140, 420, 140, '떼지 않음', 'bad')
    f.arrow(205, 102, 205, 122); f.arrow(520, 102, 520, 122)
    f.h = 178
    return f

# ---- 11장 ----
@figure('cc-11-1_문은_그대로_열_개')
def f():
    ok, no = num('java/ManyVirtual', r'1,000개: \{.*조회함=(\d+)'), num('java/ManyVirtual', r'1,000개: \{연결을 못 얻음=(\d+)')
    f = Figure('스레드는 1,000개로 늘었는데 문은 10개예요', 226, '가상 스레드 천 개가 DB 연결 열 개를 두고 줄을 서서 300밀리초 안에 일부만 조회하고 나머지는 연결을 얻지 못하는 그림')
    f.panel(24, 58, 260, 150, '가상 스레드 1,000개', 'main')
    for i in range(48): f.box(40 + i % 12 * 19.5, 98 + i // 12 * 24, 14, 16, '', tone='main')
    f.arrow(284, 134, 336, 134); f.panel(336, 58, 130, 150, 'DB 연결 10개', 'shared')
    for i in range(10): f.box(352 + i % 2 * 52, 98 + i // 2 * 20, 46, 15, '', tone='shared')
    f.arrow(466, 108, 520, 108, tone='good'); f.arrow(466, 168, 520, 168, tone='bad')
    f.box(520, 82, 176, 48, f'조회 {ok}건', tone='good'); f.box(520, 144, 176, 48, f'실패 {no}건', sub='0.3초를 기다려도 못 얻음', tone='bad')
    f.h = 224
    return f

@figure('cc-11-2_내려놓고_기다리기')
def f():
    f = Figure('기다리는 동안 진짜 스레드를 내려놔요', 262, '가상 스레드가 기다릴 때 운반 스레드에서 내려와 다른 가상 스레드가 올라타고, 기다림이 끝나면 다시 올라타는 시간표')
    x0 = 150
    for i, (n, t) in enumerate((('가상 1', 'plain'), ('가상 2', 'plain'), ('운반 스레드', 'shared'))): f.text(24, 88 + i * 48, n, 14, t, True)
    bar(f, x0, x0 + 90, 68, '일', 'main'); bar(f, x0 + 94, x0 + 360, 68, '기다림', None); bar(f, x0 + 364, x0 + 454, 68, '일', 'main')
    bar(f, x0, x0 + 90, 116, '', None); bar(f, x0 + 94, x0 + 184, 116, '일', 'good'); bar(f, x0 + 188, x0 + 546, 116, '기다림', None)
    bar(f, x0, x0 + 90, 164, '1', 'main'); bar(f, x0 + 94, x0 + 184, 164, '2', 'good'); f.box(x0 + 188, 164, 172, 30, '다른 일을 태움', tone='rest', size=14, bold=False); bar(f, x0 + 364, x0 + 454, 164, '1', 'main'); f.box(x0 + 458, 164, 88, 30, '', tone='rest')
    f.h = 212
    return f

@figure('cc-11-3_경쟁은_그대로')
def f():
    plain, locked = re.search(r'그냥 ([\d,]+), 락 ([\d,]+)', record('java/ManyVirtual')).groups()
    kt = re.search(r'그냥 더하기 ([\d,]+) / Mutex ([\d,]+)', record('app/kotlin-Counting'))
    return pairs('가볍게 만들었을 뿐, 끼어듦은 그대로예요', ('실행 단위', '코드', '결과'), [
        ('가상 스레드\n1만 개', 'int seen = plain; Thread.[[sleep]](1);\nplain = seen + 1;', f'{plain}\n(10,000이어야 해요)', 'bad'),
        ('가상 스레드\n1만 개', 'LOCK.[[lock]](); try { locked++; } …', locked, 'good'),
        ('코루틴 100개\n1,000번씩', '[[plain++]]', f'{kt[1]}\n(100,000이어야 해요)', 'bad'),
        ('코루틴 100개\n1,000번씩', 'mutex.[[withLock]] { guarded++ }', kt[2], 'good')], '가상 스레드와 코루틴도 보호하지 않으면 증가가 사라지고 락과 Mutex를 쓰면 정확한 결과', widths=(120, 336, 168))

@figure('cc-11-4_붙잡힌_운반_스레드')
def f():
    a, b = re.search(r'안 ([\d.]+)초, ReentrantLock 안 ([\d.]+)초', record('java/Pinned-21')).groups()
    c, d = re.search(r'안 ([\d.]+)초, ReentrantLock 안 ([\d.]+)초', record('java/Pinned-25')).groups()
    f = Figure('0.1초 쉬는 가상 스레드 40개, 코어 4개', 236, '자바 21에서 synchronized 안에서 쉬면 1초가 걸리고 ReentrantLock은 0.1초, 자바 25에서는 둘 다 0.1초인 비교')
    for i, (v, s, l) in enumerate((('Java 21', a, b), ('Java 25', c, d))):
        y = 62 + i * 82; f.text(24, y + 40, v, 15, 'plain', True)
        for j, (n, x) in enumerate((('synchronized 안', s), ('ReentrantLock 안', l))):
            yy = y + j * 34; t = 'bad' if float(x) > 0.5 else 'good'
            f.text(110, yy + 19, n, 14); w = float(x) * 330; f.box(240, yy, w, 26, '', tone=t); f.text(250 + w, yy + 19, f'{x}초', 14, t, True)
    f.h = 222
    return f

@figure('cc-11-5_멈추는_곳이_틈')
def f():
    return race('한 번에 하나씩 돌아도, 멈추는 곳에서 끼어들어요', slots=4, now=3, desc='한 번에 하나만 실행되는 코루틴 A와 B가 delay에서 멈추는 사이 서로 끼어들어 같은 0을 읽고 1을 쓰는 시간표', times=['', '', '', ''],
        rows=[lane('코루틴 A', (0, '읽고 delay', '0', 'main', 'r'), (2, '이어서 쓰기', '1', 'main', 'w')),
              state('stock', (0, 2, '0', 'plain'), (2, 3, '1', 'plain'), (3, 4, '1 (2여야 해요)', 'bad')),
              lane('코루틴 B', (1, '읽고 delay', '0', 'main', 'r^'), (3, '이어서 쓰기', '1', 'bad', 'w^'))])

@figure('cc-11-6_취소는_부탁')
def f():
    t = re.findall(r'(\d\.\d)초', record('app/kotlin-Stopping'))
    return pairs('취소를 부탁한 뒤 끝나기까지', ('반복문 안', '코드', '끝나기까지'), [
        ('계산만 함', 'repeat(10) { [[spin(100)]] }', f'{t[0]}초', 'bad'),
        ('스스로 확인', 'repeat(10) { [[ensureActive()]]; spin(100) }', '0.1초 안', 'good'),
        ('멈추는 함수', 'repeat(10) { [[delay(100)]] }', '0.1초 안', 'good'),
        ('신호를 삼킴', 'try { delay(100) }\n[[catch (e: Exception)]] { spin(100) }', f'{t[3]}초', 'bad')], '계산만 하거나 취소 예외를 삼키는 코루틴은 끝까지 돌고, ensureActive나 delay가 있으면 바로 끝나는 결과', widths=(140, 350, 134))

@figure('cc-11-7_함께_끝나는_가족')
def f():
    f = Figure('하나가 실패하면 형제도 멈춰요', 236, 'coroutineScope 안의 회원, 자전거, 요금 조회 중 자전거가 실패하면 부모에게 알려지고 부모가 나머지를 취소하는 나무 그림')
    f.box(270, 62, 180, 46, 'coroutineScope', tone='plan')
    for i, (n, sub, t) in enumerate((('자전거', '0.05초에 실패', 'bad'), ('회원', '취소', 'rest'), ('요금', '취소', 'rest'))):
        x = 60 + i * 220; f.box(x, 158, 160, 52, n, sub=sub, tone=t)
        if i == 0: f.arrow(x + 80, 158, 300, 108, tone='bad')
        else: f.arrow(360 + (i - 1) * 60, 108, x + 80, 158, tone='rest', dashed=True)
    f.text(130, 128, '실패를 알림', 14, 'bad', True); f.text(586, 128, '멈춰 달라고 전함', 14, 'rest', True)
    f.h = 226
    return f
