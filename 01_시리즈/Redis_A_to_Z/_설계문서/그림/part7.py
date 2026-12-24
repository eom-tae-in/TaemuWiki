"""7부(24~27장)의 그림. 값은 _실습/기록/cli/2*와 probe/, events/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, TONES, Figure, bar, figure, flow, hbars, keyspace, lane, matrix, pairs, race, ruler, state, steps, table

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N, W = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest'), lambda t: (t, 'now')

# ---- 24장 ----
@figure('rd-24-1_끊긴_동안의_방송')
def f():
    return race('끊긴 동안의 방송은 다시 오지 않아요', [
        lane('보내는 쪽', (0, 'v8', '받은 연결 1', 'main', 'w'), (1, 'v9', '받은 연결 0', 'bad', 'w'), (3, 'v10', '받은 연결 1', 'main', 'w')),
        state('채널', (0, 4, '지금 듣는 연결에만 전하고, 남기지 않아요', 'shared')),
        lane('듣는 쪽', (0, 'v8 받음', '', 'good', 'r'), (1, '연결 끊김', '', None, ''), (2, '다시 구독', '', 'now', 'w^'), (3, 'v10 받음', '', 'good', 'r'))], 4,
        'v9가 있었다는 것조차 알 수 없어요.', '구독자의 연결이 끊긴 사이 발행된 v9가 전달되지 않고 다시 이은 뒤 v10만 오는 시간표', left=90, now=1)

@figure('rd-24-2_다시_이으면_지금_값부터')
def f():
    return race('다시 이을 때 지금 값을 읽어 메워요', [
        lane('방송', (0, 'v8', '', 'main', ''), (1, 'v9', '아무도 못 들음', 'bad', ''), (4, 'v10', '', 'main', '')),
        state('화면', (0, 3, 'v8', 'rest'), (3, 4, 'v9', 'good'), (4, 5, 'v10', 'main')),
        lane('듣는 쪽', (0, '받음', '', 'main', 'w^'), (1, '끊김', '', None, ''), (2, '다시 구독', '저절로', 'now', ''), (3, 'GET 지금 값', 'v9', 'good', 'w^'), (4, '받음', '', 'main', 'w^'))], 5,
        '빠진 소식이 아니라, 지금 상태를 가져와요.', '구독이 다시 이어질 때 원본에서 현재 값을 읽어 화면을 맞추는 시간표', left=84, now=2)

@figure('rd-24-3_받은_연결_1의_뜻')
def f():
    n = re.search(r'([\d,]+)번 보냈을', log('probe/SlowListener'))[1]
    return flow('PUBLISH의 답 1은 "보낼 줄에 넣었다"예요', [('PUBLISH', '답은 1', 'main'), ('보낼 줄', '서버 메모리에 쌓임', 'now'), ('네트워크', '느리거나 막힘', 'rest'), ('앱의 처리', '했는지 모름', 'bad')],
        '발행한 메시지가 서버의 출력 줄과 네트워크를 거쳐 앱에 이르기까지', f'읽지 않는 구독자에게 {n}번을 보내자 서버가 연결을 끊었어요.', labels={})

# ---- 25장 ----
@figure('rd-25-1_소식은_지울_때_와요')
def f():
    rows = re.findall(r'키\s+([\d,]+)개.*?마지막 ([\d,]+)ms', log('probe/LateNotice'))
    v = [int(m.replace(',', '')) for _, m in rows]
    return hbars('정한 시각부터 마지막 만료 소식까지', [(f'{n}개', x, 'good' if x < 500 else 'now' if x < 2000 else 'bad', f'{x / 1000:.1f}초 뒤') for (n, _), x in zip(rows, v)],
        '같은 시각에 끝나는 키의 수에 따라 마지막 만료 소식이 온 시각', '소식은 끝나는 시각이 아니라 Redis가 실제로 지울 때 와요.', left=130, right=110)

@figure('rd-25-2_소식과_원본_훑기')
def f():
    gone = set(re.findall(r'R\d\d', re.search(r'빠진 것: (.*)', log('events/ExpiryCharge'))[1]))
    f = Figure('요금 열 건 가운데 소식으로 붙은 것', 250, '만료 소식으로 처리된 대여와 구독이 끊긴 동안 빠진 대여, 원본을 훑어 채운 결과')
    for k, name in enumerate(('만료 소식만', '원본 훑기까지')):
        y = 74 + k * 56; f.text(24, y + 23, name, 14, 'plain', True)
        for i in range(10):
            r = f'R{i + 1:02d}'; miss = r in gone
            tone = ('bad' if miss else 'main') if k == 0 else ('good' if miss else 'main')
            f.box(150 + i * 55, y, 48, 36, r if not (miss and k == 0) else '빠짐', tone=tone, size=13, bold=False)
    f.note(f'두 서버가 꺼진 사이 {len(gone)}건이 끝났고, 그 소식은 다시 오지 않았어요.', 190)
    return f

# ---- 26장 ----
@figure('rd-26-1_기록과_두_가지_자리')
def f():
    f = Figure('기록은 남고, 그룹마다 자리를 따로 기억해요', 380, '스트림의 기록 여섯 개와 그룹 두 개가 저마다 어디까지 나눠 줬고 무엇이 확인되지 않았는지')
    f.text(24, 94, 'Stream', 14, 'shared', True)
    for i in range(6): f.box(112 + i * 98, 72, 90, 36, f'{1000 + i}-0', tone='shared', size=14, bold=False)
    for k, (g, given, pend, note) in enumerate((('rewards', 4, {2: 'w1', 3: 'w2'}, '확인 안 됨 2건'), ('stats', 6, {}, '모두 확인'))):
        y = 146 + k * 88; f.text(24, y + 16, g, 14, 'main', True); f.text(24, y + 36, note, 13, 'rest')
        for i in range(6):
            who = pend.get(i)
            f.box(112 + i * 98, y, 90, 44, ('처리 중' if who else '확인함') if i < given else '아직', sub=who or '', tone='now' if who else 'good' if i < given else 'rest', size=13, bold=bool(who))
        x = 112 + given * 98 - 4
        f.line(x, y - 14, x, y + 50, 'main', width=3)
    f.text(112 + 4 * 98 - 4, 126, '여기까지 나눠 줌', 13, 'main', True, 'middle')
    f.note('읽어도 기록은 그대로예요. 그룹의 자리와 목록만 바뀌어요.', 322)
    return f

@figure('rd-26-2_기호_세_개')
def f():
    return steps('어디부터 읽을지 정하는 기호', ('치는 말', '뜻', '언제'), [
        ('XREADGROUP … >', '아직 그룹의 누구에게도 안 준 것', '평소', 'main'),
        ('XREADGROUP … 0', '내가 받고 확인하지 않은 것', '다시 켜졌을 때', 'now'),
        ('XGROUP CREATE … 0', '이 그룹은 처음 기록부터', '지난 것도 필요', 'good'),
        ('XGROUP CREATE … $', '이 그룹은 지금 다음 것부터', '지난 것은 건너뜀', 'rest')],
        '0은 자리마다 뜻이 달라요.', '스트림을 읽을 위치를 정하는 기호 네 가지의 뜻과 쓰는 때', widths=(180, 300, 140))

@figure('rd-26-3_나누면_순서가_뒤집혀요')
def f():
    return race('나눠 받으면 끝나는 순서가 달라져요', [
        lane('w1', (0, 'B17 v8 받음', '', 'main', ''), (1, '느린 일', '', None, ''), (3, 'v8 저장', '늦게 끝남', 'bad', 'w')),
        state('화면의 B17', (0, 2, 'v7', 'rest'), (2, 3, 'v9', 'good'), (3, 4, 'v8', 'bad')),
        lane('w2', (1, 'B17 v9 받음', '', 'main', ''), (2, 'v9 저장', '', 'good', 'w^'))], 4,
        '받는 순서는 지켜져도, 끝나는 순서는 아니에요.', '한 그룹의 두 작업자가 같은 자전거의 두 버전을 나눠 받아 옛 버전이 나중에 저장되는 시간표', left=100, now=3)

@figure('rd-26-4_백_개씩_묶어_담아요')
def f():
    t = log('cli/26-inside'); keys = re.search(r'radix-tree-keys\s+(\d+)', t)[1]
    f = Figure('1,000건이 묶음 열 개에 들어 있어요', 254, '스트림 안에서 번호 순서의 나무가 백 개씩 담은 묶음을 가리키는 모습')
    f.box(24, 96, 130, 56, '번호 나무', sub=f'{keys}칸', tone='plan', size=14)
    for i, (a, b) in enumerate((('1~100번째', '첫 번호 + 차이'), ('101~200번째', '칸 이름은 한 번만'), ('901~1,000번째', '새 기록은 끝에'))):
        f.box(250 + (i * 152), 78 if i < 3 else 0, 138, 92, a, sub=b, tone='shared', size=14)
    f.text(250 + 2 * 152 - 7, 190, '', 13)
    f.arrow(154, 124, 250, 124, tone='plan')
    f.note('번호로 묶음을 바로 찾아서, 가운데부터 읽어도 빨라요.', 190)
    return f

# ---- 27장 ----
@figure('rd-27-1_죽은_작업자의_일_이어받기')
def f():
    return race('확인하지 않은 일은 남이 이어받아요', [
        lane('w1', (0, '읽음', 'E1', 'main', 'w'), (1, '200점 지급', 'DB 커밋', 'good', ''), (2, '죽음', '확인 못 함', 'bad', '')),
        state('확인 목록', (0, 3, 'E1 · w1', 'now'), (3, 4, 'E1 · w2', 'shared'), (4, 5, '비었음', 'good')),
        lane('w2', (3, '넘겨받음', 'XAUTOCLAIM', 'main', 'w^'), (4, '이미 지급됨', '확인만 함', 'good', 'w^'))], 5,
        '다시 오는 것은 막을 수 없어요. 원장이 한 번만 주게 해요.', '작업자가 지급을 커밋하고 확인 전에 죽은 뒤 다른 작업자가 넘겨받아 중복 없이 끝내는 시간표', left=96, now=2)

@figure('rd-27-2_네_번_받고_한_번_지급')
def f():
    return matrix('네 번 받아도 지급은 한 번이에요', '', ('판정', '인정한 이벤트', '지급', '잔액'), [
        (('E1 · 200점', '처음'), [G('지급'), '1', '1건', '1,200']),
        (('E1 · 200점', '다시 옴'), [N('이미 받음'), '1', '1건', '1,200']),
        (('E2 · 200점', '같은 반납'), [N('이미 줬음'), '2', '1건', '1,200']),
        (('E1 · 900점', '내용이 다름'), [X('격리'), '2', '1건', '1,200'])],
        '받은 기록과 지급 기록의 고유 키가 따로 있어요.', '같은 이벤트와 같은 보상의 다른 이벤트와 본문이 바뀐 이벤트를 차례로 받았을 때의 판정과 잔액', first=170, h=46)

@figure('rd-27-3_본문이_먼저_잘리면')
def f():
    return steps('Redis만 보면 다 끝난 것 같아요', ('무엇을 봤나', '보이는 것', '뜻'), [
        ('본문 (XLEN)', '0건', '보존 한도로 잘림', 'now'),
        ('확인 목록', '1건, 넘겨받으니 0건', '본문이 없어\n번호만 지워짐', 'now'),
        ('원장과 반납 기록', '반납 R1, R2 / 지급 R1', 'R2가 빠짐', 'bad')],
        '지급이 됐는지는 원장에서만 알 수 있어요.', '확인 전에 본문이 잘려 나갔을 때 스트림과 확인 목록과 원장이 보여 주는 것', widths=(150, 260, 190))

@figure('rd-27-4_세_가지_전달_방법')
def f():
    return matrix('무엇이 필요하면 무엇을 고르나', '', ('Pub/Sub', 'Streams', 'Kafka'), [
        ('끊긴 동안의 것', [X('사라져요'), G('남아 있어요'), G('남아 있어요')]),
        (('확인하는 단위', '못 끝낸 것 찾기'), [X('없어요'), G('한 건씩'), W('자리 하나')]),
        (('보존의 한계', '얼마나 오래'), [X('0초'), W('Redis 메모리'), G('디스크, 정한 기간')]),
        (('따로 켤 것', '운영 비용'), [G('Redis뿐'), G('Redis뿐'), W('브로커 여러 대')])],
        '셋 다 "한 번만 처리"는 원장이 해요.', '펍섭과 스트림과 카프카를 보존과 확인 단위와 운영 비용으로 견준 표', first=160, h=46)
