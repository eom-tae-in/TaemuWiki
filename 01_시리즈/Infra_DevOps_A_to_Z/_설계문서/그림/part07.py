"""7부(24~27장)의 그림. 값은 _실습/기록의 24-*, 25-*, 26-*, 27-*와 models/loop에서 옮겼어요."""
import re
from if_fig import *
rows = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]

@figure('if-p7_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 원하는 모습을 맞춰 주는 이들을 만나요', 214, '제출한 YAML을 받는 API 서버, 수를 맞추는 컨트롤러, 작업의 종류, 고장 난 Pod를 차례로 다루는 그림')
    for i, (t, s) in enumerate((('제출하면 누가', '24장'), ('지우면 왜 다시', '25장'), ('어떤 종류로', '26장'))):
        x = 24 + i * 236; f.box(x, 66, 200, 58, t, sub=s, tone='main', size=14)
        if i < 2: f.arrow(x + 200, 95, x + 236, 95, tone='main')
    f.box(24, 138, 672, 40, '그래도 안 켜지면 어디를 볼까 (27장)', tone='now', size=14); return f

# ---- 24장 ----
@figure('if-24-1_모두가_API_서버만_봐요')
def f():
    f = Figure('부품끼리는 서로 부르지 않아요. API 서버만 봐요', 372, 'API 서버가 가운데 있고 kubectl, 컨트롤러, 스케줄러, 노드의 kubelet이 저마다 API 서버에 읽고 쓰며 etcd에는 API 서버만 닿는 그림')
    f.panel(156, 58, 540, 176, '컨트롤 플레인', 'main'); f.panel(24, 248, 672, 66, '일하는 노드', 'good')
    f.box(24, 100, 104, 54, 'kubectl', '제출하는 나', 'rest', size=14)
    f.box(270, 90, 184, 54, 'API 서버', '문지기이자 창구', 'main', size=14); f.box(508, 90, 170, 54, 'etcd', '적어 두는 곳', 'shared', size=14)
    f.box(172, 178, 176, 44, '컨트롤러: 수를 맞춰요', tone='now', size=14); f.box(460, 178, 218, 44, '스케줄러: 자리를 정해요', tone='now', size=14)
    f.box(150, 264, 200, 40, 'kubelet: 켜고 지켜봐요', tone='good', size=14); f.box(410, 264, 266, 40, 'containerd: 컨테이너를 만들어요', tone='good', size=14)
    f.arrow(128, 122, 270, 117, tone='main'); f.arrow(454, 117, 508, 117, tone='shared'); f.arrow(272, 178, 310, 144, tone='now'); f.arrow(490, 178, 440, 144, tone='now')
    f.arrow(352, 264, 404, 144, tone='good'); f.arrow(350, 284, 410, 284, tone='good')
    f.note('화살표는 먼저 말을 거는 쪽이에요. 저마다 지켜보다 자기 몫만 해요.', 324); return f

@figure('if-24-2_문이_네_개예요')
def f():
    f = Figure('etcd에 적히기 전에 지나는 문', 250, '누구인가, 해도 되나, 읽을 수 있나, 규칙에 맞나의 네 문을 차례로 지나고 문마다 거절하는 번호가 다른 그림')
    for i, (t, s, c, w) in enumerate((('누구인가', '인증', '401', '틀린 토큰'), ('해도 되나', '인가', '403', '권한이 없음'), ('읽을 수 있나', '모양', '400', '모르는 칸'), ('규칙에 맞나', 'admission', '403', 'root, 개수 초과'))):
        x = 24 + i * 142; f.box(x, 66, 118, 56, t, sub=s, tone='main', size=14); f.arrow(x + 118, 94, x + 142, 94, tone='main')
        f.arrow(x + 59, 122, x + 59, 146, tone='bad'); f.text(x + 59, 164, c, 14, 'bad', True, 'middle'); f.text(x + 59, 184, w, 13, 'plain', False, 'middle')
    f.box(592, 66, 104, 56, 'etcd', '적어요', 'shared', size=14); f.note('403이 두 군데서 나요. 까닭의 글을 읽어야 갈려요.', 200); return f

@figure('if-24-3_멈춰도_앱은_돌아요')
def f():
    R = rows('scripts/24-stop', 1, 6); good = lambda t: (t, 'bad' if re.search('안|못|Pending', t) else 'good')
    return matrix('컨트롤 플레인의 부품을 하나씩 멈추면', '멈춘 부품', ['앱의 요청', '조회', '새 Pod', '개수 늘리기'],
        [(r[0].replace('kube-', ''), [good(r[1]), good(r[2]), good(r[3].split(' (')[0]), good(r[4])]) for r in R], '이미 도는 앱은 어느 것이 멈춰도 답했어요.', '스케줄러가 없으면 새 Pod가 Pending이고 컨트롤러 매니저가 없으면 개수가 안 늘며 API 서버나 etcd가 없으면 아무것도 못 바꾸지만 앱의 요청은 모두 답한 표', first=180, h=36)

# ---- 25장 ----
@figure('if-25-1_주인을_따라가요')
def f():
    f = Figure('저마다 바로 아래 하나만 맡아요', 258, 'Deployment가 ReplicaSet을, ReplicaSet이 Pod를 맡고 kubelet이 Pod 안의 컨테이너를 다시 켜는 그림')
    for i, (t, s, w, tone) in enumerate((('Deployment', '어떤 버전으로', '새 버전이면 ReplicaSet을 하나 더', 'main'), ('ReplicaSet', '몇 개나', '모자라면 Pod를 더', 'now'), ('Pod', '어느 노드에서', '컨테이너가 죽으면 kubelet이 다시', 'good'))):
        y = 62 + i * 48; f.box(24 + i * 60, y, 150, 40, t, tone=tone, size=14); f.text(190 + i * 60, y + 25, s, 14, 'plain', True); f.text(420, y + 25, w, 14, 'rest', False)
        if i < 2: f.arrow(60 + i * 60, y + 40, 90 + i * 60, y + 54, tone=tone)
    f.note('지운 것의 바로 위 주인이 다시 만들어요. 주인이 없으면 끝이에요.', 208); return f

@figure('if-25-2_다시_켜짐과_새로_생김')
def f():
    R = rows('scripts/25-keeps', 1, 4); a, b, c = R
    S = lambda now, was: ('그대로', 'good') if now == was else ('바뀜', 'bad')
    F = lambda v: ('남아요', 'good') if v == '있음' else ('사라져요', 'bad')
    return matrix('무엇이 남나', '남는 것', ['컨테이너가 다시 켜짐', 'Pod가 새로 생김'],
        [('Pod의 이름과 IP', [S(b[1:3], a[1:3]), S(c[1:3], a[1:3])]), ('emptyDir의 파일', [F(b[4]), F(c[4])]), ('컨테이너 안에 쓴 파일', [F(b[3]), F(c[3])])],
        'RESTARTS가 오르면 왼쪽, AGE가 짧으면 오른쪽이에요.', '컨테이너가 다시 켜지면 이름과 IP와 emptyDir가 남고 컨테이너 안에 쓴 파일은 사라지며, Pod가 새로 생기면 모두 바뀌거나 사라지는 표', first=230, h=40)

@figure('if-25-3_소식이_아니라_지금을_봐요')
def f():
    R = rows('models/loop', 1, 5)
    return hbars('원하는 수와 어긋나 있던 바퀴 (200바퀴 가운데)', [(f'{r[0]}, 소식 {r[1]} 잃음', int(r[3]), 'bad' if int(r[3]) else 'good') for r in R],
        '소식대로 한 번씩만 움직이면 소식을 10퍼센트 잃을 때 199바퀴 어긋나고, 지금 수를 보고 맞추면 0바퀴인 막대', '쿠버네티스의 컨트롤러는 아래 두 줄처럼 움직여요.', left=230)

@figure('if-25-4_하나라도_답이_없으면')
def f():
    return matrix('다 세어야 지울 수 있어요', '누가 맡은 종류인가', ['답하나', '안에 남은 것'],
        [('쿠버네티스 자신', [('답해요', 'good'), ('0개', 'good')]), ('앱이 더한 API', [('답이 없어요', 'bad'), ('몰라요', 'bad')])],
        '하나라도 모르면 이름공간은 Terminating에 머물러요.', '이름공간을 지울 때 쿠버네티스 자신의 종류는 0개로 셌지만 앱이 더한 API가 답하지 않아 남은 것을 몰라 멈추는 표')

# ---- 26장 ----
@figure('if-26-1_끝이_있나_자리가_있나')
def f():
    return steps('어떤 종류를 고를까', ('일의 성질', '예', '종류'), [
        ('늘 켜져 있고\n서로 똑같음', '웹 API, 메시지를 받아 처리하는 앱', 'Deployment', 'main'), ('이름과 디스크가\n저마다 다름', 'DB, 카프카', 'StatefulSet', 'shared'), ('노드마다 하나', '로그 모으기, 노드 지켜보기', 'DaemonSet', 'good'),
        ('한 번 하고 끝', 'DB 표 바꾸기, 자료 옮기기', 'Job', 'now'), ('정해진 때마다', '밤마다 정산', 'CronJob', 'now')], '끝나는 일을 Deployment로 돌리면 끝날 때마다 다시 켜요.', '일의 성질에 따라 Deployment, StatefulSet, DaemonSet, Job, CronJob을 고르는 표', widths=(170, 290, 150))

@figure('if-26-2_겹칠_때의_규칙_셋')
def f():
    f = Figure('매분 시작, 한 번에 100초 걸리는 작업', 330, 'Allow는 앞의 것이 안 끝나도 새로 시작해 둘이 겹치고, Forbid는 겹치는 때를 건너뛰어 앞의 것이 끝난 뒤 시작하고, Replace는 앞의 것을 죽이고 새로 시작해 하나도 못 끝내는 시간표')
    X0, k = 130, 2.3
    for m in range(5): f.text(X0 + m * 60 * k, 64, f'{m}분', 13, 'rest', False, 'middle'); f.shapes.append(f'<path d="M{X0 + m * 60 * k:g} 72V262" stroke="#CED4DA" stroke-dasharray="4 4"/>')
    def go(y, name, runs):
        f.text(24, y + 22, name, 14, 'plain', True)
        for s, e, line, tone, t in runs: f.box(X0 + s * k, y + line * 24, (min(e, 240) - s) * k, 21, t, tone=tone, size=13)
    go(80, 'Allow', [(0, 100, 0, 'main', ''), (60, 160, 1, 'main', ''), (120, 220, 0, 'main', ''), (180, 280, 1, 'main', '')])
    go(146, 'Forbid', [(0, 100, 0, 'good', '끝까지'), (100, 200, 1, 'good', '끝까지'), (200, 300, 0, 'good', '')])
    go(210, 'Replace', [(0, 60, 0, 'bad', '죽음'), (60, 120, 1, 'bad', '죽음'), (120, 180, 0, 'bad', '죽음'), (180, 240, 1, 'bad', '')])
    f.note('Forbid는 건너뛴 하나를 앞의 것이 끝나자마자 시작해요.', 276); return f

@figure('if-26-3_다시_돌면_또_더해요')
def f():
    R = rows('scripts/26-twice', 1, 3)
    return hbars('1,000점에 200점을 한 번 줘야 해요. Pod는 세 번 돌았어요', [(r[0], int(r[3]), 'bad' if r[3] != '1200' else 'good', f'{int(r[3]):,}점') for r in R],
        '그냥 더하면 세 번 모두 더해 1600점이 되고 지급 번호를 먼저 적으면 1200점인 막대', '작업이 다시 돌아도 결과가 같게 만드는 것은 작업의 몫이에요.', left=210)

# ---- 27장 ----
Z = {r[0]: r for r in rows('scripts/27-zoo', 3, 12)}
@figure('if-27-1_어느_걸음에서_멈췄나')
def f():
    f = Figure('Pod가 켜지는 다섯 걸음과 멈춘 자리', 322, '자리 정하기, 이미지 받기, 설정 넣기, 실행하기, 준비되기의 다섯 걸음마다 멈추면 보이는 상태와 볼 곳을 적은 그림')
    L = [('자리 정하기', 'Pending', '이벤트', 'c d e'), ('이미지 받기', 'ErrImagePull', '이벤트', 'a'), ('설정 넣기', 'CreateContainerConfigError', '이벤트', 'b'), ('실행하기', 'Error, OOMKilled', '로그와 종료 코드', 'f g h'), ('준비되기', 'Running인데 0/1', '검사 주소', 'i')]
    for x, t in ((24, '걸음'), (190, 'STATUS에 보이는 말'), (462, '볼 곳'), (620, '실험의 Pod')): f.text(x, 64, t, 13, 'rest')
    for i, (a, b, c, d) in enumerate(L):
        y = 74 + i * 40; f.box(24, y, 140, 32, a, tone='main', size=14); f.box(190, y, 250, 32, b, tone='bad', size=14); f.text(462, y + 21, c, 14, 'plain', True); f.text(620, y + 21, d, 14, 'rest')
    f.note('앞 걸음이 끝나야 다음으로 가요. 상태의 이름이 걸음을 알려 줘요.', 276); return f

@figure('if-27-2_기다리는_시간이_두_배씩')
def f():
    return vbars('죽을 때마다 다시 켜기까지 기다리는 시간 (초)', [(f'{i + 1}번째', v, 'bad' if v == 300 else 'main') for i, v in enumerate((10, 20, 40, 80, 160, 300, 300))],
        '10초에서 시작해 두 배씩 늘어 300초에서 멈추는 막대', '고친 뒤에도 최대 5분을 기다려요. 새 Pod로 바꾸면 처음부터예요.', height=260)

@figure('if-27-3_시작_검사가_시간을_벌어요')
def f():
    f = Figure('켜지는 데 20초 걸리는 앱', 250, '생존 검사만 있으면 9초쯤마다 죽어 영영 못 켜지고 시작 검사가 있으면 20초 뒤 켜져 요청을 받는 비교')
    X0, k = 170, 8.6
    for s in (0, 20, 40, 60): f.text(X0 + s * k, 64, f'{s}초', 13, 'rest', False, 'middle')
    f.text(24, 104, '생존 검사만', 14, 'plain', True); f.text(24, 164, '시작 검사도 함께', 14, 'plain', True)
    for i in range(5): f.box(X0 + i * 12 * k, 82, 11 * k, 34, '켜는 중 ✕', tone='bad', size=13)
    f.box(X0, 142, 20 * k, 34, '켜는 중', tone='rest', size=13); f.box(X0 + 20 * k, 142, 40 * k, 34, '요청을 받아요', tone='good', size=14)
    f.note('시작 검사가 끝나기 전에는 생존 검사를 하지 않아요.', 196); return f
