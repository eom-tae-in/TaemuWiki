"""5부(16~19장)의 그림. 값은 _실습/기록의 java/PollSizes, WaitForMore, Backlog, Restart, AutoCommit, LateRetry, LateOwner, NeverEnding, OutOfOrder, InParallel에서 옮겼어요."""
import re

from kf_fig import Figure, bar, figure, hbars, lane, log, matrix, plog, race, state, steps

# ---- 16장 ----
@figure('kf-16-1_세_개의_진도')
def f():
    f = Figure('한 번 다녀와서 1,000건, poll은 100건씩', 300, '소비자가 1,000건을 받아 두고 poll로 300건을 건넸으며 앱은 210건을 끝냈고 그룹이 저장한 위치는 아직 없는 그림')
    x = lambda v: 150 + v * 0.53
    for i, (name, v, text, tone) in enumerate((('받아 둔 것', 1000, '소비자 안의 통: 1,000건', 'shared'), ('position', 300, 'poll 3번 = 300', 'main'), ('끝낸 것', 210, '앱만 알아요', 'good'), ('저장한 위치', 0, '', 'rest'))):
        y = 70 + i * 52; f.text(24, y + 25, name, 14, 'plain', True)
        if v: bar(f, x(0), x(v), y, text, tone, h=38)
        else: f.line(x(0), y, x(0), y + 38, 'bad', width=3); f.text(x(0) + 10, y + 25, '없음. 아직 커밋을 안 했어요', 14, 'bad', True)
    f.text(24, 286, '넷은 저마다 따로 움직여요', 14, 'rest'); return f

@figure('kf-16-2_쌓기와_멈추기')
def f():
    t = log('java/Backlog'); v = [int(x.replace(',', '')) for x in re.findall(r'가장 많은 건수 ([\d,]+)', t)]
    return hbars('일이 느릴 때 메모리에 쌓인 건수', [('그냥 쌓기', v[0], 'bad', f'{v[0]:,}건'), ('넘치면 pause', v[1], 'good', f'{v[1]:,}건')], '받는 대로 큐에 쌓으면 2만 건 가까이 쌓이고 1,000건에서 pause하면 1,400건을 넘지 않는 비교', left=140, right=110)

@figure('kf-16-3_모아_받기')
def f():
    rows = re.findall(r'bytes +([\d,]+), fetch.max.wait.ms (\d+) → 60건에 다녀온 횟수 +(\d+), 도착까지 가운뎃값 (\d+)ms, 가장 늦은 것 (\d+)ms', log('java/WaitForMore'))
    cells = [((f'{a}바이트', f'최대 {b}ms'), [(f'{c}번', 'bad' if int(c) > 50 else 'good'), (f'{d}ms', 'good' if int(d) < 20 else 'now'), (f'{e}ms', 'good' if int(e) < 20 else 'bad' if int(e) > 400 else 'now')]) for a, b, c, d, e in rows]
    return matrix('모아 받으면 덜 다녀오고, 늦게 와요', '이만큼 모이면, 또는 이 시간이면', ['다녀온 횟수', '가운뎃값', '가장 늦은 것'], cells, '', '60건을 받을 때 바로 받기, 500ms 모으기, 100ms 모으기의 요청 횟수와 지연 비교', first=210, h=46)

# ---- 17장 ----
@figure('kf-17-1_어디서_시작하나')
def f():
    f = Figure('저장한 위치가 있으면 그 자리, 없으면 설정대로', 262, '저장한 위치 1이 있는 보상 그룹은 1번에서, 새 그룹은 earliest면 0번, latest면 3번에서 시작하는 그림')
    at = plog(f, 170, 132, [('E1,200', 'main'), ('E2,200', 'main'), ('E1,900', 'main')], cw=120, name='반납 토픽')
    for o, t, tone, y in ((0, '새 그룹, earliest', 'good', 84), (1, '보상 그룹(저장 1)', 'now', 84), (3, '새 그룹, latest', 'plan', 84)):
        f.text(at(o), y, t, 14, tone, True, 'middle'); f.arrow(at(o), y + 8, at(o), 130, tone=tone)
    f.text(24, 240, '보상 그룹은 earliest로 켜도 1번이에요', 14, 'rest'); return f

@figure('kf-17-2_자동_커밋의_세_결말')
def f():
    f = Figure('같은 자동 커밋, 세 가지 결말', 262, 'poll 반복 안에서 처리하면 E5와 E6이 두 번, 예외로 닫으면 E2부터 E4까지 사라지고, 다른 스레드에 넘기면 E3부터 E9까지 사라지는 그림')
    t = log('java/AutoCommit')
    def nums(kind, block):
        m = re.search(kind + r' (없음|E\d)(?:~E(\d))?', block)
        return set() if m[1] == '없음' else set(range(int(m[1][1]), int(m[2] or m[1][1]) + 1))
    for i, (name, sub, block) in enumerate(zip(('반복 안에서', '예외로 닫기', '넘기고 poll'), ('처리하다 죽음', 'close()', '하다 죽음'), re.split(r'\n(?=\S)', t.strip()))):
        y = 66 + i * 62; f.text(24, y + 18, name, 14, 'plain', True); f.text(24, y + 38, sub, 13, 'rest')
        two, none = nums('두 번 처리', block), nums('처리하지 않음', block)
        for k in range(10): f.box(140 + k * 56, y, 50, 42, f'E{k}', sub='두 번' if k in two else '사라짐' if k in none else '', tone='now' if k in two else 'bad' if k in none else 'good', size=14)
    return f

@figure('kf-17-3_뒤로_간_위치')
def f():
    return race('늦은 재시도가 저장한 위치를 뒤로 돌려요', [
        lane('소비자', (0, '5를 저장', '', 'main', 'x'), (1, '10을 저장', '', 'good', 'w'), (2, '5를 다시', '실패했던 것', 'bad', 'w')),
        state('저장한 위치', (0, 1, '없음', 'rest'), (1, 2, '10', 'good'), (2, 4, '5', 'bad')),
        lane('다시 켜면', (3, '5번부터', '5건을 또 처리', 'bad', 'r^'))],
        4, '', '5를 저장하는 첫 비동기 커밋이 실패하고 10이 저장된 뒤 5를 다시 보내 위치가 뒤로 가는 시간표', left=112, now=2)

# ---- 18장 ----
@figure('kf-18-1_늦은_주인')
def f():
    return race('A는 자기가 주인인 줄 알아요', [
        lane('A', (0, 'E1을 받음', '', 'main', 'r'), (1, '느린 처리', '', None, '', 2), (3, '200점 지급', '늦은 쓰기', 'bad')),
        state('파티션 주인', (0, 1.5, 'A', 'main'), (1.5, 4, 'B (3초가 지나서)', 'good')),
        lane('B', (2, 'E1을 받음', '200점 지급', 'good', 'r^'))],
        4, '', 'A가 E1을 오래 처리하는 동안 파티션 주인이 B로 바뀌고 B가 지급한 뒤 A도 지급하는 시간표', left=112, now=3)

@figure('kf-18-2_내려놓을_때')
def f():
    return steps('이름이 비슷해도 할 일이 달라요', ('불리는 함수', '지금 상태', '해도 되는 일'), [
        ('onPartitions\nRevoked', '곧 내려놓아요. 아직 내 것이에요', '끝낸 데까지\n저장', 'good'),
        ('onPartitions\nLost', '이미 남의 것이에요\n제한 시간을 넘겨 쫓겨났어요', '버리기만\n저장 금지', 'bad'),
        ('onPartitions\nAssigned', '새로 받았어요', '목록 새로\n만들기', 'main')],
        '', '세 가지 콜백마다 파티션의 주인이 누구이고 무엇을 해도 되는지 비교', widths=(140, 320, 150))

@figure('kf-18-3_끝없는_되풀이')
def f():
    f = Figure('제한보다 긴 묶음은 끝나지 않아요', 250, '제한 2초에 5건 묶음은 3초가 걸려 거절되고 되풀이되고 2건 묶음은 1.2초라 다음으로 넘어가는 비교')
    x = lambda s: 130 + s * 58
    for i, (name, dur, marks) in enumerate((('5건씩', 3.0, ('E0~E4', 'E0~E4', 'E0~E4')), ('2건씩', 1.2, ('E0~1', 'E2~3', 'E4~5', 'E6~7', 'E8~9')))):
        y = 76 + i * 84; f.text(24, y + 26, name, 15, 'plain', True); at = 0
        for k, m in enumerate(marks): f.box(x(at), y, dur * 58 - 6, 42, m, sub='거절됨' if i == 0 else '저장됨', tone='bad' if i == 0 else 'good', size=13 if i else 14); at += dur
    f.line(x(2) - 3, 66, x(2) - 3, 130, 'now', width=3); f.text(x(2) + 4, 142, 'poll 제한 2초를 넘어요', 14, 'now', True); f.text(130, 226, '묶음마다 1.2초라 제한 안에 다음 poll을 불러요', 14, 'good', True); return f

# ---- 19장 ----
@figure('kf-19-1_이어서_끝난_데까지')
def f():
    f = Figure('이어서 끝난 데까지만 저장해요', 316, '100, 103, 102, 101 순서로 끝날 때 저장해도 되는 위치가 101, 101, 101, 104인 그림')
    done = []
    for i, (o, nx) in enumerate(re.findall(r'(\d+) 끝남 → 저장해도 되는 다음 위치 (\d+)', log('java/OutOfOrder'))):
        done.append(int(o)); y = 72 + i * 58; f.text(24, y + 26, f'{o}이 끝남' if o != '103' else '103이 끝남', 14, 'plain', True)
        for k in range(4):
            n = 100 + k; f.box(140 + k * 92, y, 84, 42, str(n), sub='끝남' if n in done else '하는 중', tone='good' if n in done else 'now', size=14)
        f.arrow(512, y + 21, 560, y + 21, tone='main'); f.box(560, y, 130, 42, f'{nx} 저장', tone='good' if nx == '104' else 'main', size=15)
    return f

@figure('kf-19-2_일꾼과_poll_스레드')
def f():
    f = Figure('Kafka와 말하는 것은 poll 스레드 하나예요', 336, 'poll 스레드가 레코드를 키마다 정해진 줄로 넘기고 일꾼이 완료 쪽지를 돌려주면 이어서 끝난 데까지 저장하는 그림')
    f.box(24, 122, 150, 74, 'poll 스레드', sub='받기, 저장, pause', tone='main', size=15)
    for i, k in enumerate(('A:B1, A:B4', 'A:B2', 'A:B3, A:B5')):
        y = 70 + i * 70; f.box(290, y, 200, 48, f'일꾼 {i + 1}', sub=f'{k} 차례로', tone='good', size=14); f.arrow(174, 145 + i * 12, 290, y + 24, tone='main')
        f.arrow(490, y + 24, 556, 145 + i * 12, tone='good')
    f.box(556, 122, 140, 74, '완료 쪽지', sub='파티션마다 미완료 목록', tone='now', size=15)
    f.line(626, 196, 626, 284, 'now'); f.line(626, 284, 99, 284, 'now'); f.arrow(99, 284, 99, 196, tone='now')
    f.text(24, 316, 'poll 스레드가 이어서 끝난 데까지 커밋해요', 14, 'now', True); return f

@figure('kf-19-3_빠르기와_순서')
def f():
    rows = re.findall(r'^(.*?) → ([\d.]+)초, 동시에 맡은 것 최대 (\d+)건, 상태가 거꾸로 간 자전거 (\d+)대', log('java/InParallel'), re.M)
    return matrix('빨라지면서 순서도 지키려면', '400건, 한 건에 2~8ms', ['걸린 시간', '거꾸로 간 자전거'], [(n, [(f'{s}초', 'bad' if float(s) > 2 else 'good'), (f'{w}대', 'bad' if int(w) else 'good')]) for n, s, _, w in rows], '', '한 줄, 여덟이 아무거나, 여덟이 키마다 한 줄로 처리한 시간과 순서가 어긋난 자전거 수', first=230, h=46)
