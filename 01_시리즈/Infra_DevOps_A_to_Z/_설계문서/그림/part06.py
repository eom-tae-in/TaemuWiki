"""6부(20~23장)의 그림. 값은 _실습/기록의 20-*, 21-*, 22-*, 23-*에서 옮겼어요."""
import re
from if_fig import *
rows = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]

@figure('if-p6_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 클릭 대신 파일로 자원을 바꿔요', 214, '코드와 계획과 적용이 이어지고 아래에서 상태가 받치며 마지막에 Terraform과 Argo CD의 몫을 가르는 그림')
    for i, (t, s) in enumerate((('코드', '20장'), ('계획과 적용', '21장'), ('누가 무엇을 맡나', '23장'))):
        x = 24 + i * 236; f.box(x, 66, 200, 58, t, sub=s, tone='main', size=14)
        if i < 2: f.arrow(x + 200, 95, x + 236, 95, tone='main')
    f.box(24, 138, 672, 40, '코드와 진짜를 잇는 장부, 상태 (22장)', tone='shared', size=14); return f

# ---- 20장 ----
@figure('if-20-1_코드와_상태와_진짜')
def f():
    f = Figure('Terraform은 셋을 맞대 보고 차이만큼 움직여요', 268, '왼쪽의 코드와 가운데의 상태와 오른쪽의 진짜 자원을 Terraform이 비교해 진짜를 코드에 맞추는 그림')
    for i, (t, s, tone) in enumerate((('코드', '있어야 할 모습', 'main'), ('상태', '이름과 번호의 장부', 'shared'), ('진짜 AWS', '지금 있는 것', 'good'))):
        f.box(24 + i * 236, 66, 200, 56, t, sub=s, tone=tone, size=14)
    f.box(24, 164, 672, 44, 'Terraform: 다른 것을 찾아 계획을 세워요', tone='now', size=14)
    for x, two in ((124, 0), (360, 1), (596, 1)):
        f.arrow(x - 8, 122, x - 8, 164, tone='now')
        if two: f.arrow(x + 12, 164, x + 12, 122, tone='good')
    f.note('초록 화살표만 무언가를 바꿔요. 코드는 사람이 고쳐요.', 216); return f

@figure('if-20-2_두_번_시키면')
def f():
    a, b = rows('scripts/20-twice', 1, 3)
    f = Figure('같은 것을 두 번 돌린 뒤 남은 VPC', 206, '명령을 적은 대본은 두 번 돌리면 VPC가 둘이 되고 모습을 적은 코드는 두 번 돌려도 하나인 비교')
    for r, (n, row, tone) in enumerate((('명령을 적은 대본', a, 'bad'), ('모습을 적은 코드', b, 'good'))):
        y = 64 + r * 48; f.text(24, y + 23, n, 14, 'plain', True)
        for k in range(int(row[2][0])): f.box(190 + k * 150, y, 138, 34, 'VPC', tone=tone if k == 0 or tone == 'good' else 'bad', size=14)
        f.text(520, y + 23, f'한 번 {row[1]}, 두 번 {row[2]}', 14, tone, True)
    f.note('두 번 돌려도 결과가 같은 성질을 멱등이라고 해요.', 158); return f

@figure('if-20-3_다시_만들_수_있는_것')
def f():
    L = [r for r in rows('scripts/20-rebuild', 0, 40) if r[0] in ('사라지기 전', '다시 만든 뒤')]
    b, a = L; names = ('코드에 적은 자원', '손으로 만든 버킷의 사진', '손으로 뜬 DB 스냅샷', '손으로 넣은 규칙')
    f = Figure('환경이 통째로 사라진 뒤 코드로 다시 만들면', 292, '코드에 적은 자원 41개는 모두 돌아왔지만 손으로 만든 사진, 스냅샷, 규칙은 0개인 비교')
    for x, t in ((270, '사라지기 전'), (430, '다시 만든 뒤')): f.text(x, 64, t, 13, 'rest')
    for r, n in enumerate(names):
        y = 74 + r * 42; ok = a[r + 1] == b[r + 1]; f.text(24, y + 22, n, 14, 'plain', True)
        f.box(270, y, 130, 32, b[r + 1], tone='main', size=14); f.arrow(400, y + 16, 430, y + 16); f.box(430, y, 130, 32, a[r + 1], tone='good' if ok else 'bad', size=14); mark(f, 580, y + 22, ok, '돌아옴' if ok else '사라짐')
    f.note('코드가 돌려주는 것은 모양이에요. 데이터는 백업이 돌려줘요.', 244); return f

# ---- 21장 ----
@figure('if-21-1_계획과_적용_사이')
def f():
    return race('계획과 적용 사이에 끼어들 수 있어요', [
        lane('나', (0, 'plan 저장', '', 'main', 'r'), (4, 'apply', '', 'now', 'w')),
        state('상태 파일', (0, 5, '그대로면 통과, 바뀌었으면 거절', 'shared')),
        lane('다른 사람', (1, '리뷰', '', None, ''), (2, 'apply', '상태가 바뀜', 'bad', 'w'), (3, '콘솔에서 바꿈', '상태는 그대로', 'bad', ''))],
        5, '동료의 apply는 막아 줘요. 콘솔에서 바꾼 것은 못 알아채요.', '계획을 저장하고 적용하기 전에 동료가 적용하면 상태가 바뀌어 거절되고 콘솔에서 바꾸면 상태가 그대로라 통과하는 시간표', times=['10:00', '10:05', '10:10', '10:15', '10:30'], left=130)

@figure('if-21-2_예산을_넘는_계획은_거절해요')
def f():
    f = Figure('적용하기 전에 막는 DB 연결 예산 (144개)', 300, '평시 10개는 144로 딱 맞고 11개는 156으로 넘치며 종료 중이 3개로 늘면 평시 10개는 168로 넘치고 8개라야 144로 맞는 막대 비교')
    X0, k = 230, 2.1; lim = X0 + 144 * k
    for r, (n, v) in enumerate((('평시 10, 종료 중 1', 144), ('평시 11, 종료 중 1', 156), ('평시 10, 종료 중 3', 168), ('평시 8, 종료 중 3', 144))):
        y = 72 + r * 42; ok = v <= 144; f.text(24, y + 21, n, 14, 'plain', True)
        f.box(X0, y, v * k, 30, f'{v}개', tone='good' if ok else 'bad', size=14); mark(f, 610, y + 21, ok, '통과' if ok else '거절')
    f.line(lim, 60, lim, 240, 'now') if hasattr(f, 'line') else f.shapes.append(f'<path d="M{lim:g} 60V240" stroke="#F59F00" stroke-width="2.5" stroke-dasharray="6 4"/>')
    f.note('추가 1개를 더하고 풀 12를 곱해요. 노란 줄이 예산이에요.', 250); return f

@figure('if-21-3_중간에_실패하면')
def f():
    f = Figure('셋 가운데 둘째에서 실패하면 되돌리지 않아요', 244, '첫 적용에서 network는 만들어지고 database는 실패해 더럽혀지고 entry는 시작하지 않으며 다시 적용하면 database와 entry만 만드는 그림')
    for r, (n, cells) in enumerate((('첫 apply', (('network', '만듦', 'good'), ('database', '실패', 'bad'), ('entry', '시작 안 함', 'rest'))), ('고친 뒤 apply', (('network', '그대로', 'rest'), ('database', '다시 만듦', 'good'), ('entry', '만듦', 'good'))))):
        y = 66 + r * 68; f.text(24, y + 29, n, 14, 'plain', True)
        for i, (t, s, tone) in enumerate(cells):
            f.box(150 + i * 186, y, 166, 48, t, sub=s, tone=tone, size=14, dashed=s == '시작 안 함')
            if i < 2: f.arrow(316 + i * 186, y + 24, 336 + i * 186, y + 24)
    f.note('이미 만든 것은 남아요. 원인을 고치고 다시 돌리면 이어서 해요.', 196); return f

# ---- 22장 ----
@figure('if-22-1_상태는_이름과_번호의_장부')
def f():
    f = Figure('상태는 코드의 이름과 진짜 번호를 이어요', 250, '코드의 이름 aws_vpc.main이 상태 장부에서 vpc-0a1b와 이어지고 장부가 없으면 Terraform이 새로 하나 더 만드는 그림')
    f.box(24, 72, 190, 48, 'aws_vpc.main', '코드의 이름', 'main', size=14); f.box(265, 72, 190, 48, 'main = vpc-0a1b', '상태의 한 줄', 'shared', size=14); f.box(506, 72, 190, 48, 'vpc-0a1b', '진짜 VPC', 'good', size=14)
    f.arrow(214, 96, 265, 96, tone='main'); f.arrow(455, 96, 506, 96, tone='good')
    f.box(24, 144, 190, 48, 'aws_vpc.main', '코드의 이름', 'main', size=14); f.empty(265, 144, 190, 48, '장부가 없음'); f.box(506, 144, 190, 48, '하나 더 만들어요', '진짜는 이제 둘', 'bad', size=14)
    f.arrow(214, 168, 265, 168, tone='main'); f.arrow(455, 168, 506, 168, tone='bad')
    f.note('장부를 잃으면 코드가 있어도 내 것을 못 알아봐요.', 202); return f

@figure('if-22-2_상태를_나누면_실수도_나뉘어요')
def f():
    f = Figure('dev 폴더에서 실수로 모두 지웠어요', 262, '상태가 하나면 dev와 prod가 함께 지워지고 상태를 환경마다 나누면 dev만 지워지는 비교')
    for i, (t, cells, tone) in enumerate((('상태가 하나', (('dev 망', 'bad'), ('prod 망', 'bad'), ('prod DB', 'bad')), 'bad'), ('환경과 층마다 하나씩', (('dev 망', 'bad'), ('prod 망', 'good'), ('prod DB', 'good')), 'good'))):
        x = 24 + i * 344; f.panel(x, 58, 328, 136, t, tone)
        for j, (n, c) in enumerate(cells):
            if i: f.panel(x + 8 + j * 106, 92, 100, 92, '', 'shared')
            f.box(x + 14 + j * 106, 112, 88, 52, n, '지워짐' if c == 'bad' else '무사', c, size=14)
    f.note('주황 상자 하나가 상태 하나예요. 명령은 자기 상태 안만 건드려요.', 208); return f

@figure('if-22-3_이름만_바꿨는데_다_지운대요')
def f():
    return pairs('코드의 이름을 main에서 core로 바꿀 때', ('적은 것', '코드', '계획'), [
        ('이름만 바꿈', 'resource "aws_vpc" "core" {', '2개 지우고\n2개 만듦', 'bad'),
        ('옮겼다고도 적음', 'moved {\n  from = aws_vpc.main\n  to   = aws_vpc.core\n}', '바꿀 것 없음', 'good')],
        '진짜 VPC는 그대로인데 장부의 이름만 고쳐요.', '이름만 바꾸면 둘을 지우고 둘을 만드는 계획이 나오고 moved를 적으면 바꿀 것이 없는 비교')

# ---- 23장 ----
@figure('if-23-1_오래_가는_것과_자주_바뀌는_것')
def f():
    f = Figure('오래 가는 것은 Terraform, 자주 바뀌는 것은 GitOps', 340, '아래부터 네트워크와 DB, 클러스터와 권한은 Terraform이, 애드온과 앱은 Argo CD가, 개수는 HPA가 맡는 층 그림')
    L = [('Pod의 개수', '몇 분마다', 'HPA', 'now'), ('앱의 이미지와 설정', '하루 몇 번', 'Argo CD', 'good'), ('애드온', '한 달에 몇 번', 'Argo CD', 'good'), ('클러스터와 권한', '석 달에 한 번', 'Terraform', 'main'), ('네트워크와 DB', '한 해에 몇 번', 'Terraform', 'main')]
    for x, t in ((24, '자원'), (300, '바뀌는 때'), (520, '주인')): f.text(x, 64, t, 13, 'rest')
    for r, (a, b, c, tone) in enumerate(L):
        y = 74 + r * 42; f.box(24, y, 250, 34, a, tone=tone, size=14); f.text(300, y + 23, b, 14, 'plain'); f.box(520, y, 176, 34, c, tone=tone, size=14)
    f.note('한 칸의 주인은 하나예요. 아래로 갈수록 바꾸기 무서워요.', 290); return f

@figure('if-23-2_둘이_번갈아_고쳐요')
def f():
    R = rows('scripts/23-owner', 8, 11); f = Figure('GitOps는 4개, Terraform은 2개라고 믿으면', 262, '두 자동화가 번갈아 돌 때마다 replicas가 4와 2를 오가고 주인을 정한 뒤에는 4로 머무는 꺾은 그림')
    pts = [('Terraform', 2)] + [p for r in R for p in (('GitOps', int(r[1][0])), ('Terraform', int(r[2][0])))] + [('GitOps', 4), ('Terraform', 4)]
    X0, st = 70, 74; Y = lambda v: 190 - (v - 2) * 50
    f.shapes.append(f'<rect x="{X0 + 6.5 * st:g}" y="60" width="{2 * st - 16:g}" height="150" rx="8" fill="#EBFBEE"/>')
    for v in (2, 4): f.text(24, Y(v) + 5, f'{v}개', 14, 'rest', True); f.shapes.append(f'<path d="M{X0 - 8} {Y(v)}H690" stroke="#DEE2E6"/>')
    f.shapes.append('<path d="M' + ' L'.join(f'{X0 + i * st:g} {Y(v):g}' for i, (_, v) in enumerate(pts)) + '" fill="none" stroke="#868E96" stroke-width="2"/>')
    for i, (w, v) in enumerate(pts): f.shapes.append(f'<circle cx="{X0 + i * st:g}" cy="{Y(v):g}" r="8" fill="{"#1971C2" if w == "Terraform" else "#2F9E44"}"/>')
    f.text(X0 + 7.4 * st, 80, '주인을 정함', 14, 'good', True, 'middle')
    f.note('파랑은 Terraform이, 초록은 GitOps가 고친 뒤예요.', 214); return f

@figure('if-23-3_칸마다_쥔_이가_있어요')
def f():
    f = Figure('API 서버는 칸마다 누가 적었는지 기억해요', 250, 'Deployment의 replicas는 gitops가, template과 strategy는 Terraform이, status는 쿠버네티스의 컨트롤러가 쥔 표')
    for r, (c, w, t, tone) in enumerate((('spec.replicas', 'gitops', '다른 이가 apply하면 충돌', 'good'), ('spec.template', 'HashiCorp', 'Terraform이 적은 칸', 'main'), ('status', 'kube-controller-manager', '사람은 적지 않아요', 'rest'))):
        y = 66 + r * 44; f.box(24, y, 180, 36, c, tone=tone, size=14); f.arrow(204, y + 18, 244, y + 18, tone=tone); f.box(244, y, 220, 36, w, tone=tone, size=14); f.text(482, y + 23, t, 14, 'plain')
    f.note('실험에서 읽은 managedFields를 그대로 옮겼어요.', 202); return f
