"""7부(24~27장)의 그림. 값은 _실습/기록의 java/DualWrite, BrokerAway, TwoAtOnce, BalanceDrift, SentNotMarked, TwoRelays, Cdc, OldState, Missing, Saga에서 옮겼어요."""
import re

from kf_fig import Figure, figure, flow, hbars, lane, log, matrix, plog, race, state, steps

# ---- 24장 ----
@figure('kf-24-1_한_곳에만_써요')
def f():
    f = Figure('두 곳에 쓰지 말고, 한 곳에 함께 써요', 318, '위는 서비스가 DB와 Kafka에 따로 써서 사이에 틈이 있고, 아래는 반납과 편지를 한 DB 트랜잭션에 적고 릴레이가 Kafka로 나르는 그림')
    f.box(24, 92, 120, 54, '반납 서비스', tone='rest', size=15); f.box(260, 66, 130, 42, 'DB에 반납', tone='main', size=14); f.box(260, 128, 130, 42, 'Kafka에 알림', tone='shared', size=14)
    f.arrow(144, 110, 260, 88, tone='main'); f.arrow(144, 128, 260, 148, tone='rest', dashed=True); f.text(200, 164, '✕', 20, 'bad', True, 'middle')
    f.text(420, 104, '둘 사이에서 꺼지면', 14, 'bad', True); f.text(420, 126, '반납은 됐는데 아무도 몰라요', 14, 'rest')
    f.line(24, 190, 696, 190, 'rest', width=1)
    f.box(24, 230, 120, 54, '반납 서비스', tone='rest', size=15); f.panel(206, 204, 230, 100, 'DB 트랜잭션 하나', 'good')
    f.box(220, 240, 96, 46, '반납', tone='good', size=14); f.box(326, 240, 96, 46, '편지', tone='good', size=14)
    f.arrow(144, 257, 206, 257, tone='good'); f.box(488, 234, 88, 46, '릴레이', tone='main', size=14); f.box(620, 234, 76, 46, 'Kafka', tone='shared', size=14)
    f.arrow(436, 257, 488, 257, tone='main'); f.arrow(576, 257, 620, 257, tone='main'); return f

@figure('kf-24-2_네_방법의_결말')
def f():
    v = re.findall(r'→ 반납 (\d)건, 사건 (\d)건', log('java/DualWrite')); rows = []
    for i, n in enumerate(('DB 먼저', 'Kafka 먼저', '커밋 뒤 콜백', '편지함')):
        rows.append((n, [((f'{a} / {b}') + ('' if a == b else ' 빠짐' if a > b else ' 헛소문'), 'good' if a == b else 'bad') for a, b in v[i * 3:i * 3 + 3]]))
    return matrix('반납 한 건의 결말: DB의 반납 / 토픽의 사건', '', ['사이에서 꺼짐', 'DB가 거절', '브로커가 없음'], rows, '두 숫자가 같으면 어긋나지 않은 거예요', '네 방법과 세 사고마다 DB의 반납 수와 토픽의 사건 수')

@figure('kf-24-3_브로커가_얼어붙은_2초')
def f():
    v = re.findall(r'반납 성공 (\d+)/60, 사건이 빠진 반납 (\d+)건, 반납 없이 나간 사건 (\d+)건\s+DB 연결을 쥔 시간 최대 ([\d,]+)ms', log('java/BrokerAway'))
    rows = []
    for n, (ok, miss, ghost, ms) in zip((('트랜잭션 안에서', '보내고 기다리기'), ('커밋 뒤 콜백', ''), ('편지함', '')), v):
        rows.append((n if n[1] else n[0], [(f'{60 - int(ok)}건', 'good' if ok == '60' else 'bad'), (f'{miss}건', 'good' if miss == '0' else 'bad'), (f'{ghost}건', 'good' if ghost == '0' else 'bad'), (f'{ms}ms', 'good' if int(ms.replace(',', '')) < 200 else 'bad')]))
    return matrix('반납 60건이 오는 동안 브로커를 2초 얼렸어요', '', ['실패한 반납', '빠진 사건', '헛소문', 'DB 연결'], rows, 'DB 연결: 요청 하나가 연결을 쥐고 있던 가장 긴 시간', '세 방법마다 실패한 반납, 빠진 사건, 반납 없이 나간 사건, DB 연결을 쥔 시간', first=170, h=48)

# ---- 25장 ----
@figure('kf-25-1_두_번_물어요')
def f():
    f = Figure('원장 앞에서 두 번 물어요', 300, '사건 ID가 처음인지 먼저 묻고 지급이 처음인지 다시 물어 네 가지 결과로 나누는 그림')
    f.box(24, 78, 150, 60, '반납 사건', sub='E1, A:R1', tone='rest', size=15)
    f.box(240, 78, 180, 60, '같은 사건인가?', sub='수신 기록', tone='main', size=15); f.box(500, 78, 180, 60, '같은 지급인가?', sub='지급 원장', tone='main', size=15)
    f.arrow(174, 108, 240, 108); f.arrow(420, 108, 500, 108); f.text(460, 98, '처음', 13, 'main', anchor='middle')
    f.arrow(300, 138, 260, 206, tone='rest'); f.arrow(360, 138, 400, 206, tone='bad'); f.arrow(540, 138, 480, 206, tone='bad'); f.arrow(590, 138, 540, 206, tone='rest'); f.arrow(640, 138, 652, 206, tone='good')
    f.box(170, 206, 140, 58, '건너뛰기', sub='내용이 같음', tone='rest', size=15); f.box(340, 206, 150, 58, '충돌 보관', sub='내용이 다름', tone='bad', size=15)
    f.box(502, 206, 88, 58, '안 더함', sub='값이 같음', tone='rest', size=14); f.box(602, 206, 98, 58, '200점 지급', sub='처음', tone='good', size=14); return f

@figure('kf-25-2_동시에_두_대')
def f():
    return race('같은 순간에 같은 지급을 처리해요', [
        lane('서버 1', (0, '지급 넣기', '아직 커밋 전', 'main', 'w'), (2, '커밋', '', 'good', 'w')),
        state('고유 키', (0, 2, '서버 1이 잡고 있어요', 'now'), (2, 4, 'A:R1은 지급됨', 'good')),
        lane('서버 2', (1, '지급 넣기', '기다려요', 'now', 'w^'), (3, '0줄', '이미 있어요', 'rest'))],
        4, '서버 1이 되돌리면 서버 2의 지급이 들어가요', '서버 1이 고유 키를 잡은 동안 서버 2의 삽입이 기다리다가 커밋 뒤 0줄을 받는 시간표', left=100)

@figure('kf-25-3_원장과_잔액')
def f():
    v = [int(x.replace(',', '')) for x in re.findall(r'잔액 ([\d,]+)점', log('java/BalanceDrift'))]
    return hbars('원장 합계는 모두 40,000점인데 잔액은', [('늘 더하기', v[0], 'bad', f'{v[0]:,}점. 두 배'), ('읽고 계산해서 쓰기', v[1], 'bad', f'{v[1]:,}점. {40000 - v[1]:,} 사라짐'), ('새로 줄 때만 더하기', v[2], 'good', f'{v[2]:,}점')], '같은 원장에서 잔액을 더하는 세 방법의 결과. 늘 더하면 두 배, 읽고 덮어쓰면 모자라고, 새로 지급했을 때만 DB에서 더하면 맞아요', left=170, right=190)

# ---- 26장 ----
@figure('kf-26-1_폴링과_CDC')
def f():
    f = Figure('편지를 꺼내는 두 가지 길', 300, '위는 릴레이가 편지함 표를 조회해 보내고 보냈음을 적는 폴링, 아래는 DB의 변경 기록을 커넥터가 이어 읽어 보내고 위치를 Kafka에 적는 CDC 그림')
    f.text(24, 78, '폴링: 표를 물어봐요', 14, 'main', True); f.text(24, 194, 'CDC: 변경 기록을 이어 읽어요', 14, 'plan', True)
    for y, a, b, tone, where in ((92, '편지함 표', '릴레이', 'main', '표의 sent_at 칸'), (208, 'DB 변경 기록', 'Debezium', 'plan', 'Kafka의 토픽')):
        f.box(24, y, 140, 50, a, tone='good', size=15); f.box(250, y, 130, 50, b, tone=tone, size=15); f.box(466, y, 100, 50, 'Kafka', tone='shared', size=15)
        f.arrow(164, y + 25, 250, y + 25, tone=tone); f.arrow(380, y + 25, 466, y + 25, tone=tone)
        f.text(250, y + 72, f'어디까지 했나: {where}', 13, 'rest')
    f.text(584, 114, '보내고 나서', 13, 'bad', True); f.text(584, 134, '적기 전에', 13, 'bad', True); f.text(584, 154, '꺼지면 두 번', 13, 'bad', True); f.text(584, 230, '여기도', 13, 'bad', True); f.text(584, 250, '같아요', 13, 'bad', True); return f

@figure('kf-26-2_적기_전에_세_번')
def f():
    v = re.findall(r'토픽 (\d+)줄, "보냈음" (\d+)통', log('java/SentNotMarked'))
    return matrix('편지 20통을 나르는 동안 세 번 죽었어요', '', ['첫 번째', '두 번째', '세 번째', '끝까지'], [
        ('토픽의 줄', [(f'{a}줄', 'main') for a, _ in v]), ('"보냈음"', [(f'{b}통', 'rest' if int(b) < 20 else 'good') for _, b in v]),
        ('차이', [(f'{int(a) - int(b)}', 'bad') for a, b in v])], '차이 3 = 두 번 간 편지. 사건 ID가 같아서 지급은 20건이에요', '릴레이가 죽을 때마다 토픽의 줄 수가 보냈음 표시보다 하나씩 더 많아지는 표', first=130)

@figure('kf-26-3_나눠_가지면')
def f():
    return race('편지를 나눠 가지면 뒤의 묶음이 먼저 갈 수 있어요', [
        lane('릴레이 1', (0, '1~20 잡기', '', 'main'), (3, '1~20 보냄', '늦게', 'bad', 'w')),
        state('토픽', (0, 2, '비어 있음', 'rest'), (2, 3, '21~40', 'now'), (3, 4, '21~40, 1~20', 'bad')),
        lane('릴레이 2', (1, '21~40 잡기', '건너뛰고', 'main'), (2, '21~40 보냄', '', 'now', 'w^'))],
        4, '두 번 간 것은 없지만, 한 자전거의 새 상태 뒤에 옛 상태가 도착해요', '릴레이 둘이 편지를 나눠 잡은 뒤 뒤쪽을 잡은 릴레이가 먼저 보내서 순서가 뒤집히는 시간표', left=100)

@figure('kf-26-4_CDC도_다시_보내요')
def f():
    f = Figure('일꾼을 죽였다 켜면 마지막에 저장한 자리부터', 250, '커넥터가 20통을 보내고 위치를 저장하기 전에 죽은 뒤 다시 켜져 1번부터 25번까지 보내 토픽이 45줄이 되는 그림')
    k = (696 - 24) / 45
    f.text(24, 82, '죽기 전', 14, 'rest', True); f.box(24, 94, 20 * k - 4, 48, '1~20통', tone='main', size=15)
    f.text(32 + 20 * k, 82, '다시 켠 뒤', 14, 'rest', True); f.box(24 + 20 * k, 94, 20 * k - 4, 48, '1~20통 또', tone='bad', size=15); f.box(24 + 40 * k, 94, 5 * k, 48, '21~25', tone='good', size=14)
    f.line(24 + 20 * k - 2, 72, 24 + 20 * k - 2, 160, 'bad', width=3); f.text(24 + 20 * k - 10, 178, '위치는 아직 저장 전이었어요', 14, 'bad', True, 'end')
    f.text(24, 224, '토픽 45줄, 서로 다른 사건 25건, 지급 25건', 15, 'good', True); return f

# ---- 27장 ----
@figure('kf-27-1_상태와_증감')
def f():
    return matrix('도착한 순서 7, 8, 10, 9번', '', ['지도(전체 상태)', '자전거 수(증감)'], [
        ('온 대로', [('9 수리 중', 'bad'), ('6대', 'good')]), ('옛것 버리기', [('10 대여 가능', 'good'), ('7대', 'bad')]), ('번호를 이어서', [('10 대여 가능', 'good'), ('6대', 'good')])],
        '실제: 10 대여 가능, 6대', '도착 순서가 뒤바뀐 사건을 세 방법으로 적용했을 때 상태와 증감의 결과', first=170)

@figure('kf-27-2_빈틈을_봐요')
def f():
    f = Figure('5번이 왔는데 우리는 3번까지예요', 250, '번호 4가 빠진 것을 5가 왔을 때 알아채고 원본에 다시 물어 전체 상태를 받는 그림')
    for i, (n, t) in enumerate((('1', 'good'), ('2', 'good'), ('3', 'good'), ('4', 'bad'), ('5', 'now'))):
        f.box(24 + i * 70, 92, 60, 46, '?' if n == '4' else n, tone=t, size=16, dashed=n == '4')
    f.text(264, 82, '안 옴', 13, 'bad', True, 'middle'); f.arrow(334, 138, 334, 180, tone='now'); f.box(230, 180, 208, 46, '원본에 다시 묻기', tone='main', size=15)
    f.arrow(438, 203, 500, 203, tone='good'); f.box(500, 176, 196, 54, '6번까지, 7대', sub='전체 상태로 바꿔요', tone='good', size=15); f.text(400, 120, '빈틈을 안 보면 6대', 14, 'bad', True); return f

@figure('kf-27-3_세_번_죽은_대여')
def f():
    v = re.findall(r'타고 간 사람 (\d+)명, 결제된 채 못 탄 사람 (\d+)명, 돈을 안 내고 탄 사람 (\d+)명', log('java/Saga'))
    return matrix('대여 30건. 일꾼이 세 번 죽고, 자물쇠가 가끔 답하지 않아요', '', ['타고 감', '돈만 냄', '공짜로 탐'], [
        (('catch에서 환불', '한 번에 처리'), [(f'{v[0][0]}명', 'rest'), (f'{v[0][1]}명', 'bad'), (f'{v[0][2]}명', 'bad')]), (('진행표', '한 단계씩'), [(f'{v[1][0]}명', 'rest'), (f'{v[1][1]}명', 'good'), (f'{v[1][2]}명', 'good')])],
        '자물쇠가 거절한 6명은 환불받았어요', '한 번에 처리하는 방법은 돈만 낸 사람과 공짜로 탄 사람이 남고 진행표 방법은 둘 다 0명인 비교', first=180, h=48)
