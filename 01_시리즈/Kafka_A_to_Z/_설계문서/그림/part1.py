"""1부(00~03장)의 그림. 값은 _실습/기록의 cli/00-*, first/LedgerProbe, java/FourWays, java/SameAddress, docker/listeners에서 옮겼어요."""
import re

from kf_fig import G, N, X, Figure, figure, flow, hbars, lane, log, matrix, plog, race, state, steps

# ---- 00장 ----
@figure('kf-00-1_지급하고_적기_전에_꺼짐')
def f():
    return race('200점을 준 뒤, 읽은 위치를 적기 전에 꺼졌어요', [
        lane('보상 서버', (0, 'E1 읽음', '', 'main'), (1, '200점 지급', '', 'good', 'w'), (2, '꺼짐', '', None)),
        state('DB 잔액', (0, 1, '1,000', 'rest'), (1, 4, '1,200', 'good'), (4, 5, '1,400', 'bad')),
        lane('다시 켠 서버', (3, 'E1 또 읽음', '', 'main', 'r'), (4, '또 지급', '', 'bad', 'w^')),
        state('저장한 위치', (0, 5, '0 (다음에 읽을 번호)', 'shared'))],
        5, '', '보상 서버가 E1을 읽어 200점을 지급하고 위치를 저장하기 전에 꺼진 뒤, 다시 켠 서버가 저장된 위치 0부터 E1을 또 읽어 1,400점이 되는 시간표', left=118, now=4)

@figure('kf-00-2_여섯_번_봐도_세_줄')
def f():
    f = Figure('여섯 번 봤지만 적힌 줄은 셋이에요', 268, '파티션 0에 E1 200점, E2 200점, E1 900점이 번호 0, 1, 2로 적혀 있고 두 번 읽어도 끝 번호가 3인 그림')
    plog(f, 130, 112, ['E1, 200', 'E2, 200', 'E1, 900'], cw=136, name='파티션 0', marks=[(3, '끝 번호 3', 'shared', 'top')])
    for i, t in enumerate(('첫 번째 읽기', '두 번째 읽기')):
        y = 192 + i * 34; f.text(24, y + 5, t, 14, 'plain', True); f.arrow(130, y, 536, y, tone='main')
        f.text(548, y + 5, '0, 1, 2', 14, 'main', True)
    return f

@figure('kf-00-3_또_읽기와_또_보내기')
def f():
    f = Figure('또 읽으면 그대로, 또 보내면 한 줄이 늘어요', 262, '같은 레코드를 두 번 읽으면 줄이 하나이고 같은 내용을 두 번 보내면 줄이 둘인 비교')
    for x, t, s, tone in ((24, '같은 자리를 두 번 읽기', '끝 번호 1', 'good'), (372, '같은 내용을 두 번 보내기', '끝 번호 2', 'bad')):
        f.panel(x, 62, 324, 172, t, tone); f.text(x + 14, 218, s, 14, tone, True)
    for i in range(2): f.text(62 + i * 0, 120 + i * 22, ('읽음', '또 읽음')[i], 14, 'rest')
    f.box(150, 106, 90, 44, 'E1, 200', tone='main', size=14); f.text(195, 168, '0', 13, 'rest', anchor='middle')
    f.box(410, 106, 110, 44, 'E1, 200', tone='main', size=14); f.box(526, 106, 110, 44, 'E1, 200', tone='bad', size=14)
    f.text(465, 168, '0', 13, 'rest', anchor='middle'); f.text(581, 168, '1', 13, 'rest', anchor='middle')
    return f

@figure('kf-00-4_세_문제_세_열쇠')
def f():
    return steps('겉모습은 모두 "두 번"이지만 볼 것이 달라요', ('온 것', '무슨 일인가', '알아보는 값'), [
        ('E1, 200\n또 옴', '같은 줄을 다시 읽었어요\n번호가 처음과 같아요', '사건 ID E1', 'main'),
        ('E2, 200', '새 이름으로 온 같은 반납\n대여는 여전히 R1', '지급 키 A, R1', 'shared'),
        ('E1, 900', '이름은 같은데 금액이 달라요\n자동으로 고르면 안 돼요', '본문 비교', 'bad')],
        '', '같은 줄의 재독, 다른 ID의 같은 반납, 같은 ID의 다른 금액을 각각 사건 ID, 지급 키, 본문 비교로 알아보는 그림', widths=(110, 330, 160))

# ---- 01장 ----
FOUR = log('java/FourWays')
def ms(head): return int(re.search(re.escape(head) + r'\]\n  A:R1 응답\s+(\d+) ms', FOUR)[1])
@figure('kf-01-1_손님이_기다린_시간')
def f():
    a, b, c = ms('응답 전에 모두 처리'), ms('DB 작업 테이블'), ms('Kafka에 적기')
    return hbars('손님이 반납 버튼을 누르고 기다린 시간', [('응답 전에 모두 처리', a, 'bad', f'{a} ms'), ('DB 작업 테이블에 적기', b, 'good', f'{max(b, 1)} ms 이하'), ('Kafka에 적기', c, 'good', f'{c} ms')],
                 '응답 전에 보상과 푸시까지 처리한 경우와 할 일만 적어 둔 두 경우의 응답 시간 막대', left=190)

@figure('kf-01-2_지금과_나중')
def f():
    f = Figure('반납이 끝나야 답하고, 나머지는 따로 흘러요', 292, '반납 확정까지가 응답 전이고 보상, 통계, 알림은 응답 뒤에 각자 처리되는 그림')
    f.box(24, 128, 130, 60, '반납 요청', tone='main'); f.arrow(154, 158, 190, 158, tone='main')
    f.box(190, 128, 150, 60, '반납 저장', sub='여기까지가 응답 전', tone='good'); f.arrow(340, 158, 376, 158, tone='main')
    f.box(376, 128, 110, 60, '반납 기록', tone='shared')
    for i, (t, s, tone) in enumerate((('보상 200점', '몇 초 안에', 'main'), ('통계', '오늘 안에', 'plain'), ('푸시 알림', '실패해도 됨', 'plain'))):
        y = 62 + i * 76; f.arrow(486, 158, 530, y + 30, tone='shared'); f.box(530, y, 166, 60, t, sub=s, tone=tone)
    return f

@figure('kf-01-3_끝낸_뒤에_남는_것')
def f():
    return matrix('끝낸 일이 남아 있어야 나중에 온 서비스도 읽어요', '', ('실패 책임', '끝낸 뒤', '새 구독자'), [
        (('동기 호출', '바로 부르기'), [N('부른 쪽'), N('안 남음'), X('다시 부르기')]),
        (('DB 작업 테이블', '할 일 목록'), [G('일꾼'), N('지우면 없음'), X('못 봄')]),
        (('작업 큐', '하나씩 가져감'), [G('일꾼'), N('확인하면 없음'), X('못 봄')]),
        (('이벤트 로그', 'Kafka'), [G('각 그룹'), G('기간만큼 남음'), G('처음부터')])],
        '', '동기 호출, DB 작업 테이블, 작업 큐, 이벤트 로그의 실패 책임, 끝낸 뒤 남는 것, 새 구독자가 볼 수 있는지 비교', first=180, h=48)

# ---- 02장 ----
@figure('kf-02-1_레코드의_칸')
def f():
    f = Figure('레코드 하나에는 이런 칸이 있어요', 326, '보낸 쪽이 적는 key, value, headers, timestamp와 저장될 때 정해지는 topic, partition, offset을 나눈 그림')
    f.panel(24, 60, 396, 246, '보낸 쪽이 적어요', 'main')
    for i, (k, v, s) in enumerate((('key', 'A:R1', '어느 줄로 갈까'), ('value', 'E1,200', '무슨 일이 있었나'), ('headers', 'correlation-id', '봉투에 붙인 쪽지'), ('timestamp', '반납한 때', '설정에 따라 달라요'))):
        y = 98 + i * 50; f.text(40, y + 26, k, 14, 'plain', code=True); f.box(132, y, 128, 40, v, tone='main', size=14); f.text(272, y + 26, s, 13, 'rest')
    f.panel(440, 60, 256, 246, '저장된 자리', 'shared')
    for i, (k, v, s) in enumerate((('topic', 'lab06-returns', ''), ('partition', '0', ''), ('offset', '0', ''))):
        y = 98 + i * 50; f.text(456, y + 26, k, 14, 'plain', code=True); f.box(548, y, 134, 40, v, tone='shared', size=14)
    f.text(456, 276, '번호는 브로커가 매겨요', 13, 'rest')
    return f

@figure('kf-02-2_이름표의_수명')
def f():
    return matrix('이름표마다 살아남는 때가 달라요', '', ('다시 읽기', '다시 발행', '토픽 새로 만들기'), [
        (('물리 위치', '토픽, 파티션, 오프셋'), [G('같음'), X('바뀜'), X('남의 것이 됨')]),
        (('사건 ID', 'A, E1'), [G('같음'), G('같아야 함'), G('같음')]),
        (('대여 ID', 'A, R1'), [G('같음'), G('같음'), G('같음')])],
        '', '물리 위치, 사건 ID, 대여 ID가 재독, 재발행, 토픽 재생성 뒤에도 같은 것을 가리키는지 비교', first=180, h=50)

@figure('kf-02-3_같은_자리_다른_사건')
def f():
    f = Figure('토픽을 새로 만들자 같은 자리에 다른 사건이 있어요', 246, '토픽을 지우고 같은 이름으로 다시 만들면 파티션 0 오프셋 0에 E1 대신 E7이 놓이는 전과 후')
    for x, t, e, r, tone in ((24, '처음 만든 토픽', 'E1, 200', '처리', 'good'), (372, '다시 만든 토픽', 'E7, 200', '이미 했다며 버림', 'bad')):
        f.panel(x, 62, 324, 162, t, 'shared'); f.box(x + 20, 104, 120, 46, e, tone='main'); f.text(x + 80, 168, '파티션 0, 오프셋 0', 13, 'rest', anchor='middle')
        f.arrow(x + 140, 127, x + 176, 127); f.box(x + 176, 104, 132, 46, r, tone=tone, size=14); f.text(x + 20, 206, '위치로 거르는 소비자', 13, 'rest')
    f.arrow(348, 127, 372, 127, tone='rest')
    return f

# ---- 03장 ----
@figure('kf-03-1_안내_데스크')
def f():
    f = Figure('처음 붙은 주소는 안내 데스크예요', 318, '클라이언트가 127.0.0.1:19092로 붙어 브로커 주소 목록을 받고, 돌려받은 localhost:9092로 다시 붙으려다 실패하는 그림')
    f.panel(24, 62, 210, 232, '내 프로그램', 'main'); f.panel(486, 62, 210, 232, '브로커 1', 'shared')
    for i, (t, s, tone, back) in enumerate((('127.0.0.1:19092로 연결', '처음 적은 주소', 'main', False), ('"localhost:9092로 오세요"', '돌려받은 주소', 'shared', True), ('localhost:9092로 연결', '아무도 없는 문', 'bad', False))):
        y = 132 + i * 62
        f.arrow(486 if back else 234, y, 234 if back else (486 if i == 0 else 400), y, tone=tone, dashed=i == 2)
        f.text(360 if i < 2 else 317, y - 10, t, 14, tone, True, 'middle'); f.text(40, y + 5, s, 14, 'rest')
    f.text(412, 262, '✕', 19, 'bad', True)
    f.text(502, 130, '실제로 열린 문', 14, 'plain'); f.text(502, 152, '127.0.0.1:19092', 13, 'good', code=True)
    return f

@figure('kf-03-2_문을_둘로')
def f():
    f = Figure('오는 곳마다 다른 문을 열고, 그 문의 주소를 알려 줘요', 262, '내 컴퓨터는 HOST 문으로 들어와 127.0.0.1:19092를 돌려받고 이웃 컨테이너는 DOCKER 문으로 들어와 broker:9092를 돌려받는 그림')
    f.panel(452, 62, 244, 176, '브로커 1', 'shared')
    for i, (who, door, addr) in enumerate((('내 컴퓨터', 'HOST', '127.0.0.1:19092'), ('이웃 컨테이너', 'DOCKER', 'broker:9092'))):
        y = 104 + i * 66; f.box(24, y, 150, 50, who, tone='main'); f.arrow(174, y + 16, 468, y + 16, tone='main'); f.arrow(468, y + 36, 174, y + 36, tone='good')
        f.box(468, y, 212, 50, door, tone='plan'); f.text(321, y + 9, '연결', 13, 'main', anchor='middle'); f.text(321, y + 54, addr, 13, 'good', code=True, anchor='middle')
    return f

@figure('kf-03-3_어디서_막혔나')
def f():
    return steps('앞에서부터 하나씩 확인해요', ('묻는 것', '보는 법', '아니면'), [
        ('처음 주소에\n닿나?', '이름 풀이와 포트 연결', '주소, 방화벽', 'bad'),
        ('무엇을\n돌려받나?', '브로커가 준 주소 목록', 'advertised\n.listeners', 'bad'),
        ('그 주소가\n나에게 닿나?', '프로그램이 도는 자리에서 확인', '문을 나누기', 'bad'),
        ('리더가 있나?', '토픽의 파티션별 리더', '브로커 상태', 'bad')],
        '', '처음 주소, 돌려받은 주소, 그 주소의 도달 여부, 리더를 차례로 확인하는 진단 순서', widths=(130, 320, 150))
