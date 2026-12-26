"""16부(60~63장)와 운영 안내서의 그림. 값은 _실습/기록의 60-stages, 62-overlap, 63-demo와 models/ladder에서 옮겼어요."""
import re
from if_fig import *
cut = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]
num = lambda s: float(re.search(r'[\d.]+', s.replace(',', '')).group(0))

@figure('if-p16_이번_부에서_다룰_곳')
def f():
    f = Figure('배운 것을 하나로 이어 끝까지 보여 줘요', 214, '크기 정하기, 끝까지 잇기, 나쁜 날 겪기, 넘기기의 네 걸음')
    for i, (t, s) in enumerate((('크기', '60장'), ('길', '61장'), ('나쁜 날', '62장'), ('넘기기', '63장'))):
        x = 24 + i * 176; f.box(x, 66, 144, 58, t, sub=s, tone=('now', 'main', 'bad', 'good')[i], size=15)
        if i < 3: f.arrow(x + 144, 95, x + 176, 95, tone='rest')
    f.box(24, 146, 672, 36, '얼마나 갖출까, 어떻게 이을까, 무엇을 견딜까, 누가 지킬까', tone='rest', size=14); return f

@figure('if-60-1_한_칸_오를_때마다_사는_것')
def f():
    R = {r[0]: r for r in cut('models/ladder', 1, 6)}; m = [next((c for c in r if c.startswith('$')), '') for r in R.values()]
    f = Figure('칸마다 사는 것이 달라요', 330, '서버 하나, 관리형 DB, 서버 둘, EKS로 오르는 계단과 칸마다 사는 것과 한 달 값')
    S = (('서버 하나', '앱이 죽으면 다시 켜짐', m[0], 'rest'), ('+ 관리형 DB', '자료가 서버보다 오래 삶', m[1], 'good'), ('서버 둘 + 앞문', '서버 하나가 꺼져도 됨', m[2], 'main'), ('작은 EKS', '여러 팀, 여러 앱을 한 규칙으로', m[4], 'now'))
    for i, (t, s, v, tone) in enumerate(S):
        y = 250 - i * 62; x = 24 + i * 96; f.box(x, y, 260, 52, t, sub=s, tone=tone, size=15); f.text(x + 274, y + 31, f'한 달 {v}', 15, tone, True)
    return f

@figure('if-60-2_어느_사고를_견디나')
def f():
    tone = lambda t: 'good' if t == '없음' else 'bad' if '안 돌아' in t else 'now' if '%' in t else 'good' if num(t) < 1 else 'now'
    rows = [(r[0].split(' (')[0], [(c, tone(c)) for c in r[1:4]]) for r in cut('scripts/60-stages', 1, 4)]
    return matrix('크게 다른 것은 "컴퓨터가 꺼짐"이에요', '못 쓴 시간', ['서버에서 바로', 'Compose + 앞문', '쿠버네티스'], rows, '서버 하나는 사람이 켤 때까지 안 돌아와요.', '세 구성에서 앱이 죽고 버전을 바꾸고 컴퓨터가 꺼졌을 때 못 쓴 시간', first=140)

@figure('if-60-3_처음부터와_나중에')
def f():
    f = Figure('나중에 넣기 어려운 것은 처음부터', 318, '처음부터 갖출 것과 신호가 오면 넣을 것을 나눈 두 칸')
    for x, t, tone, L in ((24, '처음부터', 'good', ('백업과 되살리는 연습', '이미지로 묶기', '설정과 비밀을 밖에', '로그에 번호 하나', '앞 버전으로 되돌리기')), (372, '신호가 오면', 'now', ('쿠버네티스와 GitOps', '저절로 늘리기', '일부에게 먼저 보내기', '분산 추적', '다른 지역의 복제'))):
        f.panel(x, 60, 324, 200, t, tone)
        for i, l in enumerate(L): f.text(x + 22, 104 + i * 32, '· ' + l, 15)
    f.note('왼쪽은 하루이틀 일이고, 없이 큰 뒤에 넣으면 몇 달이에요.', 272); return f

@figure('if-61-1_걸음마다_남는_번호')
def f():
    f = Figure('걸음마다 앞의 번호를 적어 둬요', 300, '소스 커밋, 이미지 digest, 설정 커밋, Pod, 대여 번호로 이어지고 거꾸로도 갈 수 있는 길')
    S = (('소스', '커밋 번호', 'main'), ('이미지', 'digest + 소스 이름표', 'now'), ('설정 저장소', 'digest를 적은 커밋', 'main'), ('Pod', '받아 온 digest', 'now'), ('이용자의 답', 'x-release, 대여 번호', 'good'))
    P = ((24, 66), (260, 66), (496, 66), (496, 166), (260, 166))
    for i, ((t, s, tone), (x, y)) in enumerate(zip(S, P)):
        f.box(x, y, 200, 58, t, sub=s, tone=tone, size=15)
        if i < 2: f.arrow(x + 200, y + 29, x + 236, y + 29)
    f.arrow(596, 124, 596, 166); f.arrow(496, 195, 460, 195); f.arrow(260, 195, 124, 126, '거꾸로', tone='good', dashed=True)
    f.note('번호가 하나라도 끊기면 거기서 멈춰요.', 248); return f

@figure('if-61-2_다섯_번_물으면_소스예요')
def f():
    return steps('대여 번호에서 소스 한 줄까지', ('묻는 말', '물을 곳', '얻는 것'), [
        ('누가 답했나', '모아 둔 로그에서 대여 번호로', 'Pod의 이름', 'main'), ('무엇이 도나', 'Pod가 받아 온 이미지', 'digest', 'main'), ('누가 올렸나', '설정 저장소에서 digest로', '설정 커밋', 'main'),
        ('어느 소스인가', '이미지에 붙인 이름표', '소스 커밋', 'now'), ('무엇을 바꿨나', '소스 저장소', '바뀐 한 줄', 'good')], '', '대여 번호에서 Pod, digest, 설정 커밋, 소스 커밋, 바뀐 줄까지 가는 다섯 질문', widths=(150, 290, 154))

@figure('if-61-3_점검마다_잡는_것이_달라요')
def f():
    return matrix('어디서 묻느냐에 따라 보이는 것이 달라요', '올린 것', ['후보에게 직접', '이용자의 길로'], [('지도를 끈 r2', [G('잡음'), N('여기까지 안 옴')]), ('대여가 7초인 r2', [G('잡음'), N('여기까지 안 옴')]), ('Service 이름표 오타', [X('못 봄'), G('잡음, 그동안 실패')])],
        '셋째는 후보가 멀쩡해요. 틀린 것은 그 앞의 길이에요.', '잘못된 배포 셋을 후보 점검과 바꾼 뒤 점검이 잡는지 적은 표', first=210)

@figure('if-62-1_나쁜_날_셋과_막는_것')
def f():
    return steps('막는 것은 미리 넣어 둔 셋이에요', ('나쁜 날', '막는 것', '결과'), [
        ('답을 잃음', '같은 열쇠면 같은 대여를 돌려줘요', '대여 하나', 'good'), ('AI가 몰림', '자리는 넷. 넘치면 "나중에"', '대여는 그대로', 'good'), ('DB가 옛날로', '자물쇠의 기록과 맞대고 잠가요', '틀린 것만 멈춤', 'now')],
        '셋 다 없던 것을 그날 만들 수는 없어요.', '응답 유실, AI 폭주, 옛 DB의 세 나쁜 날과 막는 것과 결과', widths=(130, 340, 154))

@figure('if-62-2_다른_Pod가_같은_답을_줘요')
def f():
    f = Figure('기억은 Pod가 아니라 DB에 있어요', 302, '첫 요청은 Pod 하나가 저장하고 죽어 503이 되고 같은 열쇠의 둘째 요청은 다른 Pod가 DB에서 같은 대여를 찾아 답하는 그림')
    f.box(24, 122, 120, 60, '이용자', '열쇠 K1', 'main', size=15); f.box(286, 66, 170, 60, 'Pod 하나', '저장하고 죽음', 'bad', size=15); f.box(286, 180, 170, 60, '다른 Pod', '열쇠를 찾아봄', 'good', size=15)
    cylinder(f, 566, 112, 130, 82, 'DB', '대여 하나')
    f.arrow(144, 140, 286, 98, '첫 요청: 503', tone='bad'); f.arrow(144, 166, 286, 208, '다시: 202', tone='good'); f.arrow(456, 98, 566, 134, '저장', tone='rest'); f.arrow(566, 176, 456, 208, '같은 번호', tone='good')
    f.note('열쇠와 대여를 한 트랜잭션에 적어서예요.', 254); return f

@figure('if-62-3_겹칠_때_Pod와_연결')
def f():
    R = [r for r in cut('scripts/62-overlap', 1, 60) if len(r) == 6 and r[0].endswith(('초', '전'))]; t = [0 if '전' in r[0] else num(r[0]) for r in R]
    step = lambda ys: [p for i, y in enumerate(ys) for p in ([(t[i], y)] if i == 0 else [(t[i], ys[i - 1]), (t[i], y)])]
    total = step([sum(int(x) for x in r[1:4]) for r in R]); ready = step([int(r[1]) for r in R]); most = max(y for _, y in total)
    return plot('배포까지 겹치면 최대보다 많아져요', [('켜진 Pod 모두', total, 'now'), ('준비된 Pod', ready, 'good')], 'HPA가 늘리는 동안 새 버전을 올렸을 때 준비된 Pod와 모든 Pod의 수가 바뀌는 선', yticks=[0, 2, 4, 5, most], xticks=[0, 50, 100, 150] if t[-1] > 150 else [0, 30, 60, 90, 120], xlabel='손님이 몰린 뒤(초)', ylabel='Pod 수', ymax=most + 1,
                note='연결의 예산은 가장 많을 때의 Pod로 셈해요.')

@figure('if-62-4_되살린_DB와_자물쇠의_기록')
def f():
    return matrix('DB 혼자서는 멀쩡해 보여요', '자전거', ['되살린 DB', '자물쇠의 기록', '진짜 세상'], [('A의 L401', [N('타는 중'), N('한 번 열림'), ('이미 돌려줌', 'now')]), ('A의 L402', [X('비어 있음'), G('한 번 열림'), ('V402가 타는 중', 'now')])],
        'L402를 그대로 열면 남이 타는 자전거를 빌려줘요.', '되살린 DB와 자물쇠의 기록과 실제 상태를 자전거 둘에 대해 견준 표', first=120)

@figure('if-63-1_십_분_시연의_여덟_걸음')
def f():
    R = [r for r in cut('scripts/63-demo', 1, 10)]; at = [r[0] for r in R]
    f = Figure('절반은 일부러 고장 내요', 300, '정상, 거꾸로, 나쁜 설정, 응답 유실, 세 번 온 반납, AI 폭주, 노드 비우기, 장부의 여덟 걸음과 시작한 때')
    S = (('정상', 'good'), ('거꾸로 찾기', 'main'), ('나쁜 설정', 'bad'), ('저장 뒤 죽음', 'bad'), ('세 번 온 반납', 'bad'), ('AI 폭주', 'bad'), ('노드 비우기', 'now'), ('장부', 'good'))
    for i, (t, tone) in enumerate(S):
        x = 24 + (i % 4) * 176; y = 66 + (i // 4) * 88; f.box(x, y, 144, 58, t, sub=at[i], tone=tone, size=15)
        if i % 4 < 3: f.arrow(x + 144, y + 29, x + 176, y + 29, tone='rest')
    f.arrow(624, 124, 96, 154, tone='rest'); f.note(f'작은 글은 시작한 때예요. {at[-1]}에 끝났어요.', 246); return f

@figure('if-63-2_주인은_칸마다_하나예요')
def f():
    f = Figure('아래로 갈수록 자주 바뀌어요', 318, '네트워크와 클러스터는 Terraform, 애드온은 플랫폼 팀, 배포 설정은 Argo CD, 앱의 수는 HPA가 주인인 네 층')
    for i, (t, s, who, tone) in enumerate((('네트워크, 클러스터, 권한', '몇 달에 한 번', 'Terraform', 'rest'), ('애드온과 컨트롤러', '한 달에 한 번', '플랫폼 팀', 'rest'), ('앱의 배포 설정', '하루에 몇 번', 'Git과 Argo CD', 'main'), ('앱의 개수', '1분에 한 번', 'HPA', 'now'))):
        y = 62 + i * 50; f.box(24, y, 300, 42, t, tone=tone, size=15); f.text(350, y + 26, s, 14, 'rest'); f.box(496, y, 200, 42, who, tone='good', size=15)
    f.note('한 칸을 둘이 쓰면 서로 되돌려요.', 270); return f

@figure('if-63-3_AWS에_올리면')
def f():
    f = Figure('내 컴퓨터의 것과 짝이 맞아요', 356, 'ALB에서 EKS의 대여용 노드와 AI용 노드로 나뉘고 RDS, ECR, Secrets Manager를 쓰는 AWS 구성')
    f.panel(180, 62, 330, 226, 'VPC의 안쪽 서브넷, 영역 둘', 'rest')
    f.box(24, 122, 120, 60, 'ALB', '인증서, 방화벽', 'main', size=15); f.box(200, 104, 140, 60, '대여와 일꾼', '노드 그룹 하나', 'good', size=14); f.box(200, 206, 140, 60, 'AI 검사', '따로 둔 노드', 'now', size=14)
    cylinder(f, 384, 100, 110, 70, 'RDS', '대기 하나'); f.arrow(144, 146, 200, 136); f.arrow(340, 134, 384, 134); f.arrow(270, 164, 270, 206, tone='now')
    for i, (t, s) in enumerate((('ECR', '이미지'), ('Secrets Manager', '비밀번호'), ('S3', '사진, 로그'))): f.box(540, 74 + i * 72, 156, 56, t, sub=s, tone='rest', size=14)
    f.note('Gateway 자리에 ALB, 창고 자리에 ECR, 비밀 자리에 Secrets Manager예요.', 302); return f

@figure('if-r1_새벽의_첫_십오_분')
def f():
    f = Figure('까닭을 몰라도 여기까지는 할 수 있어요', 250, '영향, 증거, 최근 변경, 되돌리기, 알리기의 첫 십오 분')
    for i, (t, s, m, tone) in enumerate((('영향', '누가 못 하나', '1분', 'bad'), ('증거', '옮겨 두기', '3분', 'now'), ('최근 변경', '무엇이 바뀌었나', '5분', 'main'), ('되돌리기', '의심되면 먼저', '10분', 'good'), ('알리기', '다음 소식 시각', '15분', 'main'))):
        x = 24 + i * 138; f.box(x, 84, 120, 60, t, sub=s, tone=tone, size=15); f.text(x + 60, 74, m, 14, 'rest', False, 'middle')
        if i < 4: f.arrow(x + 120, 114, x + 138, 114, tone='rest')
    f.note('15분 안에 안 나으면 다음 사람을 깨워요.', 186); return f

# 부록의 그림: 통합 프로젝트, 설계 문서, 결정문, 계산표
@figure('if-c1_JAR는_하나_역할은_다섯')
def f():
    f = Figure('파일은 하나고 이름표만 달라요', 330, 'JAR 하나가 APP_ROLE 값에 따라 표 만들기, API, 일꾼, 가짜 자물쇠, 가짜 AI로 켜지는 그림')
    f.box(24, 140, 160, 70, 'moduta.jar', '이미지도 하나', 'main', size=16)
    for i, (t, s, tone) in enumerate((('migrate', '표를 만들고 끝남', 'rest'), ('api', '지도, 대여, 반납을 받음', 'good'), ('worker', '자물쇠와 포인트를 처리', 'good'), ('device', '실습에만: 자물쇠 흉내', 'now'), ('ai', '실습에만: 사진 검사 흉내', 'now'))):
        y = 62 + i * 50; f.box(330, y, 120, 40, t, tone=tone, size=15); f.text(466, y + 25, s, 14, 'rest'); f.arrow(184, 175, 330, y + 20, tone='rest')
    f.text(250, 78, 'APP_ROLE', 14, 'main', True, 'middle'); return f

@figure('if-c2_단계마다_무엇이_바뀌나')
def f():
    return matrix('이용자의 한 줄은 다섯 단계 내내 같아요', '단계', ['켜는 것', '바꾸는 것', '시험'], [
        ('1. 프로세스', [('java -jar', 'rest'), ('손과 Nginx', 'rest'), G('26개')]), ('2. Compose', [('이미지', 'main'), ('스크립트', 'rest'), G('27개')]),
        ('3. 쿠버네티스', [('Pod', 'main'), ('Git 커밋', 'main'), G('27개')]), ('4. 길 잇기', [('CI가 만든 것', 'main'), ('병합', 'main'), G('막기까지')]), ('5. AWS', [('계획만', 'now'), ('계획만', 'now'), ('심사까지', 'now')])],
        '한 단계가 통과해야 다음 단계로 가요.', '통합 프로젝트의 다섯 단계에서 켜는 법, 바꾸는 법, 시험이 어떻게 달라지는지 적은 표', first=130)

@figure('if-d1_요청의_길')
def f():
    f = Figure('이용자는 DB까지만 기다려요', 330, '브라우저에서 DNS, 앞문, Service, API Pod, DB로 가고 자물쇠에는 일꾼이 나중에 가는 요청의 길')
    for i, (t, s, tone) in enumerate((('브라우저', 'HTTPS', 'main'), ('앞문', 'TLS가 여기서 끝남', 'now'), ('API Pod', '둘에서 다섯', 'good'))):
        x = 24 + i * 176; f.box(x, 76, 144, 60, t, sub=s, tone=tone, size=15); f.arrow(x + 144, 106, x + 176, 106, tone='rest')
    cylinder(f, 552, 70, 130, 76, 'DB', '대여와 명령'); f.box(376, 206, 144, 60, '일꾼', '적힌 명령을 읽음', 'good', size=15); f.box(200, 206, 144, 60, '자물쇠 회사', '바깥', 'bad', size=15)
    f.arrow(617, 148, 520, 236, tone='rest'); f.text(590, 214, '나중에', 14, 'rest'); f.arrow(376, 236, 344, 236); f.note('자물쇠는 그 뒤에 일꾼이 열어요. 늦어도 화면은 안 멈춰요.', 282); return f

@figure('if-d2_배포의_길')
def f():
    f = Figure('사람은 병합까지만 해요', 326, '커밋, 시험, 이미지, 설정 커밋, 배포 전 점검, 조금씩 바꾸기, 바꾼 뒤 점검으로 이어지는 배포의 길')
    S = (('병합', '사람', 'main'), ('시험, 이미지', 'Actions', 'rest'), ('설정에 digest', '봇의 커밋', 'main'), ('표 바꾸기', '먼저 도는 Job', 'rest'), ('후보 점검', '손님은 아직 옛것', 'now'), ('조금씩 바꿈', 'Deployment', 'good'), ('이용자의 길로 점검', '틀리면 되돌림', 'now'))
    P = ((24, 66), (200, 66), (376, 66), (552, 66), (552, 178), (376, 178), (176, 178))
    for (t, s, tone), (x, y) in zip(S, P): f.box(x, y, 168 if t.startswith('이용자') else 144, 60, t, sub=s, tone=tone, size=14)
    for a, b in ((168, 200), (344, 376), (520, 552)): f.arrow(a, 96, b, 96, tone='rest')
    f.arrow(624, 126, 624, 178, tone='rest'); f.arrow(552, 208, 520, 208, tone='rest'); f.arrow(376, 208, 344, 208, tone='rest'); f.note('운영 클러스터의 열쇠는 Argo CD만 가져요.', 268); return f

@figure('if-d3_권한의_길')
def f():
    return steps('저마다 제 일만큼만 할 수 있어요', ('누가', '무엇을 보여 주고', '무엇을 할 수 있나'), [
        ('GitHub Actions', '이 저장소, 이 가지라는 표', '이미지 올리기만', 'main'), ('Argo CD', '읽기 전용 배포 키', '이름공간 moduta만', 'main'), ('API Pod', 'ServiceAccount의 표', '사진 버킷에 쓰기', 'good'), ('일꾼 Pod', 'ServiceAccount의 표', '자물쇠 회사의 비밀 읽기', 'good'), ('당번', '회사 로그인, 한 시간', '보기와 되돌리기', 'now')],
        '표는 한 시간쯤이면 죽어요. 오래 사는 것은 배포 키뿐이고, 읽기만 돼요.', 'GitHub Actions, Argo CD, API Pod, 일꾼 Pod, 당번이 무엇을 보여 주고 무엇을 할 수 있는지', widths=(150, 250, 220))

@figure('if-d4_데이터의_길')
def f():
    f = Figure('돌아갈 수 없는 일 앞에는 기록이 있어요', 318, '대여와 명령을 한 번에 적고 일꾼이 자물쇠를 열고 반납 사건으로 포인트를 주는 데이터의 길')
    for x, t, s, tone in ((24, '대여 + 명령', '한 트랜잭션', 'good'), (270, '자물쇠 열기', '명령 번호로 한 번', 'bad'), (516, '확인됨', '모르면 물어봄', 'now')): f.box(x, 66, 180, 60, t, sub=s, tone=tone, size=15)
    for x, t, s, tone in ((24, '반납 사건', '번호로 거르기', 'main'), (270, '지급 원장', '대여마다 한 줄', 'good'), (516, '잔액', '원장과 같은 트랜잭션', 'good')): f.box(x, 170, 180, 60, t, sub=s, tone=tone, size=15)
    for y in (96, 200): f.arrow(204, y, 270, y, tone='rest'); f.arrow(450, y, 516, y, tone='rest')
    f.note('문이 열리는 것만 못 물러요. 나머지는 다시 해도 같아요.', 256); return f

@figure('if-d5_네트워크와_노드')
def f():
    f = Figure('바깥에서 닿는 것은 앞문 하나예요', 340, '두 가용 영역에 공용 서브넷의 ALB와 NAT, 안쪽 서브넷의 노드, 더 안쪽의 DB가 놓인 배치')
    for i, z in enumerate(('영역 a', '영역 c')):
        x = 24 + i * 340; f.panel(x, 58, 330, 226, z, 'rest')
        f.box(x + 18, 90, 294, 46, 'ALB의 한쪽, NAT', tone='main', size=15); f.box(x + 18, 154, 294, 46, '노드: 대여용' + (', AI용' if i else ''), tone='good', size=15); f.box(x + 18, 218, 294, 46, 'RDS ' + ('주' if i == 0 else '대기'), tone='now', size=15)
    f.note('노드와 DB에는 바깥 주소가 없어요. 나가는 길(NAT)도 영역마다 따로예요.', 292); return f

@figure('if-a1_결정_하나의_일곱_칸')
def f():
    f = Figure('다시 볼 조건이 있어야 결정문이에요', 262, '배경, 고른 것, 버린 것, 대가, 확인한 증거, 되돌리는 법, 다시 볼 조건의 일곱 칸')
    for i, (t, s, tone) in enumerate((('배경', '왜 정하나', 'rest'), ('고른 것', '한 문장', 'good'), ('버린 것', '왜 버렸나', 'bad'), ('대가', '무엇을 잃나', 'bad'), ('증거', '재 본 값', 'main'), ('되돌리기', '드는 시간', 'now'), ('다시 볼 때', '숫자 하나', 'good'))):
        x = 24 + (i % 4) * 172; y = 62 + (i // 4) * 76; f.box(x, y, 156, 60, t, sub=s, tone=tone, size=15)
    f.note('"나중에 검토"는 조건이 아니에요.', 212); return f

@figure('if-s1_하나를_바꾸면_이어져요')
def f():
    f = Figure('손님 수가 다섯 칸을 바꿔요', 250, '1초의 요청에서 CPU, Pod, 연결, 노드, 돈으로 이어지는 계산의 순서')
    for i, (t, s, tone) in enumerate((('요청', '1초에 몇 번', 'main'), ('CPU', '한 번에 몇 ms', 'rest'), ('Pod', '요청량의 65%로', 'good'), ('연결', 'Pod × 풀', 'bad'), ('노드와 돈', '남는 자리까지', 'now'))):
        x = 24 + i * 138; f.box(x, 72, 120, 60, t, sub=s, tone=tone, size=15)
        if i < 4: f.arrow(x + 120, 102, x + 138, 102, tone='rest')
    f.text(24, 172, '연결에서 막히면 Pod를 늘려도 소용이 없어요.', 15, 'bad'); f.note('빨간 칸이 이 서비스에서 가장 먼저 막혀요.', 190); return f

@figure('if-s2_어디가_먼저_막히나')
def f():
    return hbars('여유가 가장 적은 곳이 다음 일이에요', [('Pod 하나의 메모리', 39, 'good', '200MB / 512MB'), ('API Pod의 수', 50, 'now', '5개 / 10개'), ('DB 연결, 배포와 겹칠 때', 58, 'bad', '84개 / 144개')], '가장 바쁠 때 메모리와 Pod의 수와 DB 연결이 한도의 몇 퍼센트를 쓰는지 견준 막대', '한도를 가득으로 놓고 그렸어요. 연결이 가장 먼저 차요.', scale=100, left=210)
