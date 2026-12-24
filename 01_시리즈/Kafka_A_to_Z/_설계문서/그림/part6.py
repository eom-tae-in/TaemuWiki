"""6부(20~23장)의 그림. 값은 _실습/기록의 java/StopAt, Restarted, Waiting, Forgotten, LagOne, Transform, Fenced, DbInside, CommitLost와 cli/22-markers에서 옮겼어요."""
import re

from kf_fig import Figure, figure, flow, hbars, lane, log, matrix, plog, race, state, steps

# ---- 20장 ----
@figure('kf-20-1_멈춘_줄이_정해요')
def f():
    f = Figure('두 일 사이에서 멈추면 순서가 결말을 정해요', 262, '위치를 먼저 저장하면 사이에서 멈출 때 지급이 0번이고, 지급을 먼저 하면 사이에서 멈출 때 지급이 2번인 그림')
    for i, (a, b, res, sub, tone) in enumerate((('위치 저장', '200점 지급', '0번', '1,000점', 'bad'), ('200점 지급', '위치 저장', '2번', '1,400점', 'bad'))):
        y = 78 + i * 92
        f.box(24, y, 150, 56, a, tone='main', size=15); f.box(330, y, 150, 56, b, tone='rest', size=15, dashed=True)
        f.line(174, y + 28, 236, y + 28, 'main'); f.text(252, y + 35, '✕', 22, 'bad', True, 'middle'); f.text(252, y + 62, '여기서 꺼짐', 13, 'bad', True, 'middle')
        f.arrow(268, y + 28, 330, y + 28, tone='rest', dashed=True); f.box(540, y, 156, 56, f'지급 {res}', sub=sub, tone=tone, size=16)
    f.text(24, 72, '빠질 수 있어요(at-most-once)', 13, 'rest'); f.text(24, 164, '두 번 할 수 있어요(at-least-once)', 13, 'rest'); return f

@figure('kf-20-2_아홉_결말')
def f():
    v = re.findall(r'지급 (\d)번, 잔액 ([\d,]+)점', log('java/StopAt')); rows = []
    for i, n in enumerate((('저장 먼저', ''), ('지급 먼저', ''), ('지급 먼저', '고유 키 있음'))):
        rows.append((n if n[1] else n[0], [(f'{c}번, {m}점', 'good' if c == '1' else 'bad') for c, m in v[i * 3:i * 3 + 3]]))
    return matrix('아홉 번 죽여 본 결말', '지급 횟수와 잔액', ['시작 전', '두 일 사이', '끝낸 뒤'], rows, '', '세 가지 순서와 세 멈춤 지점마다 지급 횟수와 잔액', first=150, h=46)

@figure('kf-20-3_모든_틈')
def f():
    f = Figure('반납 한 건이 지나는 틈 네 곳', 250, '원본 DB, 보내기, 토픽, 지급, 위치 저장 사이의 네 틈에서 각각 빠짐이나 두 번이 생기고 막는 방법이 다른 그림')
    names = (('반납 DB', 'main'), ('보내기', 'shared'), ('토픽', 'shared'), ('지급 DB', 'good'), ('위치 저장', 'main'))
    for i, (n, t) in enumerate(names):
        f.box(24 + i * 141, 78, 108, 52, n, tone=t, size=15)
        if i: f.arrow(24 + i * 141 - 33, 104, 24 + i * 141, 104, tone='rest')
    for i, (a, b, ch) in enumerate((('빠짐', '편지함', '24장'), ('두 번', '사건 ID', '21장'), ('다시 읽기', '저장한 위치', '17장'), ('두 번', '고유 키', '25장'))):
        x = 148 + i * 141; f.line(x, 112, x, 152, 'bad'); f.text(x, 172, a, 14, 'bad', True, 'middle'); f.text(x, 194, b, 14, 'good', True, 'middle'); f.text(x, 214, ch, 13, 'rest', anchor='middle')
    return f

# ---- 21장 ----
@figure('kf-21-1_알아보는_범위')
def f():
    return steps('브로커가 "아까 그거네"라고 알아보는 때', ('누가 다시 보냈나', '브로커가 보는 이름표', '저장된 줄'), [
        ('클라이언트의\n자동 재시도', '같은 프로듀서, 같은 순번', '1줄', 'good'),
        ('앱이 send를\n한 번 더', '같은 프로듀서, 다음 순번', '2줄', 'bad'),
        ('다시 켠 앱이\n또 보냄', '새 프로듀서, 순번 0', '2줄', 'bad')],
        '', '자동 재시도는 한 줄, 앱의 재호출과 재시작 뒤의 재발행은 두 줄이 되는 비교', widths=(150, 320, 130))

@figure('kf-21-2_순번_검사')
def f():
    f = Figure('파티션의 리더가 프로듀서마다 적어 두는 것', 246, '리더가 프로듀서 P7의 마지막 순번 4를 기억해서 4가 다시 오면 저장하지 않고 5면 저장하고 7이면 거절하는 그림')
    f.box(260, 92, 180, 80, '프로듀서 P7', sub='마지막 순번 4', tone='shared', size=16)
    for i, (n, r, tone) in enumerate((('순번 4', '이미 있어요. 저장 안 함, 성공이라고 답함', 'now'), ('순번 5', '다음 차례예요. 저장', 'good'), ('순번 7', '6이 비었어요. 거절', 'bad'))):
        y = 66 + i * 56; f.box(24, y, 120, 40, n, tone=tone, size=15); f.arrow(144, y + 20, 260, 112 + i * 20, tone=tone)
        f.arrow(440, 112 + i * 20, 480, y + 20, tone=tone)
        a, _, b = r.partition('. '); f.text(488, y + 16, a + '.', 14, tone, True); f.text(488, y + 36, b, 13, 'rest')
    return f

# ---- 22장 ----
@figure('kf-22-1_열린_트랜잭션_뒤')
def f():
    f = Figure('확정된 것만 읽는 쪽은 열린 트랜잭션 앞에서 기다려요', 254, '파티션에 열린 트랜잭션의 T1과 상관없는 P2가 있을 때 모두 읽기는 끝 2까지, 확정된 것만 읽기는 0에서 멈추는 그림')
    at = plog(f, 190, 126, [('T1', 'now'), ('P2', 'good')], cw=130, name='파티션')
    f.text(at(0), 116, '아직 열림', 13, 'now', True, 'middle'); f.text(at(1), 116, '상관없는 레코드', 13, 'good', True, 'middle')
    f.line(190, 92, 190, 184, 'bad', width=3); f.text(24, 84, '확정된 것만 읽는 쪽의 끝: 0', 14, 'bad', True)
    f.line(450, 92, 450, 184, 'main', width=3); f.text(462, 84, '모두 읽는 쪽의 끝: 2', 14, 'main', True)
    f.text(24, 232, 'P2는 이미 저장됐지만 T1의 결말이 날 때까지 못 봐요', 14, 'rest'); return f

@figure('kf-22-2_시간표')
def f():
    return race('같은 파티션을 두 방법으로 읽어요', [
        lane('프로듀서', (0, 'T1을 보냄', '트랜잭션 안', 'now', 'w'), (1, 'P2를 보냄', '트랜잭션 밖', 'main', 'w'), (3, '취소', '', 'bad', 'w')),
        state('모두 읽기', (0, 1, 'T1', 'now'), (1, 4, 'T1, P2', 'bad')),
        state('확정된 것만', (0, 3, '아무것도 안 보임', 'rest'), (3, 4, 'P2', 'good'))],
        4, '', '트랜잭션이 열려 있는 동안 확정된 것만 읽기는 아무것도 못 보고 취소 뒤 P2만 보는 시간표', left=112)

@figure('kf-22-3_표시도_자리를_차지해요')
def f():
    f = Figure('표시도 번호를 하나 차지해요', 226, '확정한 레코드, COMMIT 표시, 취소한 레코드, ABORT 표시, 평범한 레코드가 오프셋 0부터 4까지 차지하는 그림')
    at = plog(f, 60, 92, [('200점', 'good'), ('COMMIT', 'plan'), ('200점', 'bad'), ('ABORT', 'plan'), ('평범', 'main')], cw=104, name='', size=14, end=False)
    f.text(at(0), 84, '보여요', 13, 'good', True, 'middle'); f.text(at(2), 84, '안 보여요', 13, 'bad', True, 'middle'); f.text(at(1), 84, '표시', 13, 'plan', True, 'middle'); f.text(at(3), 84, '표시', 13, 'plan', True, 'middle'); f.text(at(4), 84, '보여요', 13, 'main', True, 'middle')
    f.text(24, 202, '끝 번호는 5인데 확정된 것만 읽으면 두 건이에요', 14, 'rest'); return f

# ---- 23장 ----
@figure('kf-23-1_함께_확정')
def f():
    f = Figure('결과와 읽은 위치를 한 봉투에 넣어요', 280, 'Kafka 트랜잭션 안에는 결과 레코드와 입력 그룹의 위치가 함께 들어가고 외부 DB와 HTTP 호출은 밖에 있는 그림')
    f.panel(24, 62, 420, 200, 'Kafka 트랜잭션', 'good')
    f.box(44, 104, 180, 60, '결과 레코드', sub='출력 토픽', tone='good', size=15); f.box(244, 104, 180, 60, '읽은 위치', sub='__consumer_offsets', tone='good', size=15)
    f.text(234, 200, '함께 확정되거나, 함께 취소돼요', 14, 'good', True, 'middle'); f.text(234, 226, '같은 클러스터 안에서만', 13, 'rest', anchor='middle')
    f.panel(476, 62, 220, 200, '트랜잭션 밖', 'bad')
    for i, (n, s) in enumerate((('지급 DB', '고유 키'), ('영수증 HTTP', '중복 방지 키'), ('잠금장치', '상태 조회'))): f.box(492, 96 + i * 54, 188, 46, n, sub=s, tone='bad', size=14)
    return f

@figure('kf-23-2_세_번_죽여도')
def f():
    v = re.findall(r'적힌 줄 (\d+), 확정된 줄 (\d+), 두 번 나온 대여 (\d+)건', log('java/Transform'))
    return hbars('60건을 바꾸는 동안 세 번 죽였어요', [('보내고 저장', int(v[0][1]), 'bad', f'{v[0][1]}줄. {v[0][2]}건이 두 번'), ('트랜잭션, 적힌 줄', int(v[1][0]), 'rest', f'{v[1][0]}줄'), ('트랜잭션, 확정된 줄', int(v[1][1]), 'good', f'{v[1][1]}줄')], '트랜잭션 없이는 75줄이 보이고, 트랜잭션으로 묶으면 75줄이 적혀도 확정된 줄은 60인 비교', left=170, right=180)

@figure('kf-23-3_DB는_남아요')
def f():
    return race('Kafka 트랜잭션을 취소해도 DB는 그대로예요', [
        state('지급 원장', (0, 1, '1,000점', 'rest'), (1, 3, '1,200점', 'good'), (3, 4, '1,400점', 'bad')),
        lane('보상 서비스', (1, '지급', 'DB 커밋', 'main', 'w'), (2, '취소', 'Kafka만', 'now'), (3, '또 지급', '다시 읽어서', 'bad', 'w')),
        state('읽은 위치', (0, 4, '0. 취소됐으니 다시 읽어요', 'rest'))],
        4, '', 'DB에 지급을 커밋한 뒤 Kafka 트랜잭션만 취소하면 다시 읽을 때 두 번 지급되는 시간표', left=112, now=3)

@figure('kf-23-4_옛_프로듀서')
def f():
    return race('새 프로듀서가 켜지면 옛것은 끝이에요', [
        lane('옛 프로듀서', (0, '트랜잭션 염', '한 건 보냄', 'main', 'w'), (2, '확정하려 함', '', 'bad', 'x')),
        state('번호표', (0, 1, 'epoch 0', 'main'), (1, 4, '더 큰 epoch', 'good')),
        lane('새 프로듀서', (1, '같은 ID로 시작', '옛 트랜잭션 취소', 'good', 'w^'), (3, '새로 확정', '', 'good'))],
        4, '', '같은 트랜잭션 ID로 새 프로듀서가 시작하면 epoch이 커지고 옛 프로듀서의 확정이 거절되는 시간표', left=112, now=2)
