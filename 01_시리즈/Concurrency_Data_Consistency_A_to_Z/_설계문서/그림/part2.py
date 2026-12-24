"""2부(04~07장)의 그림. 값은 _실습/기록/의 실행 결과에서 옮겼어요."""
from cc_fig import Figure, bar, figure, lane, mark, obj, pairs, race, record, state

import re

def stress(test, result):
    """jcstress 기록에서 (그 결과가 나온 횟수, 모두 몇 번)을 읽어요."""
    part = re.search(rf'^{re.escape(test)}: 모두 ([\d,]+)번\n((?:   .*\n?)*)', record('app/jcstress'), re.M)
    hit = re.search(rf'^   {re.escape(result)}\s+([\d,]+)번', part[2], re.M)
    return (int(hit[1].replace(',', '')) if hit else 0), int(part[1].replace(',', ''))
def times(test, result): return f'{stress(test, result)[0]:,}번'
def total(test):
    n = stress(test, '-')[1]
    return f'{n // 10**8}억 {n % 10**8 // 10**7}천만 번 중' if n % 10**8 >= 10**7 else f'{n // 10**8}억 번 중'

# ---- 04장 ----
@figure('cc-04-1_깃발과_값')
def f():
    f = Figure('깃발을 봤다고 값까지 보이는 것은 아니에요', 292, '가격을 쓰고 깃발을 올린 스레드와 깃발을 본 다음 가격을 읽는 스레드. 보통 변수는 옛 값 0이 보일 수 있고 volatile 깃발은 7이 보장되는 비교')
    for x, title, tone, seen, edge in ((24, '보통 변수', 'bad', '가격: 0 또는 7', False), (372, 'volatile 깃발', 'good', '가격: 7', True)):
        f.panel(x, 58, 324, 210, title, tone)
        f.text(x + 16, 108, '쓰는 쪽', 14, 'rest', True); f.text(x + 182, 108, '읽는 쪽', 14, 'rest', True)
        f.box(x + 16, 118, 126, 38, '가격 = 7', tone='main'); f.box(x + 16, 180, 126, 38, '깃발 올림', tone='main')
        f.box(x + 182, 180, 126, 38, '깃발 봤음', tone='main'); f.box(x + 182, 222, 126, 36, seen, tone=tone)
        f.arrow(x + 79, 156, x + 79, 180)
        if edge: f.arrow(x + 142, 199, x + 182, 199, tone='good')
        else: f.text(x + 162, 205, '?', 18, 'bad', True, 'middle')
    return f

@figure('cc-04-2_끝나지_않는_반복')
def f():
    return pairs('main이 "그만"이라고 썼는데 반복문이 멈추지 않아요', ('변수', '반복문', '3초 뒤'), [
        ('보통 변수', 'while (![[plainStop]]) n++;', '계속 돌아요', 'bad', dict(miss='한 번만 읽고 다시 안 읽어도 돼요')),
        ('volatile', 'while (![[volatileStop]]) n++;', '멈췄어요', 'good')], '보통 변수로 만든 멈춤 깃발은 3초가 지나도 반복문을 끝내지 못하고 volatile은 끝낸 결과')

@figure('cc-04-3_둘_다_못_봤어요')
def f():
    return pairs('각자 이름을 쓰고 상대를 확인했어요', ('변수', '왼쪽 스레드 / 오른쪽 스레드', '둘 다 0을 읽음'), [
        ('보통 변수', 'a = 1;  r1 = [[b]];\nb = 1;  r2 = [[a]];', times('Dekker.Plain', '0, 0') + '\n' + total('Dekker.Plain'), 'bad'),
        ('volatile', 'volatile int a, b;\n(코드는 같아요)', times('Dekker.Volatile', '0, 0') + '\n' + total('Dekker.Volatile'), 'good')], '두 스레드가 자기 변수에 1을 쓰고 상대 변수를 읽을 때 보통 변수는 둘 다 0을 읽는 일이 약 5천만 번, volatile은 0번')

@figure('cc-04-4_앞뒤를_잇는_길')
def f():
    f = Figure('스레드 사이에 앞뒤를 만드는 네 가지 길', 296, '락 풀기와 다음 락 걸기, volatile 쓰기와 읽기, 스레드 시작, 스레드 종료 확인이 앞의 일을 뒤의 일에 보이게 하는 그림')
    for i, (a, b) in enumerate((('락을 풀기', '같은 락을 걸기'), ('volatile에 쓰기', '그 값을 읽기'), ('t.start()', 't의 첫 줄'), ('t의 마지막 줄', 't.join() 다음 줄'))):
        x, y = 24 + (i % 2) * 348, 62 + (i // 2) * 112
        f.panel(x, y, 324, 98)
        f.box(x + 14, y + 14, 126, 30, '앞서 한 일 전부', tone='main', size=14); f.box(x + 184, y + 54, 126, 30, '모두 보여요', tone='good', size=14)
        f.box(x + 14, y + 54, 126, 30, a, tone='plan', size=14); f.box(x + 184, y + 14, 126, 30, b, tone='plan', size=14)
        f.arrow(x + 140, y + 66, x + 184, y + 34, tone='plan')
    return f

@figure('cc-04-5_깃발을_언제_올리나')
def f():
    return pairs('깃발을 봤는데 옛 가격이 나온 횟수', ('깃발', '쓰는 쪽의 코드', '옛 가격을 봄'), [
        ('보통 변수', 'price = 7; [[ready = 1]];', times('Publish.Plain', '1, 0'), 'bad'),
        ('volatile, 먼저 올림', '[[ready = 1]]; price = 7;', times('Publish.FlagFirst', '1, 0'), 'bad'),
        ('volatile, 나중에', 'price = 7; [[ready = 1]];', times('Publish.VolatileFlag', '1, 0'), 'good')], '보통 깃발은 만 오천 번, volatile 깃발을 값보다 먼저 올리면 63만 번 옛 가격이 보이고, 값을 쓴 뒤 올리면 0번인 관측', widths=(160, 312, 142))

@figure('cc-04-6_덜_만들어진_객체')
def f():
    f = Figure('다 만들기 전에 건네진 객체가 보였어요', 262, '쓰는 쪽은 네 칸이 모두 1인 객체를 만들었는데 읽는 쪽이 한 칸이 0인 객체를 본 관측과, final로 바꾸면 0번인 결과')
    obj(f, 24, 62, 150, 'new Price(1)', ['a, b, c, d', '모두 1'], 'main')
    f.arrow(174, 104, 226, 104); obj(f, 226, 62, 214, '보통 필드를 읽은 쪽', ['합계 4 (정상)', ('합계 3: ' + times('HandOver.PlainFields', '3'), 'bad')], 'bad')
    obj(f, 226, 166, 214, 'final 필드를 읽은 쪽', ['합계 4만 보여요'], 'good')
    f.line(99, 146, 99, 200, 'rest'); f.arrow(99, 200, 226, 200)
    f.box(468, 70, 228, 70, '한 칸이 아직 0', sub='만드는 중인 객체를 봤어요', tone='bad'); f.box(468, 170, 228, 62, f'{total("HandOver.FinalFields")} 0번', sub='생성자가 끝난 값만 보여요', tone='good')
    return f

# ---- 05장 ----
@figure('cc-05-1_최신_값을_봤는데도')
def f():
    return race('둘 다 최신 값을 읽었는데 하나가 사라져요', slots=4, now=3, desc='두 스레드가 volatile 값 5를 읽고 각각 6을 써서 증가 하나가 사라지는 시간표',
        rows=[lane('스레드 A', (0, '읽기', '5', 'main', 'r'), (2, '쓰기', '5 + 1', 'main', 'w')),
              state('volatile', (0, 2, '5', 'plain'), (2, 3, '6', 'plain'), (3, 4, '6 (7이어야 해요)', 'bad')),
              lane('스레드 B', (1, '읽기', '5', 'main', 'r^'), (3, '쓰기', '5 + 1', 'bad', 'w^'))])

@figure('cc-05-2_세_가지_더하기')
def f():
    seen = [int(x.replace(',', '')) for x in re.findall(r'volatile\+\+ +([\d,]+)', record('java/VolatileCount'))]
    return pairs('두 스레드가 10만 번씩 1을 더했어요', ('방법', '코드', '20만이어야 해요'), [
        ('volatile 증가', '[[visible++]];', f'{min(seen) // 10000}만~{max(seen) // 10000 + 1}만', 'bad', dict(miss='읽기, 더하기, 쓰기가 따로예요')),
        ('원자적 증가', 'atomic.[[incrementAndGet]]();', '200,000', 'good'),
        ('직접 만든 CAS', 'if (looped.[[compareAndSet]](seen, next))\n    return;   // 아니면 다시', '200,000', 'good')], 'volatile 증가는 매번 모자라고 원자적 증가와 CAS 반복은 정확히 20만인 결과')

@figure('cc-05-3_지면_다시_읽기')
def f():
    return race('졌다는 것을 알면 다시 할 수 있어요', slots=5, desc='A가 5를 읽은 사이 B가 6으로 바꿔 A의 CAS가 실패하고, A가 6을 다시 읽어 7로 바꾸는 시간표',
        rows=[lane('스레드 A', (0, '읽기', '5', 'main', 'r'), (2, 'CAS 5→6', '지금은 6: 실패', 'bad', 'r'), (3, '다시 읽기', '6', 'main', 'r'), (4, 'CAS 6→7', '성공', 'good', 'w')),
              state('atomic', (0, 1, '5', 'plain'), (1, 4, '6', 'plain'), (4, 5, '7', 'good')),
              lane('스레드 B', (1, 'CAS 5→6', '성공', 'good', 'w^'))])

@figure('cc-05-4_같은_내용_다른_객체')
def f():
    f = Figure('CAS는 내용이 아니라 "같은 객체인가"를 봐요', 208, '참조가 가리키는 객체와 내용이 같아도 새로 만든 객체로 비교하면 거절되고 읽어 둔 그 객체로 비교하면 성공하는 그림')
    f.text(24, 76, '지금 들어 있는 것', 14, 'shared', True); obj(f, 24, 88, 180, 'Bike 객체', ['가능 · 7'], 'shared')
    f.box(300, 62, 180, 48, '아까 읽은 그 객체', tone='main'); f.box(300, 126, 180, 48, '새로 만든 객체', sub='가능 · 7', tone='rest')
    f.arrow(300, 86, 204, 108, tone='good'); f.arrow(300, 150, 204, 136, tone='bad', dashed=True)
    f.box(520, 62, 176, 48, '성공', tone='good'); f.box(520, 126, 176, 48, '거절', sub='내용이 같아도 달라요', tone='bad')
    f.arrow(480, 86, 520, 86, tone='good'); f.arrow(480, 150, 520, 150, tone='bad')
    return f

@figure('cc-05-5_나눠_세는_카운터')
def f():
    f = Figure('LongAdder는 여러 칸에 나눠 세고, 물어볼 때 더해요', 232, '네 스레드가 각자의 칸에 더하고 sum이 칸을 차례로 읽어 더하는 동안 다른 칸이 바뀌는 그림')
    for i, v in enumerate((3, 2, 4, 1)):
        x = 24 + i * 120
        f.box(x, 62, 108, 34, f'스레드 {"ABCD"[i]}', tone='main', size=14); f.arrow(x + 54, 96, x + 54, 126, tone='main'); f.box(x, 128, 108, 40, str(v), tone='shared')
    f.text(24, 196, 'sum()이 왼쪽부터 읽는 동안에도 칸은 바뀌어요', 14, 'bad', True)
    f.box(530, 128, 166, 40, 'sum() = 10?', tone='bad'); f.arrow(492, 148, 530, 148, tone='bad')
    return f

def speeds():
    return [tuple(int(v) for v in re.findall(r'\s(\d+)[,개 ]', l.replace('스레드 ', ' ')))[:4] for l in record('java/Counters').splitlines()]

@figure('cc-05-6_몰릴_때의_속도')
def f():
    f = Figure('1초에 몇 번 더했나요? (백만 번)', 322, '스레드 1개, 2개, 4개일 때 AtomicLong, LongAdder, synchronized의 초당 증가 횟수를 길이로 비교한 막대')
    rows = speeds(); top = max(max(r[1:]) for r in rows); y = 62
    for n, a, b, c in rows:
        f.text(24, y + 40, f'스레드 {n}개', 14, 'plain', True)
        for k, (name, v, tone) in enumerate((('AtomicLong', a, 'main'), ('LongAdder', b, 'good'), ('synchronized', c, 'rest'))):
            yy = y + k * 25
            f.text(118, yy + 15, name, 13, 'rest'); w = max(3, v / top * 400)
            f.box(220, yy, w, 19, '', tone=tone); f.text(228 + w, yy + 15, str(v), 14, tone, True)
        y += 84
    return f

# ---- 06장 ----
@figure('cc-06-1_자물쇠가_둘')
def f():
    f = Figure('메서드가 아니라 객체에 자물쇠가 있어요', 300, '서비스 객체 두 개가 각자의 자물쇠를 잠그면 두 요청이 함께 들어가고, 자전거 객체의 자물쇠를 함께 쓰면 한 명은 기다리는 비교')
    for x, title, tone in ((24, '서비스를 잠그면', 'bad'), (372, '자전거를 잠그면', 'good')): f.panel(x, 58, 324, 218, title, tone)
    for i, n in enumerate('AB'):
        x = 40 + i * 154
        f.box(x, 98, 138, 34, f'요청 {n}', tone='main', size=14); f.arrow(x + 69, 132, x + 69, 152, tone='main')
        f.box(x, 154, 138, 40, f'서비스 {i + 1}의 자물쇠', tone='plan', size=14); f.arrow(x + 69, 194, x + 69 + (30 if i == 0 else -30), 222, tone='bad')
        x += 348
        f.box(x, 98, 138, 34, f'요청 {n}', tone='main', size=14); f.arrow(x + 69, 132, x + 69 + (30 if i == 0 else -30), 170, tone='good' if i == 0 else 'rest', dashed=i == 1)
    f.box(84, 224, 204, 38, '자전거: 둘 다 들어옴', tone='bad', size=14)
    f.box(432, 172, 204, 40, '자전거의 자물쇠', tone='plan', size=14); f.box(432, 224, 204, 38, 'A 먼저, B는 기다림', tone='good', size=14)
    return f

@figure('cc-06-2_무엇을_잠갔나')
def f():
    return pairs('같은 자전거를 두 요청이 다퉜어요', ('서비스 객체', '잠그는 코드', '성공한 사람'), [
        ('하나', '[[synchronized]] boolean take(Bike b)', '1명', 'good'),
        ('둘', '[[synchronized]] boolean take(Bike b)', '2명', 'bad', dict(miss='서비스마다 자물쇠가 따로예요')),
        ('둘', 'synchronized ([[bike]]) { … }', '1명', 'good'),
        ('둘', '[[static]] synchronized boolean take(…)', '1명', 'good'),
        ('섞어 씀', 'this를 잠근 코드 + 자전거를 잠근 코드', '2명', 'bad')], '서비스 객체의 수와 잠그는 대상에 따라 성공자가 한 명 또는 두 명인 결과')

@figure('cc-06-3_기다렸다가_새로_읽기')
def f():
    return race('B는 기다렸다가, 바뀐 값을 읽어요', slots=4, desc='A가 락을 쥐고 읽고 쓰는 동안 B는 기다리고, A가 락을 푼 뒤 B가 사용 불가를 읽어 거절되는 시간표', times=['', '', '', ''],
        rows=[lane('요청 A', (0, '락 걸고 읽기', '"사용 가능"', 'main', 'r'), (1, '쓰고 락 풀기', '성공', 'good', 'w')),
              state('자전거 B17', (0, 1, '사용 가능', 'plain'), (1, 4, '사용 불가', 'rest')),
              lane('요청 B', (0, '락을 기다림', '', None, '', 2), (2, '락 걸고 읽기', '"사용 불가"', 'main', 'r^'), (3, '락 풀기', '거절', 'rest', ''))])

@figure('cc-06-4_자물쇠의_크기')
def f():
    f = Figure('자물쇠 하나로 다 잠그면 남의 자전거도 기다려요', 312, '자전거 네 대를 자물쇠 하나로 잠그면 100밀리초 일이 줄을 서서 400밀리초, 자전거마다 잠그면 100밀리초에 끝나는 시간표')
    x0, k = 160, 1.25
    for top, title, tone, one in ((62, '자물쇠 하나: 약 400ms', 'bad', True), (190, '자전거마다: 약 100ms', 'good', False)):
        f.text(24, top + 14, title, 14, tone, True)
        for i in range(4):
            y = top + 24 + i * 23; s = i * 100 if one else 0
            f.text(24, y + 15, f'자전거 B1{7 + i}' if i < 3 else '자전거 B20', 13, 'rest')
            if s: bar(f, x0, x0 + s * k, y, '', None, h=19)
            bar(f, x0 + s * k, x0 + (s + 100) * k, y, '', 'main', h=19)
    f.note()
    f.h = 312
    return f

@figure('cc-06-5_락을_다루는_책임')
def f():
    return pairs('ReentrantLock이 더 해 주는 일과 우리가 할 일', ('상황', '코드', '결과'), [
        ('락이 안 풀림', 'lock.[[tryLock]](200, MILLISECONDS)', '200ms 뒤 포기', 'good'),
        ('기다리다 중단', 'lock.[[lockInterruptibly]]();', '바로 그만둠', 'good'),
        ('기다리다 중단', '[[synchronized]] (monitor) { … }', '계속 기다림', 'bad'),
        ('예외가 남', 'lock.lock(); … throw … ;\nlock.unlock();', '영원히 잠김', 'bad', dict(miss='finally가 없어요'))], '시간 한도와 인터럽트는 ReentrantLock으로 다룰 수 있고 finally 없이 예외가 나면 락이 풀리지 않는 결과')

# ---- 07장 ----
@figure('cc-07-1_서로_기다리는_고리')
def f():
    f = Figure('서로가 쥔 것을 기다리면 고리가 생겨요', 270, '요청 A는 B17을 쥐고 B18을 기다리고 요청 B는 B18을 쥐고 B17을 기다려 고리가 된 대기 그래프')
    f.box(60, 78, 170, 54, '요청 A', tone='main'); f.box(490, 178, 170, 54, '요청 B', tone='main')
    f.box(490, 78, 170, 54, '자전거 B18', tone='shared'); f.box(60, 178, 170, 54, '자전거 B17', tone='shared')
    f.arrow(230, 105, 490, 105, '기다려요', 'bad', True); f.arrow(490, 205, 230, 205, '기다려요', 'bad', True)
    f.arrow(145, 178, 145, 132, 'A가 쥠', 'rest'); f.arrow(575, 132, 575, 178, 'B가 쥠', 'rest')
    return f

@figure('cc-07-2_깨어난_뒤_다시_보기')
def f():
    return race('한 대가 왔는데 둘이 깨어났어요', slots=4, now=3, times=['', '반납', 'A 먼저', 'B 다음'], desc='자전거를 기다리던 A와 B가 반납 하나에 함께 깨어나, 다시 확인하지 않은 B가 자전거를 마이너스 1대로 만드는 시간표',
        rows=[lane('요청 A', (0, '기다림', '', None, '', 2), (2, '가져감', '', 'good', 'w')),
              state('남은 자전거', (0, 1, '0대', 'plain'), (1, 2, '1대', 'good'), (2, 3, '0대', 'plain'), (3, 4, '-1대', 'bad')),
              lane('요청 B', (0, '기다림', '', None, '', 3), (3, '가져감', '확인 안 함', 'bad', 'w^'))])

@figure('cc-07-3_같은_순서로_잠그기')
def f():
    return race('모두 B17부터 잠그면 고리가 생기지 않아요', slots=5, times=[''] * 5, desc='두 요청이 모두 B17부터 잠가서 B는 첫 락에서 기다리고, A가 둘 다 풀면 B가 이어서 끝나는 시간표',
        rows=[lane('요청 A', (0, 'B17 잠금', '', 'main', ''), (1, 'B18 잠금', '', 'main', ''), (2, '둘 다 풀기', '완료', 'good', '')),
              lane('요청 B', (0, 'B17을 기다림', '아무것도 안 쥠', None, '', 3), (3, 'B17 잠금', '', 'main', ''), (4, 'B18 잠금', '완료', 'good', ''))])

@figure('cc-07-4_양보만_하는_둘')
def f():
    f = Figure('둘 다 똑같이 양보하면 끝나지 않아요', 262, '두 요청이 같은 박자로 시도하고 쉬면 계속 부딪히고, 쉬는 길이를 무작위로 하면 한쪽이 먼저 끝나는 시간표')
    for top, title, tone, rows in ((58, '똑같이 1박자 쉼', 'bad', ('X-X-X-', 'X-X-X-')), (158, '무작위로 쉼', 'good', ('X--O  ', 'X-O   '))):
        f.text(24, top + 14, title, 14, tone, True)
        for i, r in enumerate(rows):
            y = top + 22 + i * 32
            f.text(24, y + 19, f'요청 {"AB"[i]}', 14)
            for j, c in enumerate(r):
                x = 160 + j * 88
                if c == 'X': f.box(x, y, 82, 27, '부딪힘', tone='bad', size=13)
                elif c == 'O': f.box(x, y, 82, 27, '완료', tone='good', size=13)
                elif c == '-': f.box(x, y, 82, 27, '쉼', tone='rest', size=13, bold=False)
    return f

@figure('cc-07-5_세마포어_래치_배리어')
def f():
    f = Figure('셋은 세는 것이 달라요', 262, '세마포어는 안에 있는 수, 래치는 남은 일의 수, 배리어는 도착한 사람 수를 세는 그림')
    for i, (n, what, inner) in enumerate((('세마포어', '안에 있는 수', 'sem'), ('래치', '남은 일의 수', 'latch'), ('배리어', '도착한 사람 수', 'bar'))):
        x = 24 + i * 228
        f.panel(x, 58, 216, 180, n, 'plan'); f.text(x + 14, 106, what, 14, 'rest')
        if inner == 'sem':
            f.box(x + 14, 118, 116, 104, '', tone='good')
            for k in range(3): f.box(x + 26, 126 + k * 31, 92, 26, '작업', tone='main', size=13)
            for k in range(2): f.box(x + 142, 134 + k * 36, 60, 26, '대기', tone='rest', size=13)
        elif inner == 'latch':
            for k, t in enumerate(('2', '1', '0')): f.box(x + 14 + k * 66, 124, 54, 44, t, tone='good' if t == '0' else 'plain')
            f.arrow(x + 68, 146, x + 80, 146); f.arrow(x + 134, 146, x + 146, 146); f.box(x + 14, 184, 186, 34, '0이면 모두 출발', tone='good', size=14)
        else:
            f.box(x + 14, 124, 88, 44, 'A 도착', tone='main', size=14); f.box(x + 112, 124, 88, 44, 'B 도착', tone='main', size=14); f.box(x + 14, 184, 186, 34, '다 모이면 출발, 다시 씀', tone='good', size=14)
    return f
