"""7부(24~27장)의 그림. 값은 _실습/기록/contract/, backend/의 24-*, 25-*, 26-*, 27-*에서 옮겼어요."""
import re

from te_fig import ROOT, Figure, figure, matrix, steps, table

BUSY = int(re.search(r'300ms: 실패 (\d+)번', (ROOT / '_실습/기록/contract/24-busy.txt').read_text(encoding='utf-8'))[1])

MISS, CATCH = ('통과 (놓침)', 'bad'), ('실패로 잡음', 'good')
OK, NG = ('지킴', 'good'), ('깨짐', 'bad')

# ---- 24장 ----
@figure('te-24-1_어디를_바꿔_끼우나')
def f():
    f = Figure('가짜를 멀리 둘수록 진짜로 도는 코드가 늘어요', 306, '인터페이스 대역은 서비스만, HTTP 스텁은 어댑터와 HTTP까지, 기억하는 서버는 문이 움직인 횟수까지 볼 수 있는 비교')
    f.text(24, 72, '흉내 내는 자리', 13, 'rest'); f.text(556, 72, '새로 보이는 것', 13, 'rest')
    rows = (('인터페이스 대역', 1, '대역', '서비스의 판단'), ('HTTP 스텁', 3, '스텁', '요청 모양, 오류, 지연'), ('기억하는 서버', 3, '서버', '실제로 일어난 횟수'))
    names = ('서비스', '어댑터', 'HTTP')
    for i, (n, k, fake, told) in enumerate(rows):
        y = 82 + i * 72
        f.text(24, y + 32, n, 14, 'plain', True, room=124)
        for j in range(k):
            f.box(152 + j * 98, y, 80, 52, names[j], tone='main', size=14); f.arrow(232 + j * 98, y + 26, 250 + j * 98, y + 26)
        x = 152 + k * 98
        f.box(x, y, 86, 52, fake, tone='now' if i < 2 else 'good', size=14)
        f.text(556, y + 32, told, 14, 'plain', True, room=144)
    return f

@figure('te-24-2_결함_넷과_흉내_셋')
def f():
    return matrix('요청을 들여다보고 장면을 나눠야 잡혀요', '어댑터의 결함', ('인터페이스 대역', '늘 성공하는 스텁', '장면을 나눈 스텁'), [
        ('필드 이름이 틀림', [MISS, MISS, CATCH]), ('거절을 성공으로 읽음', [MISS, MISS, CATCH]), ('시간 제한이 없음', [MISS, MISS, CATCH]), ('끊긴 연결을 못 다룸', [MISS, MISS, CATCH])],
        '', '어댑터 결함 네 가지를 인터페이스 대역, 늘 성공하는 스텁, 장면을 나눈 스텁이 잡는지', h=42, first=196)

@figure('te-24-3_두_번_움직인_문')
def f():
    f = Figure('정해진 답만 하는 스텁은 문이 두 번 움직인 것을 몰라요', 236, '답을 잃고 같은 명령을 다시 보내는 코드가 정해진 답만 하는 스텁에서는 통과하고 기억하는 서버에서는 문이 두 번 움직여 실패하는 비교')
    for i, (n, a, b, out, t) in enumerate((('정해진 답만 하는 스텁', ('답 없음', 'rest'), ('OPENED', 'rest'), '통과 (놓침)', 'bad'), ('기억하는 서버', ('움직임 1번', 'now'), ('움직임 2번', 'bad'), '실패로 잡음', 'good'))):
        y = 82 + i * 76
        f.text(24, y + 31, n, 14, 'plain', True, room=170)
        f.box(204, y, 136, 50, a[0], tone=a[1], size=14); f.arrow(340, y + 25, 372, y + 25); f.box(372, y, 136, 50, b[0], tone=b[1], size=14); f.arrow(508, y + 25, 552, y + 25, tone=t); f.box(552, y, 144, 50, out, tone=t, size=14)
    f.text(272, 70, 'D1을 보냄', 13, 'rest', False, 'middle'); f.text(440, 70, 'D1을 또 보냄', 13, 'rest', False, 'middle')
    return f

@figure('te-24-4_바쁠_때만_실패한다')
def f():
    f = Figure('짧은 시간 제한은 컴퓨터가 바쁠 때 실패해요', 196, f'여섯 개를 동시에 돌렸을 때 보통의 제한이 300ms면 12번 가운데 {BUSY}번 실패하고 10초면 12번 모두 통과')
    for i, (n, bad) in enumerate((('300ms', BUSY), ('10초', 0))):
        y = 72 + i * 56
        f.text(24, y + 24, n, 15, 'plain', True)
        for k in range(12):
            f.box(100 + k * 38, y, 32, 36, '✕' if k < bad else '✓', tone='bad' if k < bad else 'good', size=14)
        f.text(568, y + 24, f'12번 중 {bad}번 실패', 14, 'bad' if bad else 'good', True, room=130)
    return f

# ---- 25장 ----
@figure('te-25-1_누가_무엇을_쓰나')
def f():
    U, N = ('씀', 'main'), ('', 'rest')
    return matrix('같은 응답이라도 쓰는 필드가 달라요', '응답의 필드', ('모바일 앱', '정산 서비스', '다음 앱'), [
        ('approvalId', [U, N, U]), ('state', [U, N, U]), ('bikeId', [N, U, N]), ('heldVersion', [N, U, N]), ('unlockBy (아직 없음)', [N, N, U])],
        '', '승인 API 응답의 필드마다 모바일 앱, 정산 서비스, 다음 앱이 쓰는지', h=36, first=200)

@figure('te-25-2_계약이_오가는_길')
def f():
    f = Figure('쓰는 쪽이 적고, 주는 쪽이 지켜요', 268, '앱의 테스트가 계약 파일을 만들고 승인 API가 그 파일의 요청을 하나씩 받아 답이 맞는지 확인하는 두 단계')
    f.text(24, 74, '앱의 저장소에서', 13, 'main', True); f.text(424, 74, '승인 API의 저장소에서', 13, 'shared', True)
    f.box(24, 88, 130, 60, '앱의 통신 코드', tone='main', size=14); f.arrow(154, 118, 190, 118); f.box(190, 88, 120, 60, '모의 서버', sub='계약대로 답함', tone='now', size=14)
    f.box(424, 88, 120, 60, '계약의 요청', tone='now', size=14); f.arrow(544, 118, 580, 118); f.box(580, 88, 116, 60, '진짜 API', tone='shared', size=14)
    f.box(258, 192, 204, 52, '계약 파일', sub='처음 상태, 요청, 답의 규칙', tone='good', size=14)
    f.arrow(250, 148, 300, 192, tone='good'); f.arrow(420, 192, 470, 148, tone='good')
    return f

@figure('te-25-3_바꾼_것과_깨진_쪽')
def f():
    S = lambda t: (t, 'good' if t in ('호환', '같음') else 'bad')
    return matrix('바꾼 필드를 쓰는 쪽만 깨져요', '바꾼 것', ('모바일 앱', '정산 서비스', '다음 앱', '명세 비교'), [
        ('그대로', [OK, OK, NG, S('같음')]), ('unlockBy 더함', [OK, OK, OK, S('호환')]), ('heldVersion 지움', [OK, NG, NG, S('깨짐')]), ('heldVersion "8"', [OK, NG, NG, S('깨짐')]),
        ('approvalId null', [NG, OK, NG, ('호환', 'bad')]), ('HELD는 LOCKED로', [NG, OK, NG, S('깨짐')]), ('phone 필수', [NG, NG, NG, S('깨짐')])],
        '', '승인 API의 일곱 가지 상태에서 세 소비자의 계약과 명세 비교의 판정', h=36, first=196)

# ---- 26장 ----
@figure('te-26-1_똑같이_보이는_세_가지')
def f():
    W = ('답 없음', 'rest')
    return matrix('우리에게는 똑같이 답 없음이에요', '정말 일어난 일', ('우리가 본 것', '문', '다시 물으면', '적을 것'), [
        ('명령이 닿기 전에 끊김', [W, ('그대로', 'rest'), ('모름', 'now'), ('PENDING', 'now')]), ('열리고 답을 잃음', [W, ('열림', 'good'), ('기록 있음', 'good'), ('OPENED', 'good')]), ('열렸는데 조회도 안 됨', [W, ('열림', 'good'), ('모름', 'now'), ('PENDING', 'now')])],
        'PENDING은 실패가 아니라 아직 모른다는 뜻이에요.', '답이 없는 세 경우에 문이 실제로 움직였는지, 조회하면 무엇을 아는지, 무엇을 적어야 하는지', h=48, first=200)

@figure('te-26-2_또_보내면_늘어나는_것')
def f():
    G, X = lambda t: (t, 'good'), lambda t: (t, 'bad')
    return matrix('답이 없다고 또 보내면 문이 두 번 움직여요', '장면', ('답', '보낸 횟수', '문이 움직임', '판정'), [
        ('답이 옴', [G('OPENED'), G('1'), G('1'), ('통과', 'rest')]), ('답을 잃음, 기록 있음', [G('OPENED'), X('2'), X('2'), CATCH]), ('답을 잃음, 조회도 모름', [G('PENDING'), X('2'), X('2'), CATCH]), ('닿지 않음', [G('PENDING'), X('2'), G('0'), CATCH])],
        '돌려준 답은 네 장면 모두 맞아요.', '답이 없으면 또 보내는 결함을 네 장면에서 돌렸을 때 돌려준 답, 보낸 횟수, 문이 움직인 횟수와 판정', h=40, first=206)

@figure('te-26-3_시간_예산')
def f():
    f = Figure('횟수만 세면 사용자가 3초를 기다려요', 290, '조회 한 번이 300ms씩 답이 없을 때 횟수만 세면 3000ms, 전체 1초 예산을 두면 1000ms에 포기하는 시간표')
    x = lambda ms: 130 + ms * 560 / 3000
    for ms in (0, 1000, 2000, 3000): f.text(x(ms), 66, f'{ms / 1000:g}초', 13, 'rest', False, 'middle'); f.line(x(ms), 74, x(ms), 214, 'rest', width=1)
    for y, n, at, end, tone in ((92, '다섯 번까지', (0, 400, 900, 1600, 2700), 3000, 'bad'), (162, '모두 합쳐 1초', (0, 400, 900), 1000, 'good')):
        f.text(24, y + 24, n, 14, 'plain', True, room=104)
        for a in at: f.box(x(a), y, x(min(a + 300, end)) - x(a), 38, '물음' if min(a + 300, end) - a >= 300 else '', tone='main', size=13)
        f.text(x(end) + (8 if end == 1000 else -4), y + (24 if end == 1000 else 56), f'{end / 1000:g}초에 포기', 14, tone, True, 'start' if end == 1000 else 'end')
    f.note('물음 하나는 답 없이 300ms를 써요. 빈 곳은 쉬는 시간이에요.')
    return f

@figure('te-26-4_늦은_답의_자리')
def f():
    f = Figure('늦은 답은 그 명령의 줄에만 적어요', 268, 'D1의 늦은 답을 명령 번호로 찾으면 R1의 줄에, 자전거 번호로 찾으면 다른 사람의 R2 줄에 적히는 비교')
    cols = (('명령', 56), ('승인', 56), ('자전거', 70), ('상태', 98))
    for x, n, tone, tones, st in ((24, '명령 번호로 찾음', 'good', {(0, 3): 'good'}, ('OPENED', 'PENDING')), (416, '자전거 번호로 찾음', 'bad', {(1, 3): 'bad'}, ('PENDING', 'OPENED'))):
        table(f, x, 92, cols, (('D1', 'R1', 'B17', st[0]), ('D2', 'R2', 'B17', st[1])), name=n, tone=tone, tones=tones, h=36)
    f.box(314, 118, 92, 58, 'D1의 답', sub='이제 옴', tone='now', size=14)
    f.note('자전거로 찾으면 R2의 문이 열린 것으로 적혀요. R2는 아직 몰라요.')
    return f

# ---- 27장 ----
@figure('te-27-1_네_번_온_이벤트')
def f():
    f = Figure('네 번 왔지만 보상은 한 번이에요', 286, 'E1 200점, 같은 E1, 번호만 다른 E2, 내용이 바뀐 E1이 차례로 왔을 때 판정과 지갑 점수')
    rows = (('E1 · 200점', '처음', '지급', '1,200', 'good'), ('E1 · 200점', '번호도 내용도 같음', '같은 이벤트', '1,200', 'rest'), ('E2 · 200점', '번호는 새것, 대여는 같음', '같은 보상', '1,200', 'rest'), ('E1 · 900점', '번호는 같고 내용이 다름', '충돌, 따로 적음', '1,200', 'bad'))
    f.text(24, 70, '온 이벤트', 13, 'rest'); f.text(180, 70, '전에 받은 것과 견주면', 13, 'rest'); f.text(420, 70, '판정', 13, 'rest'); f.text(620, 70, '지갑', 13, 'rest')
    for i, (e, why, told, pts, t) in enumerate(rows):
        y = 80 + i * 48
        f.box(24, y, 126, 38, e, tone='now' if i == 3 else 'main', size=14); f.text(180, y + 25, why, 14, 'plain'); f.box(420, y, 170, 38, told, tone=t, size=14); f.text(620, y + 25, pts, 15, 'plain', True)
    return f

@figure('te-27-2_키가_하나면')
def f():
    G, X = lambda t: (t, 'good'), lambda t: (t, 'bad')
    return matrix('두 키는 하는 일이 달라요', '중복을 알아보는 방법', ('지갑', '번호만 다른 E2', '내용이 바뀐 E1'), [
        ('두 키를 모두 봄', [G('1,200점'), G('같은 보상'), G('충돌로 적음')]), ('이벤트 번호만', [X('1,400점'), X('또 줌'), X('못 알아봄')]), ('업무 키만', [G('1,200점'), G('같은 보상'), X('못 알아봄')])],
        '', '이벤트 번호와 업무 키를 모두 볼 때와 하나만 볼 때 지갑 점수와 E2, 바뀐 E1의 판정', h=48, first=190)

@figure('te-27-3_읽기만_해도_되나')
def f():
    G, X = lambda t: (t, 'good'), lambda t: (t, 'bad')
    return matrix('클래스로 읽혔다고 맞는 이벤트는 아니에요', '온 JSON', ('Jackson 2 기본', 'Jackson 3 기본', '확인하며 읽기'), [
        ('points가 없음', [X('0점'), G('거절'), G('거절')]), ('"200" (글자)', [X('200점'), X('200점'), G('거절')]), ('200.5', [X('200점'), X('200점'), G('거절')]), ('모르는 필드가 더 있음', [X('거절'), G('200점'), G('200점')])],
        '', '네 가지 JSON을 Jackson 2와 3의 기본 설정, 직접 확인하는 코드로 읽은 결과', h=42, first=200)
