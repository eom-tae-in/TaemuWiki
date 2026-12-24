"""9부(32~35장)의 그림. 값은 _실습/기록/cli/와 probe/, spring/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, TONES, Figure, bar, figure, flow, hbars, lane, mark, matrix, obj, race, ruler, state, steps, table

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N, W = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest'), lambda t: (t, 'now')

# ---- 32장 ----
@figure('rd-32-1_사진과_일기')
def f():
    return race('사진은 찍은 때까지, 일기는 적은 데까지', [
        lane('앱', (0, 'v1 저장', '', 'main', ''), (1, '사진 찍기', 'SAVE', 'now', 'w'), (2, 'v2 저장', '', 'main', ''), (3, '꺼짐', '', 'bad', ''), (4, '다시 켬', '', 'main', '')),
        state('사진(RDB)', (0, 1, '아직 없음', 'rest'), (1, 4, '찍은 v1', 'now'), (4, 5, 'v1', 'bad')),
        state('일기(AOF)', (0, 2, 'v1', 'good'), (2, 4, 'v1, v2', 'good'), (4, 5, 'v2', 'good'))], 5,
        '사진을 찍은 뒤의 쓰기는 사진에 없어요.', '같은 순서로 쓴 뒤 다시 켰을 때 스냅샷에는 v1이, 추가 기록 파일에는 v2가 남는 시간표', left=104, now=3)

@figure('rd-32-2_디스크까지_가는_길')
def f():
    f = Figure('"OK"를 받았을 때 글은 어디쯤 있을까', 286, '쓰기가 레디스 메모리에서 운영체제를 거쳐 디스크로 가는 길과, 무엇이 꺼지면 어디까지 사라지는지')
    for x, t, s, tone in ((24, 'Redis', '메모리', 'main'), (262, '운영체제', '아직 메모리', 'now'), (500, '디스크', '꺼져도 남음', 'good')): f.box(x, 78, 172, 62, t, sub=s, tone=tone, size=15)
    f.arrow(196, 109, 262, 109, 'write', tone='main'); f.arrow(434, 109, 500, 109, 'fsync', tone='good')
    f.text(24, 176, 'Redis만 죽으면', 14, 'plain', True); bar(f, 200, 696, 158, 'write까지 간 것은 남아요', 'good')
    f.text(24, 216, '전원이 나가면', 14, 'plain', True); bar(f, 200, 490, 198, 'fsync 전이면 사라져요', 'bad'); bar(f, 500, 696, 198, 'fsync한 것만', 'good')
    f.note('fsync는 "정말 디스크에 적어라"라고 시키는 일이에요.', 238)
    return f

@figure('rd-32-3_설정마다_위험한_만큼')
def f():
    kill = {m[0].strip(): m[1] for m in re.findall(r'^(.+?)\s{2,}[\d,]+\s+[\d,]+\s+([\d,]+)$', log('cli/32-kill'), re.M)}
    most = re.search(r'everysec.*가장 긴 것\s+([\d.]+)ms', log('cli/32-window'))[1]
    cost = dict(re.findall(r'연결\s+1개, (\w+)\s+초당\s+([\d,]+)번', log('cli/32-cost')))
    return matrix('덜 잃으려면 쓰기마다 디스크를 기다려요', '', ('Redis만 죽음', '전원이 나가면', '연결 1개의 쓰기'), [
        ('저장 안 함', [X('모두 잃음'), X('모두 잃음'), N('재지 않음')]),
        ('RDB', [X('사진 뒤의 것'), X('사진 뒤의 것'), N('재지 않음')]),
        (('AOF everysec', '기본'), [G(f"{kill['AOF, 1초마다 fsync']}개 잃음"), W(f'최근 {float(most) / 1000:.1f}초쯤'), G(f"초당 {cost['everysec']}번")]),
        ('AOF always', [G(f"{kill['AOF, 매번 fsync']}개 잃음"), G('답한 것은 남음'), W(f"초당 {cost['always']}번")])],
        '정전은 직접 하지 않고, 적히는 시간으로 짐작했어요.', '저장 설정마다 프로세스 종료와 정전에서 잃는 양과 쓰기 속도를 견준 표', first=150, h=44)

@figure('rd-32-4_다시_쓰면_결과만_남아요')
def f():
    f = Figure('다시 쓰기: 과정은 버리고 결과만', 306, '십만 번 더한 추가 기록 파일을 다시 써서 결과만 담은 기본 파일과 빈 증가분 파일로 바꾸는 모습')
    y = obj(f, 24, 66, 270, '다시 쓰기 전', [('base 1   89바이트', 'rest'), ('incr 1   2,700,023바이트', 'bad'), 'INCR 십만 줄'], tone='bad')
    obj(f, 400, 66, 296, '다시 쓴 뒤', [('base 2   108바이트', 'good'), 'lab05:n = 100000', ('incr 2   0바이트', 'good')], tone='good')
    f.arrow(294, 122, 400, 122, tone='main'); f.text(347, 110, '다시 쓰기', 13, 'main', True, 'middle')
    f.box(24, y + 16, 672, 44, '목록(manifest): 1번 묶음 → 2번 묶음으로 한 번에 바꿔 적음', tone='shared', size=14)
    f.note('그동안 들어온 쓰기는 새 incr 파일에 적혀요.', y + 76)
    return f

@figure('rd-32-5_사진을_찍는_동안')
def f():
    big = log('cli/32-big'); cow = re.findall(r'더 쓴 메모리 ([\d.]+)MB', big); fork = re.findall(r'멈춘 시간 ([\d.]+)ms', big)
    f = Figure('사진은 둘로 갈라진 쪽이 찍어요', 296, '레디스가 자식 프로세스를 만들어 사진을 찍게 하고, 그동안 바뀐 부분만 메모리를 더 쓰는 모습')
    f.box(24, 76, 210, 60, '원래 Redis', sub='계속 명령을 받아요', tone='main', size=15)
    f.box(24, 164, 210, 60, '갈라진 쪽', sub='그 순간의 값을 적어요', tone='now', size=15)
    f.arrow(129, 136, 129, 164, tone='now'); f.text(142, 155, f'갈라지기 {fork[0]}ms', 13, 'now')
    f.text(290, 92, '같은 메모리를 함께 봐요. 바뀐 쪽만 복사해요', 14, 'plain', True)
    for i in range(8): f.box(290 + i * 50, 108, 44, 34, '', tone='now' if i in (2, 5, 6) else 'shared', size=13)
    f.text(290, 176, '쓰기가 없으면', 14, 'rest'); f.text(430, 176, f'+{cow[0]}MB', 15, 'good', True)
    f.text(290, 204, '쓰기가 몰리면', 14, 'rest'); f.text(430, 204, f'+{cow[1]}MB', 15, 'bad', True)
    f.note('자료 174MB로 잰 값이에요. 최악이면 두 배까지 필요해요.', 240)
    return f

# ---- 33장 ----
@figure('rd-33-1_켜진_때와_열어도_되는_때')
def f():
    f = Figure('켜졌다고 다 된 것이 아니에요', 306, '백업, 사고, 새 서버가 켜진 때, 원본과 맞춰 열어도 되는 때를 한 줄에 놓고 잃은 구간과 복구 시간을 나눈 그림')
    x = ruler(f, 60, 660, 176, 0, 10, [(0, '백업', 'main'), (4, '사고', 'bad'), (6, '켜짐', 'now'), (10, '맞춰서 엶', 'good')])
    bar(f, x(0), x(4), 128, '잃은 구간', 'bad'); bar(f, x(4), x(10), 128, '못 쓰는 구간', 'now')
    f.text((x(0) + x(4)) / 2, 106, 'RPO', 16, 'bad', True, 'middle'); f.text((x(4) + x(10)) / 2, 106, 'RTO', 16, 'now', True, 'middle')
    f.box(x(6) - 62, 212, 124, 32, '옛값 40대', tone='bad', size=14); f.box(x(10) - 80, 212, 116, 32, '옛값 0대', tone='good', size=14)
    f.note('켜진 서버를 그대로 열면 옛 상태가 보여요.', 254)
    return f

@figure('rd-33-2_되살리면_달라지는_것')
def f():
    return matrix('백업은 그 순간으로 되돌려요', '', ('백업할 때', '사고 직전', '되살린 뒤'), [
        ('B17의 버전', [N('v7'), N('v8'), X('v7')]),
        ('로그아웃한 세션', [N('있음'), N('지움'), X('되살아남')]),
        ('백업 뒤의 로그인', [N('없음'), N('있음'), X('없음')]),
        ('60초짜리 키', [N('60초 남음'), N('흐르는 중'), W('55초 남음')])],
        '끝나는 시각은 시계로 적혀 있어서, 꺼져 있던 시간도 흘러가요.', '백업 시점과 사고 직전과 되살린 뒤의 값을 견준 표', first=170, h=42)

@figure('rd-33-3_목록과_파일의_짝')
def f():
    return race('목록과 파일이 다른 때의 것이면 안 켜져요', [
        lane('복사', (0, '목록 복사', '1번을 가리킴', 'main', 'r'), (2, '파일 복사', '2번만 있음', 'bad', 'r')),
        state('폴더', (0, 1, '1번 묶음', 'rest'), (1, 4, '2번 묶음, 1번은 지움', 'now')),
        lane('Redis', (1, '다시 쓰기', '', 'now', 'w'), (3, '복사본으로 켜기', '1번이 없어요', 'bad', ''))], 4,
        '다시 쓰기를 멈추고, 끝난 것을 본 뒤, 폴더째 복사해요.', '추가 기록 파일을 복사하는 도중 다시 쓰기가 끝나 목록과 파일이 어긋나는 시간표', left=84, now=1)

# ---- 34장 ----
@figure('rd-34-1_답은_먼저_복제는_나중')
def f():
    return race('답은 먼저, 복제는 나중', [
        lane('앱', (0, 'v8로 쓰기', '', 'main', 'w'), (1, 'OK 받음', '', 'good', ''), (2, '목록 열기', '복제본에서', 'main', ''), (3, 'v7이 보임', '', 'bad', '')),
        state('주 노드', (0, 5, 'v8', 'good')),
        state('복제본', (0, 4, 'v7', 'bad'), (4, 5, 'v8', 'good'))], 5,
        '틀린 것이 아니라 아직 안 온 거예요.', '주 노드가 먼저 답하고 복제본은 나중에 받아서 그 사이에 옛값이 읽히는 시간표', left=84, now=2)

@figure('rd-34-2_놓친_만큼만_다시')
def f():
    f = Figure('놓친 것이 남아 있으면 그만큼만 다시 받아요', 318, '복제 이력의 위치 위에 최근 1메가바이트를 남겨 둔 구간을 놓고, 조금 놓친 복제본과 많이 놓친 복제본을 견준 그림')
    f.text(24, 88, '주 노드가 보낸 글', 14, 'plain', True); bar(f, 190, 480, 70, '오래된 것은 버림', None); bar(f, 480, 696, 70, '최근 1MB를 남겨 둠', 'shared')
    f.text(24, 146, '500KB 놓침', 14, 'good', True); bar(f, 190, 590, 128, '여기까지 받음', 'main'); bar(f, 590, 696, 128, '이어서', 'good')
    f.text(24, 204, '5,000KB 놓침', 14, 'bad', True); bar(f, 190, 260, 186, '받음', 'main'); bar(f, 260, 480, 186, '이제 없음', 'bad'); bar(f, 480, 696, 186, '', None)
    f.text(190, 250, '남겨 둔 구간 밖이면 사진부터 통째로 다시 받아요.', 14, 'bad', True)
    f.note('남겨 두는 자리가 복제 백로그예요. 기본이 1MB예요.', 268)
    return f

@figure('rd-34-3_확인이_말해_주는_것')
def f():
    return steps('무엇을 기다렸느냐에 따라 아는 것이 달라요', ('받은 답', '확실한 것', '아직 모르는 것'), [
        ('OK', '주 노드의 메모리에 있음', '복제본, 디스크', 'bad'),
        ('WAIT 1 → 1', '복제본 하나의 메모리에도 있음', '그 복제본이 이어받을지', 'now'),
        ('WAITAOF 1 1 → 1, 1', '두 서버의 디스크에 있음', '그 복제본이 이어받을지', 'now')],
        '셋 다 "절대 안 잃는다"는 약속은 아니에요.', '쓰기 뒤에 받은 답의 종류마다 확실한 것과 아직 모르는 것', widths=(170, 246, 190))

@figure('rd-34-4_확인한_쪽이_이어받지_않으면')
def f():
    f = Figure('확인해 준 복제본이 이어받는다는 보장은 없어요', 322, '복제본 R1만 v8을 받았는데 주 노드가 죽고 R2가 이어받으면 v8이 사라지는 모습')
    f.box(24, 120, 150, 66, '주 노드', sub='v8, 죽음', tone='bad', size=15)
    f.box(300, 74, 160, 58, 'R1', sub='v8 받음', tone='good', size=15); f.box(300, 176, 160, 58, 'R2', sub='v7, 밀려 있음', tone='bad', size=15)
    f.arrow(174, 138, 300, 104, 'WAIT 1의 답 1', tone='good'); f.arrow(174, 170, 300, 205, tone='rest')
    f.box(540, 74, 156, 58, 'R1이 이어받음', sub='v8이 남음', tone='good', size=14); f.box(540, 176, 156, 58, 'R2가 이어받음', sub='v8이 사라짐', tone='bad', size=14)
    f.arrow(460, 103, 540, 103, tone='good'); f.arrow(460, 205, 540, 205, tone='bad')
    f.note('Sentinel은 많이 받은 쪽을 고르지만, R1이 함께 죽으면 못 골라요.', 262)
    return f

# ---- 35장 ----
@figure('rd-35-1_서버가_바뀐_때와_앱이_된_때')
def f():
    s = log('spring/Failover'); at = {k: float(re.search(r'([\d.]+)초  [^\n]*' + k, s)[1]) for k in (r'\+sdown', r'\+odown', r'\+promoted', r'\+switch', '앱의 첫 성공')}
    f = Figure('서버가 바뀌어도 앱은 아직이에요', 330, '주 노드가 죽은 뒤 감지, 합의, 승격, 앱의 첫 성공까지 걸린 시간을 한 줄에 놓은 그림')
    k = 540 / at['앱의 첫 성공']; x = lambda v: 100 + v * k
    a, o, p, w, e = at[r'\+sdown'], at[r'\+odown'], at[r'\+promoted'], at[r'\+switch'], at['앱의 첫 성공']
    f.text(24, 104, '서버', 14, 'plain', True); f.text(24, 172, '앱', 14, 'plain', True)
    bar(f, x(0), x(a), 84, '정말 죽었나?', 'now'); bar(f, x(o), x(p), 84, '뽑고 승격', 'main'); bar(f, x(w), x(e) + 40, 84, '새 주 노드', 'good')
    bar(f, x(0), x(e), 152, '실패가 이어짐', 'bad'); bar(f, x(e), x(e) + 40, 152, '됨', 'good')
    ruler(f, x(0), x(e) + 40, 214, 0, at['앱의 첫 성공'] + 40 / k, [(0, '0초', 'bad'), (a, f'{a}초', 'now'), (p, f'{p}초', 'main'), (e, f'{e}초', 'good')])
    f.note('주 노드가 죽고 1초를 기다리게 한 실험이에요. 기본은 30초예요.', 270)
    return f

@figure('rd-35-2_정족수와_과반')
def f():
    return matrix('판단에는 정족수, 전환에는 과반이 필요해요', '', ('정족수 1: 중단 판단', '과반: 전환할 대표'), [
        (('Sentinel 3대', '모두 살아 있음'), [G('판단함'), G('뽑힘 → 전환')]),
        (('Sentinel 3대', '1대만 살아 있음'), [G('판단함'), X('못 뽑음 → 그대로')]),
        (('Sentinel 2대', '1대가 함께 죽음'), [G('판단함'), X('못 뽑음 → 그대로')])],
        '그래서 서로 다른 장비에 3대부터 둬요.', '센티널 수와 살아 있는 수에 따라 중단 판단과 전환이 되는지', first=190, h=50)

@figure('rd-35-3_깨어난_옛_주_노드')
def f():
    return race('죽은 줄 알았던 주 노드가 깨어나요', [
        lane('앱 1', (2, '옛 주소로 씀', '9:HELD', 'bad', 'w'), (4, '그 쓰기는 없음', '', 'bad', '')),
        state('옛 주 노드', (0, 2, '얼어 있음', 'rest'), (2, 3, 'OK', 'bad'), (3, 5, '복제본, 덮어씀', 'now')),
        state('새 주 노드', (0, 1, '복제본', 'rest'), (1, 5, '9:AVAILABLE', 'good'))], 5,
        'OK를 받은 쓰기인데, 이력이 버려졌어요.', '얼어 있던 옛 주 노드가 깨어나 받은 쓰기가 새 주 노드의 복제본이 되면서 사라지는 시간표', left=104, now=2)

@figure('rd-35-4_주소를_묻는_순서')
def f():
    return flow('앱은 이름을 묻고, 주소를 받아요', [('앱', 'lab05의 주인은?', 'main'), ('Sentinel', '지금은 7002번', 'shared'), ('주 노드', '여기로 명령을 보냄', 'good')],
        '앱이 센티널에게 이름으로 주 노드의 주소를 묻고 그 주소로 연결하는 길', '명령은 Sentinel을 지나가지 않아요. 주소만 물어요.', labels={}, gap=60)

@figure('rd-35-5_끊긴_연결과_멈춘_연결')
def f():
    s = log('spring/StuckLink'); ok = re.search(r'UPSTREAM\)까지:\s+([\d.]+)초', s)[1]
    died = re.search(r'([\d.]+)초  앱의 첫', log('spring/Failover'))[1]
    return matrix('연결이 끊겨야 앱이 다시 물어봐요', '', ('주 노드가 죽음', '주 노드가 얼어 있음'), [
        (('그냥 Sentinel 설정', '끊기면 다시 물음'), [G(f'{died}초 뒤 됨'), X('15초가 지나도 실패')]),
        (('readFrom까지 설정', '전환 알림을 들음'), [N('재지 않음'), G(f'{ok}초 뒤 됨')])],
        '얼어 있으면 연결이 그대로라, 앱은 답을 기다리기만 해요.', '주 노드가 죽은 때와 얼어 있는 때에 센티널 설정마다 앱이 다시 되기까지 걸린 시간', first=200, h=52)
