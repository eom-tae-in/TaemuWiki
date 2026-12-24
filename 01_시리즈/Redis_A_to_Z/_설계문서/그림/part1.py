"""1부(00~03장)의 그림. 값은 _실습/기록/cli/00-*, 01-*, 02-*, 03-*와 probe/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, Figure, bar, figure, flow, hbars, keyspace, lane, matrix, race, ruler, state, steps

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest')

# ---- 00장 ----
@figure('rd-00-1_지운_뒤에_온_옛값')
def f():
    return race('지운 다음에 옛값이 들어왔어요', [
        lane('지도 조회', (0, 'DB에서 7 읽음', '', 'main'), (1, '멈춤', '', None, '', 2), (3, '7을 저장', '', 'bad', 'w')),
        state('Redis', (0, 3, '비어 있음', 'rest'), (3, 4, '7 AVAILABLE', 'bad')),
        lane('대여 승인', (1, '8로 커밋', '', 'good', 'w'), (2, '캐시 삭제', '', 'main', 'w^')),
        state('원본 DB', (0, 1, '7 AVAILABLE', 'rest'), (1, 4, '8 HELD', 'good'))],
        4, '', '조회가 DB에서 7을 읽고 멈춘 사이 승인이 8로 커밋하고 캐시를 지웠는데, 그 뒤에 조회가 7을 Redis에 넣는 시간표', now=3)

@figure('rd-00-2_삭제_0건과_1건')
def f():
    f = Figure('지운 개수가 0이든 1이든 옛값은 들어와요', 300, '캐시가 비어 있던 경우와 최신값이 있던 경우 모두 삭제 뒤에 늦은 저장이 오면 7이 남는 비교')
    for x, t in ((158, '지우기 전'), (318, 'DEL의 답'), (446, '늦은 저장'), (574, '남은 값')): f.text(x, 70, t, 13, 'rest')
    for i, (n, sub, before, tone, gone) in enumerate((('비어 있었다', '캐시 미스', None, 'rest', '0'), ('최신값이 있었다', '다른 조회가 넣음', '8:HELD', 'good', '1'))):
        y = 84 + i * 104
        f.text(24, y + 30, n, 14, 'plain', True); f.text(24, y + 50, sub, 13, 'rest')
        if before: f.box(158, y, 122, 70, before, tone=tone, size=14)
        else: f.empty(158, y, 122, 70, '없음')
        f.arrow(280, y + 35, 318, y + 35)
        f.box(318, y, 90, 70, gone, sub='지운 개수', tone='main', size=19); f.arrow(408, y + 35, 446, y + 35)
        f.box(446, y, 90, 70, '7 저장', tone='bad', size=14); f.arrow(536, y + 35, 574, y + 35, tone='bad')
        f.box(574, y, 122, 70, '7:AVAILABLE', tone='bad', size=14)
    return f

@figure('rd-00-3_정보의_나이')
def f():
    f = Figure('유효기간 30초인데 45초 지난 정보를 봐요', 214, '원본을 읽은 0초, 저장한 15초, 만료되는 45초를 눈금에 표시하고 유효기간은 저장한 때부터 세는 그림')
    x = ruler(f, 40, 680, 150, 0, 48, [(0, '0초 읽음', 'main'), (15, '15초 저장', 'bad'), (45, '45초 사라짐', 'good')])
    f.empty(x(0), 72, x(15) - x(0), 30, '멈춰 있던 시간')
    f.box(x(15), 72, x(45) - x(15), 30, '유효기간 30초', tone='main', size=14)
    f.box(x(0), 108, x(45) - x(0), 26, '화면에 보인 정보의 나이: 많으면 45초', tone='now', size=14)
    return f

@figure('rd-00-4_세_질문')
def f():
    f = Figure('캐시 삭제 한 번이 남긴 세 가지 질문', 262, '화면의 나이, 승인의 최종 판정, Redis 장애라는 세 질문과 각각을 다루는 부')
    for i, (q, who, where, t) in enumerate((('얼마나 옛 정보를 보나?', '표시용 캐시', '3부, 5부', 'main'), ('누가 승인을 정하나?', '원본 DB의 조건', '5부, 6부, 8부', 'good'), ('Redis가 멈추면?', '줄인 기능과 복구', '9부, 10부, 11부', 'shared'))):
        y = 62 + i * 64
        f.box(24, y, 230, 50, q, tone=t); f.arrow(254, y + 25, 296, y + 25, tone=t); f.box(296, y, 200, 50, who, size=14); f.arrow(496, y + 25, 538, y + 25); f.box(538, y, 158, 50, where, tone='rest', size=14)
    return f

# ---- 01장 ----
@figure('rd-01-1_세_자리')
def f():
    f = Figure('같은 값이 세 자리에 있을 수 있어요', 336, '서버 A와 서버 B 안의 메모리, 둘이 함께 보는 Redis, 기준이 되는 원본 DB')
    for i, (n, v, t) in enumerate((('서버 A의 메모리', '8 HELD', 'good'), ('서버 B의 메모리', '7 AVAILABLE', 'bad'))):
        x = 24 + i * 246; f.panel(x, 62, 226, 88, n, 'main'); f.box(x + 14, 98, 198, 40, v, tone=t, size=14)
        f.arrow(x + 113, 150, x + 113, 186, tone='main')
    f.panel(24, 186, 472, 60, '', 'shared'); f.text(40, 222, 'Redis', 15, 'shared', True); f.box(150, 196, 330, 40, '8 HELD', tone='good', size=14)
    f.arrow(260, 246, 260, 274, tone='rest')
    f.panel(24, 274, 472, 50, '', 'plan'); f.text(40, 304, '원본 DB', 15, 'plan', True); f.box(150, 280, 330, 38, '8 HELD, 이력 저장', tone='good', size=14)
    for y, a, b in ((106, '가장 빠름', '서버마다 따로'), (216, '네트워크 한 번', '모두 함께, 메모리'), (299, '가장 느릴 수 있음', '모두 함께, 디스크')):
        f.text(516, y - 4, a, 14, 'plain', True); f.text(516, y + 16, b, 13, 'rest')
    return f

COST = log('probe/CostOfHit')
def cost(p): return float(re.search(p, COST)[1])
@figure('rd-01-2_아끼는_시간')
def f():
    pk, heavy = cost(r'기본 키 조회: 캐시 없이 ([\d.]+)'), cost(r'20만 건 집계: 캐시 없이 ([\d.]+)')
    r = re.findall(r'적중률 (\d+)%면 평균 ([\d.]+) ms', COST); even = re.findall(r'적중률: ([\d.]+)%', COST)
    f = Figure('무거운 조회일수록 캐시가 이득이에요', 316, '기본 키 조회와 20만 건 집계의 캐시 없는 시간과 적중률별 평균 시간을 막대로 견준 그림')
    for k, (y0, name, most, rows, be) in enumerate(((58, '기본 키로 한 줄 읽기', max(pk, float(r[1][1])), (('캐시 없이', pk, 'rest'), ('적중률 95%', float(r[0][1]), 'good'), ('적중률 60%', float(r[1][1]), 'bad')), even[0]),
                                                 (190, '20만 건 집계', heavy, (('캐시 없이', heavy, 'rest'), ('적중률 95%', float(r[2][1]), 'good'), ('적중률 60%', float(r[3][1]), 'good')), even[1]))):
        f.text(24, y0 + 12, name, 14, 'plain', True); f.text(696, y0 + 12, f'본전이 되는 적중률 {be}%', 13, 'shared', True, 'end')
        for i, (n, v, t) in enumerate(rows):
            y = y0 + 22 + i * 30; f.text(24, y + 17, n, 14); f.box(120, y, max(4, 440 * v / most), 24, '', tone=t); f.text(128 + max(4, 440 * v / most), y + 17, f'{v:.2f} ms', 14, t, True)
    return f

# ---- 02장 ----
@figure('rd-02-1_GET_한_번의_길')
def f():
    f = Figure('GET 한 번은 이 길을 지나요', 268, '애플리케이션의 메서드 호출이 바이트로 바뀌어 네트워크를 지나고 서버가 실행한 뒤 다시 자바 값으로 돌아오는 길')
    top = (('get("k17")', '자바 메서드'), ('바이트로 바꾸기', '키와 명령'), ('TCP 연결', '보낸 순서대로'), ('명령 읽기', '길이만큼'))
    for i, (t, s) in enumerate(top):
        x = 24 + i * 174; f.box(x, 64, 150, 58, t, sub=s, tone='main' if i < 3 else 'shared', size=14)
        if i < 3: f.arrow(x + 150, 93, x + 174, 93, tone='main')
    f.arrow(621, 122, 621, 168, tone='shared')
    for i, (t, s) in enumerate((('"7:AVAILABLE"', '자바 String'), ('글자로 바꾸기', '없으면 null'), ('바이트로 답하기', '$11 …'), ('키 찾아 실행', '메모리에서'))):
        x = 24 + i * 174; f.box(x, 168, 150, 58, t, sub=s, tone='main' if i < 2 else 'shared', size=14)
        if i < 3: f.arrow(x + 174, 197, x + 150, 197, tone='good')
    f.text(24, 252, '파랑은 애플리케이션과 네트워크, 주황은 Redis 서버', 13, 'rest')
    return f

@figure('rd-02-2_길이를_먼저_적는_편지')
def f():
    f = Figure('RESP는 길이를 먼저 적어요', 232, 'GET k17 명령을 배열 2개, 3바이트 GET, 3바이트 k17로 나눠 적은 바이트')
    f.text(24, 72, '보내는 바이트', 13, 'rest')
    x = 24
    for t, w, tone in (('*2', 70, 'plan'), ('$3', 70, 'plan'), ('GET', 110, 'main'), ('$3', 70, 'plan'), ('k17', 110, 'main')): f.box(x, 82, w - 6, 40, t, tone=tone, code=True); x += w
    for cx, t in ((56, '조각 2개'), (126, '3바이트'), (216, '명령'), (306, '3바이트'), (396, '키')): f.text(cx, 142, t, 13, 'rest', anchor='middle')
    f.text(24, 176, '돌아온 바이트', 13, 'rest')
    x = 140
    for t, w, tone in (('$11', 70, 'plan'), ('7:AVAILABLE', 170, 'good')): f.box(x, 158, w - 6, 40, t, tone=tone, code=True); x += w
    f.text(24, 218, '조각마다 뒤에 줄바꿈(\\r\\n)이 붙어요', 13, 'rest')
    return f

@figure('rd-02-3_빈_값과_없는_키')
def f():
    return matrix('빈 문자열과 없는 키는 달라요', '', ('서버의 답', 'redis-cli', '자바 get()', 'EXISTS'), [
        (('빈 공지', '값이 있어요'), [('$0', 'good'), ('""', 'good'), ('""', 'good'), ('1', 'good')]), (('적은 적 없음', '키가 없어요'), [('$-1', 'rest'), ('(nil)', 'rest'), ('null', 'rest'), ('0', 'rest')])],
        '', '빈 문자열과 없는 키가 서버 바이트, CLI, 자바, EXISTS에서 다르게 보이는 표', h=50, first=150)

# ---- 03장 ----
@figure('rd-03-1_한_줄로_선_명령')
def f():
    f = Figure('무거운 명령 하나가 뒤의 모두를 세워요', 252, '세 연결의 명령이 한 줄로 실행되고 SMEMBERS가 끝날 때까지 GET 두 개가 기다리는 시간표')
    for i, n in enumerate(('연결 A', '연결 B', '연결 C')): f.text(24, 88 + i * 42, n, 14, 'plain', True)
    f.box(100, 68, 330, 32, 'SMEMBERS (멤버 50만 개)', tone='bad', size=14)
    f.empty(130, 110, 300, 32, '기다림'); f.box(434, 110, 56, 32, 'GET', tone='good', size=14)
    f.empty(180, 152, 310, 32, '기다림'); f.box(494, 152, 56, 32, 'GET', tone='good', size=14)
    f.line(100, 200, 696, 200, 'rest'); f.text(100, 222, '명령을 실행하는 스레드는 하나예요', 14, 'shared', True); f.text(696, 222, '시간 →', 13, 'rest', anchor='end')
    return f

SLOW = log('probe/SlowNeighbor')
@figure('rd-03-2_이웃이_만든_지연')
def f():
    rows = []
    for name, label, tone in (('조용할 때', '조용할 때', 'good'), ('KEYS', 'KEYS, 키 50만 개', 'bad'), ('SMEMBERS', 'SMEMBERS, 50만 개', 'bad'), ('DEL', 'DEL, 50만 개 집합', 'bad'), ('UNLINK', 'UNLINK, 같은 집합', 'good')):
        line = next(l for l in SLOW.splitlines() if l.startswith(name)); mid, worst = re.search(r'가운데 ([\d.]+) ms.*가장 느림 ([\d.]+)', line).groups()
        rows.append((label, float(worst), tone, f'{worst} ms'))
    return hbars('옆 연결의 GET이 가장 오래 기다린 시간', rows, '무거운 명령별로 다른 연결의 GET이 가장 오래 기다린 시간을 막대로 견준 그림', '가운데 값은 모두 0.2 ms 아래라, 평균만 보면 안 보여요.')

@figure('rd-03-3_일하는_스레드')
def f():
    f = Figure('명령은 한 줄, 곁의 일은 다른 스레드', 262, '주 스레드는 명령을 차례로 실행하고 입출력 스레드와 뒷정리 스레드, 저장용 자식 프로세스가 곁에서 일하는 그림')
    f.panel(24, 60, 432, 92, '주 스레드', 'shared')
    for i, t in enumerate(('읽기', '명령 실행', '답 쓰기')): f.box(40 + i * 136, 96, 126, 42, t, tone='shared' if i == 1 else 'plain', size=14)
    f.box(478, 60, 218, 92, '입출력 스레드', sub='읽기와 쓰기를 나눠 맡음\n기본은 꺼짐', tone='plan', size=14, dashed=True)
    f.box(24, 172, 324, 70, '뒷정리 스레드', sub='UNLINK한 메모리 반납, fsync, 파일 닫기', tone='rest', size=14)
    f.box(372, 172, 324, 70, '자식 프로세스', sub='스냅샷과 AOF 다시 쓰기 (9부)', tone='rest', size=14)
    return f
