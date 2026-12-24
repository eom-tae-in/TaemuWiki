"""3부(08~11장)의 그림. 값은 _실습/기록/cli/08-*~11-*와 probe/의 기록에서 옮겼어요."""
import re

from rd_fig import ROOT, TONES, Figure, bar, figure, flow, hbars, keyspace, lane, matrix, race, ruler, state, steps, table

def log(name): return (ROOT / '_실습' / '기록' / f'{name}.txt').read_text(encoding='utf-8')
G, X, N = lambda t: (t, 'good'), lambda t: (t, 'bad'), lambda t: (t, 'rest')

# ---- 08장 ----
@figure('rd-08-1_같은_Hash_두_모양')
def f():
    m = re.findall(r'MEMORY USAGE lab05:\{A:S1\}:info\n\(integer\) (\d+)', log('cli/08-encoding'))
    f = Figure('작을 때는 한 줄로 붙이고, 크면 표로 바꿔요', 306, 'listpack은 필드와 값을 한 덩어리에 이어 붙이고, hashtable은 칸마다 따로 두고 주소로 잇는 비교')
    f.text(24, 74, 'listpack', 15, 'good', True); f.text(110, 74, '빈틈없이 이어 붙임', 13, 'rest'); f.text(696, 74, f'{m[0]}바이트', 15, 'good', True, 'end')
    x = 24
    for t, w in (('name', 74), ('Station-1', 110), ('available', 104), ('2', 44), ('capacity', 100), ('15', 50)): f.box(x, 86, w, 40, t, tone='good', size=14); x += w
    f.text(24, 164, 'hashtable', 15, 'bad', True); f.text(116, 164, '칸마다 따로 두고 주소로 이음', 13, 'rest'); f.text(696, 164, f'{m[1]}바이트', 15, 'bad', True, 'end')
    for i, (k, v) in enumerate((('name', 'Station-1'), ('available', '2'), ('memo', '65바이트 글'))):
        y = 176 + i * 40; f.box(24, y, 64, 32, '주소', tone='rest', size=13); f.arrow(88, y + 16, 128, y + 16); f.box(128, y, 130, 32, k, tone='bad', size=14); f.arrow(258, y + 16, 298, y + 16); f.box(298, y, 170, 32, v, tone='bad', size=14)
    f.text(496, 210, '찾기는 늘 빠르지만', 14); f.text(496, 234, '주소와 여유 칸이 자리를', 14); f.text(496, 258, '더 차지해요', 14, 'bad', True)
    return f

@figure('rd-08-2_필드_하나가_넘긴_경계')
def f():
    r = dict((int(a), int(b.replace(',', ''))) for a, b in re.findall(r'필드 (\d+)개: \w+\s+([\d,]+)바이트', log('probe/SameData')))
    return hbars('필드 하나를 더했더니 일곱 배가 됐어요', [('필드 512개', r[512], 'good', f'{r[512]:,}바이트, listpack'), ('필드 513개', r[513], 'bad', f'{r[513]:,}바이트, hashtable')],
        '필드 512개일 때와 513개일 때 Hash 하나의 메모리', right=230, left=130)

@figure('rd-08-3_같은_정보_다섯_모양')
def f():
    d = {a.strip(): int(b) for a, b in re.findall(r'^  (.+?)\s+[\d.]+MB, 한 곳에\s+(\d+)바이트', log('probe/SameData'), re.M)}
    k = list(d)
    return hbars('대여소 한 곳을 담는 데 든 메모리', [('JSON 문자열', d[k[0]], 'good'), ('Hash', d[k[1]], 'good'), ('항목마다 키 하나', d[k[2]], 'now'), ('Hash + 메모 64바이트', d[k[4]], 'now'), ('Hash + 메모 65바이트', d[k[3]], 'bad')],
        '같은 대여소 정보를 다섯 가지로 담았을 때 한 곳의 메모리', '만 곳을 넣고 서버 전체가 늘어난 만큼을 나눈 값이에요.', unit='바이트')

@figure('rd-08-4_64바이트_한_칸')
def f():
    r = re.findall(r'^\s+(\d+)\s+(\d+)바이트\s+(\d+)바이트', log('probe/EmbedLimit'), re.M); a, b = r[1], r[2]
    f = Figure('키와 값이 64바이트 한 칸에 들어가면 하나로', 286, '키 길이가 길수록 값이 함께 들어갈 자리가 줄어드는 그림')
    for i, (k, n) in enumerate(((a[0], a[1]), (b[0], b[1]))):
        y = 72 + i * 76; k, n = int(k), int(n); s = 672 / 64
        f.box(24, y, 16 * s, 44, '머리말 16', tone='rest', size=14, bold=False); f.box(24 + 16 * s, y, (k + 3) * s, 44, f'키 {k}', tone='main', size=14); f.box(24 + (19 + k) * s, y, (n + 4) * s, 44, f'값은 {n}바이트까지', tone='good', size=14)
    f.text(24, 246, '넘으면 값은 다른 칸에 두고 주소로 이어요 (raw)', 14, 'bad', True); f.text(24, 268, '유효기간이 있으면 8바이트를 더 써서 자리가 더 줄어요', 13, 'rest')
    return f

# ---- 09장 ----
@figure('rd-09-1_키_이름의_조각')
def f():
    f = Figure('키 이름은 조각마다 맡은 일이 있어요', 246, '서비스, 형식 버전, 중괄호로 묶은 지역과 대여소, 내용으로 나뉜 키 이름')
    x = 24
    for t, w, tone, a, b in (('lab05', 96, 'rest', '어느 서비스', '남의 키와 구별'), (':', 14, None, '', ''), ('v2', 70, 'plan', '형식 버전', '배포할 때 분리'), (':', 14, None, '', ''), ('{A:S1}', 180, 'shared', '지역과 대여소', '함께 다룰 묶음'), (':', 14, None, '', ''), ('info', 110, 'good', '무엇', '갱신과 수명의 단위')):
        if tone: f.box(x, 72, w, 50, t, tone=tone, code=True, size=17); f.text(x + w / 2, 150, a, 14, tone, True, 'middle'); f.text(x + w / 2, 172, b, 13, 'rest', anchor='middle')
        else: f.text(x + w / 2, 104, t, 20, 'plain', True, 'middle')
        x += w + (22 if tone else 8)
    f.text(24, 222, '중괄호 안은 클러스터에서 같은 서버에 모이게 해요(37장). 필요할 때만 써요', 13, 'rest')
    return f

@figure('rd-09-2_크게_하나와_작게_여럿')
def f():
    rows = []
    for line, n, s in (('큰 Hash 하나', '큰 Hash 하나', '10만 칸'), ('100개씩', '묶은 Hash', '100칸씩 1천 개'), ('작은 키 10만', '작은 키', '10만 개'), ('작은 키, 긴 이름', '작은 키, 긴 이름', '이름 70자쯤')):
        l = next(x for x in log('probe/BigOrSmall').splitlines() if x.startswith(line)); v = re.findall(r'([\d.,]+(?:MB|µs)|(?<=\s)-(?=$))', l)
        c = lambda t: 'rest' if t == '-' else ('bad' if (t.endswith('MB') and float(t[:-2]) > 9) or (t.endswith('µs') and float(t[:-2].replace(',', '')) > 1000) else 'good' if (t.endswith('µs') or float(t[:-2]) < 2) else 'now')
        rows.append(((n, s), [(v[0], c(v[0])), (v[1], 'good'), (v[2], c(v[2])), (v[3] if v[3] != '-' else '해당 없음', c(v[3]))]))
    return matrix('10만 곳의 남은 대수를 담는 네 방법', '', ('메모리', '한 곳 읽기', '지우기', '전부 꺼내기'), rows, '적당히 묶으면 메모리도, 한 번에 하는 일도 작아요.', '큰 해시 하나와 묶은 해시와 작은 키의 메모리와 명령 시간', h=48, first=176)

@figure('rd-09-3_훑는_동안_바뀌면')
def f():
    t = log('probe/ScanWhole'); a = int(re.search(r'내내 있던 500개 가운데 빠진 것: (\d+)', t)[1]); b = re.search(r'지운 500개 가운데 나온 것: (\d+)', t)[1]; c = re.search(r'넣은 500개 가운데 나온 것: (\d+)', t)[1]
    return steps('SCAN이 약속하는 것은 하나뿐이에요', ('키 500개씩', '훑는 동안', '받은 개수'), [
        ('내내 있던 키', '처음부터 끝까지 있었음', f'{500 - a}개\n꼭 나와요', 'good'), ('도중에 지운 키', '훑는 사이 사라짐', f'{b}개\n이미 없는 키', 'now'), ('도중에 넣은 키', '훑는 사이 생김', f'{c}개\n빠질 수 있음', 'now')],
        '', '훑는 동안 내내 있던 키와 지운 키와 새로 넣은 키가 각각 몇 개 나왔는지', widths=(160, 260, 190))

# ---- 10장 ----
@figure('rd-10-1_덮어쓰면_사라지는_기한')
def f():
    f = Figure('값만 바꿨는데 기한까지 사라졌어요', 268, '유효기간 120초로 저장한 뒤 일반 SET으로 덮어쓰면 기한이 없어지고 KEEPTTL을 쓰면 남는 비교')
    for i, (n, w, t, end, y) in enumerate((('그냥 SET', 'SET … 16', 'bad', '기한 없음. 계속 남아요', 70), ('기한을 지키며', 'SET … 15 KEEPTTL', 'good', '120초에 사라져요', 164))):
        f.text(24, y + 26, n, 14, 'plain', True); f.box(150, y, 150, 42, 'SET … 17 EX 120', tone='main', size=14); f.arrow(300, y + 21, 330, y + 21)
        f.box(330, y, 166, 42, w, tone=t, size=14); f.arrow(496, y + 21, 526, y + 21, tone=t); f.box(526, y, 170, 42, ('TTL -1', 'TTL 양수')[i], tone=t, size=14)
        f.text(526, y + 66, end, 13, t, True)
    return f

@figure('rd-10-2_읽히지_않아도_남아_있어요')
def f():
    r = re.findall(r'^\s+(\d+)ms\s+([\d,]+)\s+(\d+)MB', log('probe/ExpireLate'), re.M)
    rows = [(f'{int(ms) / 1000:g}초 뒤' if ms != '0' else '끝난 순간', max(0, int(k.replace(',', '')) - 300000), 'bad' if int(k.replace(',', '')) > 300500 else 'good', f'{max(0, int(k.replace(",", "")) - 300000):,}개, 메모리 {mb}MB') for ms, k, mb in r if ms != '200']
    return hbars('기한이 끝난 30만 개가 메모리에서 사라지기까지', rows, '만료된 키가 메모리에 남아 있는 수가 몇 초에 걸쳐 줄어드는 막대', '읽으면 처음부터 모두 "없음"이에요. 자리는 나중에 비어요.', left=110, right=220)

@figure('rd-10-3_기한을_지키는_명령')
def f():
    f = Figure('칸 하나만 바꾸면 지키고, 통째로 바꾸면 없애요', 224, '기한을 지키는 명령과 없애는 명령과 다시 정하는 명령')
    for i, (n, t, cmds, s) in enumerate((('그대로 둬요', 'good', 'INCR, APPEND,\nHSET, LPUSH, ZADD', '안의 것만 바꿈'), ('없애요', 'bad', 'SET, GETSET,\nPERSIST', '새 값으로 바꿈'), ('다시 정해요', 'main', 'EXPIRE, GETEX,\nSET … EX', '직접 적음'))):
        x = 24 + i * 230; f.panel(x, 62, 212, 142, n, t)
        for k, c in enumerate(cmds.split('\n')): f.text(x + 16, 122 + k * 24, c, 14, 'plain', True)
        f.text(x + 16, 188, s, 13, 'rest')
    return f

# ---- 11장 ----
@figure('rd-11-1_가득_찼을_때_네_갈래')
def f():
    t = log('probe/MemoryFull'); b = re.split(r'\n(?=\w)', t.strip())
    def cell(k, slow):
        s = next(x for x in b if x.startswith(k[0]) and (k[1] in x.split(':')[0]) and (('0.15초' in x.split(':')[0]) == slow))
        ref, ev = re.search(r'거절 (\d+)번', s)[1], re.search(r'밀려난 키 (\d+)개', s)[1]; rev = re.search(r'버전 키 (\S+?),', s)[1]
        return [(f'{ref}번 거절', 'bad') if ref != '0' else ('모두 받음', 'good'), (f'{ev}개', 'now') if ev != '0' else ('0개', 'rest'), (rev, 'good' if rev == '남음' else 'bad')]
    return matrix('같은 90장을 넣어도 정책마다 달라요', '', ('쓰기', '밀려난 키', '기한 없는 버전 키'), [
        (('noeviction', '기본값'), cell(('noeviction', '기한 없음'), False)), (('allkeys-lru', '모두가 후보'), cell(('allkeys-lru', '기한 없음'), True)),
        (('volatile-lru', '기한 있는 키가 없음'), cell(('volatile-lru', '기한 없음'), False)), (('volatile-lru', '사진에 기한 있음'), cell(('volatile-lru', '기한 있음'), True))],
        '', '네 정책에서 쓰기 거절과 밀려난 키 수와 버전 키의 생존', h=52, first=190)

@figure('rd-11-2_한_번_훑기에_약한_LRU')
def f():
    r = re.findall(r'^(\S+)\s+인기 100곳 가운데 살아남은 것 (\d+)곳', log('probe/WhoSurvives'), re.M); d = dict((a, int(b)) for a, b in r)
    return hbars('한 번만 볼 5만 개가 밀려든 뒤 남은 인기 대여소', [('LFU (자주 쓴 것)', d['allkeys-lfu'], 'good', f"{d['allkeys-lfu']}곳"), ('아무거나', d['allkeys-random'], 'now', f"{d['allkeys-random']}곳"), ('LRU (최근 쓴 것)', d['allkeys-lru'], 'bad', f"{d['allkeys-lru']}곳")],
        '세 축출 정책에서 인기 키 100개 가운데 살아남은 수', '방금 쓴 것만 보면, 스쳐 간 키가 인기 키보다 새것이에요.', scale=100, right=80)

@figure('rd-11-3_지워도_줄지_않는_메모리')
def f():
    r = re.findall(r'^(.+?)\s+쓰는 메모리\s+(\d+)MB, .*?RSS\)\s+(\d+)MB', log('probe/Fragmented'), re.M); r = [r[1], r[2]]
    f = Figure('키를 지워도 운영체제에는 바로 안 돌려줘요', 250, '40만 개를 넣은 뒤와 열에 아홉을 지운 뒤의 used_memory와 RSS 막대')
    most = max(int(x[2]) for x in r)
    for i, (n, u, s) in enumerate(r):
        y = 66 + i * 88; f.text(24, y + 40, n, 14, 'plain', True)
        for k, (v, t, lab) in enumerate(((int(u), 'main', 'Redis가 쓰는 것'), (int(s), 'rest', '운영체제가 준 것'))):
            yy = y + k * 34; w = max(4, 330 * v / most); f.box(170, yy, w, 26, '', tone=t); f.text(178 + w, yy + 18, f'{v}MB', 14, t, True); f.text(696, yy + 18, lab, 13, 'rest', anchor='end')
    return f
