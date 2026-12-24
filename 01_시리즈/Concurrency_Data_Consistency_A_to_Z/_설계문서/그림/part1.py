"""1부(00~03장)의 그림. 값은 _실습/기록/java/의 실행 결과와 본문 표에서 옮겼어요."""
from cc_fig import Figure, bar, figure, history, lane, mark, obj, pairs, race, state, table

@figure('cc-00-1_두_명이_성공한_순간')
def f():
    return race('한 대를 두 명이 가져간 순간', slots=4, now=3, desc='요청 A와 B가 차례로 사용 가능을 읽은 뒤, 둘 다 사용 불가로 쓰고 성공한 시간표',
        rows=[lane('요청 A', (0, '읽기', '"사용 가능"', 'main', 'r'), (2, '쓰고 성공', '아까 읽은 값으로', 'good', 'w')),
              state('자전거 B17', (0, 2, '사용 가능', 'plain'), (2, 4, '사용 불가', 'rest')),
              lane('요청 B', (1, '읽기', '"사용 가능"', 'main', 'r^'), (3, '쓰고 성공', '아까 읽은 값으로', 'bad', 'w^')),
              state('성공한 사람', (0, 2, '0명', 'plain'), (2, 3, '1명', 'plain'), (3, 4, '2명', 'bad'))])

@figure('cc-00-2_성공_두_번의_두_얼굴')
def f():
    f = Figure('"성공"이 두 번 보여도 뜻은 둘이에요', 352, '같은 승인 R1을 두 번 본 경우와 서로 다른 승인 R1, R2가 생긴 경우를 나란히 비교한 그림')
    for x, title, tone in ((24, '✓ 같은 승인을 두 번 봤어요', 'good'), (372, '✕ 승인이 두 건 생겼어요', 'bad')):
        f.panel(x, 58, 324, 220, title, tone)
    f.text(40, 112, 'A의 화면', 13, 'rest'); f.text(200, 112, '다시 누른 화면', 13, 'rest')
    f.box(40, 120, 134, 44, '성공 R1', tone='main'); f.box(200, 120, 134, 44, '성공 R1', tone='main')
    f.text(388, 112, 'A의 화면', 13, 'rest'); f.text(548, 112, 'B의 화면', 13, 'rest')
    f.box(388, 120, 134, 44, '성공 R1', tone='main'); f.box(548, 120, 134, 44, '성공 R2', tone='bad')
    table(f, 40, 194, [('승인 번호', 100), ('사람', 80), ('자전거', 100)], [('R1', 'A', 'B17')], '승인 기록 1건', tones={0: 'good'}, h=26)
    table(f, 388, 194, [('승인 번호', 100), ('사람', 80), ('자전거', 100)], [('R1', 'A', 'B17'), ('R2', 'B', 'B17')], '승인 기록 2건', tones={0: 'plain', 1: 'bad'}, h=26)
    f.note()
    return f

@figure('cc-00-4_한_번에_확인하고_바꾸기')
def f():
    return race('확인과 변경을 붙이면 한 명만 성공해요', slots=4, desc='두 요청이 모두 사용 가능을 읽었지만, 바꾸는 순간의 값을 다시 확인해서 A만 성공하고 B는 거절되는 시간표',
        rows=[lane('요청 A', (0, '읽기', '"사용 가능"', 'main', 'r'), (2, '확인+변경', '아직 가능? 네', 'good', 'w')),
              state('자전거 B17', (0, 2, '사용 가능', 'plain'), (2, 4, '사용 불가', 'rest')),
              lane('요청 B', (1, '읽기', '"사용 가능"', 'main', 'r^'), (3, '확인+변경', '아직 가능? 아니요', 'rest', 'r^')),
              state('성공한 사람', (0, 2, '0명', 'plain'), (2, 4, '1명', 'good'))])

@figure('cc-00-3_세_방법의_결과')
def f():
    return pairs('두 스레드가 자전거 한 대를 100번씩 다퉜어요', ('바꾸는 방법', '바꾸는 코드', '100번 모두'), [
        ('따로 쓰기', 'free.[[set]](false);', '2명 성공', 'bad', dict(miss='지금도 비었는지 묻지 않아요')),
        ('묻고 바꾸기', 'free.[[compareAndSet]](true, false);', '1명 성공', 'good'),
        ('각자 묻기', 'free.[[compareAndSet]](true, false);', '2명 성공', 'bad', dict(miss='A와 B의 free가 서로 다른 변수예요'))],
        '따로 쓰기는 두 명, 같은 변수에 CAS는 한 명, 각자 변수에 CAS는 두 명이 성공한 결과를 코드와 짝지은 그림')

@figure('cc-00-5_여섯_가지_순서')
def f():
    f = Figure('두 요청이 섞이는 순서는 여섯 가지예요', 396, '읽기와 결정 두 단계씩을 늘어놓은 여섯 순서와, 무조건 쓸 때와 CAS로 쓸 때의 성공자 수')
    f.text(500, 68, '무조건 쓰기', 14, 'plain', True, 'middle'); f.text(626, 68, 'CAS', 14, 'plain', True, 'middle')
    rows = [('A읽기 A결정 B읽기 B결정', 1), ('A읽기 B읽기 A결정 B결정', 2), ('A읽기 B읽기 B결정 A결정', 2), ('B읽기 A읽기 A결정 B결정', 2), ('B읽기 A읽기 B결정 A결정', 2), ('B읽기 B결정 A읽기 A결정', 1)]
    for r, (o, n) in enumerate(rows):
        y = 80 + r * 40
        f.text(24, y + 21, str(r + 1), 14, 'rest', True)
        for i, s in enumerate(o.split()): f.box(48 + i * 96, y, 90, 32, s[0] + ' ' + s[1:], tone='main' if s[0] == 'A' else 'shared', size=14)
        f.box(452, y, 96, 32, f'{n}명' + (' ✕' if n > 1 else ''), tone='bad' if n > 1 else 'good', size=14)
        f.box(578, y, 96, 32, '1명', tone='good', size=14)
    f.note()
    return f

@figure('cc-00-6_제자리로_돌아온_상태')
def f():
    return race('상태는 돌아왔지만 같은 기회가 아니에요', slots=4, now=3, desc='지각한 요청이 사용 가능 7을 읽은 뒤 다른 사람이 빌리고 반납해 9가 되었고, 지각한 요청의 변경이 거절되는 시간표',
        rows=[lane('지각한 요청', (0, '읽기', '"가능 · 7"', 'main', 'r'), (1, '멈춰 있음', '', None, '', 2), (3, '7에서 바꾸기', '지금은 9라서 거절', 'rest', 'r')),
              state('자전거 B17', (0, 1, '가능 · 7', 'good'), (1, 2, '불가 · 8', 'rest'), (2, 4, '가능 · 9', 'good')),
              lane('다른 사람', (1, '빌리기', '7 → 8', 'main', 'w^'), (2, '반납', '8 → 9', 'main', 'w^'))])

# ---- 01장 ----
def raw(name):
    """Switching이 적어 둔 '일한 구간'(마이크로초)을 읽어요."""
    from cc_fig import ROOT
    lines = (ROOT / '_실습/기록/java' / (name + '.txt')).read_text(encoding='utf-8').splitlines()[-2:]
    return [[tuple(int(v) / 1000 for v in r.split('-')) for r in l.split()] for l in lines]

@figure('cc-01-1_번갈아_하기와_함께_하기')
def f():
    f = Figure('둘 다 "동시에"라고 말하지만 다른 일이에요', 420, '코어 하나에서 두 스레드가 번갈아 일한 기록과 코어 네 개에서 겹쳐서 일한 기록을 60밀리초 막대로 비교한 그림')
    x0, w = 96, 600
    for top, name, title, tone in ((58, 'Switching-1-raw', '코어 하나: 번갈아 해요 (동시성)', 'shared'), (212, 'Switching-4-raw', '코어 여러 개: 정말 함께 해요 (병렬성)', 'main')):
        f.text(24, top + 14, title, 15, tone, True)
        both = raw(name)
        for k in (0, 1):
            y = top + 28 + k * 42
            f.text(24, y + 21, '스레드 ' + 'AB'[k], 14, 'plain', True)
            f.shapes.append(f'<rect x="{x0}" y="{y}" width="{w}" height="32" rx="4" fill="#F1F3F5"/>')
            for a, b in both[k]:
                a, b = max(a, 0), min(b, 60)
                if b - a < 0.1: continue
                line, fill = (('#2F6FEB', '#E7F0FF'), ('#E8590C', '#FFF0E6'))[k]
                f.shapes.append(f'<rect x="{x0 + a * w / 60:g}" y="{y}" width="{(b - a) * w / 60:g}" height="32" rx="4" fill="{fill}" stroke="{line}" stroke-width="1.5"/>')
        for ms in range(0, 61, 20): f.text(x0 + ms * w / 60, top + 130, f'{ms}ms', 13, 'rest', anchor='start' if ms == 0 else 'end' if ms == 60 else 'middle')
    f.note()
    return f

@figure('cc-01-2_무엇이_무엇_안에_있나')
def f():
    f = Figure('스레드끼리는 메모리를 함께 쓰고, 프로세스끼리는 따로 써요', 424, '프로세스 두 개가 각자의 힙을 가지고, 프로세스 안의 스레드들이 그 힙을 함께 쓰며, 운영체제가 스레드를 코어에 올리는 그림')
    for x, n in ((24, '프로세스 1'), (372, '프로세스 2')):
        f.panel(x, 58, 324, 190, n, 'plain')
        f.box(x + 16, 96, 292, 54, '힙: 함께 쓰는 객체', sub='bike = 사용 가능', tone='shared')
        for i in (0, 1): f.box(x + 16 + i * 150, 176, 142, 56, f'스레드 {"AB"[i] if x == 24 else "CD"[i]}', sub='자기 지역 변수', tone='main'); f.arrow(x + 87 + i * 150, 176, x + 87 + i * 150, 150, tone='main')
    f.box(24, 268, 672, 34, '운영체제가 스레드를 코어에 올려요', tone='plan', size=14)
    for i in range(4): f.box(24 + i * 171, 318, 159, 34, f'코어 {i + 1}', tone='rest', size=14)
    f.note(y=366)
    return f

@figure('cc-01-3_멈춘_사이에_사라진_증가')
def f():
    return race('A가 깨어나 옛 값으로 덮어써요', slots=4, now=3, times=['A의 차례', 'A의 차례 끝', 'B의 차례', '다시 A'], desc='코어 하나에서 A가 1000을 읽고 멈춘 사이 B가 1800까지 올렸는데 A가 돌아와 1001을 써서 800번의 증가가 사라지는 시간표',
        rows=[lane('스레드 A', (0, '읽기', '1000', 'main', 'r'), (1, '멈춰 있음', '', None, '', 2), (3, '쓰기', '1000 + 1', 'bad', 'w')),
              state('count', (0, 2, '1000', 'plain'), (2, 3, '1000 → 1800', 'good'), (3, 4, '1001', 'bad')),
              lane('스레드 B', (2, '800번 증가', '읽고 쓰기 800번', 'main', 'w^'))])

@figure('cc-01-4_부르고_기다리는_네_가지')
def f():
    f = Figure('부른 쪽이 그동안 무엇을 하나요?', 444, '200밀리초 걸리는 답을 동기 블로킹, 동기 논블로킹, 비동기, 비동기 후 기다림 네 가지로 받을 때 main 스레드와 일꾼 스레드의 시간표')
    x0, k = 176, 2.0
    X = lambda ms: x0 + ms * k
    f.text(X(0), 76, '0ms', 13, 'rest'); f.text(X(200), 76, '200ms', 13, 'rest', anchor='middle')
    f.line(X(200), 84, X(200), 366, 'rest', True, 1.5)
    rows = [('부르고 멈추기', [('main', 0, 200, None, '멈춰서 기다림'), ('main', 200, 256, 'good', '처리')]),
            ('자꾸 물어보기', [('main', 0, 14, 'main', ''), ('main', 18, 64, 'rest', '딴 일'), ('main', 68, 82, 'main', ''), ('main', 86, 132, 'rest', '딴 일'), ('main', 136, 150, 'main', ''), ('main', 154, 200, 'rest', '딴 일'), ('main', 200, 256, 'good', '처리')])]
    y = 90
    for name, bars in rows:
        f.text(24, y + 24, name, 14, 'plain', True)
        for _, a, b, tone, t in bars: bar(f, X(a), X(b), y, t, tone, h=36)
        y += 54
    f.text(X(0), y + 6, '파란 칸마다 "왔나요?" 하고 직접 다시 물어봐요', 13, 'main'); y += 22
    f.text(24, y + 22, '맡기고 떠나기', 14, 'plain', True); f.text(124, y + 22, 'main', 13, 'rest'); f.text(124, y + 62, '일꾼', 13, 'rest')
    bar(f, X(0), X(256), y, '맡기고 다음 일을 계속해요', 'main', h=34); bar(f, X(0), X(200), y + 40, '답을 준비', 'plan', h=34); bar(f, X(200), X(256), y + 40, '처리', 'good', h=34)
    y += 94
    f.text(24, y + 22, '맡기고 멈추기', 14, 'plain', True)
    bar(f, X(0), X(200), y, 'get()에서 멈춰서 기다림', None, h=36); bar(f, X(200), X(256), y, '처리', 'good', h=36)
    f.note()
    return f

# ---- 02장 ----
@figure('cc-02-1_규칙이_있어야_틀렸다고_말해요')
def f():
    f = Figure('규칙을 적어야 틀린 줄을 찾을 수 있어요', 372, '사용 불가인 자전거에는 승인이 정확히 한 건 있어야 한다는 규칙으로 세 가지 자료를 판정한 그림')
    f.box(24, 56, 672, 44, '규칙: 사용 불가인 자전거에는 지금 번호와 같은 승인이 정확히 한 건 있다', tone='plan', size=15)
    data = [('B17', '사용 불가 · 8', [('R1', '8')], True, '맞아요: 한 건'), ('B18', '사용 불가 · 8', [], False, '틀려요: 0건'), ('B19', '사용 불가 · 8', [('R2', '8'), ('R3', '8')], False, '틀려요: 두 건')]
    for i, (b, st, ap, ok, msg) in enumerate(data):
        x = 24 + i * 228
        f.panel(x, 116, 216, 180, '', 'good' if ok else 'bad')
        f.text(x + 14, 142, f'자전거 {b}', 14, 'plain', True); f.box(x + 14, 152, 188, 32, st, tone='rest', size=14)
        if ap: table(f, x + 14, 196, [('승인', 94), ('번호', 94)], ap, tones={} if ok else {0: 'bad', 1: 'bad'}, h=24)
        else: f.empty(x + 14, 196, 188, 40, '승인 기록 없음')
        mark(f, x + 14, 288, ok, msg, 14)
    f.note(y=312)
    return f

@figure('cc-02-2_경쟁의_세_조건')
def f():
    f = Figure('셋이 모두 맞아야 경쟁이 생겨요. 하나만 빼도 사라져요', 330, '함께 쓴다, 고친다, 겹친다 세 조건과 각각을 없애는 방법')
    cols = [('함께 쓴다', '두 스레드가 같은 객체를 봐요', '각자 따로 갖기', '지역 변수, 복사본'), ('고친다', '적어도 하나가 값을 써요', '바꾸지 않기', '불변 객체, 새로 만들기'), ('겹친다', '확인과 변경 사이에 끼어들어요', '한 번에 하나씩', 'CAS, 락, 트랜잭션')]
    for i, (a, b, c, d) in enumerate(cols):
        x = 24 + i * 232
        f.box(x, 62, 208, 72, a, sub=b, tone='bad')
        if i < 2: f.text(x + 220, 104, '+', 18, 'plain', True, 'middle')
        f.arrow(x + 104, 134, x + 104, 182, '없애려면', 'good')
        f.box(x, 184, 208, 66, c, sub=d, tone='good')
    f.note()
    return f

@figure('cc-02-3_마일리지가_사라지는_순서')
def f():
    return race('50점을 쓴 일이 없었던 일이 됐어요', slots=4, now=3, desc='적립 200과 사용 50이 모두 1000을 읽고, 사용이 950을 쓴 다음 적립이 1200을 덮어써서 사용이 사라지는 시간표',
        rows=[lane('적립 +200', (0, '읽기', '1,000', 'main', 'r'), (3, '통째로 쓰기', '1,000 + 200', 'bad', 'w')),
              state('마일리지', (0, 2, '1,000', 'plain'), (2, 3, '950', 'plain'), (3, 4, '1,200', 'bad')),
              lane('사용 -50', (1, '읽기', '1,000', 'main', 'r^'), (2, '통째로 쓰기', '1,000 - 50', 'main', 'w^'))])

@figure('cc-02-4_더하라고_시키기')
def f():
    return pairs('"이 값으로 바꿔"와 "이만큼 더해"는 달라요', ('시키는 말', '코드', '1,000번 실행'), [
        ('이 값으로 바꿔', 'int seen = points;\npoints = [[seen + delta]];', '1,150점: 0번\n950점 아니면 1,200점', 'bad', dict(miss='옛 값으로 계산한 답을 써요')),
        ('이만큼 더해', 'shared.[[addAndGet]](delta);', '1,150점: 1,000번', 'good')],
        '읽은 값으로 계산해 덮어쓰면 1000번 모두 틀리고, 더하기를 한 동작으로 하면 모두 1150점인 결과')

@figure('cc-02-5_원자성_가시성_순서')
def f():
    f = Figure('"틀렸다"의 원인은 셋 중 어디에 있나요?', 298, '중간에 끼어드는 원자성 문제, 쓴 값이 안 보이는 가시성 문제, 적힌 순서와 다르게 보이는 순서 문제를 예로 비교한 그림')
    cols = [('원자성', '중간에 끼어들어요', 'A: 읽기 1,000', 'B: 읽고 쓰기 950', 'A: 쓰기 1,200'),
            ('가시성', '쓴 값이 안 보여요', 'A: stop = true', 'B: stop을 읽음', 'B: 아직 false'),
            ('순서', '적은 순서와 다르게 보여요', 'A: 값 쓰고 깃발 올림', 'B: 깃발을 봄', 'B: 값은 아직 옛것')]
    for i, (n, what, s1, s2, s3) in enumerate(cols):
        x = 24 + i * 228
        f.panel(x, 58, 216, 164, n, 'main'); f.text(x + 14, 107, what, 14)
        for k, t in enumerate((s1, s2, s3)): f.box(x + 14, 118 + k * 34, 188, 28, t, tone='bad' if k == 2 else 'rest', size=14, bold=k == 2)
    f.note()
    return f

@figure('cc-02-6_두_걸음_사이를_들여다보기')
def f():
    return race('두 걸음 사이를 누군가 보고 있어요', slots=4, now=2, desc='승인 작업이 자전거를 먼저 바꾸고 승인을 나중에 적는 사이에 검사하는 스레드가 들어와 승인 없는 사용 불가를 보는 시간표',
        rows=[lane('승인 작업', (1, '자전거 바꾸기', '7 → 8', 'main', 'w'), (3, '승인 적기', 'R1 · 8', 'main', '')),
              state('자전거', (0, 1, '사용 가능 · 7', 'plain'), (1, 4, '사용 불가 · 8', 'rest')),
              state('승인 기록', (0, 3, '없음', 'plain'), (3, 4, 'R1 · 8', 'good')),
              lane('검사', (2, '둘 다 읽기', '불가인데 0건?', 'bad', 'r^'))], gap=22)

# ---- 03장 ----
@figure('cc-03-1_줄을_세워_보기')
def f():
    f = Figure('겹친 일을 한 줄로 세워 봐요. 세울 수 있으면 맞는 실행이에요', 388, '겹쳐서 실행된 두 기록 중 하나는 A 다음 B로 세울 수 있고, 두 명 모두 성공한 기록은 어떻게 세워도 말이 안 되는 그림')
    for x, tone, b, bt, res in ((24, 'good', '거절', 'rest', None), (372, 'bad', '성공', 'bad', 1)):
        f.panel(x, 58, 324, 252, '실제로는 겹쳤어요', tone)
        history(f, x + 40, x + 304, 100, 4, [('A', 0, 3, '성공', 'main', None), ('B', 1, 4, b, bt, None)], 24)
        f.text(x + 16, 200, '한 줄로 세우면', 14, 'plain', True)
        if res is None:
            f.box(x + 16, 212, 130, 34, 'A 성공', tone='main', size=14); f.arrow(x + 146, 229, x + 178, 229); f.box(x + 178, 212, 130, 34, 'B 거절', tone='rest', size=14)
            mark(f, x + 16, 284, True, '말이 돼요. A가 먼저였던 거예요')
        else:
            f.text(x + 16, 228, 'A 먼저? B는 거절돼야 해요', 14); f.text(x + 16, 250, 'B 먼저? A는 거절돼야 해요', 14)
            mark(f, x + 16, 284, False, '어떤 순서로도 말이 안 돼요')
    f.note()
    return f

@figure('cc-03-2_효과가_나는_한순간')
def f():
    f = Figure('시작과 끝 사이 어딘가에, 효과가 난 한순간이 있어요', 316, '대여와 겹친 조회는 효과가 나기 전에 보면 가능, 뒤에 보면 불가이고 둘 다 맞는 실행인 그림')
    x0, k = 120, 142
    f.box(x0, 62, 4 * k, 34, '', tone='main'); f.text(x0 + 16, 84, '시작 → 아직 효과 없음', 14, 'main', True); f.text(x0 + 2 * k + 16, 84, '효과가 났음 → 끝', 14, 'main', True)
    cx = x0 + 2 * k
    f.shapes.append(f'<path d="M{cx} 56V206" stroke="#F59F00" stroke-width="3"/><circle cx="{cx}" cy="206" r="6" fill="#F59F00"/>')
    f.text(24, 84, '대여', 14, 'plain', True); f.text(24, 134, '자전거', 14, 'shared', True); f.text(24, 180, '겹친 조회', 14, 'plain', True)
    f.box(x0, 114, 2 * k - 4, 32, '사용 가능', tone='plain', size=14); f.box(cx + 4, 114, 2 * k - 4, 32, '사용 불가', tone='rest', size=14)
    f.box(x0 + 40, 160, 180, 32, '"가능"을 봄 ✓', tone='good', size=14); f.box(cx + 60, 160, 180, 32, '"불가"를 봄 ✓', tone='good', size=14)
    f.text(cx, 230, '여기서 CAS가 성공했어요', 14, 'shared', True, 'middle')
    f.note()
    return f

@figure('cc-03-3_끝난_뒤에_본_옛_값')
def f():
    f = Figure('대여가 끝났는데 B는 "가능"을 봤어요', 348, '대여가 끝난 뒤 조회가 옛 값을 본 기록은 실제 시간을 지키면 순서를 세울 수 없고, 시간을 무시하면 조회가 먼저였다고 세울 수 있는 그림')
    f.text(24, 72, '실제로 일어난 일', 14, 'plain', True)
    history(f, 60, 696, 84, 4, [('A', 0, 2, '대여 성공', 'main', None), ('B', 3, 4, '조회: 가능', 'shared', None)], 24)
    f.text(24, 188, '실제 시간을 지키면', 14, 'plain', True); f.text(372, 188, '시간을 따지지 않으면', 14, 'plain', True)
    f.box(24, 200, 140, 34, 'A 대여', tone='main', size=14); f.arrow(164, 217, 196, 217); f.box(196, 200, 140, 34, 'B "가능"?', tone='bad', size=14)
    f.box(372, 200, 140, 34, 'B "가능"', tone='shared', size=14); f.arrow(512, 217, 544, 217); f.box(544, 200, 140, 34, 'A 대여', tone='main', size=14)
    mark(f, 24, 262, False, '말이 안 돼요'); mark(f, 372, 262, True, 'B가 먼저였던 셈 치면 말이 돼요')
    f.note()
    return f

@figure('cc-03-4_네_가지_약속')
def f():
    f = Figure('두 가지만 물으면 이름이 정해져요', 318, '한 값인지 여러 값 묶음인지, 실제 시간을 지키는지에 따라 선형화 가능성, 순차적 일관성, 엄격한 직렬 가능성, 직렬 가능성으로 나뉘는 표 그림')
    f.text(292, 76, '값 하나를 한 번씩 다뤄요', 15, 'plain', True, 'middle'); f.text(558, 76, '여러 값을 묶어서 다뤄요', 15, 'plain', True, 'middle')
    f.text(24, 116, '실제 시간을', 14, 'plain', True); f.text(24, 136, '지켜요', 14, 'plain', True)
    f.text(24, 192, '실제 시간은', 14, 'plain', True); f.text(24, 212, '안 따져요', 14, 'plain', True)
    f.box(164, 88, 256, 64, '선형화 가능성', sub='끝난 일은 꼭 보여요', tone='main')
    f.box(430, 88, 256, 64, '엄격한 직렬 가능성', sub='묶음도 끝난 순서대로', tone='good')
    f.box(164, 164, 256, 64, '순차적 일관성', sub='스레드마다 자기 순서만', tone='rest')
    f.box(430, 164, 256, 64, '직렬 가능성', sub='순서가 하나 있으면 돼요', tone='plan')
    f.note()
    return f

@figure('cc-03-5_모든_순서를_대_보기')
def f():
    f = Figure('"불가"를 본 뒤에 "가능"을 봤어요. 순서가 있을까요?', 404, 'A의 대여와 겹쳐 B는 불가를, 그 뒤 C는 가능을 본 기록에서 가능한 세 순서가 모두 막히는 그림')
    history(f, 60, 696, 64, 6, [('A', 0, 6, '대여 성공', 'main', None), ('B', 0.7, 2.4, '조회: 불가', 'rest', None), ('C', 3.4, 5.1, '조회: 가능', 'shared', None)], 24)
    f.text(24, 212, 'B는 C보다 앞. 남는 순서는 셋', 14, 'plain', True)
    rows = [(('A 대여', 'main'), ('B 불가 ✓', 'rest'), ('C 가능 ✕', 'bad'), '이미 대여됐는데 "가능"'),
            (('B 불가 ✕', 'bad'), ('A 대여', 'main'), ('C 가능', 'shared'), '아직 대여 전인데 "불가"'),
            (('B 불가 ✕', 'bad'), ('C 가능', 'shared'), ('A 대여', 'main'), '아직 대여 전인데 "불가"')]
    for i, (a, b, c, why) in enumerate(rows):
        y = 224 + i * 40
        for j, (t, tone) in enumerate((a, b, c)):
            f.box(24 + j * 150, y, 122, 32, t, tone=tone, size=14)
            if j: f.arrow(24 + j * 150 - 28, y + 16, 24 + j * 150, y + 16)
        f.text(462, y + 21, why, 14, 'bad')
    f.note()
    return f
