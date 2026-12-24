"""11부(40~43장)의 그림. 값은 _실습/기록/cli/와 probe/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, Figure, bar, figure, flow, hbars, lane, mark, matrix, obj, race, ruler, state, steps

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N, W = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest'), lambda t: (t, 'now')

# ---- 40장 ----
@figure('rd-40-1_요청_하나가_시간을_쓰는_곳')
def f():
    f = Figure('GET 하나가 시간을 쓰는 여섯 곳', 318, '요청 하나가 연결 기다림, 가는 길, 줄 서기, 실행, 오는 길, 글자 풀기를 차례로 지나고 서버의 느린 명령 기록은 실행만 재는 모습')
    names = [('연결 기다림', 'rest', '앱'), ('가는 길', 'rest', '네트워크'), ('줄 서기', 'bad', 'Redis'), ('실행', 'good', 'Redis'), ('오는 길', 'rest', '네트워크'), ('글자 풀기', 'rest', '앱')]
    for i, (t, tone, who) in enumerate(names): f.box(24 + i * 112, 74, 104, 54, t, sub=who, tone=tone, size=14)
    x = 24 + 3 * 112
    f.line(x, 146, x + 104, 146, 'good', width=4); f.text(x + 52, 168, 'SLOWLOG이 재는 곳', 14, 'good', True, 'middle')
    f.line(24, 194, 688, 194, 'main', width=4); f.text(356, 216, '사용자가 기다리는 시간', 14, 'main', True, 'middle')
    f.note('서버 기록이 깨끗해도, 나머지 다섯 곳에서 느릴 수 있어요.', 238)
    return f

@figure('rd-40-2_평균은_느린_사람을_숨겨요')
def f():
    s = [[float(x) for x in re.findall(r'([\d.]+)ms', l)] for l in log('probe/SlowOnes').split('\n') if l.startswith('보고서')]
    show = lambda v: f'{v:.1f}ms'
    rows = [(n, [G(show(s[0][i])), (X if s[1][i] > 5 else G)(show(s[1][i]))]) for i, n in ((1, '50번째'), (0, '평균'), (2, '95번째'), (3, '99번째'))]
    return matrix('100명을 빠른 순서로 세우면', '몇 번째 사람인가', ('보고서 없음', '큰 보고서와 함께'), rows, '절반은 그대로 빨라요. 뒤쪽 몇 명만 훨씬 오래 기다려요.', '큰 보고서 작업이 있을 때와 없을 때의 평균과 50, 95, 99번째 사람이 기다린 시간', first=170, h=36)

@figure('rd-40-3_재는_쪽도_함께_멈춰요')
def f():
    s = re.findall(r'0\.1초 넘게 기다린 요청\s+([\d,]+)개', log('probe/WhoWaited'))
    f = Figure('서버가 1초 멈춘 동안 누가 기다렸을까요', 318, '답을 받아야 다음을 보내는 방법은 멈춘 동안 요청 하나만 재고, 시각을 정해 보내는 방법은 그동안 온 구백 명 남짓을 모두 재는 모습')
    f.box(280, 62, 200, 168, '', tone='now'); f.text(380, 82, '멈춘 1초', 14, 'now', True, 'middle')
    f.text(24, 126, '답을 받고 다음', 14, 'plain', True)
    for i in range(6): f.box(160 + i * 20, 108, 12, 26, '', tone='good')
    f.box(280, 108, 196, 26, '하나만 오래', tone='bad', size=13)
    for i in range(5): f.box(486 + i * 20, 108, 12, 26, '', tone='good')
    f.text(600, 126, f'{s[0]}개', 15, 'bad', True)
    f.text(24, 186, '정한 시각마다', 14, 'plain', True)
    for i in range(6): f.box(160 + i * 20, 160, 12, 40, '', tone='good')
    for i in range(10): f.box(280 + i * 20, 152 + i * 4, 196 - i * 20, 5, '', tone='bad')
    for i in range(5): f.box(486 + i * 20, 160, 12, 40, '', tone='good')
    f.text(600, 186, f'{s[1]}개', 15, 'bad', True); f.text(600, 84, '0.1초 넘음', 13, 'rest')
    f.note('사람은 서버가 멈춰도 계속 와요. 온 때부터 재야 해요.', 244)
    return f

@figure('rd-40-4_느린_곳마다_지문이_달라요')
def f():
    return matrix('원인마다 불어나는 칸이 달라요', '', ('연결 기다림', '오가기', '글자 풀기', 'SLOWLOG'), [
        ('옆의 느린 명령', [N('-'), X('늘어남'), N('-'), X('이름이 남음')]),
        ('먼 길', [N('-'), X('늘어남'), N('-'), N('없음')]),
        ('모자란 연결', [X('늘어남'), N('-'), N('-'), N('없음')]),
        ('큰 값', [N('-'), X('늘어남'), X('늘어남'), N('없음')])],
        '"Redis가 느려요" 넷 가운데 셋은 서버 기록에 없어요.', '느린 원인 넷마다 앱의 단계별 시간과 서버의 느린 명령 기록 가운데 어디가 달라지는지', first=140, h=40)

@figure('rd-40-5_같은_초에_놓고_보기')
def f():
    rows = [l for l in log('probe/SameWindow').split('\n')[1:] if l.strip()]
    app = [re.search(r'가장 긴 것 (\d+)ms', l) for l in rows]
    f = Figure('앱의 기록과 서버의 기록을 같은 초에 놓아요', 300, '아홉 초 동안 앱이 본 느린 요청과 서버의 기록을 같은 시간 줄에 놓아 서버 기록이 없는 느림을 찾는 모습')
    w = 64; x0 = 112
    for i in range(9): f.text(x0 + i * w + w / 2, 72, f'{i}초', 13, 'rest', anchor='middle')
    f.text(24, 112, '앱', 14, 'plain', True); f.text(24, 172, '서버', 14, 'plain', True)
    for i, m in enumerate(app):
        if m: f.box(x0 + i * w + 2, 88, w - 4, 38, f'{m[1]}ms', tone='bad', size=14)
        else: f.box(x0 + i * w + 2, 88, w - 4, 38, '', tone='plain')
    f.box(x0 + w + 2, 148, w - 4, 38, '조회', tone='now', size=14); f.box(x0 + 3 * w + 2, 148, w * 4 - 4, 38, 'fork와 저장', tone='now', size=14)
    f.empty(x0 + 7 * w + 2, 148, w - 4, 38, '없음')
    f.note('서버가 조용한데 앱만 느린 초가 있어요. 그때는 서버 밖을 봐요.', 214)
    return f

# ---- 41장 ----
@figure('rd-41-1_층마다_분모가_달라요')
def f():
    f = Figure('적중률은 "무엇의 몇 %인가"부터 물어요', 330, '요청 만 개 가운데 첫 층에서 6,500개, 둘째 층에서 2,800개가 끝나고 700개만 원본으로 가는 모습')
    for i, (name, total, hit, rate, nxt) in enumerate((('L1', 10000, 6500, '10,000의 65%', 3500), ('Redis', 3500, 2800, '3,500의 80%', 700), ('DB', 700, 0, '', 0))):
        y = 72 + i * 62; w = 460 * total / 10000; h = 460 * hit / 10000
        f.text(24, y + 26, name, 15, 'plain', True)
        if hit:
            f.box(90, y, h, 40, f'{hit:,} 적중', tone='good', size=14) if h > 130 else None
            if h <= 130: f.box(90, y, h, 40, f'{hit:,}', tone='good', size=14)
            f.box(90 + h, y, w - h, 40, f'{nxt:,}' if w - h > 40 else '', tone='bad', size=14); f.text(570, y + 26, rate, 14, 'good', True)
        else: f.box(90, y, w, 40, '', tone='bad'); f.text(90 + w + 10, y + 26, '700, 전체의 7%', 14, 'bad', True)
    f.note('Redis가 멈추면 3,500이 모두 DB로 가요. 평소 700의 다섯 배예요.', 264)
    return f

@figure('rd-41-2_마흔_칸이_모두_차야_해요')
def f():
    s = re.findall(r'통째로 적중\s+([\d.]+)%', log('probe/MapOf40'))
    f = Figure('키마다 95%인데 화면은 열에 하나만 통째로 적중', 330, '대여소 마흔 곳을 읽는 화면에서 키마다 따로 만료될 때와 지역이 함께 만료될 때 화면이 통째로 적중하는 비율이 크게 다른 모습')
    def grid(x, y, miss):
        for i in range(40): f.box(x + (i % 10) * 14, y + (i // 10) * 14, 11, 11, '', tone='bad' if i in miss else 'good')
    f.text(24, 84, '제각각 만료', 14, 'plain', True); f.text(24, 178, '함께 만료', 14, 'plain', True)
    for i, miss in enumerate(((7, 31), (12,), (), (3, 18, 26))): grid(130 + i * 142, 66, miss)
    for i, miss in enumerate(((), (), (), range(40))): grid(130 + i * 142, 160, miss)
    f.text(130, 142, f'빠진 칸이 하나도 없는 화면 {s[0]}%', 14, 'bad', True); f.text(130, 236, f'빠진 칸이 하나도 없는 화면 {s[1]}%', 14, 'good', True)
    f.note('키 적중률은 둘 다 95%예요. DB로 가는 화면 수는 17배 넘게 달라요.', 262)
    return f

@figure('rd-41-3_서버가_적중으로_세는_것')
def f():
    return matrix('서버의 숫자와 사용자의 숫자는 달라요', '', ('서버가 센 것', '실제로 있던 일'), [
        ('MGET 5개, 둘이 없음', [N('적중 3, 놓침 2'), W('요청 하나가 원본에')]),
        ('"없다"고 적어 둔 값', [G('적중'), W('찾는 것은 없었음')]),
        ('EXISTS, TTL', [G('적중'), W('값을 읽지 않음')]),
        ('SET, INCR', [N('세지 않음'), W('쓰기')])],
        '서버는 키를 세고, 사용자는 화면을 세요.', '명령마다 서버의 적중 수와 놓침 수에 어떻게 더해지는지와 실제로 일어난 일', first=220, h=38)

@figure('rd-41-4_느린_사람은_놓친_사람')
def f():
    rows = log('probe/ThreeShapes').split('\n'); i = next(k for k, l in enumerate(rows) if l.startswith('L1과')); p = re.findall(r'([\d.]+)ms', next(l for l in rows[i:] if '평소' in l))
    n = int(re.findall(r'DB 조회\s+([\d,]+)', next(l for l in rows[i:] if '평소' in l))[0].replace(',', '')); miss = round(n / 45)
    f = Figure('p95와 p99는 놓친 사람이 정해요', 270, '요청 백 개를 빠른 순서로 세우면 앞의 아흔둘은 캐시, 뒤의 여덟은 원본을 읽은 요청이라 95번째와 99번째가 원본의 속도인 모습')
    k = 672 / 100; cut = 100 - miss
    f.box(24, 96, k * cut, 46, f'캐시에서 끝난 {cut}명', tone='good', size=15); f.box(24 + k * cut, 96, k * miss, 46, '', tone='bad')
    f.text(696, 88, f'원본에 간 {miss}명', 14, 'bad', True, 'end')
    for at, v, tone in ((50, p[0], 'good'), (95, p[1], 'bad'), (99, p[2], 'bad')):
        f.line(24 + k * at, 142, 24 + k * at, 158, tone, width=2)
    f.text(24 + k * 50, 176, f'p50 {p[0]}ms', 14, 'good', True, 'middle'); f.text(24 + k * 95 - 6, 176, f'p95 {p[1]}ms · p99 {p[2]}ms', 14, 'bad', True, 'end')
    f.note('캐시를 더 빠르게 해도 p99는 그대로예요. 놓친 요청을 빠르게 해야 해요.', 204)
    return f

@figure('rd-41-5_메모리를_두_배씩')
def f():
    s = re.findall(r'(\d+)MB .*?적중률 ([\d.]+)%(?:.*?마다 \+([\d.]+)%p)?', log('probe/MoreMemory'))
    tone = ['good', 'good', 'main', 'main', 'rest']
    return hbars('메모리를 두 배씩 늘리면 적중률은', [(f'{mb}MB', float(h), tone[i], f'{h}%' + (f'  (1MB마다 +{d}%p)' if d else '')) for i, (mb, h, d) in enumerate(s)],
        '캐시 메모리를 1MB에서 16MB까지 두 배씩 늘릴 때의 적중률과 1MB마다 오른 폭', '처음 1MB가 가장 값져요. 인기 있는 것부터 담기기 때문이에요.', left=90, right=170, scale=100)

# ---- 42장 ----
@figure('rd-42-1_Redis가_멈췄는데_반납이_안_돼요')
def f():
    f = Figure('Redis가 멈췄는데, Redis를 안 쓰는 반납이 안 돼요', 330, '지도 요청이 멈춘 Redis를 지나 원본으로 몰려 데이터베이스 연결 열 개를 모두 차지하고 반납이 연결을 얻지 못하는 모습')
    f.box(24, 76, 130, 54, '지도 요청', sub='초마다 250번쯤', tone='main', size=14); f.box(230, 76, 110, 54, 'Redis', sub='멈춤', tone='bad', size=15); f.arrow(154, 103, 230, 103, tone='main')
    f.box(440, 76, 256, 118, '', tone='plain'); f.text(568, 98, 'DB 연결 10개', 14, 'plain', True, 'middle')
    for i in range(10): f.box(456 + (i % 5) * 46, 110 + (i // 5) * 38, 40, 30, '지도', tone='bad', size=13)
    f.arrow(340, 103, 440, 130, '모두 원본으로', tone='bad')
    f.box(24, 196, 130, 54, '반납 요청', sub='DB만 써요', tone='main', size=14); f.arrow(154, 223, 440, 180, tone='bad', dashed=True); f.text(300, 232, '남은 연결이 없음', 14, 'bad', True, 'middle')
    f.note('한 기능의 캐시 고장이 다른 기능의 고장이 돼요.', 268)
    return f

@figure('rd-42-2_셋을_막아야_반납이_살아요')
def f():
    s = re.findall(r'멈춘 동안\s+반납 제때 답함\s+([\d.]+)%\s+지도 제때 답함\s+([\d.]+)%(?: \((.*?)\))?', log('probe/Chain'))
    c = lambda v: (G if float(v) > 90 else X)(f'{float(v):.0f}%')
    return matrix('Redis가 멈춘 5초 동안 1초 안에 답한 비율', '', ('반납', '지도'), [
        (('기본값', '명령 하나를 60초까지'), [c(s[0][0]), c(s[0][1])]),
        (('0.1초만 기다림', '모두 DB로'), [c(s[1][0]), c(s[1][1])]),
        (('0.1초, 차단기, DB 자리 4개', '없으면 옛값'), [c(s[2][0]), G(f'100%, {s[2][2].split(",")[0]}')])],
        '빨리 포기하기만 해서는 부족해요. 원본도 지켜야 해요.', '세 가지 설정에서 Redis가 멈춘 동안 반납과 지도가 제때 답한 비율', first=250, h=50)

@figure('rd-42-3_거절과_침묵')
def f():
    return steps('안 되는 모양이 다르면 할 일도 달라요', ('무슨 일', '돌아온 것', '앱이 할 일'), [
        ('꺼짐', 'Connection refused', '다음 방법으로', 'main'),
        ('켜지는 중', 'LOADING', '다음 방법으로', 'main'),
        ('연결 자리 꽉 참', 'max number of clients', '연결 수를 확인', 'main'),
        ('긴 스크립트', 'BUSY', '운영자가 멈춤', 'main'),
        ('얼어 있음', '아무 말도 없음', '시간 한도만이 답', 'bad')],
        '가장 무서운 것은 오류가 아니라 침묵이에요.', 'Redis가 안 되는 다섯 가지 모양과 돌아온 답과 앱이 할 일', widths=(140, 300, 160))

@figure('rd-42-4_다시_보내기가_곱해져요')
def f():
    n = [int(x.replace(',', '')) for x in re.findall(r'닿은 명령\s+([\d,]+)번', log('probe/Retries'))]
    return hbars('사용자 요청 100번이 Redis에는', [('다시 보내지 않기', n[0], 'good', f'{n[0]}번'), ('한 층에서 세 번', n[1], 'now', f'{n[1]}번'), ('세 층에서 세 번씩', n[2], 'bad', f'{n[2]:,}번'), ('한 층, 예산 안에서', n[3], 'good', f'{n[3]}번')],
        '다시 보내는 방법마다 사용자 요청 백 번이 Redis에 몇 번 닿는지', '층마다 세 번이면 3 × 3 × 3이에요. 아픈 서버에 27배를 보내요.', left=170, right=90)

@figure('rd-42-5_차단기의_세_상태')
def f():
    f = Figure('차단기는 세 상태를 오가요', 262, '평소에는 묻고, 잇달아 실패하면 쉬고, 쉬는 시간이 끝나면 한 명만 보내 보는 차단기의 상태')
    f.box(24, 84, 160, 62, '평소', sub='모두 물어요', tone='good'); f.box(280, 84, 160, 62, '쉬는 중', sub='아무도 묻지 않아요', tone='bad'); f.box(536, 84, 160, 62, '한 명만', sub='되는지 물어봐요', tone='now')
    f.arrow(184, 104, 280, 104, '5번 실패', tone='bad'); f.arrow(440, 104, 536, 104, '0.5초 뒤', tone='main'); f.arrow(536, 130, 440, 130, '실패', tone='bad', above=False)
    f.line(616, 146, 616, 174, 'good'); f.line(616, 174, 104, 174, 'good'); f.arrow(104, 174, 104, 148, tone='good'); f.text(360, 168, '되면 모두 다시', 14, 'good', True, 'middle')
    f.note('쉬는 동안에는 기다리는 시간이 0이에요.', 198)
    return f

@figure('rd-42-6_빈_캐시로_문_열기')
def f():
    n = re.findall(r'동시에\s+(\d+)명\s+첫', log('probe/Rewarm')); less = [sum(map(int, x.split(','))) for x in re.findall(r'\[([\d, ]+)\]', log('probe/Rewarm'))]
    return hbars('빈 캐시로 다시 열 때 원본에 동시에 간 사람', [(name, int(n[i]), tone, f'{n[i]}명' + (f'  (안내로 바꾼 요청 {less[i]:,}개)' if less[i] else '')) for i, (name, tone) in enumerate((('그냥 열기', 'bad'), ('인기 600곳 먼저', 'now'), ('원본 자리 8개', 'good'), ('둘 다', 'good')))],
        '빈 캐시로 다시 열 때 네 방법마다 원본에 동시에 몰린 요청 수', '먼저 채우면 안내가 줄고, 자리를 정하면 원본이 버텨요.', left=170, right=230)

# ---- 43장 ----
@figure('rd-43-1_문은_다섯_개예요')
def f():
    return steps('문마다 막는 것이 달라요', ('문', '묻는 것', '못 막는 것'), [
        ('네트워크', '어디에서 왔나요?', '안에 들어온 사람', 'rest'),
        ('비밀값과 TLS', '누구인가요?', '비밀값을 가진 사람', 'rest'),
        ('ACL', '이 계정이 써도 되는 키인가요?', '같은 계정을 쓰는 사람들', 'rest'),
        ('앱의 권한 검사', '이 사람이 봐도 되나요?', '백업을 가진 사람', 'rest'),
        ('백업과 기록', '파일은 누가 열 수 있나요?', '여기가 마지막 문', 'good')],
        '위에서 못 막는 것을 아래 문이 막아요.', '네트워크, 인증, ACL, 앱의 권한 검사, 백업 접근이 저마다 막는 것과 못 막는 것', widths=(130, 320, 180))

@figure('rd-43-2_규칙_한_줄_읽기')
def f():
    f = Figure('ACL 규칙은 왼쪽부터 하나씩 더해요', 316, 'ACL SETUSER의 규칙 다섯 조각이 저마다 무엇을 허락하는지 풀어 쓴 모습')
    for i, (code, text, tone) in enumerate((('on >비밀값', '이 비밀값으로 들어올 수 있어요', 'rest'), ('~lab05:{A:*', '이 모양의 키만', 'main'), ('resetchannels', '채널은 하나도 안 돼요', 'rest'), ('-@all', '명령을 모두 거둬요', 'bad'), ('+get', 'GET 하나만 돌려줘요', 'good'))):
        y = 64 + i * 38; f.box(24, y, 210, 32, code, tone=tone, size=14, code=True); f.text(250, y + 21, text, 14, 'plain')
    f.text(500, 86, 'GET A/B17', 14, 'plain', True); mark(f, 610, 86, True, '됨')
    f.text(500, 122, 'SET A/B17', 14, 'plain', True); mark(f, 610, 122, False, 'NOPERM')
    f.text(500, 158, 'GET B/B17', 14, 'plain', True); mark(f, 610, 158, False, 'NOPERM')
    f.note('모두 막고 필요한 것만 여는 순서로 써요.', 258)
    return f

@figure('rd-43-3_들어와_있는_연결은')
def f():
    return matrix('바꾸면 누구에게 언제 통할까요', '', ('들어와 있는 연결', '새 연결'), [
        ('명령과 키 규칙', [G('바로 바뀜'), G('바뀜')]),
        ('비밀값 바꾸기', [X('그대로 씀'), G('옛 비밀값 거절')]),
        ('사용자 끄기 (off)', [X('그대로 씀'), G('거절')]),
        ('CLIENT KILL USER', [G('끊김'), N('다시 들어올 수 있음')]),
        ('사용자 지우기', [G('끊김'), G('거절')])],
        '비밀값이 새면 바꾸고, 끊고, 새 연결로 확인해요.', '권한을 바꾸는 방법마다 이미 들어와 있는 연결과 새 연결에 통하는지', first=210, h=36)

@figure('rd-43-4_계정은_하나_사람은_여럿')
def f():
    f = Figure('Redis는 앱 하나만 봐요', 296, '두 지역 직원이 같은 앱을 거쳐 같은 Redis 계정으로 읽기 때문에 사람을 가리는 일은 앱이 해야 하는 모습')
    f.box(24, 74, 130, 46, 'A 지역 직원', tone='main', size=14); f.box(24, 146, 130, 46, 'B 지역 직원', tone='shared', size=14)
    f.box(264, 92, 150, 82, '앱', sub='여기서 사람을 가려요', tone='good'); f.arrow(154, 97, 264, 118, tone='main'); f.arrow(154, 169, 264, 148, tone='rest')
    f.box(540, 74, 156, 118, 'Redis', sub='계정 app만 보여요', tone='rest'); f.arrow(414, 133, 540, 133, 'app으로', tone='main')
    f.note('ACL은 앱과 앱 사이를, 앱은 사람과 사람 사이를 갈라요.', 230)
    return f
