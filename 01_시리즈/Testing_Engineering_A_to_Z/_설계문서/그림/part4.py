"""4부(12~15장)의 그림. 값은 _실습/기록/unit/의 12-*, 13-*, 14-*, 15-*에서 옮겼어요."""
from te_fig import TONES, Figure, bar, figure, lane, mark, matrix, obj, pairs, race, ruler, state, steps, table

OK, NG, MISS = ('통과', 'rest'), ('실패로 잡음', 'good'), ('통과 (놓침)', 'bad')

# ---- 12장 ----
@figure('te-12-1_같은_약속_두_구현')
def f():
    f = Figure('같은 검사를 통과한 만큼만 믿어요', 262, '우리 코드가 Device 약속에 꽂힌 메모리 대역이나 HTTP 어댑터를 쓰고, 둘 다 같은 계약 검사를 거치는 그림')
    f.box(24, 112, 150, 60, '우리 코드', sub='Unlocker', tone='main'); f.arrow(174, 142, 226, 142)
    f.box(226, 76, 120, 132, 'Device', sub='보내기\n묻기', tone='plan')
    for y, n, s, t in ((76, '메모리 대역', '빠르고 상황을 정함', 'shared'), (152, 'HTTP 어댑터', '진짜로 보냄', 'main')):
        f.arrow(346, y + 28, 392, y + 28); f.box(392, y, 160, 56, n, sub=s, tone=t, size=14)
        f.arrow(552, y + 28, 592, y + 28, tone='good')
    f.box(592, 76, 104, 132, '같은 검사', sub='D1은 열림\nD2는 모름', tone='good', size=14)
    f.text(24, 242, '검사에 없는 차이는 대역으로 알 수 없어요.', 14, 'rest')
    return f

@figure('te-12-2_네_장면')
def f():
    return matrix('우리가 아는 것과 장치에서 일어난 일은 달라요', '장면', ('돌아온 응답', '물어본 결과', '우리의 답', '정말 움직임'), [
        ('응답이 옴', [('성공', 'good'), ('안 물음', 'rest'), ('열림', 'good'), ('1번', 'main')]),
        ('기록은 찾음', [('없음', 'bad'), ('열림', 'good'), ('열림', 'good'), ('1번', 'main')]),
        ('움직였지만 모름', [('없음', 'bad'), ('모름', 'now'), ('모름', 'now'), ('1번', 'main')]),
        ('도착하지 않음', [('없음', 'bad'), ('모름', 'now'), ('모름', 'now'), ('0번', 'main')])],
        '맨 오른쪽 칸은 시험용 장치 안을 볼 수 있는 테스트만 알아요.', '네 장면마다 응답, 조회 결과, 우리의 답, 장치가 실제로 움직인 횟수', h=38, first=170)

@figure('te-12-3_한_객체의_세_역할')
def f():
    return pairs('대역 하나가 세 역할을 해요', ('하는 일', 'FakeDevice의 코드', '역할'), [
        ('부른 것을 적음', 'sent.add(command);', '스파이', 'main'), ('정해 둔 답을 줌', 'throw new TimeoutException(…);', '스텁', 'plan'),
        ('상태를 흉내 냄', 'if (scene != Scene.NOT_DELIVERED) effects++;', '페이크', 'shared')], '', 'sent에 적는 줄은 스파이, 예외를 던지는 줄은 스텁, effects를 늘리는 줄은 페이크', widths=(136, 376, 100))

@figure('te-12-4_답만_보면')
def f():
    return matrix('무턱대고 다시 보내는 구현을 돌렸어요', '장면', ('답만 봄', '보낸 횟수도', '움직인 횟수도'), [
        ('응답이 옴', [OK, OK, OK]), ('기록은 찾음', [MISS, NG, NG]), ('움직였지만 모름', [MISS, NG, NG]), ('도착하지 않음', [MISS, NG, MISS])],
        '응답이 온 장면에서는 다시 보내지 않아 결함이 없어요.', '재전송 결함을 답만 보는 검사는 모두 놓치고 보낸 횟수를 보는 검사는 세 장면에서 잡는 표', h=38, first=170)

@figure('te-12-5_틀린_대역_셋')
def f():
    return steps('대역이 틀리면 초록색도 틀려요', ('틀린 대역', '무엇이 다른가', '잡은 검사'), [
        ('번호를 안 봄', '보내지 않은 D2를 물어도 열림', 'D2는\n모름이어야', 'good'), ('아무 JSON이나', '장치는 command_id를 요구하는데\ncommandId도 받아 줌', '필드 이름을\n보는 서버', 'good'),
        ('중복을 받아 줌', 'K1을 두 번 저장하면 2건', '두 번째는\n거절해야', 'good')], '', '번호를 보지 않는 조회 대역, 필드 이름을 확인하지 않는 스텁, 중복을 허용하는 저장소와 각각을 잡은 검사', widths=(150, 320, 140))

# ---- 13장 ----
@figure('te-13-1_검사_셋_구현_셋')
def f():
    G, B = lambda t: (t, 'good'), lambda t: (t, 'bad')
    return matrix('좋은 검사는 가운데 칸에서만 실패해요', '무엇을 확인하나', ('맞는 구현', '두 번 보냄', '안쪽만 정리'), [
        ('돌려준 답', [G('통과'), B('통과'), G('통과')]), ('보낸 명령과 횟수', [G('통과'), G('실패'), G('통과')]), ('안쪽 메서드', [G('통과'), B('통과'), B('실패')])],
        '빨간 칸은 틀린 판정이에요.', '답만 보면 두 번 보낸 것을 놓치고, 안쪽 메서드를 보면 두 번 보낸 것은 놓치고 정리한 코드에서 실패하는 표', h=46, first=190)

@figure('te-13-2_verify가_보는_자리')
def f():
    f = Figure('verify는 부른 것까지만 봐요', 214, '우리 코드가 대역을 부른 것은 verify가 보지만 진짜 장치가 받았는지와 문이 열렸는지는 보지 못하는 그림')
    f.box(24, 88, 130, 54, '우리 코드', tone='main'); f.arrow(154, 115, 250, 115, 'send("D1")', tone='good')
    f.box(250, 88, 110, 54, '대역', tone='shared')
    f.empty(400, 88, 120, 54, '장치가 받음'); f.empty(560, 88, 136, 54, '문이 열림')
    f.line(360, 115, 400, 115, 'rest', dashed=True); f.line(520, 115, 560, 115, 'rest', dashed=True)
    f.line(154, 164, 250, 164, 'good', width=4); f.text(202, 190, 'verify', 14, 'good', True, 'middle')
    f.line(400, 164, 696, 164, 'rest', width=4); f.text(548, 190, '다른 증거가 필요해요', 14, 'rest', True, 'middle')
    return f

@figure('te-13-3_틀린_번호로_물으면')
def f():
    return pairs('D1 대신 R1로 묻는 결함을 심었어요', ('대역의 준비', '코드', '테스트'), [
        ('아무 번호나', 'when(device.lookup(any()))', '통과\n(놓침)', 'bad'), ('번호를 정함', 'when(device.lookup("D1"))', '실패\nnull이 옴', 'now'),
        ('엄격한 스텁', '@ExtendWith(\n    MockitoExtension.class)', '실패\n번호가 달라요', 'good')], '', 'any를 쓰면 통과하고, 번호를 정하면 null로 실패하고, 엄격한 스텁은 번호가 다르다고 알려주는 비교', widths=(140, 330, 140))

@figure('te-13-4_코틀린의_any')
def f():
    return pairs('Kotlin에서는 null이 새는 자리가 둘이에요', ('경우', '코드', '결과'), [
        ('Mockito의 any', 'lock.open(ArgumentMatchers.any())', '준비하다\n터짐', 'bad'), ('Kotlin용 any', 'on { open(any()) } doReturn "열림"', '통과', 'good'),
        ('준비를 잊음', 'lock.open("D1").trim()', '값을 쓰다\n터짐', 'bad')], '', 'Mockito의 any는 준비하는 줄에서 NullPointerException, mockito-kotlin의 any는 통과, 준비를 잊은 대역은 값을 쓰는 줄에서 실패', widths=(140, 330, 140))

# ---- 14장 ----
@figure('te-14-1_한_덩어리와_네_조각')
def f():
    f = Figure('섞여 있는 네 가지를 나눠요', 300, '한 메서드에 섞인 시간, 정책, 저장, 외부 명령을 ReturnDesk와 네 조각으로 나누고 각각을 무엇으로 바꿔 시험하는지 보여주는 그림')
    f.panel(24, 60, 190, 222, 'giveBack 하나', tone='bad')
    for i, t in enumerate(('지금 시각', '요금 계산', '파일에 적기', '장치 부르기')): f.box(40, 96 + i * 45, 158, 36, t, tone='plain', size=14)
    f.arrow(214, 171, 262, 171)
    f.box(262, 141, 124, 60, 'ReturnDesk', sub='순서만', tone='main', size=14)
    for i, (n, s, w, t) in enumerate((('시계', 'Clock', '멈춘 시계', 'now'), ('요금', 'UsageFee', '그대로', 'good'), ('원장', 'Ledger', '한 줄 람다', 'shared'), ('자물쇠', 'Lock', '한 줄 람다', 'shared'))):
        y = 60 + i * 57
        f.line(386, 171, 418, y + 25, 'rest'); f.box(418, y, 130, 50, n, sub=s, tone='plain', size=14); f.arrow(548, y + 25, 580, y + 25); f.box(580, y + 7, 116, 36, w, tone=t, size=14)
    return f

@figure('te-14-2_세_걸음')
def f():
    return pairs('실패를 보고, 최소로 고치고, 그다음 다듬어요', ('걸음', '바꾼 곳', '테스트'), [
        ('Red', 'for (int tries = 0; tries < [[2]]; tries++)', '실패\n[D1, D1]', 'bad'), ('Green', 'for (int tries = 0; tries < [[1]]; tries++)', '통과', 'good'),
        ('Refactor', '} catch (TimeoutException noReply) {\n    return device.lookup(command);', '통과', 'main')], '', 'Red에서 실패를 확인하고, 숫자 하나만 바꿔 통과시키고, 반복문을 없애 다듬는 세 걸음', widths=(110, 370, 130))

@figure('te-14-3_저장이_실패하면')
def f():
    f = Figure('실패를 한 줄로 만들 수 있어요', 236, '원장 저장이 성공하면 잠금까지 가고 실패하면 잠금이 실행되지 않는 두 흐름')
    for i, (n, w, ok) in enumerate((('저장 성공', '원장 200', True), ('저장 실패', '예외', False))):
        y = 66 + i * 78
        f.text(24, y + 32, n, 15, 'plain', True)
        f.box(130, y, 150, 52, '요금 계산', sub='200원', tone='main', size=14); f.arrow(280, y + 26, 330, y + 26)
        f.box(330, y, 150, 52, w, tone='good' if ok else 'bad', size=14); f.arrow(480, y + 26, 530, y + 26, dashed=not ok)
        if ok: f.box(530, y, 166, 52, '잠금', tone='good', size=14)
        else: f.empty(530, y, 166, 52, '실행 안 됨')
    return f

# ---- 15장 ----
@figure('te-15-1_두_줄만_고쳐요')
def f():
    f = Figure('적어 둔 글 여덟 줄 중 둘이 약속과 달라요', 350, '초과 시간 여덟 개에 대해 지금 나오는 요금과 약속한 요금. 600초와 1200초만 다르다')
    rows = ((0, '무료', '무료'), (1, '200원', '200원'), (599, '200원', '200원'), (600, '400원', '200원'), (601, '400원', '400원'), (1199, '400원', '400원'), (1200, '600원', '400원'), (1201, '600원', '600원'))
    bad = [i for i, r in enumerate(rows) if r[1] != r[2]]
    at = table(f, 24, 64, [('초과', 130), ('지금 나오는 글', 180), ('약속', 180)], [(f'{a:,}초', b, c) for a, b, c in rows], tones={i: 'bad' for i in bad})
    for i in bad: f.box(540, at(i) - 14, 156, 28, '이 줄만 고침', tone='good', size=13); f.arrow(514, at(i), 540, at(i), tone='good')
    return f

@figure('te-15-2_두_검사가_보는_것')
def f():
    return matrix('적어 둔 글과 약속은 다른 것을 알려줘요', '바꾼 뒤의 코드', ('옛 글과 비교', '약속과 비교'), [
        ('그대로', [('같음', 'rest'), ('두 건 실패', 'bad')]), ('모양만 정리', [('같음', 'good'), ('두 건 실패', 'bad')]), ('제대로 고침', [('두 줄 다름', 'now'), ('모두 통과', 'good')]), ('급하게 고침', [('세 줄 다름', 'bad'), ('0초 실패', 'bad')])],
        '', '옛 글과의 비교는 무엇이 바뀌었는지, 약속과의 비교는 맞는지를 알려주는 표', h=40, first=190)

@figure('te-15-3_모두_갱신')
def f():
    f = Figure('모두 갱신하면 새 결함이 정답이 돼요', 282, '세 줄이 달라졌을 때 모두 갱신하면 0초 200원 결함이 통과하고 확인한 두 줄만 갱신하면 0초에서 실패하는 그림')
    f.text(24, 74, '급하게 고친 코드', 14, 'rest', True)
    for i, (t, tone) in enumerate((('0초: 200원', 'bad'), ('600초: 200원', 'good'), ('1,200초: 400원', 'good'))): f.box(24, 88 + i * 52, 160, 42, t, tone=tone, size=14)
    for y, n, s, r, rs, t in ((82, '모두 갱신', '세 줄을 새 글로', '통과', '결함이 정답이 됨', 'bad'), (178, '확인한 것만', '약속과 맞는 두 줄', '실패', '0초: 무료여야 해요', 'good')):
        f.arrow(184, 161, 250, y + 30); f.box(250, y, 180, 60, n, sub=s, tone='plain', size=15); f.arrow(430, y + 30, 480, y + 30); f.box(480, y, 216, 60, r, sub=rs, tone=t, size=15)
    f.text(24, 268, '빨간 줄은 약속과 달라요.', 14, 'rest')
    return f

@figure('te-15-4_고치는_차례')
def f():
    f = Figure('글이 바뀌는 걸음은 한 번뿐이에요', 226, '적어 두기, 정리, 약속 테스트, 고치기, 두 줄 갱신의 다섯 걸음과 각 걸음에서 테스트 색')
    for i, (n, s, r, t) in enumerate((('적어 두기', '지금의 글', '같음', 'rest'), ('정리', '글은 그대로', '같음', 'good'), ('약속 테스트', '600초, 1,200초', '두 건 실패', 'bad'), ('고치기', '글이 바뀜', '약속 통과', 'good'), ('글 갱신', '두 줄만', '모두 통과', 'good'))):
        x = 24 + i * 137
        f.box(x, 70, 122, 62, n, sub=s, tone='now' if i == 3 else 'main', size=14); f.line(x + 61, 132, x + 61, 152, 'rest'); f.box(x, 152, 122, 38, r, tone=t, size=14)
        if i < 4: f.arrow(x + 122, 101, x + 137, 101)
    return f
