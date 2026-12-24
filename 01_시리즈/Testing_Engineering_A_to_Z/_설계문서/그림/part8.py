"""8부(28~31장)의 그림. 값은 _실습/기록/backend/, messaging/의 28-*, 29-*, 30-*, 31-*에서 옮겼어요."""
import re

from te_fig import ROOT, Figure, bar, figure, lane, matrix, race, state

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
def find(name, pattern): return [int(g) for g in re.search(pattern, log(name), re.S).groups()]

LATE, = find('backend/28-luck', r'5ms 늦게 보내기: 100번 중 (\d+)번')
TOGETHER, = find('backend/28-luck', r'함께 출발하기: 100번 중 (\d+)번')
SERVERS, = find('backend/29-servers', r'synchronized 결함, 서버 둘: 100번 중 (\d+)번')
TIMES = r'가장 빠름 +(\d+)ms, 가운데 +(\d+)ms, 가장 느림 +(\d+)ms'
QUIET, BUSY = find('messaging/30-cost', '조용할 때: +' + TIMES), find('messaging/30-cost', '바쁠 때: ' + TIMES)
EARLY, = find('messaging/30-cost', r'바쁠 때.*? 100ms를 자면 20번 중 +(\d+)번')

MISS, CATCH = ('통과 (놓침)', 'bad'), ('실패로 잡음', 'good')
G, X, N = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest')

# ---- 28장 ----
@figure('te-28-1_읽은_뒤_만난다')
def f():
    return race('둘 다 읽은 자리에서 만나게 해요', [
        lane('U1', (0, 'AVAILABLE 7', '', 'main', 'r'), (1, '만남', '', 'now'), (2, '바꾸기', '', 'main', 'w')),
        state('B17', (0, 2, 'AVAILABLE 7', 'shared'), (2, 4, 'HELD 8', 'good')),
        lane('U2', (0, 'AVAILABLE 7', '', 'main', 'r'), (1, '만남', '', 'now'), (3, '바꾸기', '', 'main', 'x'))],
        4, '', 'U1과 U2가 모두 AVAILABLE 7을 읽고 만난 뒤 U1만 HELD 8로 바꾸고 U2의 바꾸기는 0행이 되는 시간표', times=['읽기', '배리어', '쓰기', '쓰기'], now=1, left=84)

@figure('te-28-2_몇_번_드러나나')
def f():
    rows = (('차례로 부르기', 0, 'bad'), ('5ms 늦게 보내기', LATE, 'bad'), ('함께 출발하기', TOGETHER, 'now'), ('읽은 뒤 만나기', 100, 'good'))
    f = Figure('겹치게 해야 결함이 드러나요', 74 + len(rows) * 46 + 8, '두 명이 모두 빌리는 결함을 네 방법으로 100번씩 돌렸을 때 드러난 횟수')
    for i, (n, v, t) in enumerate(rows):
        y = 68 + i * 46
        f.text(24, y + 21, n, 14, 'plain', True)
        f.shapes.append(f'<rect x="176" y="{y}" width="420" height="32" rx="6" fill="#F1F3F5"/>')
        if v: f.box(176, y, max(8, 420 * v / 100), 32, '', tone=t)
        f.text(608, y + 21, f'100번 중 {v}번', 14, t, True)
    return f

@figure('te-28-3_잠그면_못_만난다')
def f():
    f = Figure('잠그는 코드는 만날 수 없고, 기다리게 해야 해요', 330, '먼저 잠그는 코드에 배리어를 두면 둘 다 멈추고, 첫째가 잠근 것을 본 뒤 둘째를 보내면 기다림을 확인할 수 있는 비교')
    for k, (y0, n, tone, rows, out) in enumerate(((58, '잠근 뒤에 만나자고 함', 'bad', (('U1', (('잠금', 'main', 1), ('U2를 기다림', 'now', 3))), ('U2', (('', None, 1), ('U1의 잠금을 기다림', 'now', 3)))), '서로 기다리다 시간 초과'),
                                               (196, '잠근 것을 보고 둘째를 보냄', 'good', (('U1', (('잠금', 'main', 1), ('쥐고 있음', 'main', 2), ('커밋', 'good', 1))), ('U2', (('', '', 1), ('기다림을 확인', 'now', 2), ('거절', 'rest', 1)))), '한 명만 승인'))):
        f.text(24, y0 + 12, n, 14, tone, True); f.text(696, y0 + 12, out, 14, tone, True, 'end')
        for i, (who, parts) in enumerate(rows):
            y, x = y0 + 24 + i * 46, 70
            f.text(24, y + 23, who, 14, 'plain', True)
            for text, t, w in parts:
                if text: f.box(x + 2, y, w * 156 - 4, 36, text, tone=t, size=14)
                x += w * 156
    return f

@figure('te-28-4_버린_결과')
def f():
    f = Figure('연결이 하나면 둘은 만날 수 없어요', 274, '연결 풀이 하나뿐이라 두 작업이 모두 오류로 끝났는데 결과를 버리는 테스트는 통과하고 모으는 테스트는 실패하는 비교')
    f.box(24, 76, 132, 50, 'U1', sub='연결을 얻음', tone='main', size=14); f.box(24, 146, 132, 50, 'U2', sub='연결을 못 얻음', tone='rest', size=14)
    for y, t in ((101, '만남 시간 초과'), (171, '연결 시간 초과')): f.arrow(156, y, 200, y, tone='bad'); f.box(200, y - 25, 160, 50, t, tone='bad', size=14)
    f.arrow(360, 136, 410, 136)
    f.box(410, 76, 142, 50, '결과를 버림', tone='plain', size=14); f.arrow(552, 101, 576, 101, tone='bad'); f.box(576, 76, 120, 50, '통과 (놓침)', tone='bad', size=14)
    f.box(410, 146, 142, 50, '결과를 모음', tone='plain', size=14); f.arrow(552, 171, 576, 171, tone='good'); f.box(576, 146, 120, 50, '실패', tone='good', size=14)
    f.note('두 명이 빌리지는 않았어요. 아무도 못 빌렸어요.')
    return f

# ---- 29장 ----
@figure('te-29-1_성공_두_번의_뜻')
def f():
    return matrix('성공 두 번보다 승인 번호를 세요', '겹친 요청', ('성공한 답', '서로 다른 승인', '저장된 승인', '판정'), [
        (('같은 요청 둘', 'U1이 k1을 두 번'), [('2', 'plain'), G('1'), G('1'), G('정상')]), (('다른 두 사람', 'U1과 U2'), [('1', 'plain'), G('1'), G('1'), G('정상')]),
        (('다른 두 사람', '확인하지 않는 결함'), [('2', 'plain'), X('2'), X('2'), X('중복 승인')])],
        '', '겹친 요청 세 가지에서 성공한 답, 서로 다른 승인 번호, 저장된 승인의 수와 판정', h=54, first=196)

@figure('te-29-2_진_쪽도_풀린다')
def f():
    f = Figure('진 쪽이 잡은 자전거까지 풀려야 해요', 282, '같은 키로 B17과 B18을 동시에 요청하면 둘 다 자기 자전거를 잡은 뒤 승인을 적다가 한쪽이 거절되고 그 자전거가 AVAILABLE 7로 돌아가는 순서')
    for x, t in ((158, '자전거를 잡음'), (344, '승인을 적음'), (566, '끝난 뒤')): f.text(x, 72, t, 13, 'rest')
    for i, (who, bike, save, st, out, ot) in enumerate((('k1로 B17', 'B17 HELD 8', '저장', 'good', 'B17 HELD 8', 'good'), ('k1로 B18', 'B18 HELD 8', '유일 제약이 거절', 'bad', 'B18 AVAILABLE 7', 'good'))):
        y = 84 + i * 70
        f.text(24, y + 31, who, 14, 'plain', True); f.box(158, y, 142, 50, bike, tone='now', size=14); f.arrow(300, y + 25, 344, y + 25)
        f.box(344, y, 172, 50, save, tone=st, size=14); f.arrow(516, y + 25, 560, y + 25, tone=ot); f.box(560, y, 136, 50, out, tone=ot, size=13)
    f.note('어느 쪽이 이길지는 정해져 있지 않아요. 진 쪽의 답은 KEY_REUSED예요.')
    return f

@figure('te-29-3_서버가_둘이면')
def f():
    return matrix('자바의 잠금은 서버 하나 안에서만 통해요', '막는 방법', ('서버 하나', '서버 둘'), [
        (('synchronized', '자바의 잠금'), [('100번 중 0번', 'good'), (f'100번 중 {SERVERS}번', 'bad')]), (('조건을 단 UPDATE', 'DB가 확인'), [('100번 중 0번', 'good'), ('100번 중 0번', 'good')])],
        '숫자는 두 명이 함께 빌린 횟수예요.', '자바 잠금과 DB 조건을 서버 하나와 둘에서 100번씩 돌려 두 명이 빌린 횟수', h=58, first=220)

@figure('te-29-4_모르면_같은_키로')
def f():
    f = Figure('커밋했는지 모르면 같은 키로 다시 물어요', 272, '커밋의 답을 잃은 두 경우에 DB에 승인이 있거나 없지만 같은 키로 다시 물으면 모두 승인 한 건이 되는 그림')
    f.text(24, 72, '우리가 본 것', 13, 'rest'); f.text(222, 72, 'DB에 있는 승인', 13, 'rest'); f.text(560, 72, '끝난 뒤', 13, 'rest')
    f.box(24, 114, 146, 54, '답을 잃음', tone='now', size=14)
    for y, n, w, t in ((84, '1건', '전의 승인을 돌려줌', 'main'), (146, '0건', '새로 승인함', 'main')):
        f.arrow(170, 141, 222, y + 24); f.box(222, y, 110, 48, n, tone=t, size=14)
        f.arrow(332, y + 24, 560, y + 24); f.text(446, y + 16, w, 13, 'plain', False, 'middle'); f.box(560, y, 136, 48, '1건, HELD 8', tone='good', size=14)
    f.note('없다고 바로 실패로 적으면, 조금 뒤에 커밋될 수도 있어요.')
    return f

@figure('te-29-5_늦은_7')
def f():
    return race('7을 보고 온 작업은 9를 바꾸지 못해요', [
        lane('늦은 U1', (0, '7을 읽음', '', 'main', 'r'), (1, '멈춤', '', None, '', 2), (3, '바꾸기', '', 'main', 'x')),
        state('B17', (0, 1, '빔 7', 'shared'), (1, 2, '빌림 8', 'now'), (2, 4, '빔 9', 'shared')),
        lane('U2', (1, '빌림', '', 'main', 'w'), (2, '반납', '', 'main', 'w'))],
        4, '', '늦은 U1이 버전 7을 읽고 멈춘 사이 U2가 빌리고 반납해 9가 되었고 U1의 바꾸기는 0행이 되는 시간표', times=['', '', '', ''], now=3, left=96)

# ---- 30장 ----
@figure('te-30-1_맞았다가_틀려진다')
def f():
    f = Figure('맞은 순간에 그만 보면 틀려지는 것을 몰라요', 268, '점수가 1000에서 0.4초 뒤 1200이 되고 0.8초 뒤 1400이 되는데 점수를 기다린 테스트는 1200에서 멈추고 끝까지 기다린 테스트는 1400을 보는 시간표')
    x = lambda ms: 40 + ms * 0.64
    for a, b, t, tone in ((0, 400, '1,000점', 'rest'), (400, 800, '1,200점', 'good'), (800, 1000, '1,400점', 'bad')): bar(f, x(a) + 2, x(b) - 2, 66, t, tone, h=40)
    for at, y, t, tone in ((0, 142, '0.5초보다 짧게 자고 봄: 1,000점', 'rest'), (400, 178, '1,200점이 될 때까지 봄: 통과 (놓침)', 'bad')):
        f.line(x(at) + 16, 108, x(at) + 16, y - 14, tone, dashed=True); f.text(x(at) + 8, y + 2, t, 14, tone, True)
    f.line(x(800) + 16, 108, x(800) + 16, 206, 'good', dashed=True); f.text(696, 224, '일이 끝난 뒤에 봄: 실패로 잡음', 14, 'good', True, 'end')
    f.text(40, 254, '보상을 두 번 주는 결함이에요. 일 하나에 0.4초가 걸려요.', 13, 'rest')
    return f

@figure('te-30-2_기다림_넷')
def f():
    P = ('통과', 'good')
    return matrix('끝난 것을 확인한 테스트만 둘을 구분해요', '기다리는 방법', ('맞는 코드', '두 번 주는 결함'), [
        ('0.5초 자기', [X('실패 (헛경보)'), ('실패 (까닭이 다름)', 'now')]), ('1,200점이 될 때까지', [P, MISS]), ('1,200점이 0.2초 이어질 때까지', [P, MISS]), ('끝까지 처리될 때까지', [P, CATCH])],
        '', '네 가지 기다리는 방법을 맞는 코드와 두 번 주는 결함에 썼을 때의 판정', h=44, first=250)

@figure('te-30-3_잠의_값')
def f():
    f = Figure('같은 일도 컴퓨터가 바쁘면 오래 걸려요', 256, '메시지 하나를 끝까지 처리하는 데 걸린 시간의 범위를 조용할 때와 바쁠 때 견주고 100밀리초 잠이 어디에 있는지 보인 눈금')
    x = lambda ms: 130 + ms * 540 / 260
    for y, n, (lo, mid, hi), t in ((84, '조용할 때', QUIET, 'good'), (144, '바쁠 때', BUSY, 'bad')):
        f.text(24, y + 21, n, 14, 'plain', True); f.box(x(lo), y, x(hi) - x(lo), 32, '', tone=t); f.line(x(mid), y - 4, x(mid), y + 36, t, width=3)
        f.text(x(hi) + 10, y + 21, f'가운데 {mid}ms', 14, t, True)
    f.line(x(100), 128, x(100), 190, 'plain', dashed=True); f.text(x(100), 208, '100ms를 자고 봄', 14, 'plain', True, 'middle')
    f.text(24, 238, f'바쁠 때는 20번 가운데 {EARLY}번이 100ms보다 오래 걸렸어요.', 13, 'rest')
    return f

@figure('te-30-4_무엇을_먼저_적나')
def f():
    f = Figure('DB를 먼저 적으면 다시 받고, 위치를 먼저 적으면 잃어요', 300, '소비자가 두 일 사이에서 죽었을 때 DB를 먼저 커밋하면 다시 받아 1200점이 유지되고 위치를 먼저 적으면 보상이 사라져 1000점인 비교')
    for i, (n, a, at, b, again, out, t) in enumerate((('DB 먼저', 'DB: 1,200점', 'shared', '위치 0', '또 받음, 이미 준 것', '1,200점', 'good'), ('위치 먼저', '위치 1', 'main', 'DB: 1,000점', '받을 것이 없음', '1,000점', 'bad'))):
        y = 84 + i * 100
        f.text(24, y + 33, n, 14, 'plain', True); f.box(116, y, 126, 54, a, tone=at, size=14); f.arrow(242, y + 27, 280, y + 27, tone='bad')
        f.box(280, y, 72, 54, '죽음', tone='bad', size=14); f.text(316, y + 74, f'{b} 그대로', 13, 'rest', False, 'middle')
        f.arrow(352, y + 27, 390, y + 27); f.box(390, y, 168, 54, again, tone='now', size=14); f.arrow(558, y + 27, 596, y + 27, tone=t); f.box(596, y, 100, 54, out, tone=t, size=15)
    f.text(116, 72, '먼저 적은 것', 13, 'rest'); f.text(390, 72, '다시 켜면', 13, 'rest')
    return f

# ---- 31장 ----
@figure('te-31-1_죽을_수_있는_세_자리')
def f():
    f = Figure('어느 자리에서 죽어도 다시 켜면 한 번이에요', 286, '반납과 보낼 것을 함께 저장하고 릴레이가 Kafka로 옮기고 소비자가 지갑에 더하는 길에서 죽을 수 있는 세 자리')
    for x, w, n, s, t in ((24, 134, '반납 DB', '반납 + 보낼 것', 'shared'), (212, 88, '릴레이', '', 'main'), (354, 88, 'Kafka', '', 'now'), (496, 88, '소비자', '', 'main'), (616, 80, '지갑', '', 'shared')): f.box(x, 74, w, 60, n, sub=s, tone=t, size=14)
    for a, b in ((158, 212), (300, 354), (442, 496), (584, 616)): f.arrow(a, 104, b, 104)
    for x, a, b in ((185, '보내기 전', '보낼 것이 남음'), (327, '확인받고 적기 전', '또 보냄'), (600, '저장하고 위치 적기 전', '또 받음')):
        f.text(x, 160, '✕', 18, 'bad', True, 'middle'); f.text(min(x, 612), 182, a, 14, 'bad', True, 'middle'); f.text(min(x, 612), 204, b, 14, 'plain', False, 'middle')
    f.note('또 보내고 또 받는 것은 받은 기록과 지급 기록이 막아요.')
    return f

@figure('te-31-2_죽은_뒤와_켠_뒤')
def f():
    return matrix('잔액보다 가운데 숫자들이 많은 것을 말해요', '죽은 자리', ('못 보낸 것', 'Kafka', '받은 기록', '지갑'), [
        (('보내기 전', '적어 둔 것이 있음'), [('1 → 0', 'main'), ('0 → 1', 'main'), ('0 → 1', 'main'), G('1,200점')]), (('확인받고 적기 전', '두 번 보냄'), [('1 → 0', 'main'), ('1 → 2', 'now'), ('0 → 1', 'main'), G('1,200점')]),
        (('위치 적기 전', '두 번 받음'), [('0', 'rest'), ('1', 'rest'), ('1 → 1', 'now'), G('1,200점')]), (('적어 두지 않음', '저장 뒤 바로 보냄'), [('0', 'bad'), ('0', 'bad'), ('0', 'bad'), X('1,000점')])],
        '앞은 죽은 뒤, 뒤는 다시 켠 뒤의 수예요.', '세 자리에서 죽은 뒤와 다시 켠 뒤의 못 보낸 것, Kafka의 메시지, 받은 기록과 지갑 점수, 그리고 적어 두지 않는 결함', h=54, first=190)

@figure('te-31-3_9가_먼저_왔다')
def f():
    return matrix('빈 번호를 기다려야 200점을 잃지 않아요', '온 것', ('번호 순서대로 더함', '큰 번호만 받음'), [
        ('9번 −50점', [('1,000점, 8을 기다림', 'now'), ('950점', 'bad')]), ('8번 +200점', [G('1,150점'), X('950점 (버림)')]), ('9번 −50점, 또', [G('1,150점'), X('950점')])],
        '1,000점, 버전 7에서 시작해요.', '9번, 8번, 9번의 순서로 증분이 왔을 때 번호 순서대로 더하는 코드와 큰 번호만 받는 코드의 점수', h=44, first=180)

@figure('te-31-4_늦게_온_7')
def f():
    return race('지운 자리에 늦은 7이 들어와요', [
        lane('느린 조회', (0, '7을 읽음', '', 'main'), (1, '멈춤', '', None, '', 2), (3, '7을 넣음', '', 'now')),
        lane('승인', (1, 'DB를 8로', '', 'main'), (2, '캐시를 비움', '', 'main')),
        state('지우기만', (0, 3, '비어 있음', 'rest'), (3, 4, '빌릴 수 있음 7', 'bad')),
        state('8을 기억', (0, 2, '비어 있음', 'rest'), (2, 3, '비어 있음, 8', 'good'), (3, 4, '비어 있음, 8', 'good'))],
        4, '', '느린 조회가 7을 읽고 멈춘 사이 8이 되고 캐시를 비웠는데, 지우기만 하면 늦은 7이 들어오고 8을 기억하면 거절하는 시간표', times=['', '', '', ''], now=3, left=100, gap=20)
