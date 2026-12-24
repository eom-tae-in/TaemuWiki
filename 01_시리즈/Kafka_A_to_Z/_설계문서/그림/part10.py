"""10부(36~39장)의 그림. 값은 _실습/기록의 java/CountRides, StreamOrTable, Repartition, JoinKinds, AddTwice, WhichDay, Grace, BadClock, WindowKinds, QuietPartition, Tasks, Rebuild, Renamed, Standby, AskStore, InsideTopics, CdcOnce, ToTable, BadRecord, WorkerGone에서 옮겼어요."""
import re

from kf_fig import G, N, X, Figure, figure, flow, hbars, log, matrix, plog, race, lane, state, steps, table

# ---- 36장 ----
@figure('kf-36-1_줄과_반납')
def f():
    v = re.findall(r'E3 반납\s+(\{.*?\})\s+(\{.*?\})', log('java/CountRides'))[0]
    f = Figure('줄을 세면 셋, 반납한 대여를 세면 둘이에요', 324, '반납 토픽의 세 줄을 그대로 세면 A가 2가 되고 대여마다 한 칸인 표로 바꾼 뒤 칸을 세면 A가 1이 되는 그림')
    for i, (a, b, tone) in enumerate((('A:R1', 'E1', 'main'), ('A:R1', 'E2', 'now'), ('B:R1', 'E3', 'main'))):
        f.box(24, 86 + i * 58, 128, 44, f'{a}  {b}', tone=tone, size=15)
    f.text(24, 74, '반납 토픽의 줄', 14, 'rest')
    f.box(500, 78, 196, 52, 'A=2  B=1', sub='온 줄의 수', tone='bad', size=17); f.arrow(152, 108, 500, 104, '줄을 바로 세기', tone='bad')
    f.text(292, 158, '대여마다 한 칸', 14, 'good', True)
    table(f, 292, 168, [('대여', 70), ('처음 온 것', 100)], [('A:R1', 'E1'), ('B:R1', 'E3')], tones={(0, 1): 'good', (1, 1): 'good'})
    f.arrow(152, 178, 292, 206, tone='good'); f.arrow(152, 224, 292, 236, tone='good')
    f.box(500, 184, 196, 52, 'A=1  B=1', sub='반납한 대여의 수', tone='good', size=17); f.arrow(462, 212, 500, 210, tone='good')
    f.note('E2는 번호가 달라서 사건 번호로 걸러도 안 걸려요'); return f

@figure('kf-36-2_줄과_표')
def f():
    rows = re.findall(r'^(\S.*?)\s{2,}(\d)\s+(\S+)\s+(\d)$', log('java/StreamOrTable'), re.M)
    f = Figure('KStream은 줄을 쌓고 KTable은 칸을 바꿔요', 300, '같은 세 값을 KStream은 일어난 일로 읽어 둘을 세고 KTable은 최신 상태로 읽어 마지막에 칸을 지우는 그림')
    cols = [('넣은 값', 150), ('KStream이 센 수', 170), ('KTable의 칸', 170), ('KTable이 센 수', 182)]
    data = [(a.strip(), n + ('  (안 셈)' if i == 2 else ''), '칸이 지워짐' if c == '없음' else c, k) for i, (a, n, c, k) in enumerate(rows)]
    table(f, 24, 66, cols, data, h=44, size=15, tones={(1, 2): 'now', (2, 1): 'rest', (2, 2): 'bad', (2, 3): 'bad'})
    f.text(24, 250, '글자 "null"은 네 글자짜리 값이에요. 아무것도 지우지 않아요', 14, 'now', True)
    f.text(24, 278, '진짜 빈 값(null)만 KTable에서 "지워라"라는 뜻이에요', 14, 'bad', True); return f

@figure('kf-36-3_다시_나누기')
def f():
    v = log('java/Repartition'); a = re.findall(r'일감 0_\d\s+\{A=(\d+), B=(\d+)\}', v); r = re.search(r'일감 1_1\s+\{A=(\d+), B=(\d+)\}', v)
    f = Figure('열쇠를 바꾸면 한 번 더 나눠 담아야 해요', 372, '대여별로 나뉜 파티션 셋에서 바로 세면 지역 수가 셋으로 쪼개지고 지역 열쇠로 다시 나눈 토픽을 거치면 한 자리에 모이는 그림')
    f.text(24, 74, '대여로 나뉜 토픽', 14, 'shared', True); f.text(222, 74, '받은 자리에서 세기', 14, 'bad', True); f.text(424, 74, '다시 나누는 토픽', 14, 'good', True); f.text(590, 74, '모아서 세기', 14, 'good', True)
    for i, (x, y) in enumerate(a):
        yy = 90 + i * 70
        f.box(24, yy, 140, 48, f'파티션 {i}', tone='shared', size=15); f.box(222, yy, 150, 48, f'A={x}  B={y}', tone='bad', size=15); f.arrow(164, yy + 24, 222, yy + 24, tone='bad')
        f.box(424, yy, 124, 48, 'A와 B' if i == 1 else '빈 파티션', tone='good' if i == 1 else 'rest', size=14)
    f.box(590, 160, 106, 48, f'A={r[1]}', sub=f'B={r[2]}', tone='good', size=15); f.arrow(548, 184, 590, 184, tone='good')
    f.text(24, 316, '같은 A가 세 군데로 나뉘었어요', 14, 'bad', True); f.text(424, 316, 'A는 늘 같은 파티션으로 가요', 14, 'good', True)
    f.text(24, 350, '대신 토픽 하나를 더 쓰고, 지역이 둘뿐이면 일이 한쪽에 몰려요', 14, 'rest'); return f

@figure('kf-36-4_짝을_못_만남')
def f():
    v = {k.strip(): int(n) for k, n in re.findall(r'^(\S.*?)\s{2,}(\d+)건 / 12건', log('java/JoinKinds'), re.M)}
    f = Figure('KTable 조인은 같은 번호의 파티션끼리만 만나요', 346, '반납은 파티션 셋이고 손님은 여섯이면 U의 반납은 1번에 손님은 4번에 있어 같은 일감에서 만나지 못하는 그림')
    f.text(24, 74, '반납 (3칸)', 14, 'shared', True); f.text(24, 158, '손님 (6칸)', 14, 'shared', True)
    for i in range(3): f.box(140 + i * 92, 62, 84, 42, 'U11의 반납' if i == 1 else str(i), tone='now' if i == 1 else 'rest', size=13)
    for i in range(6): f.box(140 + i * 92, 146, 84, 42, 'U11의 이름' if i == 4 else str(i), tone='now' if i == 4 else 'rest', size=13)
    for i in range(3): f.line(182 + i * 92, 104, 182 + i * 92, 146, 'bad' if i == 1 else 'rest', width=2)
    f.text(386, 130, '일감 1은 1번끼리만 봐요', 13, 'bad', True); f.text(438, 214, '3~5번을 만나는 반납은 없어요', 13, 'bad', True)
    y = 236
    for i, (t, k, tone) in enumerate((('그대로 KTable', '6칸, KTable', 'bad'), ('6칸으로 다시 나눔', '6칸, 반납을 6칸으로 다시 나눔', 'good'), ('GlobalKTable', '6칸, GlobalKTable', 'good'))):
        f.box(24 + i * 228, y, 216, 54, f'{v[k]}건 / 12건', sub=t, tone=tone, size=16)
    f.text(24, 324, '오류는 없었어요. 이름이 안 붙은 네 건은 그냥 결과에 없어요', 14, 'bad', True); return f

@figure('kf-36-5_합계를_더하면')
def f():
    f = Figure('결과 토픽에는 "늘어난 만큼"이 아니라 "지금 합계"가 와요', 268, '합계가 1 2 3으로 바뀔 때마다 결과 토픽에 한 줄씩 오고 더하면 6이 되지만 바꿔 적으면 3이 되는 그림')
    f.text(24, 92, '반납', 14, 'rest', True); f.text(24, 158, '결과 토픽', 14, 'shared', True)
    for i in range(3):
        x = 130 + i * 110; f.box(x, 66, 90, 40, f'R{i + 1} 반납', size=14); f.box(x, 132, 90, 40, f'A = {i + 1}', tone='shared', size=15); f.arrow(x + 45, 106, x + 45, 132)
    f.box(490, 66, 206, 46, '1 + 2 + 3 = 6', sub='온 것을 더함', tone='bad', size=15); f.box(490, 132, 206, 46, '3', sub='온 것으로 바꿔 적음', tone='good', size=15)
    f.arrow(440, 146, 490, 96, tone='bad'); f.arrow(440, 154, 490, 156, tone='good')
    f.note('시험할 때는 모아서 한 줄만 나오기도 해서 더해도 맞아 보여요'); return f

# ---- 37장 ----
@figure('kf-37-1_어느_날에_셀까')
def f():
    f = Figure('자정을 넘겨 도착한 반납은 두 날에 걸쳐 있어요', 306, '23시 59분 58초에 반납한 기록이 다음 날 0시 0분 6초에 도착해 반납 시각으로는 1일 도착 시각으로는 2일이 되는 그림')
    f.shapes.append('<rect x="24" y="66" width="336" height="116" rx="10" fill="#F8F9FA"/><rect x="364" y="66" width="332" height="116" rx="10" fill="#FFF9DB"/>')
    f.text(40, 90, '12월 1일', 15, 'plain', True); f.text(380, 90, '12월 2일', 15, 'plain', True); f.line(362, 62, 362, 188, 'now', width=2)
    f.box(170, 112, 160, 50, '23:59:58', sub='반납한 때', tone='good', size=16); f.box(396, 112, 160, 50, '00:00:06', sub='토픽에 도착한 때', tone='rest', size=16); f.arrow(330, 137, 396, 137, tone='now')
    f.text(24, 222, '도착한 때로 세면', 14, 'bad', True); f.text(190, 222, '1일 2건, 2일 2건', 15, 'bad', True); f.text(360, 222, '어제 반납이 오늘 것이 돼요', 14, 'rest')
    f.text(24, 252, '반납한 때로 세면', 14, 'good', True); f.text(190, 252, '1일 3건, 2일 1건', 15, 'good', True); f.text(360, 252, '손님이 아는 것과 같아요', 14, 'rest')
    f.text(24, 286, '대신 "1일은 이제 끝"이라고 말할 때를 정해야 해요', 14, 'now', True); return f

@figure('kf-37-2_앱의_시계')
def f():
    rows = [('R1', '1일 23:50', '1일 23:50:00', '1건', '', 'main'), ('R2', '2일 00:00:05', '2일 00:00:05', '1건', '', 'main'), ('R3', '1일 23:59:58', '2일 00:00:05', '2건', '늦었지만 셈', 'good'),
            ('(없음)', '벽시계만 1시간 뒤', '2일 00:00:05', '2건', '아무 일 없음', 'now'), ('R4', '2일 00:10:01', '2일 00:10:01', '2건', '1일 마감: 2건', 'good'), ('R5', '1일 23:58', '2일 00:10:01', '2건', '버려짐', 'bad')]
    assert '마감 A|2026-12-01 2건' in log('java/Grace')
    f = Figure('앱의 시계는 새 레코드가 와야 움직여요', 354, '레코드의 시각이 지금까지 본 것보다 늦을 때만 앱의 시계가 앞으로 가고 벽시계가 한 시간 지나도 창은 닫히지 않는 표')
    table(f, 24, 62, [('온 것', 70), ('반납한 시각', 160), ('앱의 시계', 146), ('1일의 칸', 90), ('일어난 일', 206)], [r[:5] for r in rows], h=36, size=14,
          tones={(3, 1): 'now', (3, 4): 'now', (1, 2): 'main', (4, 2): 'main', (2, 4): 'good', (4, 4): 'good', (5, 4): 'bad'})
    f.text(24, 330, '1일은 앱의 시계가 "자정 + 기다려 주는 10분"을 지나야 닫혀요', 14, 'now', True); return f

@figure('kf-37-3_하루를_자르는_자리')
def f():
    v = re.findall(r'(\d)건', log('java/WhichDay'))
    f = Figure('Kafka의 하루 창은 한국 시각 오전 9시에 바뀌어요', 322, '하루짜리 창은 UTC 자정에 맞춰져 한국 시각으로는 오전 9시부터 다음 날 오전 9시까지가 되는 그림')
    x = lambda h: 150 + h * 10.6
    for h, t in ((0, '1일 0시'), (9, '9시'), (24, '2일 0시'), (33, '9시'), (48, '3일 0시')): f.text(x(h), 78, t, 13, 'plain', True, 'middle'); f.line(x(h), 84, x(h), 222, 'rest', width=1)
    f.text(24, 118, 'Kafka 하루 창', 14, 'bad', True); f.text(24, 176, '서울의 하루', 14, 'good', True)
    f.box(x(0), 96, x(9) - x(0) - 3, 36, f'{v[2]}건', tone='bad', size=14); f.box(x(9), 96, x(33) - x(9) - 3, 36, f'1일 9시 ~ 2일 9시  {v[3]}건', tone='bad', size=14)
    f.box(x(0), 154, x(24) - x(0) - 3, 36, f'1일  {v[4]}건', tone='good', size=14); f.box(x(24), 154, x(48) - x(24) - 3, 36, f'2일  {v[5]}건', tone='good', size=14)
    for h, n in ((8.5, 'R1'), (12, 'R2'), (23.9, 'R3'), (24.6, 'R4')): f.shapes.append(f'<circle cx="{x(h):g}" cy="212" r="5" fill="#F59F00"/>')
    f.text(x(8.5), 238, 'R1', 13, 'now', True, 'middle'); f.text(x(12), 238, 'R2', 13, 'now', True, 'middle'); f.text(x(24.2), 238, 'R3 R4', 13, 'now', True, 'middle')
    f.note('시간대를 바꾸는 설정은 없어요. 하루를 직접 정한 창이 필요해요', 254); return f

@figure('kf-37-4_세_가지_창')
def f():
    v = log('java/WindowKinds')
    f = Figure('같은 네 건도 창의 모양에 따라 다르게 세요', 356, '10시 1분 4분 8분 17분의 네 건을 겹치지 않는 창과 겹치는 창과 세션 창으로 나눈 그림')
    x = lambda m: 236 + m * 15.2                                       # m은 10시 00분부터의 분
    for m, t in ((0, '10:00'), (10, '10:10'), (20, '10:20')): f.text(x(m), 68, t, 13, 'rest', False, 'middle'); f.line(x(m), 74, x(m), 330, 'rest', width=1)
    for m in (1, 4, 8, 17): f.shapes.append(f'<circle cx="{x(m):g}" cy="86" r="6" fill="#F59F00"/>')
    f.text(24, 91, '반납 네 건', 14, 'now', True)
    f.text(24, 126, '겹치지 않는 창', 14, 'main', True); f.text(24, 145, '한 건은 한 창에만', 13, 'rest')
    for a, b, n in ((0, 10, 3), (10, 20, 1)): f.box(x(a) + 2, 112, (b - a) * 15.2 - 4, 32, f'{n}건', tone='main', size=14)
    f.text(24, 192, '겹치는 창', 14, 'shared', True); f.text(24, 211, '한 건이 두 창에', 13, 'rest')
    for i, (a, b, n) in enumerate(((-5, 5, 2), (0, 10, 3), (5, 15, 1), (10, 20, 1), (15, 25, 1))): f.box(x(a) + 2, 164 + (i % 2) * 34, (b - a) * 15.2 - 4, 28, f'{n}건', tone='shared', size=14)
    f.text(24, 268, '세션 창', 14, 'good', True); f.text(24, 287, '5분 조용하면 끊김', 13, 'rest')
    f.box(x(1), 252, x(8) - x(1), 32, '3건', tone='good', size=14); f.box(x(17) - 18, 252, 36, 32, '1건', tone='good', size=14)
    f.empty(x(8) + 6, 256, x(17) - x(8) - 30, 24, '9분')
    assert '10:01~10:08 3건' in v and '10:17~10:17 1건' in v
    f.text(24, 322, '하루 통계는 겹치지 않는 창', 14, 'rest'); return f

@figure('kf-37-5_조용한_파티션')
def f():
    v = log('java/QuietPartition')
    f = Figure('시계는 파티션마다 따로 가요', 326, 'A의 파티션은 다음 날 반납이 와서 마감되지만 B의 파티션은 새 레코드가 없어 12월 1일이 끝나지 않는 그림')
    plog(f, 170, 74, ['1일 10시', '1일 12시', ('2일 0:20', 'good')], cw=112, name='0번: A', end=False)
    f.text(526, 100, '✓ 1일 마감: 2건', 14, 'good', True)
    plog(f, 170, 166, ['1일 11시'], cw=112, name='1번: B', end=False); f.empty(286, 166, 220, 42, '더 온 것이 없어요')
    f.text(526, 192, '✕ 마감이 안 나와요', 14, 'bad', True)
    f.box(24, 248, 672, 44, '파티션마다 시각만 담은 "시계용 줄"을 보내면 B도 마감돼요', tone='now', size=15)
    f.text(24, 316, '드라이버로 시험하면 파티션이 하나라 이 문제가 안 보여요', 14, 'rest'); return f

@figure('kf-37-6_다시_열린_하루')
def f():
    v = log('java/AfterRestart'); assert '껐다 켜고, 1일 23:59                    2건' in v and '[2026-12-01 1건 마감, 2026-12-01 3건 마감]' in v
    f = Figure('껐다 켜면 창의 시계가 처음부터 가요', 300, '앱이 켜져 있을 때는 2일 9시를 본 시계 때문에 1일 반납을 버리지만 다시 켠 직후에는 시계가 없어 같은 날의 반납을 세는 그림')
    f.text(24, 84, '앱의 시계', 14, 'now', True); f.text(24, 158, '1일 23시대 반납', 14, 'plain', True); f.text(24, 228, '1일의 칸', 14, 'shared', True)
    f.box(170, 62, 220, 38, '2일 09:00', tone='now', size=15); f.empty(404, 62, 60, 38, '배포'); f.box(478, 62, 218, 38, '없음 → 1일 23:59', tone='now', size=15)
    f.box(230, 134, 160, 42, '23:58 버려짐 ✕', tone='bad', size=14); f.box(478, 134, 160, 42, '23:59 셈 ✓', tone='good', size=14)
    f.arrow(310, 100, 310, 134, tone='now'); f.arrow(558, 100, 558, 134, tone='now')
    f.box(170, 204, 220, 40, '1건', sub='', tone='shared', size=15); f.box(478, 204, 218, 40, '2건', tone='shared', size=15)
    f.text(24, 280, '같은 늦은 반납인데, 배포한 때에 따라 세기도 하고 버리기도 해요', 14, 'bad', True); return f

# ---- 38장 ----
@figure('kf-38-1_상태는_두_곳에')
def f():
    f = Figure('상태는 서버의 디스크와 브로커, 두 곳에 있어요', 318, '집계 앱이 로컬 저장소에 쓰면서 변경 기록 토픽에도 보내고 서버가 사라지면 새 서버가 그 토픽을 처음부터 읽어 저장소를 되살리는 그림')
    f.box(24, 74, 120, 52, '반납 토픽', tone='shared', size=15)
    f.box(212, 62, 210, 76, '집계 서버', sub='저장소: U1 = 4', tone='main', size=15); f.arrow(144, 100, 212, 100)
    f.box(490, 74, 206, 52, '변경 기록 토픽', sub='U1=1, U1=2, U1=3, U1=4', tone='good', size=15); f.arrow(422, 100, 490, 100, tone='good')
    f.text(212, 160, '✕ 사라짐', 14, 'bad', True)
    f.box(212, 196, 210, 66, '새 서버', sub='빈 디스크', tone='rest', size=15); f.arrow(593, 126, 422, 228, tone='good'); f.text(530, 200, '처음부터 다시 읽기', 14, 'good', True)
    f.text(24, 296, '반납 토픽을 다시 읽지 않아요. 센 결과의 기록만 읽어요', 14, 'now', True); return f

@figure('kf-38-2_일감_나누기')
def f():
    v = log('java/Tasks'); g = [l.split() for l in re.search(r'스레드 3개.*?\n(.*?)스레드 10', v, re.S)[1].strip().split('\n')]
    f = Figure('일감의 수는 파티션이 정하고, 스레드는 나눠 맡아요', 322, '파티션 넷과 토폴로지 조각 둘로 일감 여덟 개가 생기고 스레드 셋이 나눠 맡는 그림')
    f.text(24, 74, '일감 여덟 개 (조각 번호_파티션 번호)', 14, 'rest')
    for r in range(2):
        f.text(24, 106 + r * 46, ['다시 나누기 전', '세는 쪽'][r], 14, 'plain', True)
        for p in range(4): f.box(150 + p * 92, 84 + r * 46, 84, 36, f'{r}_{p}', tone='main' if r == 0 else 'good', size=15)
    f.text(530, 106, '파티션 4개 ×', 14, 'rest'); f.text(530, 130, '조각 2개 = 8', 14, 'now', True)
    f.text(24, 206, '스레드 3개', 14, 'plain', True)
    for i, ts in enumerate(g):
        f.box(150 + i * 184, 186, 172, 34, '  '.join(ts), tone='shared', size=14); f.text(150 + i * 184 + 86, 238, f'스레드 {i + 1}', 13, 'rest', False, 'middle')
    f.box(24, 258, 672, 42, '스레드를 10개로 늘려도 8개만 일해요. 2개는 놀아요', tone='now', size=15); return f

@figure('kf-38-3_이름이_밀리면')
def f():
    v = log('java/Renamed'); assert 'U1의 횟수 1   (저장소 KSTREAM-AGGREGATE-STATE-STORE-0000000002)' in v
    f = Figure('줄 하나를 끼워 넣었더니 저장소의 이름이 바뀌었어요', 316, '이름을 안 붙인 저장소는 앞에 연산을 하나 더하면 번호가 밀려 새 저장소가 되고 이름을 붙이면 같은 저장소를 이어 쓰는 그림')
    for y, name, tone, one, two, n in ((66, '이름 안 붙임', 'bad', '…STORE-0000000001', '…STORE-0000000002', '1'), (182, '이름 붙임', 'good', 'by-rider', 'by-rider', '6')):
        f.text(24, y + 20, name, 15, tone, True)
        f.box(150, y, 210, 56, one, sub='1판: U1 = 5', tone='shared', size=14); f.box(462, y, 234, 56, two, sub=f'2판: 한 건 더 → U1 = {n}', tone=tone, size=14)
        if tone == 'good': f.arrow(360, y + 28, 462, y + 28, '이어짐', tone='good')
        else: f.line(360, y + 28, 462, y + 28, 'bad', width=2); f.text(411, y + 50, '✕ 끊김', 13, 'bad', True, 'middle')
    f.text(24, 150, '오류는 없어요. 손님의 다섯 번이 조용히 사라져요', 14, 'bad', True)
    f.note('운영에 나가기 전에 저장소와 다시 나누는 토픽에 모두 이름을 붙여요', 256); return f

@figure('kf-38-4_되살리는_시간')
def f():
    v = log('java/Rebuild'); s = re.findall(r'^(\S.*?)\s{2,}([\d,]+)\s+([\d.]+)초', v, re.M); assert len(s) == 6
    names = ('정해진 절차로 끔', '갑자기 죽음', '빈 새 서버')
    f = Figure('무엇이 남았는지에 따라 되살릴 줄 수가 달라요', 300, '적어도 한 번 방식은 갑자기 죽어도 폴더를 이어 쓰지만 정확히 한 번 방식은 갑자기 죽으면 처음부터 되살리는 표')
    cols = [('다시 켠 방법', 180), ('at_least_once', 246), ('exactly_once_v2', 246)]
    cell = lambda r: f'{r[1]}줄 되살림  {r[2]}초' if r[1] != '0' else f'되살릴 것 없음  {r[2]}초'
    table(f, 24, 66, cols, [(names[i], cell(s[i]), cell(s[i + 3])) for i in range(3)], h=46, size=15, tones={(0, 1): 'good', (1, 1): 'good', (0, 2): 'good', (1, 2): 'bad', (2, 1): 'bad', (2, 2): 'bad'})
    f.note('40만 줄이라 2초예요. 한 줄의 크기와 수가 늘면 그만큼 길어져요'); return f

@figure('kf-38-5_대기_사본')
def f():
    v = [tuple(map(float, r)) for r in re.findall(r'알아채기까지 ([\d.]+)초, 그 뒤 답할 때까지 ([\d.]+)초', log('java/Standby'))]
    f = Figure('대기 사본은 되살리는 시간만 줄여요', 262, '서버가 죽은 것을 알아채는 시간은 그대로이고 대기 사본이 있으면 그 뒤에 되살리는 시간이 줄어드는 막대')
    k = 58
    for y, name, (a, b) in ((74, '사본 없음', v[0]), (138, '사본 하나', v[1])):
        f.text(24, y + 27, name, 15, 'plain', True)
        f.box(140, y, a * k, 42, f'알아채기 {a}초', tone='rest', size=14); w = max(10, b * k); f.box(140 + a * k + 3, y, w, 42, '', tone='bad' if b > .5 else 'good', size=14)
        f.text(140 + a * k + w + 12, y + 27, f'{b}초', 14, 'bad' if b > .5 else 'good', True)
    f.note('알아채는 시간은 session.timeout.ms가 정해요. 실습은 6초, 기본은 45초예요'); return f

@figure('kf-38-6_누구에게_물을까')
def f():
    rows = re.findall(r'^(U\d)\s+\S+\s+\S+\s+(808\d)$', log('java/AskStore'), re.M); owner = dict(rows)['U1']; other = '8081' if owner == '8082' else '8082'
    has = lambda port: ', '.join(u for u, p in rows if p == port) + '의 칸을 가짐'
    f = Figure('손님마다 답을 아는 서버가 달라요', 280, f'U1을 {other}에 물으면 없다고 하고 주소를 찾아 {owner}에 다시 물어야 3이 나오는 그림')
    f.box(24, 108, 110, 54, 'U1은 몇 번?', tone='now', size=14)
    f.box(254, 66, 190, 56, f'{other} 서버', sub=has(other), tone='bad', size=15); f.box(254, 158, 190, 56, f'{owner} 서버', sub=has(owner), tone='good', size=15)
    f.arrow(134, 124, 254, 96, tone='bad'); f.arrow(134, 146, 254, 184, tone='good'); f.arrow(349, 122, 349, 158, '주소 찾기', tone='main')
    f.text(464, 100, 'null (오류가 아니에요)', 15, 'bad', True); f.text(464, 192, '3', 17, 'good', True)
    f.note('null은 "없다"가 아니라 "나는 모른다"일 수 있어요'); return f

# ---- 39장 ----
@figure('kf-39-1_누가_무엇을_하나')
def f():
    f = Figure('우리는 설정만 쓰고, 일꾼이 돌려요', 356, 'DB에서 토픽으로 들이는 소스 커넥터와 토픽에서 조회용 표로 내보내는 싱크 커넥터를 일꾼 두 개가 나눠 돌리고 설정과 위치와 상태를 토픽에 적는 그림')
    f.box(24, 108, 110, 60, '운영 DB', sub='일지(WAL)', tone='shared', size=15); f.box(586, 108, 110, 60, '조회용 DB', sub='표', tone='shared', size=15)
    f.shapes.append('<rect x="172" y="62" width="376" height="178" rx="12" fill="#F8F9FA" stroke="#CED4DA"/>'); f.text(188, 86, 'Kafka Connect (일꾼 두 개)', 14, 'rest', True)
    f.box(188, 104, 150, 68, '소스 커넥터', sub='일감: 읽어서 토픽에', tone='main', size=15); f.box(382, 104, 150, 68, '싱크 커넥터', sub='일감: 토픽에서 표로', tone='good', size=15)
    f.box(278, 188, 164, 40, 'Kafka 토픽', tone='shared', size=15)
    f.arrow(134, 138, 188, 138); f.arrow(532, 138, 586, 138, tone='good'); f.arrow(262, 172, 310, 188, tone='main'); f.arrow(410, 188, 458, 172, tone='good')
    for i, (t, s) in enumerate((('connect-configs', '무엇을 돌릴지'), ('connect-offsets', '소스가 어디까지 읽었나'), ('connect-status', '지금 도는 중인가'))): f.box(24 + i * 228, 262, 216, 52, t, sub=s, tone='now', size=14)
    f.text(24, 340, '일꾼이 죽어도 이 세 토픽이 남아서 다른 일꾼이 이어받아요', 14, 'rest'); return f

@figure('kf-39-2_한_건이_지나는_길')
def f():
    return flow('한 건은 세 단계를 지나 토픽에 적혀요', [('커넥터 일감', 'DB 줄 → 값', 'main'), ('한 건 변환', '가리기, 이름', 'now'), ('변환기', '값 → 바이트', 'shared'), ('토픽', '바이트만 남음', 'rest')],
        '커넥터가 만든 값이 한 건짜리 변환과 변환기를 지나 바이트로 토픽에 적히는 그림', note='싱크는 거꾸로예요. 변환기가 바이트를 먼저 값으로 바꿔요')

@figure('kf-39-3_위치보다_먼저_보냄')
def f():
    a = [int(x) for x in re.search(r'토픽 (\d+)줄, 서로 다른 사건 (\d+)건, 두 번 나온 사건 (\d+)건', log('java/CdcOnce-off')).groups()]; b = [int(x) for x in re.search(r'토픽 (\d+)줄, 서로 다른 사건 (\d+)건, 두 번 나온 사건 (\d+)건', log('java/CdcOnce-on')).groups()]
    f = Figure('레코드를 먼저 보내고 위치는 나중에 저장해요', 310, '20통을 보내고 위치를 저장하기 전에 일꾼이 죽으면 다시 켜서 20통을 또 보내고 한 트랜잭션으로 묶으면 25줄만 남는 그림')
    f.text(24, 86, '기본값', 15, 'bad', True); f.box(130, 62, 150, 40, 'E1~E20 보냄', tone='main', size=14); f.empty(292, 62, 96, 40, '✕ 죽음'); f.box(400, 62, 296, 40, 'E1~E20 또 보냄, E21~E25', tone='bad', size=14)
    f.text(130, 124, '위치는 아직 저장 전 (기본 60초마다)', 13, 'rest'); f.text(400, 124, f'토픽에 {a[0]}줄, {a[2]}건이 두 번', 14, 'bad', True)
    f.text(24, 186, '한 번만 켬', 15, 'good', True); f.box(130, 162, 150, 40, 'E1~E20 + 위치', tone='good', size=14); f.empty(292, 162, 96, 40, '✕ 죽음'); f.box(400, 162, 296, 40, 'E21~E25 + 위치', tone='good', size=14)
    f.text(130, 224, '레코드와 위치를 한 트랜잭션으로', 13, 'rest'); f.text(400, 224, f'토픽에 {b[0]}줄, 두 번 온 것 {b[2]}건', 14, 'good', True)
    f.note('읽는 쪽도 "확정된 것만 읽기"여야 해요. DB에 넣는 것은 이 약속 밖이에요'); return f

@figure('kf-39-4_넣기만_하면_두_번')
def f():
    r = {k.strip(): (n, p) for k, n, p in re.findall(r'^(\S.*?)\s{2,}12\s+(\d+)\s+(\d+)', log('java/ToTable'), re.M)}
    i, u = r['넣기만(insert)'], r['있으면 고치기(upsert)']
    return matrix('싱크의 중복은 표의 기본키가 막아요', '12건을 보냄', ['표의 줄', '점수의 합', '맞나요?'], [
        (('넣기만', 'insert'), [X(i[0] + '줄'), X(f'{int(i[1]):,}점'), X('✕ 열 건이 두 번')]), (('있으면 고치기', 'upsert + 기본키'), [G(u[0] + '줄'), G(f'{int(u[1]):,}점'), G('✓')])],
        '일꾼이 죽은 자리부터 다시 넣는 것은 둘 다 같아요', '같은 12건을 넣기만 하면 22줄이 되고 기본키로 고쳐 넣으면 12줄인 표', first=190, h=50)

@figure('kf-39-5_못_읽는_한_건')
def f():
    v = log('java/BadRecord'); assert '[모두 참기만]' in v and '표에 있는 것 [E1, E3], 격리 0건' in v and '격리 1건' in v
    return matrix('못 읽는 한 건을 만났을 때', '설정', ['일감', '표에 있는 것', 'E2는 어디에'], [
        (('기본값', 'errors.tolerance=none'), [X('멈춤'), X('없음'), N('토픽에 그대로')]), (('참기만 함', '=all'), [G('계속 감'), ('E1, E3', 'now'), X('✕ 흔적 없음')]), (('참고 격리함', '=all + DLQ 토픽'), [G('계속 감'), G('E1, E3'), G('✓ 까닭과 함께 격리')])],
        '"참기"만 켜면 가장 위험해요. 커넥터는 멀쩡해 보여요', '못 읽는 레코드에서 기본값은 일감이 멈추고 참기만 하면 흔적 없이 사라지고 격리 토픽을 함께 정하면 까닭과 함께 남는 표', first=208, h=50)

@figure('kf-39-6_일꾼이_죽은_뒤')
def f():
    v = [float(x) for x in re.findall(r'^\s*([\d.]+)초', log('java/WorkerGone'), re.M)]
    f = Figure('죽은 뒤에도 한동안 "RUNNING"이라고 답해요', 268, '일꾼이 죽은 뒤 16초 동안 상태는 RUNNING으로 보이지만 아무도 일하지 않고 그 뒤 다른 일꾼이 이어받는 시간표')
    x = lambda t: 150 + t * 30
    f.text(24, 92, '상태 화면', 14, 'plain', True); f.box(x(0), 70, x(v[1]) - x(0) - 3, 36, 'RUNNING, 맡은 일꾼은 둘째(죽음)', tone='bad', size=14); f.box(x(v[1]), 70, 66, 36, '첫째', tone='good', size=14)
    f.text(24, 150, '실제로', 14, 'plain', True); f.empty(x(0), 128, x(v[1]) - x(0) - 3, 36, '아무도 일하지 않아요'); f.box(x(v[1]), 128, 66, 36, '옮김', tone='good', size=14)
    for t in (0, 5, 10, 16): f.text(x(t), 188, f'{t}초', 13, 'rest', False, 'middle')
    f.note(f'실습은 기다림을 8초로 줄였어요. 기본은 5분이에요', 206); return f
