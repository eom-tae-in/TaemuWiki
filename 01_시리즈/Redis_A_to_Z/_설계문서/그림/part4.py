"""4부(12~15장)의 그림. 값은 _실습/기록/cli/12-*~15-*와 probe/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, TONES, Figure, bar, figure, flow, hbars, keyspace, lane, matrix, pairs, race, ruler, state, steps, table

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest')

# ---- 12장 ----
@figure('rd-12-1_하나씩과_한꺼번에')
def f():
    f = Figure('줄어드는 것은 오가는 횟수예요', 330, '명령을 하나씩 보내면 답을 받을 때마다 왕복하고, 파이프라인은 여러 명령을 한 번에 보내고 답을 이어서 받는 비교')
    def road(x, title, tone, sub):
        f.text(x, 66, title, 15, tone, True); f.text(x + 300, 66, sub, 13, 'rest', anchor='end')
        for i, n in enumerate(('앱', 'Redis')): f.box(x + i * 236, 78, 64, 30, n, tone='rest', size=14); f.line(x + 32 + i * 236, 108, x + 32 + i * 236, 306, 'rest', width=1.5)
    road(24, '하나씩', 'bad', '왕복 세 번'); road(396, '파이프라인', 'good', '왕복 한 번')
    for i in range(3):
        y = 124 + i * 62
        f.arrow(56, y, 292, y + 14, tone='bad'); f.arrow(292, y + 28, 56, y + 42, tone='bad', dashed=True); f.text(174, y - 2, f'GET {i + 1}', 13, 'plain', anchor='middle')
    for i in range(3):
        f.arrow(428, 126 + i * 16, 664, 140 + i * 16, tone='good'); f.arrow(664, 196 + i * 16, 428, 210 + i * 16, tone='good', dashed=True)
    f.text(546, 122, 'GET 1, 2, 3', 13, 'plain', anchor='middle'); f.text(546, 270, '답 1, 2, 3', 13, 'plain', anchor='middle')
    return f

@figure('rd-12-2_왕복이_만드는_시간')
def f():
    t = log('probe/RoundTrips').split('가는 데')[1]
    v = [float(x.replace(',', '')) for x in re.findall(r'([\d.,]+)ms\n?', t.split('\n', 1)[1])]
    return hbars('왕복에 2ms 걸리는 길에서 천 개 읽기', [('GET 하나씩', v[0], 'bad', f'{v[0] / 1000:.1f}초'), ('파이프라인', v[1], 'good', f'{v[1]:.0f}ms'), ('MGET 한 번', v[2], 'good', f'{v[2]:.0f}ms')],
        '천 개를 하나씩 읽을 때와 묶어서 읽을 때 걸린 시간', '서버가 일한 시간은 비슷해요. 나머지는 모두 길에서 쓴 시간이에요.', left=130, right=110)

@figure('rd-12-3_묶음_사이에_끼어드는_남')
def f():
    a = re.findall(r'본 값 ([\d,]+)가지', log('probe/CutIn'))
    f = Figure('파이프라인은 자리를 맡아 두지 않아요', 262, '파이프라인으로 보낸 명령 사이에 다른 연결의 쓰기가 들어가고, MULTI 묶음 사이에는 들어가지 않는 비교')
    for i, (n, seq, tone, r) in enumerate((('파이프라인', ('GET', 'GET', '남의 INCR', 'GET', 'GET'), 'bad', f'본 값 {a[3]}가지'), ('MULTI', ('GET', 'GET', 'GET', 'GET', '남의 INCR'), 'good', f'본 값 {a[4]}가지'))):
        y = 70 + i * 66; f.text(24, y + 26, n, 14, 'plain', True); x = 130
        for s in seq:
            w = 100 if '남' in s else 70; f.box(x, y, w, 40, s, tone='now' if '남' in s else 'main', size=14); x += w + 6
        f.text(696, y + 26, r, 14, tone, True, 'end')
    f.note('GET 2만 개를 보내는 동안 다른 연결이 값을 계속 바꿨어요.')
    return f

@figure('rd-12-4_답을_못_받은_명령')
def f():
    t = log('probe/LostReplies'); got = int(re.search(r'답 (\d+)개', t)[1]); un = int(re.search(r'모르는 것 (\d+)개', t)[1]); end = re.search(r'뒤: (\d+)점', t)[1]
    f = Figure('답이 끊겨도 서버는 이미 일했어요', 250, '더하기 천 개를 보냈는데 답은 일부만 받고 서버에서는 천 개가 모두 실행된 상태')
    k = 560 / 1000
    f.text(24, 92, '앱이 아는 것', 14, 'plain', True); f.box(136, 70, got * k, 36, f'성공 {got}', tone='good', size=14); f.box(136 + got * k + 4, 70, un * k - 4, 36, f'모름 {un}', tone='now', size=14)
    f.text(24, 146, '서버가 한 것', 14, 'plain', True); f.box(136, 124, 560, 36, '1,000번 모두 더함', tone='main', size=14)
    f.note(f'모르는 {un}개를 실패로 보고 다시 보내면 {int(end):,}점이 돼요.')
    return f

@figure('rd-12-5_묶음_크기가_옮기는_비용')
def f():
    rows = re.findall(r'^\s+([\d,]+)\s+([\d,]+)ms\s+([\d.]+)MB\s+([\d.]+)ms', log('probe/BatchSize'), re.M)
    def r(x):
        n, ms, mb, ping = x; s = float(ms.replace(',', ''))
        return ((f'{n}개씩', ''), [(f'{s / 1000:.1f}초' if s >= 1000 else f'{s:.0f}ms', 'bad' if s > 1000 else 'good'), (f'{mb}MB', 'bad' if float(mb) > 5 else 'good')])
    return matrix('1KB 값 2만 개를 읽을 때', '', ('모두 읽기', '서버에 쌓인 답(최대)'), [r(x) for x in rows], '100~1,000개쯤에서 왕복은 거의 없어지고 메모리는 작아요.', '한 묶음의 크기마다 걸린 시간과 서버에 쌓인 답의 크기', first=176, h=38)

# ---- 13장 ----
@figure('rd-13-1_오류가_난_때에_따라')
def f():
    return steps('오류를 언제 알았는지가 결과를 갈라요', ('무엇이 틀렸나', '언제 알게 되나', '남은 것'), [
        ('명령의 모양\n(인자 빠짐)'.replace('\n', ' '), '줄에 세울 때 바로 오류. EXEC가 통째로 거절', '하나도 실행 안 됨', 'good'),
        ('값의 종류 (글자에 +1)', '줄에는 섰다가 EXEC에서 실행할 때', '그 하나만 실패\n앞뒤는 그대로 남음', 'bad')],
        '되돌리기(롤백)는 어느 쪽에도 없어요.', '큐에 넣을 때의 오류와 실행할 때의 오류가 남기는 결과', widths=(176, 300, 156))

@figure('rd-13-2_줄_세웠다가_한꺼번에')
def f():
    return race('EXEC 전에는 아무것도 바뀌지 않아요', [
        lane('연결 A', (0, 'MULTI', '', 'main', ''), (1, 'DECR', 'QUEUED', 'main', ''), (2, 'GET', 'QUEUED', 'now', ''), (4, 'EXEC', '1, "1"', 'good', 'w')),
        state('남은 대수', (0, 4, '2', 'shared'), (4, 5, '1', 'good')),
        lane('연결 B', (3, 'GET', '"2"', 'rest', 'r^'))], 5,
        'A의 GET도 줄에 설 뿐이라, 그 답을 보고 결정할 수 없어요.', 'MULTI 안의 명령은 줄만 서고 EXEC에서 한꺼번에 실행되며, 그 전까지 다른 연결은 옛값을 보는 시간표', left=100, now=2)

@figure('rd-13-3_롤백이_있는_곳과_없는_곳')
def f():
    return steps('한 대를 옮기다 둘째 변경이 실패하면', ('누가', '무슨 일이 있었나', '남은 것'), [
        ('Redis MULTI', 'S1에서 빼기 성공, S2에 더하기 오류', '한 대가 사라짐\nS1=1', 'bad'), ('MySQL 트랜잭션', 'S1에서 빼기 성공, S2에 더하기 오류, ROLLBACK', '처음 그대로\nS1=2', 'good')],
        '', 'Redis의 MULTI는 앞의 변경을 남기고 MySQL은 롤백으로 되돌리는 비교', widths=(150, 326, 156))

# ---- 14장 ----
@figure('rd-14-1_지켜보고_바뀌었으면_멈추기')
def f():
    return race('내가 읽은 뒤 남이 바꿨으면 EXEC가 멈춰요', [
        lane('연결 A', (0, 'WATCH', '지켜보기', 'main', ''), (1, 'GET', '"7"', 'main', 'r'), (3, 'MULTI', 'SET 9', 'main', ''), (4, 'EXEC', '(nil)', 'bad', 'x')),
        state('lab05:watch', (0, 2, '7', 'shared'), (2, 5, '8', 'good')),
        lane('연결 B', (2, 'SET 8', '먼저 바꿈', 'good', 'w^'))], 5,
        '8이 지켜졌어요. A는 WATCH부터 다시 해요.', 'WATCH로 지켜보던 값이 바뀌어 EXEC가 실행을 멈추고 8이 남는 시간표', left=112, now=2)

@figure('rd-14-2_몰릴수록_헛수고가_늘어요')
def f():
    rows = re.findall(r'^\s+(\d+)명\s+([\d,]+)\s+([\d,]+)\s+(\d+)', log('probe/Retry'), re.M); I = lambda s: int(s.replace(',', ''))
    def r(x): 
        n, ok, tr, g = x; per = I(tr) / I(ok)
        return ((f'{n}명이 함께', ''), [(f'{per:.1f}번', 'good' if per < 1.5 else 'now' if per < 3 else 'bad'), (f'{g}건', 'good' if g == '0' else 'now' if int(g) < 20 else 'bad')])
    return matrix('같은 값을 지켜보고 고치기', '', ('한 번 고치는 데 든 시도', '열 번 해도 못 고침'), [r(x) for x in rows], '한 사람에 20번씩 고쳤어요. 같은 일을 INCR로 하면 실패가 없어요.', '동시에 고치는 사람 수에 따라 시도와 포기가 늘어나는 표', first=170, h=38)

@figure('rd-14-3_연결을_함께_쓰면')
def f():
    return race('남의 묶음에 내 저장이 딸려 들어갔어요', [
        lane('요청 1', (0, 'MULTI', '묶음 시작', 'main', 'w'), (2, 'DISCARD', '묶음 취소', 'main', 'w')),
        state('한 연결', (0, 1, '줄 세우는 중', 'shared'), (1, 2, 'SET도 줄에 섬', 'now'), (2, 3, '모두 버림', 'bad')),
        lane('요청 2', (1, 'SET S2 5', '저장한 줄 앎', 'now', 'w^'), (3, 'GET S2', '없음', 'bad', ''))], 4,
        '오류가 나지 않아요. MULTI와 WATCH는 혼자 쓰는 연결에서만 해요.', '두 요청이 연결 하나를 함께 써서 한 요청의 저장이 다른 요청의 취소에 휩쓸리는 시간표', left=100, now=1)

# ---- 15장 ----
@figure('rd-15-1_판단까지_서버에서')
def f():
    f = Figure('판단과 변경 사이에 아무도 못 들어와요', 262, '앱에서 읽고 판단하면 사이에 남이 들어오고, 스크립트로 보내면 서버 안에서 읽기와 판단과 쓰기가 이어지는 비교')
    for i, (n, seq, tone) in enumerate((('앱에서 판단', (('GET', 'main'), ('남의 DECR', 'now'), ('1이면 빼기', 'main'), ('DECR', 'bad')), 'bad'), ('스크립트', (('GET', 'main'), ('1이면 빼기', 'main'), ('DECR', 'good'), ('남의 요청', 'now')), 'good'))):
        y = 70 + i * 66; f.text(24, y + 26, n, 14, 'plain', True); x = 126
        if i: f.panel(120, y - 6, 382, 52, '', 'good')
        for s, t in seq: w = 118; f.box(x, y, w, 40, s, tone=t, size=14); x += w + 10 + (6 if i and s == 'DECR' else 0)
        f.text(696, y + 26, '-1대' if i == 0 else '0대', 14, tone, True, 'end')
    f.note('대신 스크립트가 도는 동안에는 모두가 기다려요.')
    return f

@figure('rd-15-2_검사를_앞에_두기')
def f():
    return steps('스크립트도 도중에 멈추면 쓴 것이 남아요', ('순서', '무슨 일이 있었나', 'S1, S2'), [
        ('쓰면서 확인', 'S1에서 빼고, S2에 더하다 오류', '1, HELD\n한 대가 사라짐', 'bad'), ('모두 확인하고 쓰기', 'S2가 숫자가 아님을 먼저 알고 그만둠', '1, HELD\n바뀐 것 없음', 'good')],
        '', '쓰기 전에 모든 값을 검사하면 도중에 멈춰도 남는 것이 없는 비교', widths=(160, 320, 148))

@figure('rd-15-3_guard_네_갈래')
def f():
    f = Figure('버전을 견줘 네 가지로 답해요', 310, '들어온 버전과 기억하는 버전을 견줘 오래된 것, 같은 것, 앞선 것, 기억이 없는 것으로 나누는 갈래')
    f.box(24, 130, 150, 56, 'fill 7', sub='늦게 온 저장', tone='main', size=14); f.arrow(174, 158, 214, 158)
    f.box(214, 130, 150, 56, 'rev와 비교', sub='지금 기억은 8', tone='shared', size=14)
    for i, (a, b, c, t) in enumerate((('더 작음', 'STALE', '저장 안 함', 'bad'), ('같음', 'FILLED', '저장. 이미 같으면 UNCHANGED', 'good'), ('더 큼', 'AHEAD', '변경 소식부터 확인', 'now'), ('기억 없음', 'NEED_REBUILD', '원본에서 다시 세움', 'now'))):
        y = 62 + i * 60; f.arrow(364, 158, 420, y + 23); f.box(420, y, 276, 46, f'{a}: {b}', sub=c, tone=t, size=14)
    return f

@figure('rd-15-4_이름표로_부르기')
def f():
    return race('서버가 잊었으면 글 전체를 다시 보내요', [
        lane('앱', (0, 'EVALSHA', '이름표 40바이트', 'main', 'w'), (1, 'NOSCRIPT', '모르는 이름', 'bad', 'r'), (2, 'EVAL', '글 전체', 'main', 'w'), (3, 'EVALSHA', '다시 이름표로', 'good', 'w')),
        state('서버의 기억', (0, 2, '비어 있음 (다시 켜짐)', 'rest'), (2, 4, 'guard.lua를 기억함', 'good'))], 4,
        '', '이름표로 불렀다가 서버가 모르면 글 전체를 보내고 다음부터 이름표를 쓰는 순서', left=112)
