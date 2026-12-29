"""부록의 그림. 설계 문서, 운영 안내서, 학습 로드맵에서 써요."""
from sd_fig import Figure, figure, flow, steps, system

def calls(title, who, msgs, desc, note='', step=36):
    """요청의 순서. who는 (이름, 색), msgs는 (보내는 자리, 받는 자리, 글, 색[, 점선]) 또는 (None, None, 칸막이 글)이에요."""
    left, right = 74, 646; gap = (right - left) / (len(who) - 1); xs = [left + i * gap for i in range(len(who))]
    height = 112 + step * len(msgs) + (72 if note else 24)
    f = Figure(title, height, desc)
    for x, (n, tone) in zip(xs, who): f.box(x - 50, 58, 100, 34, n, tone=tone, size=14); f.line(x, 92, x, 104 + step * len(msgs), 'rest', width=1)
    for i, m in enumerate(msgs):
        y = 124 + step * i
        if m[0] is None: f.box(24, y - 18, 672, 26, m[2], tone='now', size=13); continue
        a, b, text, tone = m[:4]; f.arrow(xs[a], y, xs[b], y, '', tone=tone, dashed=len(m) > 4)
        f.text((xs[min(a, b)] + xs[min(a, b) + 1]) / 2, y - 8, text, 14, tone, anchor='middle')     # 가운데 세로줄을 가리지 않게
    if note: f.note(note)
    return f

@figure('sd-a1_맥락_그림')
def f():
    return system('돌멩이 서비스는 누구와 이야기하나', {
        'u': (24, 72, 150, '이용자의 앱', '지도, 대여, 반납', 'rest'), 'o': (24, 168, 150, '지역 운영자', '확인할 대여, 내보내기', 'rest'), 'h': (24, 264, 150, '본사', '위임받을 때만', 'rest'),
        'm': (278, 152, 164, '돌멩이 서비스', '대여, 보상, 통계, 알림', 'main', '', 88), 'l': (546, 72, 150, '자물쇠', '명령과 확인', 'now'), 's': (546, 168, 150, '문자 발송사', '접수까지만 답함', 'now'), 'p': (546, 264, 150, '결제사', '이 책의 범위 밖', 'rest', 'dashed')},
        [('u', 'm', '', 'main', False, -8), ('o', 'm', '', 'main'), ('h', 'm', '', 'main', False, 8), ('m', 'l', '', 'now', False, -8), ('m', 's', '', 'now'), ('m', 'p', '', 'rest', True, 8)],
        '이용자의 앱, 지역 운영자, 본사가 돌멩이 서비스를 쓰고 돌멩이 서비스가 자물쇠와 문자 발송사에 말을 거는 맥락 그림. 결제사는 범위 밖', height=404, note='오른쪽의 답은 늦거나 사라질 수 있어요. 우리가 못 정해요.')

@figure('sd-a2_논리_그림')
def f():
    f = Figure('일마다 맡은 모듈과 표가 있어요', 392, '대여 모듈은 bikes, rides, ride_intents를, 장치 모듈은 lock_commands를, 보상 모듈은 grants와 balances를, 통계는 daily_returns를, 알림은 notices를, 지도는 stations를 가지며 반납 사건으로 이어지는 책임 그림')
    for x, y, t, s, tone in ((24, 62, '대여 (rental)', 'bikes, rides\nride_intents', 'main'), (256, 62, '장치 (device)', 'lock_commands', 'now'), (488, 62, '지도 (map)', 'stations\nRedis의 사본', 'shared'),
                             (24, 232, '보상 (reward)', 'grants, balances\nreceived_events', 'good'), (256, 232, '통계 (stats)', 'daily_returns\ncounted_returns', 'good'), (488, 232, '알림 (notice)', 'notices', 'good')):
        f.box(x, y, 208, 74, t, s, tone=tone, size=15)
    f.box(170, 164, 380, 40, 'outbox: 반납됐다는 사건', tone='shared', size=14)
    f.arrow(128, 136, 200, 164, tone='main'); f.arrow(232, 99, 256, 99, tone='main')
    for x in (128, 360, 592): f.arrow(360 if x == 360 else (240 if x < 360 else 480), 204, x, 232, tone='shared')
    f.note('모듈끼리는 사건으로만 알려요. 표의 예외는 아래에 적었어요.'); return f

@figure('sd-a3_배포_그림')
def f():
    f = Figure('어디서 도는지', 420, '로드밸런서 뒤에 두 구역의 앱 서버가 있고 원본 DB와 다른 구역의 대기본, Redis, Kafka, 다른 계정의 백업 보관소가 놓인 배포 그림')
    f.box(24, 62, 130, 52, '로드밸런서', '두 구역에', tone='rest', size=14)
    f.panel(186, 58, 246, 232, '구역 1', 'main'); f.panel(450, 58, 246, 232, '구역 2', 'main')
    for x, n in ((202, 'A'), (466, 'B')): f.box(x, 96, 214, 48, '앱 서버 5대', '연결 12개씩', tone='main', size=14)
    f.box(202, 162, 214, 48, '원본 DB', 'PostgreSQL', tone='shared', size=14); f.box(466, 162, 214, 48, 'DB 대기본', '기다려 주는 복제', tone='shared', size=14, dashed=True)
    f.box(202, 228, 100, 48, 'Redis', '지도', tone='shared', size=14, dashed=True); f.box(316, 228, 100, 48, 'Kafka', '사건', tone='shared', size=14, dashed=True); f.box(466, 228, 214, 48, 'Kafka 복제본', '', tone='shared', size=14, dashed=True)
    f.arrow(154, 88, 186, 88, tone='rest'); f.arrow(416, 186, 466, 186, tone='shared')
    f.box(24, 222, 130, 60, '백업 보관소', '다른 계정, 못 지움', tone='good', size=14); f.line(309, 210, 309, 219, 'good', width=2); f.line(309, 219, 194, 219, 'good', width=2); f.line(194, 219, 194, 252, 'good', width=2); f.arrow(194, 252, 154, 252, tone='good')
    f.text(24, 322, '첫날은 앱 2대와 DB, 백업만 있으면 돼요. 점선은 필요해진 뒤에 붙여요.', 14, 'rest')
    f.note('이 그림은 계획이에요. 실험은 모두 컴퓨터 한 대에서 했어요.'); return f

@figure('sd-a4_대여의_순서')
def f():
    return calls('대여 한 번의 순서', [('앱', 'rest'), ('대여 앱', 'main'), ('원본 DB', 'shared'), ('자물쇠', 'now')], [
        (0, 1, '빌리기 (키 K1, B17)', 'main'), (1, 2, '키, 확보, 대여, 명령을 한 커밋', 'shared'), (1, 0, '202, R1, 물어볼 주소', 'main', True),
        (None, None, '여기까지가 이용자가 기다리는 시간이에요'),
        (1, 3, '열어 (명령 C1, 세대 8)', 'now'), (3, 1, '받았어요', 'now', True), (3, 1, '움직였어요 (C1, 세대 8)', 'good'), (1, 2, '확인된 명령이면 ACTIVE', 'shared'),
        (0, 1, 'R1은요?', 'main'), (1, 0, 'ACTIVE. 이제 타세요', 'good', True)],
        '앱이 대여를 부르면 대여 앱이 한 커밋에 키와 확보와 대여와 명령을 적고 202로 답한 뒤, 따로 자물쇠에 명령을 보내고 확인을 받아 이용 중으로 바꾸는 순서도')

@figure('sd-a5_대여의_상태')
def f():
    f = Figure('대여 상태가 갈 수 있는 길', 366, 'HELD에서 ACTIVE, UNKNOWN, CANCELLED로, UNKNOWN에서 ACTIVE와 REVIEW로, REVIEW에서 ACTIVE와 CANCELLED로, ACTIVE에서 RETURN_PENDING, RETURNED로 가는 상태 전이도')
    B = {'H': (24, 78, 'HELD', '확보', 'main'), 'A': (246, 78, 'ACTIVE', '이용 중', 'good'), 'P': (420, 78, 'RETURN_PENDING', '반납 확인 중', 'now'), 'R': (586, 78, 'RETURNED', '끝', 'rest'),
         'U': (24, 212, 'UNKNOWN', '모름', 'now'), 'V': (246, 212, 'REVIEW', '사람이 봄', 'bad'), 'C': (586, 212, 'CANCELLED', '끝', 'rest')}
    for x, y, t, s, tone in B.values(): f.box(x, y, 146 if t == 'RETURN_PENDING' else 110, 56, t, s, tone=tone, size=13 if t == 'RETURN_PENDING' else 14)
    f.arrow(134, 106, 246, 106, '확인 옴', tone='good'); f.arrow(356, 106, 420, 106, '', tone='main'); f.arrow(566, 106, 586, 106, '', tone='main')
    f.arrow(79, 134, 79, 212, '3초', tone='now'); f.arrow(134, 240, 246, 240, '10초', tone='bad'); f.arrow(134, 220, 246, 128, tone='good'); f.arrow(301, 212, 301, 134, '확인함', tone='good')
    f.arrow(356, 240, 586, 240, '안 열렸음을 확인함', tone='rest')
    f.text(424, 170, '자물쇠의 답이 없다고 취소로 가지 않아요', 14, 'bad')
    f.note('안 열렸다는 근거가 있을 때만 HELD에서 바로 취소해요.'); return f

@figure('sd-a6_사고의_첫_십오_분')
def f():
    return steps('사고의 첫 십오 분', ['언제', '하는 일', '하지 않는 일'], [
        ('0~2분', '이용자가 무엇을 못 하는지 한 문장으로 적고, 한 명이 지휘해요', '원인부터\n찾기', 'bad'), ('2~5분', '번짐을 멈춰요. 방금 나간 배포와 설정을 되돌려요', '새 코드로\n고치기', 'bad'),
        ('5~10분', '모르는 자전거는 묶고, 받을 수 있는 것만 받아요', '모름을\n취소로 바꾸기', 'bad'), ('10~15분', '지표로 나아졌는지 보고, 대사로 남은 것을 세요', '초록불만\n보고 끝내기', 'bad')],
        '', '사고가 나면 2분 안에 영향과 지휘자를 정하고, 5분까지 되돌려 번짐을 멈추고, 10분까지 모르는 것을 묶고, 15분까지 지표와 대사로 확인하는 순서', widths=(90, 380, 140))

@figure('sd-a7_읽는_길_네_갈래')
def f():
    return steps('지금 필요한 길을 고르세요', ['누구', '읽는 순서', '걸리는 시간'], [
        ('처음', '1부 → 2부 → 3부 → 5부 → 8부 → 9부.\n장마다 그림과 세 줄만 먼저 봐요', '2주', 'main'), ('스프링 백엔드', '09, 14, 17, 29, 30, 36, 46장을 먼저.\n막힌 곳에서 앞 장으로', '1주', 'main'),
        ('면접 준비', '04, 06, 07, 17, 30장과 14부.\n45분 답변을 소리 내어', '1주', 'now'), ('지금 장애 중', '아래의 증상 색인에서 바로 가요', '10분', 'bad')],
        '걸리는 시간은 어림한 값이에요.', '처음 배우는 사람, 스프링 백엔드 개발자, 면접 준비, 장애 대응의 네 갈래 읽기 순서', widths=(120, 370, 110))

@figure('sd-a8_작은_것부터_돌려요')
def f():
    return steps('작은 것부터 돌려요', ['준비물', '볼 수 있는 것', '한 번에'], [
        ('파이썬만', '용량 계산, 지도의 거리, 자물쇠의 세대, 재시도 폭풍', '1초', 'good'), ('자바까지', '줄 세우기, 제한 시간, 차단기, 화면의 경쟁', '10초', 'good'),
        ('도커까지', '마지막 자전거 경쟁, 중복 이벤트, 통합 프로젝트', '1분', 'main'), ('전체 기록', '이 책의 모든 결과를 처음부터 다시', '1시간쯤', 'now')],
        '파이썬만 있어도 오늘 시작할 수 있어요.', '파이썬만, 자바까지, 도커까지, 전체 기록의 네 단계로 필요한 준비물과 걸리는 시간이 늘어나는 순서', widths=(110, 380, 110))
