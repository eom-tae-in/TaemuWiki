"""3부(08~11장)의 그림. 값은 _실습/기록의 java/WhenDone, FiveEndings, LeaderOnly, OneByOne, Tuning-rush, Tuning-calm, Shape, WhichTimeout, RetryOrResend, OrderSwap에서 옮겼어요."""
import re

from kf_fig import G, N, X, Figure, bar, figure, hbars, lane, log, matrix, plog, race, state, steps

# ---- 08장 ----
@figure('kf-08-1_접수증과_배달_확인')
def f():
    return race('send는 접수증이고, get이 배달 확인이에요', [
        lane('내 코드', (0, 'send', '', 'main', 'w'), (1, '접수증 받음', '끝났나? 아니요', 'now'), (2, 'get으로 기다림', '', None, '', 2), (4, '오프셋 0', '배달 확인', 'good')),
        state('대기 묶음', (0, 1, 'E1', 'main'), (1, 2, '더 올 것을 기다림', 'main'), (2, 5, '비어 있음', 'rest')),
        lane('배달 스레드', (2, '묶음을 보냄', '', 'shared', 'w'), (4, '답을 받음', '', 'shared', 'r')),
        state('브로커 파일', (0, 3, '아직 없음', 'rest'), (3, 5, 'E1', 'good'))],
        5, '', 'send가 돌아온 뒤에도 레코드는 프로듀서의 대기 묶음에 있고, 배달 스레드가 보낸 뒤에야 브로커 파일에 적혀 get이 돌아오는 시간표', left=132, now=1, times=['0ms', '20ms', '300ms', '…', '350ms'])

@figure('kf-08-2_실패가_나타나는_자리')
def f():
    return steps('어디까지 갔느냐에 따라 실패가 나타나는 자리가 달라요', ('단계', '하는 일', '실패하면'), [
        ('안내장 받기', '파티션과 리더의 주소를 알아내요', 'send가 멈춘 뒤\nFuture에 예외', 'now'),
        ('바이트로 바꾸기', '키와 값을 직렬화해요', 'send가\n바로 던짐', 'bad'),
        ('크기 재기', 'max.request.size를 넘나 봐요', 'Future에 예외', 'now'),
        ('묶음에 넣기', '파티션마다 한 묶음씩 쌓아요', 'send가 멈춘 뒤\nFuture에 예외', 'now'),
        ('보내고 답 받기', '배달 스레드가 브로커와 주고받아요', 'Future에 예외\n저장됐을 수도', 'bad')],
        '', '안내장 받기, 직렬화, 크기 재기, 묶음에 넣기, 보내고 답 받기의 다섯 단계와 각 단계에서 실패가 나타나는 자리', widths=(130, 320, 162))

@figure('kf-08-3_같은_예외_다른_결과')
def f():
    f = Figure('앱이 받은 예외는 같은데, 브로커는 달라요', 268, '요청이 가다 사라진 경우와 답이 오다 사라진 경우 모두 앱은 TimeoutException을 받지만 저장된 줄은 0과 1로 다른 비교')
    for x, t, i, kept, tone in ((24, '요청이 가다 사라짐', 0, '저장 0줄', 'rest'), (372, '답이 오다 사라짐', 1, '저장 1줄', 'now')):
        f.panel(x, 62, 324, 188, t, 'plain')
        f.box(x + 14, 104, 92, 56, '앱', sub='Timeout', tone='bad', size=14); f.box(x + 218, 104, 92, 56, '브로커', sub=kept, tone=tone, size=14)
        if i == 0:
            f.line(x + 106, 120, x + 158, 120, 'main', width=2); f.text(x + 162, 125, '✕', 16, 'bad', True)
        else:
            f.arrow(x + 106, 120, x + 218, 120, '', tone='main'); f.line(x + 218, 146, x + 172, 146, 'main', width=2); f.text(x + 154, 151, '✕', 16, 'bad', True)
        f.text(x + 162, 200, '1.5초 뒤 TimeoutException', 14, 'bad', True, 'middle')
        f.text(x + 162, 226, '다시 보내도 한 줄' if i == 0 else '다시 보내면 두 줄', 14, 'good' if i == 0 else 'bad', True, 'middle')
    return f

# ---- 09장 ----
@figure('kf-09-1_어디까지_기다리나')
def f():
    f = Figure('acks는 "누가 적을 때까지 기다리나"예요', 316, 'acks 0은 기다리지 않고, 1은 리더만, all은 리더와 따라온 복제본 모두가 적을 때까지 기다리는 비교')
    for i, (a, who, t, tone) in enumerate((('acks=0', 0, '보내면 성공으로 쳐요', 'bad'), ('acks=1', 1, '리더 혼자 적으면 성공', 'now'), ('acks=all', 3, '따라온 복제본이|모두 적으면 성공', 'good'))):
        y = 62 + i * 82; f.box(24, y, 104, 62, a, tone='main', size=15)
        for k, n in enumerate(('리더 1번', '복제본 2번', '복제본 3번')):
            on = k < who; f.box(170 + k * 112, y, 104, 62, n, sub='적은 것을 확인' if on else '모름', tone=tone if on else 'rest', size=14, dashed=not on)
        f.arrow(128, y + 31, 170, y + 31, tone='main'); 
        for k, line in enumerate(t.split('|')): f.text(514, y + 36 - 10 * t.count('|') + 21 * k, line, 14, tone, True, room=182)
    return f

@figure('kf-09-2_성공이라던_반납이_사라졌어요')
def f():
    return race('성공이라고 답한 리더가, 베껴 주기 전에 죽었어요', [
        lane('앱(acks=1)', (0, 'E1 성공', '', 'good', 'w'), (1, 'E2 성공', '오프셋 1', 'good', 'w')),
        state('리더 1번', (0, 1, 'E1', 'shared'), (1, 2, 'E1, E2', 'shared'), (2, 4, '꺼짐', 'rest')),
        state('복제본 2번', (0, 3, 'E1', 'main'), (3, 4, 'E1 (새 리더)', 'bad')),
        lane('나중에 읽기', (3, 'E1뿐', 'E2는 어디에?', 'bad', 'r'))],
        4, '', 'acks=1로 E2가 성공했지만 복제본이 베끼기 전에 리더가 꺼져, 새 리더에는 E1만 남는 시간표', left=128, now=3, times=['함께 있을 때', '복제본이 멈칫', '리더 꺼짐', '새 리더'])

@figure('kf-09-3_몇_대까지_버틸까')
def f():
    return matrix('복제본 3개일 때, acks=all이 쓸 수 있는 경우', '따라온 복제본(ISR)', ('min 1', 'min 2', 'min 3'), [
        ('3대', [G('씀'), G('씀'), G('씀')]),
        ('2대', [G('씀'), G('씀'), X('거절')]),
        ('1대(리더만)', [('씀, 사본 없음', 'now'), X('거절'), X('거절')])],
        '', '따라온 복제본 수와 min.insync.replicas의 조합마다 acks=all 쓰기를 받는지 거절하는지', first=190, h=46)

# ---- 10장 ----
def calm():
    return [(a.strip(), float(b), float(c), int(d.replace(',', ''))) for a, b, c, d in re.findall(r'^(.*?)\s*\| p50\s+([\d.]+)ms \| p99\s+([\d.]+)ms \| 요청\s+([\d,]+)개', log('java/Tuning-calm'), re.M)]
def rush():
    return [(a.strip(), int(b.replace(',', '')), int(d.replace(',', '')), float(m), float(c)) for a, b, d, m, c in re.findall(r'^(.*?)\s*\|\s*([\d,]+)건/초 \| 요청\s+[\d,]+개, 묶음\s+([\d,]+)건 \|\s+([\d.]+)MB \| CPU ([\d.]+)초', log('java/Tuning-rush'), re.M)]

@figure('kf-10-1_한가할_때와_몰릴_때')
def f():
    c, r = {x[0]: x for x in calm()}, {x[0]: x for x in rush()}
    f = Figure('기다림은 한가할 때만 느려지게 해요', 288, 'linger를 0, 5, 50으로 바꿨을 때 한가할 때의 지연은 늘고, 몰릴 때의 처리량은 거의 같은 막대 비교')
    for x, t, rows, most, tone in ((24, '한가할 때: 한 건의 지연(가운뎃값)', [(n, c[k][1], f'{c[k][1]}ms') for n, k in (('0', 'linger.ms=0'), ('5', '기본값'), ('50', 'linger.ms=50'))], 26, 'bad'),
                                  (372, '몰릴 때: 1초에 보낸 건수', [(n, r[k][1], f'{r[k][1] / 10000:.0f}만') for n, k in (('0', 'linger.ms=0'), ('5', '기본값'), ('50', 'linger.ms=50'))], 1_000_000, 'good')):
        f.panel(x, 62, 324, 208, t, 'plain')
        f.text(x + 14, 122, 'linger.ms', 13, 'rest')
        for i, (n, v, label) in enumerate(rows):
            y = 134 + i * 44; f.text(x + 50, y + 20, n, 14, 'plain', True, 'end'); w = max(3, 190 * v / most)
            f.shapes.append(f'<rect x="{x + 62}" y="{y}" width="{w:g}" height="28" rx="5" fill="{"#FFE3E3" if tone == "bad" else "#D3F9D8"}" stroke="{"#E03131" if tone == "bad" else "#2F9E44"}" stroke-width="1.5"/>')
            f.text(x + 70 + w, y + 20, label, 14, tone, True)
    return f

@figure('kf-10-2_묶음은_언제_떠날까')
def f():
    f = Figure('자리가 다 차거나, 시간이 되면 떠나요', 262, '묶음이 batch.size만큼 차면 바로, 덜 차도 linger.ms가 지나면 떠나는 두 경우')
    for i, (t, n, why, tone) in enumerate((('몰릴 때', 6, 'batch.size가 참: 바로 출발', 'good'), ('한가할 때', 2, 'linger.ms가 지남: 덜 찬 채 출발', 'now'))):
        y = 66 + i * 96; f.text(24, y + 34, t, 14, 'plain', True)
        f.panel(118, y, 318, 58, '', 'shared')
        for k in range(6):
            if k < n: f.box(126 + k * 51, y + 9, 46, 40, '반납', tone='main', size=13)
            else: f.empty(126 + k * 51, y + 9, 46, 40)
        f.arrow(436, y + 29, 474, y + 29, tone=tone); a, b = why.split(': '); f.text(482, y + 24, a, 14, tone, True); f.text(482, y + 46, b, 14, tone)
    return f

@figure('kf-10-3_압축의_값')
def f():
    r = {x[0]: x for x in rush()}
    return matrix('같은 반납 10만 건을 압축해 봤어요', '', ('디스크', '프로듀서 CPU', '1초에 보낸 건수'), [
        (n, [(f'{r[k][3]}MB', t), (f'{r[k][4]:.2f}초', u), (f'{r[k][1] / 10000:.0f}만', w)]) for n, k, t, u, w in (
            ('안 함', '기본값', 'rest', 'rest', 'rest'), ('lz4', 'compression.type=lz4', 'good', 'rest', 'good'), ('zstd', 'compression.type=zstd', 'good', 'rest', 'rest'), ('gzip', 'compression.type=gzip', 'good', 'bad', 'bad'))],
        '', '압축 안 함, lz4, zstd, gzip의 디스크 크기와 CPU 시간과 초당 건수 비교', first=110, h=40)

@figure('kf-10-4_한_건씩_기다리면')
def f():
    v = [int(x.replace(',', '')) for x in re.findall(r'모두 ([\d,]+)ms', log('java/OneByOne'))]
    return hbars('반납 300건을 모두 확인할 때까지', [('한 건씩, linger 5', v[0], 'bad', f'{v[0]:,}ms'), ('한 건씩, linger 0', v[1], 'now', f'{v[1]}ms'), ('맡기고 나중에', v[2], 'good', f'{v[2]}ms')],
                 '한 건씩 기다리면 1.8초, 맡기고 나중에 확인하면 8밀리초인 막대 그래프', left=170)

# ---- 11장 ----
@figure('kf-11-1_누가_다시_보냈나')
def f():
    f = Figure('같은 번호표로 다시 오면 한 줄, 새 번호표면 두 줄', 292, '라이브러리의 재시도는 같은 순번이라 브로커가 한 줄만 남기고, 앱이 다시 send하면 새 순번이라 두 줄이 되는 비교')
    for x, t, a, b, rows, tone in ((24, '라이브러리가 다시 보냄', '순번 0', '순번 0', ['E1'], 'good'), (372, '앱이 send를 다시 부름', '순번 0', '순번 1', ['E1', 'E1'], 'bad')):
        f.panel(x, 62, 324, 212, t, tone)
        f.box(x + 16, 104, 138, 52, 'E1', sub=f'첫 전송, {a}', tone='main', size=14); f.box(x + 170, 104, 138, 52, 'E1', sub=f'다시, {b}', tone='main' if tone == 'good' else 'bad', size=14)
        f.arrow(x + 85, 156, x + 85, 196, tone='main'); f.arrow(x + 239, 156, x + 239, 196, tone='rest' if tone == 'good' else 'bad', dashed=tone == 'good')
        f.box(x + 16, 198, 138, 34, 'E1', tone='shared', size=14)
        if tone == 'good': f.text(x + 239, 220, '이미 있음', 14, 'good', True, 'middle')
        else: f.box(x + 170, 198, 138, 34, 'E1', tone='bad', size=14)
        f.text(x + 162, 260, '저장된 줄 1' if tone == 'good' else '저장된 줄 2', 15, tone, True, 'middle')
    return f

@figure('kf-11-2_제한_시간_셋')
def f():
    f = Figure('제한 시간마다 재는 구간이 달라요', 276, 'max.block.ms는 send가 돌아오기 전, delivery.timeout.ms는 돌아온 뒤 전체, request.timeout.ms는 요청 한 번을 재는 시간 막대')
    f.text(24, 88, '하는 일', 14, 'plain', True)
    for a, b, t, tone in ((118, 214, 'send 안', 'main'), (220, 262, '묶기', 'rest'), (268, 368, '요청 1', 'shared'), (374, 404, '쉼', 'rest'), (410, 510, '요청 2', 'shared'), (516, 546, '쉼', 'rest'), (552, 652, '요청 3', 'shared')): bar(f, a, b, 68, t, tone)
    for y, n, spans, tone in ((126, 'max.block.ms', ((118, 214),), 'main'), (176, 'request.timeout.ms', ((268, 368), (410, 510), (552, 652)), 'shared'), (226, 'delivery.timeout.ms', ((220, 652),), 'good')):
        for a, b in spans: f.line(a, y, b, y, tone, width=5); f.line(a, y - 7, a, y + 7, tone, width=2); f.line(b, y - 7, b, y + 7, tone, width=2)
        f.text(spans[0][0], y + 24, n, 14, tone, True)
    f.line(217, 62, 217, 250, 'rest', dashed=True, width=1); f.text(210, 230, 'send가 돌아온 때', 13, 'rest', anchor='end'); return f

@figure('kf-11-3_순서가_뒤집힌_자전거')
def f():
    return race('앞의 요청만 거절되면 뒤의 것이 먼저 앉아요', [
        lane('프로듀서', (0, '8 대여 중', '첫 번째 시도', 'main', 'x'), (1, '9 반납됨', '', 'good', 'w'), (2, '8 대여 중', '다시 보냄', 'bad', 'w')),
        state('B17의 파티션', (0, 1, '7', 'shared'), (1, 2, '7, 9', 'shared'), (2, 4, '7, 9, 8', 'bad')),
        lane('지도', (3, '대여 중', '실제는 반납됨', 'bad', 'r'))],
        4, '', '상태 8의 요청이 거절된 사이 상태 9가 먼저 저장되고, 다시 보낸 8이 뒤에 앉아 지도가 대여 중으로 보이는 시간표', left=128, now=2)
