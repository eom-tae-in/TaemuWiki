"""8부(28~31장)의 그림. 값은 _실습/기록의 spring/WhenSaved, HandOff, OutOfOrderAck, SecondFails, TwoCommits, ListenerTx, AfterCommitKt, WhoCatches, CancelledKt, SuspendOrderKt에서 옮겼어요."""
import re

from kf_fig import Figure, figure, history, lane, log, matrix, plog, race, state, table

# ---- 28장 ----
@figure('kf-28-1_세_겹')
def f():
    f = Figure('바깥 겹을 쓸수록 내가 쓰는 코드가 줄어요', 330, 'KafkaConsumer를 리스너 컨테이너가 감싸고 그것을 Spring Boot가 감싸며 각 겹이 대신하는 일을 적은 그림')
    f.panel(24, 56, 672, 206, 'Spring Boot', 'good'); f.text(44, 106, '설정 읽기', 14, 'good'); f.text(44, 130, '빈 만들기', 14, 'good'); f.text(44, 154, '켜고 끄기', 14, 'good')
    f.panel(170, 84, 508, 164, '리스너 컨테이너', 'main'); f.text(190, 134, 'poll 되풀이', 14, 'main'); f.text(190, 158, '스레드', 14, 'main'); f.text(190, 182, '위치 저장', 14, 'main'); f.text(190, 206, '실패 처리', 14, 'main')
    f.box(330, 122, 150, 104, 'KafkaConsumer', sub='브로커와 통신', tone='shared', size=15); f.box(530, 122, 130, 104, '내 메서드', sub='한 건 처리', tone='now', size=15)
    f.arrow(480, 174, 530, 174, tone='main')
    f.note('겹이 늘어도 맨 안의 클라이언트는 그대로예요'); return f

@figure('kf-28-2_설정이_가는_길')
def f():
    f = Figure('application.yml의 값은 두 갈래로 흘러가요', 300, '설정이 ProducerFactory를 거쳐 KafkaTemplate으로, ConsumerFactory와 컨테이너 팩토리를 거쳐 리스너로 가는 그림')
    f.box(24, 134, 130, 56, 'application.yml', tone='rest', size=14)
    f.box(204, 76, 150, 50, 'ProducerFactory', tone='shared', size=14); f.box(404, 76, 130, 50, 'KafkaTemplate', tone='main', size=14); f.box(580, 76, 116, 50, 'send()', tone='now', size=14)
    f.box(204, 176, 150, 50, 'ConsumerFactory', tone='shared', size=14); f.box(404, 176, 130, 50, '컨테이너 팩토리', tone='main', size=14); f.box(576, 176, 122, 50, '@KafkaListener', tone='now', size=13)
    f.arrow(154, 150, 204, 104, tone='rest'); f.arrow(154, 174, 204, 200, tone='rest'); f.arrow(354, 101, 404, 101); f.arrow(534, 101, 580, 101); f.arrow(354, 201, 404, 201); f.arrow(534, 201, 576, 201)
    f.line(90, 190, 90, 256, 'good'); f.line(90, 256, 469, 256, 'good'); f.arrow(469, 256, 469, 226, tone='good')
    f.text(110, 276, 'listener.* 값은 여기로', 13, 'good', True); f.text(279, 70, '서버에 프로듀서 하나', 13, 'rest', False, 'middle'); f.text(638, 246, '스레드마다', 13, 'rest', False, 'middle'); f.text(638, 264, '소비자 하나', 13, 'rest', False, 'middle'); return f

@figure('kf-28-3_내_팩토리')
def f():
    v = re.findall(r'(\w+)\s+ack-mode=(\w+)\s+concurrency=(\d)', log('spring/MyOwnFactory'))
    t = lambda x, want: (x, 'good' if x == want else 'bad')
    return matrix('yml에는 record와 3이라고 적었어요', '', ['ack-mode', 'concurrency'], [
        (n, [t(a, 'RECORD'), t(c, '3')]) for n, (_, a, c) in zip(('팩토리를 새로 만듦', 'Boot의 도우미를 씀', '필요한 빈만 더함'), v)],
        '첫 줄은 오류도 경고도 없이 기본값으로 돌아갔어요', '컨테이너 팩토리를 만드는 세 방법마다 실제로 쓰인 ack-mode와 concurrency', first=220)

# ---- 29장 ----
@figure('kf-29-1_언제_저장되나')
def f():
    rows = []
    for name, key in (('RECORD', 'record '), ('BATCH (기본값)', 'batch'), ('MANUAL', 'manual '), ('MANUAL_IMMEDIATE', 'manual_immediate'), ('자동 커밋 0.1초', '자동')):
        line = next(l for l in log('spring/WhenSaved').splitlines() if l.startswith(key))
        cells = re.findall(r'없음|\b\d\b', line)[-5:]
        rows.append((name, [(c, 'rest' if c == '없음' else 'good') for c in cells]))
    return matrix('네 건을 처리하는 동안 저장된 위치', '시작할 때', ['1건째', '2건째', '3건째', '4건째', '끝난 뒤'], rows, '세 방식은 네 건을 다 끝내야 저장해요. 그 전에 죽으면 네 건이 다시 와요', '위치 저장 방식마다 한 건씩 처리할 때 저장된 위치가 언제 바뀌는지 보이는 표', first=180, h=36)

@figure('kf-29-2_넘기고_반환')
def f():
    v = re.findall(r'죽기 직전: 저장된 위치 (\d+), 지급 (\d+)건\s+.*?새로 받은 것 (\d+)건.*?지급 (\d+)건\s+반납 10건 중 지급 안 된 것 (\d+)건', log('spring/HandOff'), re.S)
    f = Figure('일을 넘기고 바로 반환하면 저장이 앞서가요', 300, '일을 넘기고 반환한 리스너는 위치가 10까지 저장됐지만 일은 4건만 끝나 6건이 사라지고, 결과를 돌려준 리스너는 끝난 곳까지만 저장되는 그림')
    for y, name, (saved, paid, again, done, lost) in ((92, '넘기고 반환', v[0]), (196, '결과를 돌려줌', v[1])):
        f.text(24, y + 26, name, 14, 'plain', True); s, p = int(saved), int(paid)
        x = plog(f, 170, y, [(str(i + 1), 'good' if i < p else ('bad' if i < s else 'rest')) for i in range(10)], cw=52, h=40, end=False, numbers=False)
        cx = 170 + s * 52
        f.line(cx, y - 14, cx, y + 54, 'now', width=3); f.text(cx - 6, y - 18, f'저장된 위치 {s}', 13, 'now', True, 'end')
        f.text(170, y + 62, f'다시 켜도 {again}건만 와요. {lost}건은 영영 지급 안 됨' if int(lost) else f'다시 켜면 {again}건이 와요. 10건 모두 지급', 14, 'bad' if int(lost) else 'good', True)
    f.text(24, 288, '초록 = 지급이 끝남, 빨강 = 끝나지 않았는데 저장됨', 13, 'rest'); return f

@figure('kf-29-3_거꾸로_간_위치')
def f():
    a, b = log('spring/OutOfOrderAck').split('[async-acks=true]')
    g = lambda s: re.findall(r'끝남 → 저장된 위치 (\w+)', s)
    c = lambda x, bad: ('없음' if x == 'null' else x, bad)
    return matrix('세 번째 일이 먼저 끝났어요', '', ['E3 끝남', 'E2 끝남', 'E1 끝남'], [
        (('async-acks 끔', '끝난 대로 저장'), [c(x, 'bad') for x in g(a)]), (('async-acks 켬', '앞이 끝날 때까지 참음'), [c(g(b)[0], 'rest'), c(g(b)[1], 'rest'), c(g(b)[2], 'good')])],
        '저장된 위치예요. 끄면 앞질렀다가 거꾸로 돌아가요', '완료 순서가 뒤집혔을 때 asyncAcks를 끄면 3, 2, 1로 저장되고 켜면 마지막에 3으로 저장되는 표', first=200, h=48)

@figure('kf-29-4_다시_오는_범위')
def f():
    return matrix('두 번째에서 실패하면 어디부터 다시 올까요?', '', ['예외를 던짐', '프로세스가 죽음'], [
        ('RECORD', [('2번부터', 'good'), ('2번부터', 'good')]), ('BATCH (기본값)', [('2번부터', 'good'), ('1번부터', 'bad')])],
        '예외는 오류 처리기가 끝난 것까지 저장해 줘요. 죽으면 그럴 틈이 없어요', '저장 방식 두 가지와 실패 두 가지마다 다시 오는 첫 번호', first=190, h=46)

# ---- 30장 ----
@figure('kf-30-1_두_커밋_사이')
def f():
    v = re.findall(r'^(.{4,}?)\s{2,}(RETURNED|RIDING)\s+(\d)건\s+(\S+)', log('spring/TwoCommits'), re.M)
    f = Figure('@Transactional 하나에 커밋은 두 번이에요', 262, 'DB 커밋이 먼저 끝나고 Kafka 커밋이 뒤따르며 그 사이에서 실패하면 DB만 바뀌는 그림')
    f.panel(24, 62, 330, 96, '@Transactional 메서드', 'main'); f.box(40, 96, 140, 46, 'DB 바꾸기', tone='main', size=14); f.box(196, 96, 142, 46, 'Kafka로 보내기', tone='main', size=14)
    f.box(400, 90, 100, 52, 'DB 커밋', tone='good', size=15); f.box(590, 90, 106, 52, 'Kafka 커밋', tone='shared', size=14); f.arrow(354, 116, 400, 116); f.arrow(500, 116, 590, 116, tone='bad')
    f.text(545, 104, '틈', 15, 'bad', True, 'middle'); f.line(545, 124, 545, 172, 'bad', width=2)
    f.text(545, 192, '여기서 실패하면', 14, 'bad', True, 'middle'); f.text(545, 214, 'DB는 반납, 토픽은 0건', 14, 'bad', True, 'middle'); f.text(24, 192, '여기서 실패하면 둘 다 없던 일이 돼요', 14, 'good', True); f.text(24, 244, '두 커밋을 하나로 만드는 장치는 없어요. 순서만 정해져 있어요', 14, 'rest'); return f

@figure('kf-30-2_어디서_실패했나')
def f():
    rows = []
    for l in log('spring/TwoCommits').splitlines()[1:]:
        m = re.match(r'(.+?)\s{2,}(RETURNED|RIDING)\s+(\d)건\s+(\S+)', l)
        if not m: continue
        same = (m[2] == 'RETURNED') == (m[3] == '1')
        rows.append((m[1].replace('DB 커밋 뒤 Kafka 커밋이 실패', 'Kafka 커밋이 실패'), [('반납됨' if m[2] == 'RETURNED' else '그대로', 'good' if same else 'bad'), (m[3] + '건', 'good' if same else 'bad')]))
    return matrix('어디서 실패했나에 따라 남는 것', '', ['DB', '토픽'], rows, '빨간 줄은 반납됐는데 아무도 몰라요', '트랜잭션 메서드의 다섯 결말마다 DB와 토픽에 남은 것', first=230, h=36)

@figure('kf-30-3_막힌_프로듀서')
def f():
    f = Figure('Kafka 커밋이 막히면 뒤의 두 건까지 건너뛰어요', 262, '첫 건의 Kafka 커밋이 펜싱으로 막히자 같은 묶음의 두 건은 불리지 않고 저장된 위치도 없는 그림')
    plog(f, 24, 92, [('R1', 'now'), ('R2', 'bad'), ('R3', 'bad')], cw=110, h=46, end=False)
    f.text(24, 174, 'R1: DB에는 지급됨', 14, 'now', True); f.text(24, 196, 'Kafka 커밋은 막힘', 14, 'now', True); f.text(190, 174, 'R2, R3: 부르지도 않음', 14, 'bad', True); f.text(190, 196, '다시 켤 때까지 안 와요', 14, 'bad', True)
    f.box(420, 86, 276, 58, '기본: 계속 poll', sub='앞자리는 이미 지나쳤어요', tone='bad', size=15); f.box(420, 162, 276, 58, '멈췄다가 다시 켜기', sub='저장된 위치부터 세 건 모두', tone='good', size=15); f.text(420, 248, 'stopContainerWhenFenced = true', 14, 'good', True); return f

@figure('kf-30-4_커밋_뒤와_편지함')
def f():
    a, b = log('spring/AfterCommitKt').split('[보낼 편지함]')
    def row(s):
        sent = re.search(r'토픽에 있음\s+\[(.*?)\]', s)[1].split(', ')
        return [('도착' if r in sent else '빠짐', 'good' if r in sent else 'bad') if r != 'R2' else ('안 보냄', 'good') for r in ('R1', 'R2', 'R3', 'R4')]
    return matrix('커밋 뒤에 보내기와 보낼 편지함', '', ['정상', '업무 예외', '브로커 거절', '커밋 뒤 죽음'], [('AFTER_COMMIT', row(a)), ('편지함', row(b))],
        '브로커가 거절했을 때도 부른 쪽은 두 방법 모두 "성공"을 봤어요', '네 상황마다 커밋 뒤 보내기는 두 번 빠지고 편지함은 모두 도착한 표', first=160, h=46)

# ---- 31장 ----
@figure('kf-31-1_누가_잡나')
def f():
    rows = []
    for l in log('spring/WhoCatches').splitlines():
        m = re.match(r'(.+?)\s{2,}((?:(?:통과|잡음)\s*){6})$', l)
        if m and m[1] != '없음': rows.append(({'계산': ('계산 실수', ''), '변환기': ('변환기 어긋남', ''), '파티션 수': ('파티션 수 다름', ''), '빠진 토픽': ('토픽 안 만듦', ''), '저장 먼저': ('저장 먼저', '')}[m[1]][0], [('잡음', 'good') if c == '잡음' else ('·', 'rest') for c in m[2].split()]))
    return matrix('버그 다섯 개를 심고 시험 여섯 가지를 돌렸어요', '', ['단위', 'Topology', '내장', '컨테이너', '실습', '죽이기'], rows, '어느 하나로 다섯 개를 모두 잡지 못해요', '버그 다섯 종류마다 어떤 시험이 잡았는지 보이는 표', first=150, h=38)

@figure('kf-31-2_기다리기만_취소')
def f():
    f = Figure('취소한 것은 기다리기예요. 보내기가 아니에요', 250, '코루틴이 0.05초 뒤 기다리기를 포기했지만 프로듀서는 0.3초 뒤 레코드를 보내 토픽에 1건이 쌓이는 시간표')
    x = lambda ms: 150 + ms * 1.35
    f.text(24, 96, '코루틴', 14, 'plain', True); f.box(x(0), 74, x(50) - x(0), 38, '', tone='main'); f.text(x(50) + 10, 98, '0.05초에 포기 ✕', 14, 'bad', True)
    f.text(24, 156, '프로듀서', 14, 'plain', True); f.box(x(0), 134, x(300) - x(0), 38, '버퍼에서 0.3초 모으기', tone='rest', size=14); f.box(x(300) + 3, 134, 76, 38, '보냄', tone='good', size=14)
    f.line(x(0), 196, 690, 196, 'rest', width=1.5); f.text(x(0), 216, '0초', 13, 'rest'); f.text(x(300), 216, '0.3초', 13, 'rest', False, 'middle'); f.text(24, 240, '토픽에는 1건이 남아요. "취소했으니 안 갔다"고 다시 보내면 두 건', 14, 'bad', True); return f

@figure('kf-31-3_suspend의_순서')
def f():
    f = Figure('suspend 리스너는 앞의 일을 기다리지 않아요', 330, '보통 리스너는 E1, E2, E3 차례로 끝나고 suspend 리스너는 함께 시작해서 E3, E2, E1 차례로 끝나는 시간표')
    f.text(24, 74, 'fun on(v)', 14, 'main', True); history(f, 130, 690, 84, 960, [('', 0, 600, 'E1', 'main', None), ('', 600, 900, 'E2', 'main', None), ('', 900, 958, 'E3', 'main', None)], h=24)
    f.text(24, 206, 'suspend', 14, 'now', True); f.text(24, 226, 'fun on(v)', 14, 'now', True); history(f, 130, 690, 196, 960, [('', 0, 600, 'E1', 'now', None), ('', 4, 300, 'E2', 'now', None), ('', 8, 66, 'E3', 'now', None)], h=24)
    f.text(24, 318, '끝난 순서 E3, E2, E1. 저장된 위치는 E1이 끝난 뒤에야 3이 돼요', 14, 'bad', True); return f
