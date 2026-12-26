"""9부(32~35장)의 그림. 값은 _실습/기록의 32-*, 33-*, 34-*, 35-*와 models/hpa에서 옮겼어요."""
import re
from if_fig import *
rows = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]
num = lambda s: float(re.search(r'[\d.]+', s.replace(',', '')).group(0))

@figure('if-p9_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 몇 개를 어디에 켤지 정해요', 214, 'Pod 하나의 크기, Pod의 개수, 노드의 개수, 노드의 종류를 차례로 정하는 그림')
    for i, (t, s) in enumerate((('하나의 크기', '32장'), ('Pod의 개수', '33장'), ('노드의 개수', '34장'), ('노드의 종류', '35장'))):
        x = 24 + i * 176; f.box(x, 66, 144, 58, t, sub=s, tone='main', size=15)
        if i < 3: f.arrow(x + 144, 95, x + 176, 95, tone='main')
    f.box(24, 138, 672, 40, '뒤에 있는 DB의 연결은 늘지 않아요', tone='shared', size=14); return f

# ---- 32장 ----
@figure('if-32-1_요청과_한도가_하는_일')
def f():
    return matrix('요청은 자리, 한도는 천장', '', ('요청(requests)', '한도(limits)'), [
        ('누가 쓰나', (('스케줄러', 'main'), ('노드의 커널', 'main'))), ('언제', (N('켜기 전, 자리 셈'), N('켜진 뒤 내내'))),
        ('CPU를 넘게 쓰면', (G('남으면 더 써요'), ('느려져요', 'now'))), ('메모리를 넘게 쓰면', (('쫓겨날 수 있어요', 'now'), X('죽어요 (137)')))],
        '250m은 CPU 하나의 4분의 1, 320Mi는 약 335MB예요.', '요청은 스케줄러가 자리를 셈할 때 쓰고 한도는 커널이 실행 중에 지키며 CPU는 느려지고 메모리는 죽는 표', first=170)

@figure('if-32-2_예약은_찼는데_노드는_한가해요')
def f():
    L = log('scripts/32-room').splitlines(); total = num(L[0].split('CPU')[1]); base = num(L[1].split('CPU')[1]); n = int(num(L[5].split('Running')[1])); used = num(L[7].split(':')[1])
    f = Figure('예약은 다 찼는데 노드는 한가해요', 232, f'줄 수 있는 CPU {total:.0f}m 가운데 요청으로 {base + n * 250:.0f}m이 예약됐지만 실제로 쓰는 것은 {used:.0f}m뿐인 막대 그림')
    W = 540; x = 150; s = W / total
    f.text(24, 88, '예약(요청)', 14); f.box(x, 66, W, 36, tone='rest'); f.box(x, 66, base * s, 36, tone='now'); f.box(x + base * s, 66, n * 250 * s, 36, f'앱 {n}개 × 250m', tone='main', size=14)
    f.text(24, 146, '진짜 사용', 14); f.box(x, 124, W, 36, tone='rest'); f.box(x, 124, max(4, used * s), 36, tone='good'); f.text(x + used * s + 12, 147, f'{used:.0f}m', 14, 'good')
    f.note('노랑은 원래 있던 시스템 Pod예요. 남은 조각에는 하나도 더 못 들어가요.', 178); return f

# ---- 33장 ----
@figure('if-33-1_비율로_한_번에_셈해요')
def f():
    return flow('원하는 수 = 올림(지금 수 × 지금 비율 ÷ 목표)', [('재요', '15초마다', 'main'), ('나눠요', '195m ÷ 250m = 78%', 'main'), ('셈해요', '4 × 78 ÷ 65 = 4.8', 'now'), ('올려요', '5개', 'good')],
        '15초마다 재고 요청으로 나눈 78퍼센트를 목표 65퍼센트로 나눠 네 개에 곱하면 4.8이고 올림해 다섯 개가 되는 그림', note='비율의 분모는 한도도 노드도 아닌 요청이에요.')

@figure('if-33-2_몰린_뒤_몇_초에_몇_개')
def f():
    R = rows('scripts/33-hpa', 1, 13); X = [num(r[0]) for r in R]
    return plot('몰린 뒤 몇 초에 몇 개가 되나', [('원하는 수', list(zip(X, [num(r[2]) for r in R])), 'now'), ('준비된 Pod', list(zip(X, [num(r[3]) for r in R])), 'good')], '요청이 몰린 뒤 원하는 수가 먼저 늘고 준비된 Pod가 뒤따라 늘며 끊긴 뒤에는 한참 지나 줄어드는 꺾은선 그림',
                xlabel='몰린 뒤 지난 초', ylabel='Pod', ymax=7, xticks=[0, 30, 60, (102, '102 끊김'), 160, 190, 220], yticks=[2, 4, 6])

@figure('if-33-3_앱을_늘려도_DB는_하나예요')
def f():
    R = rows('scripts/33-pool', 1, 4) + rows('scripts/33-pool', 11, 12)
    return vbars('앱을 늘린 것과 질의를 고친 것', [(f'앱 {r[0]}' + (', 인덱스' if i == 3 else ''), num(r[3]), 'good' if i == 3 else 'main', r[3]) for i, r in enumerate(R)], '앱 Pod를 한 개에서 네 개로 늘려도 처리량은 거의 그대로이고 인덱스를 만들면 한 개로도 열 배 넘게 처리하는 막대 그림', note='DB의 CPU는 네 번 모두 같아요. 세로는 1초에 처리한 수예요.')

# ---- 34장 ----
@figure('if-34-1_Pending을_다섯으로_갈라요')
def f():
    return steps('까닭마다 푸는 법이 달라요', ('까닭', '이벤트의 말', '노드를 늘리면'), [
        ('자리가 없음', 'Insufficient cpu', '풀려요', 'good'), ('노드보다 큼', 'Insufficient cpu', '안 풀려요', 'bad'), ('조건이 안 맞음', "didn't match node selector", '안 풀려요', 'bad'),
        ('디스크가 다른 영역', "didn't match PersistentVolume", '그 영역이면', 'now'), ('할당량', 'exceeded quota (Pod가 없음)', '안 풀려요', 'bad')],
        '첫 두 줄은 말이 같아요. 요청과 노드의 크기를 견줘요.', '자리가 없는 것만 같은 노드를 늘려 풀리고 큰 요청, 조건, 할당량은 안 풀리며 디스크는 그 영역에 늘려야 풀리는 표', widths=(170, 290, 150))

@figure('if-34-2_자리가_날_때까지_걸음마다')
def f():
    R = rows('scripts/34-join', 1, 8); T = {k: num(r[0]) for k, r in zip(('p', 'start', 'join', 'ready', 'seat', 'img', 'app'), R)}
    f = Figure(f'못 앉은 때부터 앱이 준비될 때까지 {T["app"]:.0f}초', 224, '노드를 켜고 클러스터에 들어와 준비되고 이미지를 넣고 앱이 켜지기까지의 걸음을 시간 순서로 그린 막대 그림'); s = 660 / T['app']
    for a, b, name, tone, lab in ((T['start'], T['join'], '노드를 켜고 들어옴', 'now', 0), (T['join'], T['ready'], '네트워크 준비', 'main', 1), (T['ready'], T['img'], '이미지', 'shared', 0), (T['img'], T['app'], '앱이 켜짐', 'good', 1)):
        f.box(30 + a * s, 80, max(3, (b - a) * s), 40, tone=tone); f.text(30 + (a + b) / 2 * s, 142 + lab * 20, f'{name} {b - a:.0f}초', 13, tone, anchor='middle')
    f.note('클라우드에서는 노랑이 훨씬 길어요. 가상 머신을 켜야 하니까요.', 178); return f

# ---- 35장 ----
@figure('if-35-1_나눠도_남는_길')
def f():
    f = Figure('노드는 나눴어도 이어진 길이 남아요', 306, '플랫폼 노드와 AI 노드를 나눴지만 대여 앱이 AI의 답을 기다리고 같은 DB와 캐시를 함께 쓰는 길이 남아 있는 그림')
    f.box(24, 62, 310, 90, tone='rest'); f.text(40, 84, '플랫폼 노드', 13, 'rest'); f.box(60, 96, 230, 42, '지도, 대여, 점수', tone='good', size=14)
    f.box(386, 62, 310, 90, tone='rest'); f.text(402, 84, 'AI 노드 (taint)', 13, 'rest'); f.box(426, 96, 230, 42, '사진 검사', tone='now', size=14)
    f.arrow(290, 117, 426, 117, '답을 기다려요', tone='bad')
    f.box(200, 206, 320, 42, '함께 쓰는 DB, 캐시, 네트워크', tone='shared', size=14); f.arrow(175, 152, 280, 206, tone='bad'); f.arrow(541, 152, 440, 206, tone='bad')
    f.note('빨강은 노드를 나눠도 그대로인 길이에요. 여기에 상한을 둬요.', 266); return f

@figure('if-35-2_상한이_옆_지역을_지켜요')
def f():
    R = rows('scripts/35-region', 1, 3)
    return hbars('A에 몰릴 때 B 지역의 95% 시간', [('제한 없음', int(num(R[0][2])), 'bad'), ('자리 넷, 1초', int(num(R[1][2])), 'good')], '자리에 제한이 없으면 B 지역의 요청 95퍼센트가 오래 걸리고 자리를 넷으로 막으면 짧은 막대 그림', note='B는 사진 검사를 안 써요. 그런데도 같은 스레드를 나눠 쓰느라 느려져요.', unit='ms')
