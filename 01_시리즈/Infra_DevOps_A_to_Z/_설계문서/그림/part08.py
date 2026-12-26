"""8부(28~31장)의 그림. 값은 _실습/기록의 28-*, 29-*, 30-*, 31-*에서 옮겼어요."""
import re
from if_fig import *
rows = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]

@figure('if-p8_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 켜진 Pod까지 요청이 가게 해요', 214, '밖에서 들어오는 문, 안에서 부르는 이름, 앱의 설정과 데이터, 그리고 받을 준비가 됐는지 묻는 검사를 다루는 그림')
    for i, (t, s) in enumerate((('밖에서 오는 문', '29장'), ('안에서 부르는 이름', '28장'), ('앱의 설정과 데이터', '30장'))):
        x = 24 + i * 236; f.box(x, 66, 200, 58, t, sub=s, tone='main', size=14)
        if i < 2: f.arrow(x + 200, 95, x + 236, 95, tone='main')
    f.box(24, 138, 672, 40, '지금 요청을 받아도 되나 (31장)', tone='now', size=14); return f

# ---- 28장 ----
@figure('if-28-1_이름과_명단과_포트')
def f():
    f = Figure('이름은 그대로, 명단만 바뀌어요', 322, '부르는 앱은 Service의 이름만 알고 Service는 라벨이 맞고 준비된 Pod의 명단으로 요청을 넘기며 준비 안 된 Pod와 라벨이 다른 Pod는 명단에 없는 그림')
    f.box(24, 130, 120, 56, '부르는 앱', 'http://ride-api', 'rest', size=14)
    f.box(196, 130, 140, 56, 'Service', '80 → http', 'main', size=14)
    f.arrow(144, 158, 196, 158, tone='main')
    f.text(400, 66, 'Pod (컨테이너 포트 8080)', 13, 'rest')
    for i, (t, s, tone) in enumerate((('10.244.1.91', '라벨 맞음, 준비됨', 'good'), ('10.244.2.107', '라벨 맞음, 준비됨', 'good'), ('10.244.1.92', '라벨 맞음, 준비 중', 'now'), ('10.244.2.108', '라벨 다름', 'rest'))):
        y = 76 + i * 48; f.box(400, y, 296, 40, f'{t}   {s}', tone=tone, size=14)
        if i < 2: f.arrow(336, 158, 400, y + 20, tone='good')
    f.note('초록 둘만 명단에 있어요. 준비되면 저절로 들어가고, 죽으면 빠져요.', 276); return f

@figure('if-28-2_네_가지_Service')
def f():
    return matrix('Service의 종류마다 어디까지 닿나', '종류', ('이름이 주는 것', '안에서', '노드의 포트로', '밖의 주소'), [
        ('ClusterIP', (N('가상 IP'), G('닿아요'), X('안 닿아요'), X('없음'))), ('headless', (N('Pod의 IP들'), G('닿아요'), X('안 닿아요'), X('없음'))),
        ('NodePort', (N('가상 IP'), G('닿아요'), G('닿아요'), X('없음'))), ('LoadBalancer', (N('가상 IP'), G('닿아요'), G('닿아요'), ('누가 만들면', 'now')))],
        'LoadBalancer는 NodePort를, NodePort는 ClusterIP를 품고 있어요.', 'ClusterIP와 headless는 안에서만, NodePort는 노드의 포트로도, LoadBalancer는 만들어 줄 이가 있으면 밖의 주소로도 닿는 표', first=150)

@figure('if-28-3_명단을_보면_갈려요')
def f():
    return steps('명단과 포트로 끊긴 곳을 찾아요', ('보이는 것', '뜻', '고칠 곳'), [
        ('명단 0개', '고른 Pod가 없거나 모두 준비 안 됨', '라벨, 준비 검사', 'bad'), ('명단은 있고 포트가 빔', '그 이름의 포트가 Pod에 없음', 'targetPort', 'bad'),
        ('둘 다 있고 거절', '앱이 그 번호에서 안 들음', '앱의 포트', 'bad'), ('둘 다 있고 답이 옴', '이름은 맞는데 부른 쪽이 다름', '부르는 주소', 'now')],
        '명단은 kubectl get endpointslice로 봐요.', '명단이 비었는지, 포트가 비었는지, 거절하는지에 따라 고칠 곳이 갈리는 표', widths=(190, 270, 150))

# ---- 29장 ----
@figure('if-29-1_밖에서_앱까지_다섯_고리')
def f():
    f = Figure('다섯 고리가 모두 이어져야 닿아요', 270, '이용자가 이름을 주소로 바꾸고 로드 밸런서와 프록시를 지나 길을 따라 Service의 명단에 있는 앱에 닿는 다섯 고리와 끊겼을 때 보이는 것')
    L = [('이름', 'DNS', '주소를 못 찾음'), ('주소', '로드 밸런서', '연결이 안 됨'), ('문', '프록시, TLS', '인증서 오류'), ('길', '호스트, 경로', '404'), ('앱', '명단의 Pod', '500, 503')]
    for i, (a, b, c) in enumerate(L):
        x = 24 + i * 136; f.box(x, 66, 112, 60, a, b, 'main', size=15); f.box(x, 160, 112, 40, c, tone='bad', size=13); f.arrow(x + 56, 126, x + 56, 160, tone='bad')
        if i < 4: f.arrow(x + 112, 96, x + 136, 96, tone='main')
    f.note('Gateway 자원을 적는 것은 가운데 문을 부탁하는 일이에요.', 216); return f

@figure('if-29-2_누가_무엇을_적나')
def f():
    return steps('세 사람이 저마다 자기 종이를 고쳐요', ('자원', '적는 것', '적는 사람'), [
        ('GatewayClass', '어떤 컨트롤러가 만들어 주나', '인프라 담당', 'rest'), ('Gateway', '포트, 호스트, 인증서', '플랫폼 담당', 'main'), ('HTTPRoute', '어떤 요청을 어느 Service로', '앱 담당', 'good')],
        '앱을 바꿀 때 문을 건드리지 않아도 돼요.', 'GatewayClass는 인프라 담당, Gateway는 플랫폼 담당, HTTPRoute는 앱 담당이 적는 표', widths=(170, 290, 150))

@figure('if-29-3_코드로_주인_찾기')
def f():
    return steps('받은 코드로 볼 곳이 갈려요', ('받은 답', '뜻', '답한 이'), [
        ('404, 본문 없음', '맞는 호스트나 경로가 없음', '게이트웨이', 'bad'), ('500, 본문 없음', '가리킨 Service가 없거나 허락 없음', '게이트웨이', 'bad'),
        ('503, 본문 없음', '준비된 Pod가 0개', '게이트웨이', 'bad'), ('503 MAP_UNAVAILABLE', '앱이 못 한다고 답함', '앱', 'now')],
        '코드가 같아도 본문이 달라요. 앱의 답에는 앱의 말이 있어요.', '404와 500과 본문 없는 503은 게이트웨이가, 앱의 말이 있는 503은 앱이 답한 것을 가르는 표', widths=(210, 270, 130))

# ---- 30장 ----
@figure('if-30-1_읽는_방법이_때를_정해요')
def f():
    T = [int(r[1][:-1]) for r in rows('scripts/30-when', 1, 6)]
    return steps('ConfigMap을 고친 뒤 새 값이 보이는 때', ('읽는 방법', '언제', '까닭'), [
        ('환경 변수', '다시 켤 때까지 안 바뀜', '켜질 때 한 번', 'bad'), ('폴더째 붙인 파일', f'잰 다섯 번: {min(T)}~{max(T)}초', 'kubelet이 맞춤', 'good'), ('파일 하나만 (subPath)', '다시 켤 때까지 안 바뀜', '한 번 묶고 끝', 'bad')],
        '파일이 바뀌어도 앱이 다시 읽지 않으면 그대로예요.', '환경 변수와 subPath는 다시 켤 때까지 안 바뀌고 폴더째 붙인 파일은 한참 뒤에 바뀌는 표', widths=(190, 280, 140))

@figure('if-30-2_고친_값이_이용자까지')
def f():
    return flow('고친 값이 이용자까지 가는 길', [('ConfigMap', 'API 서버', 'main'), ('노드의 파일', '1분 남짓', 'now'), ('앱의 객체', '다시 읽어야', 'bad'), ('이용자', 'Pod마다 다름', 'rest')],
        'ConfigMap에서 노드의 파일로, 앱의 객체로, 이용자의 화면으로 가는 길에서 앱이 다시 읽지 않으면 끊기는 그림', note='중간에 하나라도 안 하면 옛 값이 계속 보여요.')

# ---- 31장 ----
@figure('if-31-1_세_검사가_묻는_것')
def f():
    return steps('검사마다 묻는 것과 실패했을 때 하는 일이 달라요', ('검사', '묻는 것', '실패하면'), [
        ('시작', '다 켜졌나? 끝날 때까지 아래 둘은 쉬어요', '다시 켜요', 'rest'), ('준비', '지금 새 요청을 받아도 되나?', '명단에서 빼요', 'now'), ('생존', '다시 켜야 낫는 고장인가?', '다시 켜요', 'bad')],
        '준비는 되돌릴 수 있고, 생존은 되돌릴 수 없어요.', '시작 검사와 생존 검사는 실패하면 다시 켜고 준비 검사는 명단에서 빼기만 하는 표', widths=(110, 350, 150))

@figure('if-31-2_끝나는_순서')
def f():
    R = {w: float(t[:-1]) for t, w in rows('scripts/31-order', 1, 20)}
    at = lambda s: next(v for k, v in R.items() if s in k)
    off, term, done, gone = at('ready false'), at('SIGTERM'), at('다 마쳤어요'), at('사라졌어요'); X0, k = 170, 52
    f = Figure('Pod 하나를 지운 뒤 (초)', 330, '지우자마자 명단에서 빠지고 5초를 쉰 뒤 앱이 신호를 받아 새 연결을 닫고 하던 요청을 마치고 사라지는 시간표')
    for s in (0, 2, 4, 6, 8, 10): f.text(X0 + s * k, 64, str(s), 13, 'rest', False, 'middle'); f.shapes.append(f'<path d="M{X0 + s * k:g} 72V262" stroke="#CED4DA" stroke-dasharray="4 4"/>')
    for i, (n, a, b, t, tone) in enumerate((('명단', 0, off, '', 'now'), ('preStop 쉬기', 0, term, '앱은 아직 새 요청도 받아요', 'good'), ('앱의 마무리', term, done, '새 연결은 거절', 'now'), ('하던 요청 (9초)', 0, done, '끝까지 답해요', 'main'))):
        y = 80 + i * 46; f.text(24, y + 21, n, 14, 'plain', True); f.box(X0 + a * k, y, max(8, (b - a) * k), 32, t, tone=tone, size=13)
    f.text(X0 + off * k + 14, 101, '빠졌어요', 13, 'rest'); f.shapes.append(f'<path d="M{X0 + gone * k:g} 72V262" stroke="#C92A2A" stroke-width="2"/>')
    f.note(f'빨간 줄은 Pod가 사라진 {gone:.1f}초예요. 유예 30초를 다 쓰지 않았어요.', 276); return f

@figure('if-31-3_끝내는_방법마다_잃은_요청')
def f():
    R = rows('scripts/31-drain', 1, 5); n = lambda s: int(s.split('/')[0])
    return hbars('Pod 셋을 새것으로 바꾸는 동안 실패한 짧은 요청 (3,600개 가운데)', [(a, n(r[1]), 'bad' if n(r[1]) else 'good') for a, r in zip(('바로 끝내기', '하던 일만 마치기', '5초 쉬고 마치기', '쉬되 유예가 짧음'), R)],
        '바로 끝내기와 하던 일만 마치기는 짧은 요청을 잃고 5초 쉬고 마치면 하나도 안 잃는 막대', '마지막 방법은 짧은 요청은 지켰지만 긴 요청을 끊었어요.', left=170)
