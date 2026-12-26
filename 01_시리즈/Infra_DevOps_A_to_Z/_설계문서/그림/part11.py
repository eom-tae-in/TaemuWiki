"""11부(40~43장)의 그림. 값은 _실습/기록의 40-*, 42-*, 43-*에서 옮겼어요."""
import re
from if_fig import *
rows = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]
num = lambda s: float(re.search(r'[\d.]+', s.replace(',', '')).group(0))

@figure('if-p11_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 git에서 이용자까지예요', 214, '설정 저장소의 완성본을 Argo CD가 클러스터에 맞추고 이용자의 답까지 확인하는 길')
    for i, (t, s) in enumerate((('설정을 겹치기', '41장'), ('git이 도착하기', '40장'), ('이용자까지 확인', '42장'))):
        x = 24 + i * 236; f.box(x, 66, 200, 58, t, sub=s, tone='main', size=15)
        if i < 2: f.arrow(x + 200, 95, x + 236, 95, tone='main')
    f.box(24, 138, 672, 40, '손으로 고친 것, 지운 것, 순서 (43장)', tone='now', size=14); return f

@figure('if-40-1_커밋이_흘러가는_길')
def f():
    f = Figure('CI는 적기까지, 그다음은 안에서 읽어 가요', 282, 'CI가 이미지를 창고에 올리고 설정 저장소에 적으면 클러스터 안의 Argo CD가 설정을 읽어 맞추고 노드가 이미지를 받는 그림')
    f.box(24, 112, 120, 56, 'CI', '시험, 빌드', 'main', size=15)
    f.box(214, 66, 160, 50, '이미지 창고', tone='shared', size=14); f.box(214, 166, 160, 50, '설정 저장소', tone='shared', size=14)
    f.arrow(144, 130, 214, 95, tone='main'); f.arrow(144, 150, 214, 187, tone='main')
    f.box(436, 58, 260, 172, tone='rest'); f.text(452, 80, '클러스터', 13, 'rest')
    f.box(460, 92, 100, 46, '노드', tone='good', size=14); f.box(460, 168, 100, 46, 'Argo CD', tone='good', size=14); f.box(596, 130, 84, 46, 'Pod', tone='good', size=14)
    f.arrow(460, 110, 374, 92, '받아요', tone='good'); f.arrow(460, 191, 374, 191, '읽어요', tone='good')
    f.arrow(560, 184, 596, 164, tone='good'); f.arrow(560, 118, 596, 142, tone='good')
    f.note('클러스터로 들어오는 화살표가 없어요. 모두 안에서 밖을 읽어요.', 236); return f

@figure('if-40-2_물어보기와_알려_주기')
def f():
    R = rows('scripts/40-when', 1, 5); P = [num(r[1]) for r in R]; W = [num(r[2]) for r in R]; s = 540 / max(P[-1], W[-1])
    f = Figure('줄어드는 것은 맨 앞의 기다림뿐이에요', 232, f'물어볼 때까지 기다리면 {P[0]:.0f}초 뒤에 알고 {P[-1]:.0f}초에 끝나며 웹훅으로 알리면 {W[0]:.0f}초 만에 알고 {W[-1]:.0f}초에 끝나는 막대 그림')
    for i, (n, T) in enumerate((('물어보기', P), ('웹훅', W))):
        y = 72 + i * 62; f.text(24, y + 25, n, 14, 'plain', True); w = max(3, T[0] * s)
        f.box(130, y, w, 38, f'{T[0]:.0f}초 기다림' if w > 110 else '', tone='rest', size=14); f.box(130 + w, y, (T[-1] - T[0]) * s, 38, tone='good')
        f.text(130 + T[-1] * s + 8 if T[-1] * s < 440 else 690, y + (25 if T[-1] * s < 440 else -6), f'{T[-1]:.0f}초', 14, 'good', True, 'start' if T[-1] * s < 440 else 'end')
    f.note('초록은 적용하고 앱이 켜지는 시간이에요. 두 경우가 비슷해요.', 186); return f

@figure('if-41-1_공통에_차이만_얹어요')
def f():
    f = Figure('공통 한 벌에 차이만 얹어요', 262, '공통 폴더 하나에 환경마다의 차이를 얹어 검증과 운영의 완성본 둘을 만드는 그림')
    f.box(24, 108, 160, 70, 'base', '앱, Service', 'main', size=16)
    for y, n, d, tone in ((66, 'lab', '설정 두 줄', 'now'), (152, 'scale', 'HPA, 개수 지움', 'now')):
        f.box(260, y, 170, 60, n, d, tone, size=15); f.arrow(184, 143, 260, y + 30, tone='main'); f.arrow(430, y + 30, 500, y + 30, '얹으면', tone='good'); f.box(500, y, 196, 60, f'{n}의 완성본', '클러스터에 적을 것', 'good', size=14)
    f.note('사람이 고치는 것은 파랑과 노랑, 검사하는 것은 초록이에요.', 216); return f

@figure('if-41-2_이름이_바뀌어_새로_떠요')
def f():
    return flow('설정의 이름이 바뀌면 Pod가 새로 떠요', [('값을 바꿈', 'MAP_ENABLED', 'rest'), ('이름이 바뀜', '…2g → …gh', 'now'), ('Pod의 틀이 바뀜', '가리키는 이름', 'main'), ('새 Pod', '새 값을 읽어요', 'good')],
        '값을 바꾸면 ConfigMap의 이름 끝 지문이 바뀌고 그 이름을 적은 Pod의 틀도 바뀌어 새 Pod가 뜨는 그림', note='옛 값으로 돌리면 옛 이름이 그대로 다시 나와요.')

@figure('if-41-3_오류가_안_나는_실수')
def f():
    return steps('도구는 이름이 틀려도 말하지 않아요', ('틀린 것', '생기는 일', '오류'), [
        ('이미지의 이름', '옛 이미지 그대로', '없음', 'bad'), ('컨테이너의 이름', '컨테이너가 하나 더 생김', '없음', 'bad'), ('target의 이름', '아무 일도 없음', '없음', 'bad'), ('앱의 이름', '완성본이 안 나옴', '있음', 'good')],
        '빨강 셋은 완성본을 봐야만 알아요.', '이미지나 컨테이너나 target의 이름이 틀리면 오류 없이 빗나가고 앱의 이름이 틀리면 멈추는 표', widths=(170, 290, 150))

@figure('if-42-1_다섯_가지_완료')
def f():
    f = Figure('앞의 넷이 초록이어도 끝이 아니에요', 220, '커밋, git과 같음, 자원의 건강, Pod의 준비가 모두 정상인데 이용자의 지도만 503인 그림')
    for i, (t, s, tone) in enumerate((('커밋', '검증했나', 'good'), ('Synced', 'git과 같나', 'good'), ('Healthy', '자원이 켜졌나', 'good'), ('준비된 Pod', '받아도 되나', 'good'), ('지도 503', '이용자가 되나', 'bad'))):
        x = 24 + i * 137; f.box(x, 72, 120, 62, t, s, tone, size=15)
        if i < 4: f.arrow(x + 120, 103, x + 137, 103, tone=tone)
    f.note('저마다 자기가 맡은 물음에만 답해요. 마지막 물음은 직접 해야 해요.', 162); return f

@figure('if-42-2_어느_불이_켜지나')
def f():
    R = rows('scripts/42-signals', 1, 5); out = []
    for r in R:
        sync, health = r[1].split(' / '); ok = r[2].startswith('200')
        out.append((r[0], ((sync, 'good' if sync == 'Synced' else 'now'), (health, 'good' if health == 'Healthy' else 'now'), G('200') if ok else X('닿지 못함'))))
    return matrix('불과 이용자가 따로 움직여요', '넣은 잘못', ('git과 같나', '건강한가', '이용자'), out, '둘째 줄이 가장 위험해요. 불은 모두 초록이에요.', '없는 이미지는 건강만, 틀린 파일은 동기화만 나쁘고 이용자는 괜찮은데 Service의 라벨이 틀리면 불은 모두 초록이고 이용자만 못 닿는 표', first=200)

@figure('if-42-3_프로젝트의_울타리')
def f():
    f = Figure('울타리는 세 방향으로 쳐요', 272, 'AppProject가 읽을 저장소, 적을 이름공간, 만들 수 있는 자원의 종류를 좁히는 그림')
    f.box(270, 116, 180, 62, 'AppProject', '팀 하나의 울타리', 'main', size=16)
    for x, y, t, s, ax, ay, bx, by in ((24, 66, '어디서 읽나', '우리 설정 저장소만', 194, 100, 270, 132), (24, 170, '어디에 적나', '우리 이름공간만', 194, 192, 270, 162), (526, 118, '무엇을 만드나', '이름공간 안의 것만', 526, 147, 450, 147)):
        f.box(x, y, 170, 58, t, s, 'now', size=14); f.arrow(ax, ay, bx, by, tone='now')
    f.note('처음부터 있는 default 프로젝트는 셋을 모두 열어 둬요.', 236); return f

@figure('if-43-1_세_단추는_저마다_달라요')
def f():
    return steps('세 단추가 듣는 일이 달라요', ('단추', '언제 움직이나', '끄면'), [
        ('automated', 'git이 바뀌었을 때', '사람이 눌러요', 'main'), ('selfHeal', '클러스터가 바뀌었을 때', '어긋난 채 둬요', 'now'), ('prune', 'git에서 사라졌을 때', '남아서 쌓여요', 'bad')],
        'selfHeal과 prune은 automated 안에 적어요.', 'automated는 git이 바뀔 때, selfHeal은 클러스터가 바뀔 때, prune은 git에서 사라졌을 때 움직이는 표', widths=(150, 300, 160))

@figure('if-43-2_손으로_바꾼_것의_운명')
def f():
    R = rows('scripts/43-heal', 1, 5)
    t = lambda c: (c.split(' 만에')[0] + ' 만에 되돌림', 'now') if '만에' in c else (('남음', 'rest'))
    return matrix('손으로 바꾼 것이 어떻게 되나', '바꾼 것', ('selfHeal 끔', 'selfHeal 켬'), [(r[0].replace('git에 없는 라벨을 더함', 'git에 없는 라벨'), (t(r[1]), t(r[2]))) for r in R], 'git에 적힌 필드만 되돌려요. 적지 않은 라벨은 남아요.', 'selfHeal을 끄면 모두 남고 켜면 개수, 이미지, 지운 Service가 몇 초 만에 되돌아오며 git에 없는 라벨은 남는 표', first=230)

@figure('if-43-3_둘이_다투면')
def f():
    R = rows('scripts/43-hpa', 1, 3)
    f = Figure('개수의 주인이 둘이면 끝나지 않아요', 236, f'Argo CD는 2개로, HPA는 3개로 되풀이해 바꾸어 60초에 {R[0][1]} 바뀌고 주인을 하나로 하면 {R[1][1]} 바뀌는 그림')
    f.box(40, 74, 180, 58, 'Argo CD', 'git에는 2', 'now', size=15); f.box(270, 74, 180, 58, 'replicas', f'60초에 {R[0][1]} 바뀜', 'bad', size=15); f.box(500, 74, 180, 58, 'HPA', '적어도 3', 'main', size=15)
    f.arrow(220, 103, 270, 103, tone='now'); f.arrow(500, 103, 450, 103, tone='main')
    f.box(150, 150, 420, 38, f'git에서 그 줄을 지우면 {R[1][1]}', tone='good', size=14)
    f.note('주인을 하나로 정하는 것이 고침이에요.', 200); return f
