"""3부(08~11장)의 그림. 값은 _실습/기록/unit/의 08-*, 09-*, 10-*, 11-*에서 옮겼어요."""
from te_fig import TONES, Figure, bar, figure, lane, mark, matrix, obj, pairs, race, ruler, state, steps, table

OK, NG = ('통과', 'good'), ('실패', 'bad')

@figure('te-08-1_테스트가_지나는_길')
def f():
    f = Figure('네 곳 중 하나만 끊겨도 테스트가 사라져요', 262, '소스 폴더에서 Gradle test 작업, JUnit Platform, Jupiter 엔진을 거쳐 결과 10건이 나오는 길과 각 자리에서 끊기는 이유')
    names = (('소스 폴더', 'src/test/java', '이름이 다름'), ('Gradle', 'test 작업', '연결이나 필터'), ('JUnit Platform', '실행기', '엔진이 없음'), ('Jupiter 엔진', '@Test를 찾음', '다른 @Test'))
    for i, (n, s, b) in enumerate(names):
        x = 24 + i * 142
        f.box(x, 70, 122, 58, n, sub=s, tone='main', size=14)
        f.line(x + 61, 128, x + 61, 158, 'bad', dashed=True); f.box(x, 158, 122, 34, b, tone='bad', size=13)
        f.arrow(x + 122, 99, x + 142, 99)
    f.box(592, 70, 104, 58, '10건', sub='결과 파일', tone='good')
    f.note('끊겨도 빌드는 초록색일 수 있어요.')
    return f

@figure('te-08-2_초록색_0건')
def f():
    Z, R, E = ('초록 0건', 'bad'), ('빨강', 'good'), ('초록 8건', 'bad')
    return matrix('한 군데만 바꾸고 빌드 색을 봤어요', '바꾼 것', ('Gradle 8.14.3', 'Gradle 9.4.1', '사례 수 검사'), [
        ('연결이 빠짐', [Z, R, R]), ('폴더 이름이 다름', [Z, Z, R]), ('태그로 모두 뺌', [Z, Z, R]), ('JUnit 4의 @Test', [E, E, R]),
        ('엔진이 없음', [R, R, R]), ('없는 이름으로 찾음', [R, R, R])], '정상은 10건이에요.', '여섯 가지 실수에서 Gradle 8, Gradle 9, 사례 수 검사가 초록인지 빨강인지 보여주는 표', h=36, first=200)

@figure('te-08-3_세_가지_수')
def f():
    f = Figure('"테스트가 몇 개예요?"의 답은 셋이에요', 266, '테스트 메서드 3개가 사례 10건이 되고 비교는 3610번 일어나는 관계')
    for x, t in ((24, '메서드'), (270, '사례'), (500, '비교')): f.text(x, 72, t, 14, 'rest', True)
    rows = (('매개변수 테스트', '8건', '8번'), ('음수 거절', '1건', '1번'), ('구간을 따로 세기', '1건', '3,601번'))
    for i, (a, b, c) in enumerate(rows):
        y = 84 + i * 44
        f.box(24, y, 206, 36, a, tone='main', size=14); f.arrow(230, y + 18, 270, y + 18); f.box(270, y, 190, 36, b, tone='good' if i == 0 else 'plain', size=14); f.arrow(460, y + 18, 500, y + 18); f.box(500, y, 196, 36, c, tone='now' if i == 2 else 'plain', size=14)
    f.line(24, 220, 696, 220, 'rest'); f.text(127, 246, '3개', 16, 'main', True, 'middle'); f.text(365, 246, '10건', 16, 'good', True, 'middle'); f.text(598, 246, '3,610번', 16, 'now', True, 'middle')
    return f

@figure('te-08-4_다섯_결함과_세_검사')
def f():
    N = ('놓침', 'bad'); C = lambda t: (t, 'good')
    return matrix('결함 다섯 개를 하나씩 심었어요', '심은 결함', ('처음의 네 건', '여덟 건', '0초부터 3,600초'), [
        ('600초를 두 구간으로', [N, C('600초'), C('600초')]), ('채운 구간만 셈', [C('1초'), C('1초'), C('1초')]), ('1초까지 무료', [C('1초'), C('1초'), C('1초')]),
        ('최소 200원', [C('0초'), C('0초'), C('0초')]), ('최대 600원', [N, N, C('1,801초')])], '초록 칸은 가장 먼저 틀린 초과 시간이에요.', '다섯 결함을 네 건, 여덟 건, 전체 비교가 처음 잡은 초를 보여주는 표', h=36, first=200)

# ---- 09장 ----
@figure('te-09-1_순서마다_다른_범인')
def f():
    return matrix('실패하는 테스트가 순서마다 달라요', '테스트', ('하나씩', '순서 가', '순서 나', '순서 다', '각자 원장'), [
        ('처음에는 비어 있다', [OK, OK, OK, NG, OK]), ('한 구간이면 한 건', [OK, NG, OK, NG, OK]), ('두 구간이면 400원', [OK, OK, NG, OK, OK])],
        '범인은 테스트가 아니라 함께 쓴 원장이에요.', '원장을 함께 쓰면 실행 순서마다 실패하는 테스트가 달라지고 각자 쓰면 모두 통과하는 표', h=40, first=160)

@figure('te-09-2_객체는_테스트마다_새로')
def f():
    f = Figure('테스트마다 객체를 새로 만들어요', 298, 'BeforeAll이 한 번 돈 뒤 테스트 a와 b가 각각 새 객체에서 BeforeEach, 테스트, AfterEach를 거치고 AfterAll이 한 번 도는 그림')
    f.box(24, 64, 672, 36, 'BeforeAll  한 번', tone='shared', size=14)
    for i, (n, t) in enumerate((('객체 1', '테스트 a'), ('객체 2', '테스트 b'))):
        x = 24 + i * 344
        f.panel(x, 112, 328, 120, n, tone='main')
        for k, (s, tone) in enumerate((('BeforeEach', 'plan'), (t, 'main'), ('AfterEach', 'plan'))):
            f.box(x + 12 + k * 104, 156, 96, 56, s, tone=tone, size=13)
    f.box(24, 246, 672, 36, 'AfterAll  한 번', tone='shared', size=14)
    return f

@figure('te-09-3_어제의_파일')
def f():
    return steps('같은 테스트가 두 번째 실행부터 실패해요', ('언제', '파일이 있는 자리', '줄 수'), [
        ('첫 실행', '비어 있음 → 한 줄 덧붙임', '1줄\n통과', 'good'), ('두 번째 실행', '지난번 한 줄 → 한 줄 덧붙임', '2줄\n실패', 'bad'), ('@TempDir', '매번 새 폴더 → 한 줄 덧붙임', '1줄\n통과', 'good')],
        '', '고정된 파일은 두 번째 실행에서 두 줄이 되어 실패하고 임시 폴더는 늘 한 줄인 비교')

@figure('te-09-4_되돌려도_겹치면')
def f():
    return race('되돌려 놓아도, 그 전에 읽으면 틀려요', [
        lane('심야 테스트', (0, '300원으로', '', 'main', 'w'), (2, '200원으로', '되돌림', 'main', 'w')),
        state('요금 설정', (0, 1, '200', 'rest'), (1, 3, '300', 'shared'), (3, 4, '200', 'rest')),
        lane('낮 테스트', (1, '읽음', '200이어야 해요', 'bad', 'r'))], 4,
        '차례로 돌면 둘 다 통과해요. 겹칠 때만 깨져요.', '심야 테스트가 요금을 300원으로 바꾼 사이 낮 테스트가 읽어 실패하는 시간표')

@figure('te-09-5_저장소는_함께_대여는_따로')
def f():
    f = Figure('저장소는 함께 써도 자기 대여만 봐요', 232, '두 테스트가 각각 만든 대여 R1과 R2를 함께 쓰는 저장소에 넣고 자기 번호의 요금만 확인하는 그림')
    f.panel(270, 60, 180, 156, '함께 쓰는 저장소', tone='shared')
    for i, (t, r, w) in enumerate((('600초 테스트', 'R1', '200원'), ('601초 테스트', 'R2', '400원'))):
        y = 100 + i * 58
        f.box(24, y, 170, 44, t, tone='main', size=14); f.arrow(194, y + 22, 286, y + 22, r, tone='main'); f.box(286, y, 148, 44, f'{r}  {w}', tone='main', size=14)
        f.arrow(434, y + 22, 526, y + 22, tone='good'); f.box(526, y, 170, 44, f'{r}만 확인', tone='good', size=14)
    return f

# ---- 10장 ----
@figure('te-10-1_메시지_셋')
def f():
    return pairs('같은 결함, 알려주는 것이 달라요', ('검증문', '실패 메시지', '알게 된 것'), [
        ('참인가?', 'expected: <true>\nbut was: <false>', '틀렸다', 'bad'), ('몇 건인가?', '원장 건수 ==>\nexpected: <2> but was: <3>', '한 건이\n더 있다', 'now'),
        ('내용은?', 'some elements were not\nexpected: [(1, 200L)]', '1구간이\n두 번이다', 'good')], '', '참인지만 물은 검증, 건수를 비교한 검증, 내용을 비교한 검증의 실패 메시지 비교', widths=(120, 340, 150))

@figure('te-10-2_규칙을_빼도_초록')
def f():
    P, M, G = ('통과', 'rest'), ('통과 (놓침)', 'bad'), ('실패로 잡음', 'good')
    return matrix('환불 한도 규칙을 통째로 빼 봤어요', '테스트', ('규칙이 있을 때', '규칙을 뺐을 때'), [
        ('RuntimeException이면 통과', [P, M]), ('준비를 람다 안에 둠', [P, M]), ('종류와 이유까지 확인', [P, G])],
        '', '규칙이 없는데도 예외를 넓게 잡은 테스트와 준비를 람다에 넣은 테스트가 통과하는 표', h=40, first=230)

@figure('te-10-3_예외가_난_자리')
def f():
    f = Figure('통과시킨 예외는 다른 곳에서 났어요', 252, '두 테스트에서 예외가 실제로 난 자리와 확인하려던 규칙의 자리를 비교한 그림')
    for x, t in ((190, '준비'), (440, '환불 한도 검사')): f.text(x + 105, 72, t, 14, 'rest', True, 'middle')
    for i, (n, a, b) in enumerate((('넓게 잡음', ('rental = null', '준비를 빠뜨림'), ('NullPointerException', '번호를 읽다가')), ('준비를 안에', ('번호가 빈칸', 'IllegalArgument…'), ('실행 안 됨', '')))):
        y = 84 + i * 78
        f.text(24, y + 34, n, 15, 'plain', True)
        f.box(190, y, 210, 58, a[0], sub=a[1], tone='bad' if i else 'plain', size=14); f.arrow(400, y + 29, 440, y + 29, tone='rest', dashed=bool(i))
        if i: f.empty(440, y, 256, 58, b[0])
        else: f.box(440, y, 256, 58, b[0], sub=b[1], tone='bad', size=14)
    return f

@figure('te-10-4_목록_검증_다섯')
def f():
    P, X, M = ('통과', 'rest'), ('잡음', 'good'), ('놓침', 'bad')
    return matrix('기대는 [1, 2], 실제를 바꿨어요', '검증문', ('순서 [2,1]', '중복 [1,1,2]', '덤 [1,2,3]', '빠짐 [1]'), [
        ('contains', [M, M, M, X]), ('containsOnly', [M, M, X, X]), ('containsExactlyInAnyOrder', [M, X, X, X]), ('containsExactly', [X, X, X, X])],
        '순서가 약속이 아니면 놓쳐도 돼요.', '네 검증문이 순서, 중복, 덤, 빠짐을 잡는지 보여주는 표', h=36, first=218)

@figure('te-10-5_돈을_비교하는_네_가지')
def f():
    return pairs('돈을 비교하는 방법마다 판정이 달라요', ('비교', '코드', '판정'), [
        ('double', 'assertEquals(0.3, 0.1 + 0.2)', '실패', 'bad'), ('자릿수까지', 'assertEquals(new BigDecimal("200"),\n    new BigDecimal("200.00"))', '실패', 'bad'), ('크기만', 'assertThat(new BigDecimal("200.00"))\n    .isEqualByComparingTo("200")', '통과', 'good'), ('오차 1까지', 'assertThat(199.0)\n    .isCloseTo(200.0, within(1.0))', '통과\n1원 부족', 'bad')],
        '', 'double 비교는 실패, BigDecimal equals는 실패, 크기 비교는 통과, 오차 1을 준 비교는 1원이 부족해도 통과', widths=(130, 340, 130))

# ---- 11장 ----
@figure('te-11-1_멈춘_시계로_묻기')
def f():
    f = Figure('시계를 멈춰 두면 언제 돌려도 같은 답이에요', 296, '10시 0분 37초 무료 끝부터 멈춘 시계 여섯 자리에서 요금을 물은 눈금. 0원, 200원, 200원, 400원, 800원')
    f.text(24, 72, '멈춘 시각', 14, 'rest', True); f.text(24, 146, '요금', 14, 'rest', True)
    pts = (('10:00:37', '0원', 'rest'), ('10:00:38', '200원', 'main'), ('10:10:37', '200원', 'main'), ('10:10:38', '400원', 'shared'), ('10:31:00', '800원', 'shared'))
    for i, (t, w, tone) in enumerate(pts):
        x = 110 + i * 119
        f.box(x, 54, 110, 34, t, tone='now', size=14); f.arrow(x + 55, 88, x + 55, 122); f.box(x, 124, 110, 36, w, tone=tone, size=14)
    f.box(110, 184, 348, 36, '10:15:37에 반납한 것을 안다면', tone='good', size=14); f.arrow(458, 202, 586, 202, tone='good'); f.box(586, 184, 110, 36, '400원', tone='good', size=14)
    f.line(641, 160, 641, 184, 'rest', dashed=True)
    f.note('같은 10:31:00이어도 반납을 알면 이른 쪽을 써요.')
    return f

@figure('te-11-2_같은_순간_두_표기')
def f():
    f = Figure('빼기 전에 시간대가 사라지면 9시간이 어긋나요', 264, '같은 순간의 한국 시간과 UTC 표기는 같은 점이지만, 시간대를 버린 시각으로 빼면 컴퓨터가 UTC일 때 음수가 되어 0원이 나오는 비교')
    f.text(24, 74, '순간끼리 빼기', 14, 'good', True); f.text(24, 158, '벽시계 숫자끼리 빼기', 14, 'bad', True)
    f.box(24, 84, 250, 46, '10:10:37+09:00 = 01:10:37Z', tone='good', size=14); f.arrow(274, 107, 330, 107, tone='good'); f.box(330, 84, 200, 46, '무료 끝에서 600초 뒤', tone='good', size=14); f.arrow(530, 107, 586, 107, tone='good'); f.box(586, 84, 110, 46, '200원', tone='good')
    f.box(24, 168, 250, 46, 'UTC 컴퓨터의 01:10:37', tone='bad', size=14); f.arrow(274, 191, 330, 191, tone='bad'); f.box(330, 168, 200, 46, '10:00:37보다 앞', tone='bad', size=14); f.arrow(530, 191, 586, 191, tone='bad'); f.box(586, 168, 110, 46, '0원', tone='bad')
    f.text(24, 242, '한국 시간으로 맞춘 컴퓨터에서는 둘 다 200원이라 드러나지 않아요.', 14, 'rest')
    return f

@figure('te-11-3_멈춘_시계가_닿는_곳')
def f():
    Y, N = ('따라와요', 'good'), ('따로 가요', 'bad')
    return matrix('시계마다 따로 가요', '시간을 쓰는 곳', ('Clock 고정', 'runTest'), [
        ('주입한 Clock에 묻는 코드', [Y, N]), ('delay(10분)', [N, Y]), ('다른 디스패처의 delay', [N, N]), ('Thread.sleep', [N, N]), ('DB의 CURRENT_TIMESTAMP', [N, N])],
        '하나를 멈췄다고 나머지도 멈추지 않아요.', 'Clock 고정과 runTest가 각각 어떤 시간 사용처를 통제하는지 보여주는 표', h=36, first=250)

@figure('te-11-4_시드가_있으면_다시_만나요')
def f():
    return steps('시드를 적어 두면 같은 실패를 다시 만나요', ('실행', '뽑은 값', '다시 하면'), [
        ('시드를 안 적음', '돌릴 때마다 다른 다섯 개', '사라짐', 'bad'), ('seed=7', '2,220초 → 기대 800원, 실제 600원', '똑같이\n실패', 'good')], '', '시드를 기록하지 않으면 실패가 사라지고 시드 7이면 2220초에서 똑같이 실패하는 비교')
