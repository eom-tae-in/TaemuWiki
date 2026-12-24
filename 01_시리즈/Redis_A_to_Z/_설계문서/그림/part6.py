"""6부(20~23장)의 그림. 값은 _실습/기록/cli/2*와 probe/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, TONES, Figure, bar, figure, flow, hbars, keyspace, lane, matrix, pairs, race, ruler, state, steps, table

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N, W = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest'), lambda t: (t, 'now')

# ---- 20장 ----
@figure('rd-20-1_기한을_못_건_카운터')
def f():
    return race('기한을 못 건 카운터는 영영 남아요', [
        lane('앱', (0, 'INCR', '1', 'main', 'w'), (1, '앱이 죽음', 'EXPIRE 못 보냄', 'bad', '')),
        state('횟수', (0, 2, '1, 기한 없음', 'shared'), (2, 3, '3, 기한 없음', 'bad'), (3, 4, '4, 기한 없음', 'bad')),
        lane('다음 요청', (2, 'INCR 두 번', '3', 'main', 'w^'), (3, '11초 뒤', '4, 거절', 'bad', 'w^'))], 4,
        '세기와 기한 걸기를 한 번에 보내야 해요.', '횟수를 센 뒤 기한을 걸기 전에 앱이 죽어 카운터가 영원히 남는 시간표', left=100, now=1)

@figure('rd-20-2_네_방법으로_세기')
def f():
    rows = re.findall(r'^(\S.*?)\s{2,}((?:[OX]\s+){10})(\d+)번\s+(\d+)번', log('probe/FourWays'), re.M)
    at = [650, 950, 970, 1020, 1060, 1100, 1700, 1740, 1780, 2100]
    f = Figure('똑같은 열 번을 네 방법으로 세면 (1초에 세 번)', 376, '같은 때 도착한 요청 열 번을 네 가지 시간창으로 셌을 때 받아들인 것과 거절한 것')
    x = lambda ms: 196 + (ms - 500) / 1700 * 390
    f.text(690, 68, '1초 안에 최대', 13, 'rest', anchor='end')
    for k, (name, marks, n, most) in enumerate(rows):
        y = 96 + k * 54; f.text(24, y + 5, name, 14, 'plain', True); f.line(190, y, 596, y, 'rest')
        for i, (ms, m) in enumerate(zip(at, marks.split())):
            c = TONES['good' if m == 'O' else 'bad']; fill = c[0] if m == 'O' else '#FFFFFF'
            f.shapes.append(f'<circle cx="{x(ms):g}" cy="{y + (-7 if i % 2 == 0 else 7)}" r="6" fill="{fill}" stroke="{c[0]}" stroke-width="2" fill-opacity="0.9"/>')
        f.text(690, y + 5, f'{most}번', 16, 'good' if most == '3' else 'bad', True, 'end')
    for s in (1000, 2000):
        f.line(x(s), 80, x(s), 270, 'now', dashed=True); f.text(x(s), 288, f'{s // 1000}초', 13, 'rest', anchor='middle')
    f.note('채운 동그라미가 받아들인 요청이에요. 이동 시간창만 늘 3번을 지켜요.', 306)
    return f

@figure('rd-20-3_마흔_번을_한꺼번에')
def f():
    v = [int(x) for x in re.findall(r'허용\s+(\d+)', log('probe/Quota40'))]
    return hbars('세 번만 받아야 할 때 마흔 번이 함께 오면', [('읽고 나서 더하기', v[0], 'bad', f'{v[0]}번 허용'), ('스크립트 하나로', v[1], 'good', f'{v[1]}번 허용')],
        '읽고 더하기를 따로 할 때와 스크립트로 한 번에 할 때 허용한 요청 수', '거절은 끝나는 시각을 바꾸지 않아요.', left=150, right=110)

# ---- 21장 ----
@figure('rd-21-1_죽은_자리마다_다시_물으면')
def f():
    return matrix('도중에 죽은 뒤 같은 요청이 다시 오면', '', ('표시를 쓴 직후 죽음', 'DB에 커밋한 직후 죽음'), [
        (('표시만 믿기', 'SET NX가 있으면 성공'), [X('했다는데 승인 0건'), W('했대요, 번호는 몰라요')]),
        (('끝나고 표시', '없으면 새로 처리'), [N('해당 없음'), X('409, 이미 내 것인데')]),
        (('원본이 판정', '표시는 빠른 길'), [G('201 R1 버전 8'), G('201 R1 버전 8')])],
        '맞는 답은 원본의 기록에서만 나와요.', '멱등 처리 세 방법에서 프로세스가 죽은 자리에 따라 재요청이 받는 답', first=200, h=50)

@figure('rd-21-2_요청_하나의_세_상태')
def f():
    f = Figure('표시는 길을 줄이고, 답은 원본이 정해요', 300, '같은 요청의 표시가 없음과 진행 중과 끝남으로 바뀌고 원본의 고유 키가 최종 판정하는 흐름')
    for i, (n, s, tone) in enumerate((('표시 없음', '처음이거나 사라짐', 'rest'), ('DOING', '3초 뒤 저절로 풀림', 'now'), ('DONE', '처음 답을 담음', 'good'))):
        f.box(24 + i * 244, 74, 184, 58, n, sub=s, tone=tone, size=15)
    f.arrow(208, 95, 268, 95, 'NX', tone='main'); f.arrow(452, 95, 512, 95, '성공', tone='good')
    f.arrow(268, 120, 208, 120, tone='bad', dashed=True); f.text(238, 146, '죽으면', 13, 'bad', anchor='middle')
    f.box(146, 176, 428, 50, '원본: 승인 표의 고유 키', sub='지역, 사용자, 작업, 요청 번호', tone='good', size=14)
    f.arrow(340, 132, 340, 176, tone="main"); f.arrow(380, 176, 380, 132, tone="good")
    f.note('표시가 언제 사라져도 원본이 같은 답을 줘요.', 242)
    return f

@figure('rd-21-3_표시가_먼저_사라지면')
def f():
    return race('재시도가 표시보다 오래 살면', [
        lane('앱', (0, '첫 요청', 'SET NX → OK', 'good', 'w'), (1, '바로 다시', '(nil)', 'main', 'w'), (3, '한참 뒤', 'SET NX → OK', 'bad', 'w')),
        state('표시', (0, 2, '있음 (2초)', 'shared'), (2, 3, '사라짐', 'rest'), (3, 4, '또 있음', 'bad'))], 4,
        '원본에 고유 키가 없으면 여기서 두 번 처리돼요.', '중복 표시의 유효기간이 끝난 뒤 도착한 재시도가 새 요청으로 처리되는 시간표', left=70, now=3)

# ---- 22장 ----
@figure('rd-22-1_남의_임대를_지우면')
def f():
    return race('늦게 깬 A가 B의 임대를 지워요', [
        lane('A', (0, '잡기', '1초', 'main', 'w'), (1, '멈춤', '', None, '', 2), (3, 'DEL', '그냥 지움', 'bad', 'w')),
        state('임대', (0, 1, 'A', 'main'), (1, 2, '끝남', 'rest'), (2, 3, 'B', 'good'), (3, 4, '없음', 'bad'), (4, 5, 'C', 'shared')),
        lane('B와 C', (2, 'B 잡기', '30초', 'good', 'w^'), (4, 'C 잡기', 'B도 일하는 중', 'bad', 'w^'))], 5,
        '이름을 견주고 지우면 A는 0을 받고 B의 것이 남아요.', '기한이 끝난 작업자가 조건 없이 지워 새 주인의 임대가 사라지고 셋째가 들어오는 시간표', left=84, now=3)

@figure('rd-22-2_얼었다_깨면')
def f():
    return race('기한을 미뤄도, 멈추면 못 미뤄요', [
        lane('A', (0, '0.3초마다 미룸', '2초째 내 것', 'main', 'w'), (1, '프로세스가 멈춤', '', None, '', 2), (3, '깨어나 저장', 'A의 결과', 'bad', '')),
        state('임대', (0, 1, 'A', 'main'), (1, 2, '끝남', 'rest'), (2, 4, 'B', 'good')),
        lane('B', (2, '잡고 저장', 'B의 결과', 'good', 'w^'))], 4,
        'A는 저장한 다음에야 자기 것이 아님을 알았어요.', '기한을 계속 미루던 작업자가 멈춘 사이 기한이 끝나고 깨어나 새 결과를 덮는 시간표', left=70, now=3)

@figure('rd-22-3_전환되면_임대도_사라져요')
def f():
    return race('복제되기 전에 프라이머리가 죽으면', [
        lane('A', (0, '잡기', 'OK', 'main', 'w')),
        state('프라이머리', (0, 1, 'A', 'main'), (1, 2, '죽음', 'bad')),
        state('복제본', (0, 2, '아직 모름', 'rest'), (2, 4, 'B (새 프라이머리)', 'good')),
        lane('B', (3, '잡기', 'OK', 'bad', 'w^'))], 4,
        'A도 B도 OK를 받았어요. 둘 다 자기 차례로 알아요.', '임대가 복제되기 전에 장애 전환이 일어나 두 작업자가 함께 임대를 가지는 시간표', left=100, now=3)

# ---- 23장 ----
@figure('rd-23-1_저장하는_자리가_견줘요')
def f():
    return race('저장하는 자리가 번호를 견줘요', [
        lane('A (41번)', (0, '일 시작', '', 'main', ''), (1, '멈춤', '', None, '', 2), (3, '저장', '0행', 'bad', 'x')),
        state('job_result', (0, 2, 'initial · 40', 'rest'), (2, 4, 'new · 42', 'good')),
        lane('B (42번)', (2, '저장', '1행', 'good', 'w^'))], 4,
        '임대는 A를 못 막았지만, 42를 본 저장소는 41을 돌려보내요.', '41번 작업자가 멈춘 사이 42번이 저장하고 늦은 41번의 저장이 거절되는 시간표', left=104, now=3)

@figure('rd-23-2_누가_막아_주나')
def f():
    return matrix('무엇이 무엇을 막나', '', ('헛일 줄이기', '멈춘 작업자', '번호가 되돌아감'), [
        (('임대만', 'SET NX PX'), [G('막아요'), X('못 막아요'), X('못 막아요')]),
        (('임대 + 펜싱 번호', '저장소가 견줌'), [G('막아요'), G('막아요'), W('엉뚱한 쪽을 거절')]),
        (('원본의 조건', 'WHERE version = 7'), [W('모두 원본까지'), G('막아요'), G('상관없어요')])],
        '자전거 승인은 마지막 줄로 충분해요.', '임대와 펜싱 번호와 원본의 조건이 각각 막아 주는 문제', first=170, h=48)

@figure('rd-23-3_같은_번호가_두_번')
def f():
    return race('장애 전환 뒤 번호가 되돌아갔어요', [
        lane('A', (0, 'INCR', '42', 'main', 'w'), (3, '저장', '1행', 'now', '')),
        state('번호표', (0, 1, '42', 'main'), (1, 2, '프라이머리 죽음', 'bad'), (2, 3, '41에서 이어 감', 'rest'), (3, 5, '42', 'shared')),
        lane('B', (3, 'INCR', '42', 'bad', 'w^'), (4, '저장', '0행', 'bad', ''))], 5,
        '새 주인 B가 옛 주인 A와 같은 번호를 받아 거절당했어요.', '복제되지 않은 번호가 장애 전환으로 사라져 같은 번호가 두 번 발급되는 시간표', left=76, now=3)

@figure('rd-23-4_락을_두면_줄어드는_것')
def f():
    v = [int(x) for x in re.findall(r'요청 (\d+)번', log('probe/NeedLock'))]
    return hbars('100명이 같은 자전거를 누르면 원본까지 가는 요청', [('원본의 조건만', v[0], 'now', f'{v[0]}번'), ('앞에 락을 두면', v[1], 'good', f'{v[1]}번')],
        '락이 없을 때와 있을 때 원본 데이터베이스까지 도달한 요청 수', '승인은 두 방법 모두 1건이에요. 락은 정답이 아니라 부하를 바꿔요.', left=130, right=80)
