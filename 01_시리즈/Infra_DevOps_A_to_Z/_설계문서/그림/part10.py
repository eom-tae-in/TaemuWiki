"""10부(36~39장)의 그림. 값은 _실습/기록의 37-*, 39-*와 models/paths, models/trust에서 옮겼어요."""
import re
from if_fig import *
rows = lambda n, a, b: [re.split(r'\s{2,}', r.strip()) for r in log(n).splitlines()[a:b]]

@figure('if-p10_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 커밋이 이미지가 되기까지예요', 214, 'PR을 검사하고 같은 이미지를 만들어 신분증으로 창고에 올리는 길과 그 아래를 받치는 경계를 보여 주는 그림')
    for i, (t, s) in enumerate((('PR의 검사', '36장'), ('같은 산출물', '37장'), ('짧은 권한으로 올리기', '38장'))):
        x = 24 + i * 236; f.box(x, 66, 200, 58, t, sub=s, tone='main', size=15)
        if i < 2: f.arrow(x + 200, 95, x + 236, 95, tone='main')
    f.box(24, 138, 672, 40, '남의 코드와 우리 권한 사이의 벽 (39장)', tone='shared', size=14); return f

# ---- 36장 ----
@figure('if-36-1_사건에서_단계까지')
def f():
    f = Figure('PR 하나가 새 컴퓨터를 켜고 차례로 물어요', 262, 'PR 이벤트가 새 러너를 켜고 시험, 이미지 만들기, 켜서 물어보기를 차례로 하며 앞이 깨지면 뒤는 돌지 않는 그림')
    f.box(24, 100, 104, 56, 'PR', '이벤트', 'rest', size=15); f.arrow(128, 128, 176, 128, tone='main')
    f.box(176, 62, 520, 132, tone='rest'); f.text(192, 84, 'job: verify (새로 켠 컴퓨터)', 13, 'rest')
    for i, (t, s) in enumerate((('시험', '코드가 맞나'), ('이미지', '만들어지나'), ('켜서 묻기', '지도가 답하나'))):
        x = 192 + i * 168; f.box(x, 100, 136, 58, t, s, 'good', size=15)
        if i < 2: f.arrow(x + 136, 128, x + 168, 128, tone='good')
    f.note('시험이 깨지면 그 오른쪽은 시작도 안 해요. 끝나면 컴퓨터도 사라져요.', 210); return f

@figure('if-36-2_건너뛴_검사는_세_가지로_읽혀요')
def f():
    return steps('"안 돌았다"가 저마다 다르게 읽혀요', ('왜 안 돌았나', 'GitHub가 보는 것', '병합 단추'), [
        ('경로 필터', '워크플로가 안 켜져 답이 없음', '계속 기다림', 'now'), ('job의 if가 거짓', '건너뜀은 성공으로 셈', '그냥 켜짐', 'bad'),
        ('앞 job이 깨짐', '뒤의 job은 건너뜀', '켜질 수 있음', 'bad'), ('gate: always()', '앞의 결과를 모아 늘 답함', '맞게 막음', 'good')],
        '필수 검사로 지정할 것은 마지막 줄 하나예요.', '경로 필터는 계속 기다리고 조건으로 건너뛰면 성공이 되며 always로 도는 gate만 늘 맞게 막는 표', widths=(160, 300, 150))

@figure('if-36-3_동시에_몰린_셋')
def f():
    f = Figure('1분마다 커밋 셋, 하나에 5분', 330, '앞을 끊으면 마지막만 7분에 끝나고 그냥 두면 가운데가 시작도 못 하고 취소되며 모두 줄 세우면 15분이 걸리는 시간 그림')
    X = lambda t: 200 + t * 32
    plans = (('앞을 끊기', ((0, 1, 'A', 'bad'), (1, 2, 'B', 'bad'), (2, 7, 'C', 'good'))), ('적지 않음', ((0, 5, 'A', 'good'), (5, 10, 'C', 'good'))), ('queue: max', ((0, 5, 'A', 'good'), (5, 10, 'B', 'good'), (10, 15, 'C', 'good'))))
    for i, (n, bars) in enumerate(plans):
        y = 66 + i * 58; f.text(24, y + 25, n, 14, 'plain', True)
        for a, b, t, tone in bars: f.box(X(a), y, (b - a) * 32 - 2, 38, t, tone=tone, size=14)
    f.text(X(10) + 12, 66 + 58 + 25, 'B는 시작도 못 했어요', 13, 'bad')
    f.line(X(0), 236, X(15), 236, 'rest', width=1.5)
    for t in (0, 5, 10, 15): f.text(X(t), 256, f'{t}분', 13, 'rest', anchor='middle')
    f.note('PR은 맨 위처럼, 배포는 끊지 않고 줄을 세워요.', 276); return f

# ---- 37장 ----
@figure('if-37-1_커밋에서_Pod까지')
def f():
    f = Figure('저마다 다른 지문이 앞의 것을 가리켜요', 250, '커밋에서 JAR, 이미지 인덱스, 배포 파일, 도는 Pod까지 이어지고 이미지의 라벨로 다시 커밋을 찾는 그림')
    for i, (t, s) in enumerate((('커밋', 'git 번호'), ('JAR', 'SHA-256'), ('이미지', '인덱스 digest'), ('배포 파일', '@sha256:…'), ('Pod', 'imageID'))):
        x = 24 + i * 138; f.box(x, 66, 116, 58, t, s, 'main' if i < 3 else 'good', size=15)
        if i < 4: f.arrow(x + 116, 95, x + 138, 95, tone='main')
    f.line(634, 124, 634, 148, 'now', width=1.5); f.line(634, 148, 82, 148, 'now', width=1.5); f.arrow(82, 148, 82, 124, tone='now')
    f.text(358, 170, '이미지의 라벨에 적힌 커밋으로 거꾸로 찾아요', 13, 'now', anchor='middle')
    f.note('이미지부터는 같은 digest가 그대로 흘러가요.', 196); return f

@figure('if-37-2_같은_태그_다른_앱')
def f():
    f = Figure('태그는 옮겨졌고, 첫 노드는 안 물어봤어요', 268, '창고에서 stable 태그가 새 이미지로 옮겨졌는데 첫 노드는 전에 받은 옛 이미지를 쓰고 둘째 노드만 새 이미지를 받아 같은 배포 파일로 다른 앱이 도는 그림')
    f.box(24, 100, 170, 70, 'stable', '창고의 태그', 'shared', size=15)
    f.box(280, 66, 150, 50, '옛 이미지', tone='rest', size=14); f.box(280, 154, 150, 50, '새 이미지', tone='good', size=14)
    f.arrow(194, 122, 280, 92, '전에', tone='rest'); f.arrow(194, 148, 280, 178, '지금', tone='good')
    f.box(520, 66, 176, 50, '노드 1의 Pod', tone='bad', size=14); f.box(520, 154, 176, 50, '노드 2의 Pod', tone='good', size=14)
    f.arrow(430, 91, 520, 91, '가진 것', tone='rest'); f.arrow(430, 179, 520, 179, '새로 받음', tone='good')
    f.note('배포 파일의 글자는 둘 다 ride-api:stable이에요.', 218); return f

@figure('if-37-3_검사한_것과_배포할_것')
def f():
    f = Figure('이미지는 같고 설정만 달라요', 264, '앱의 CI는 기본 설정으로 통과했지만 배포할 설정은 지도를 꺼서 같은 이미지가 503을 내는 그림')
    for y, a, b, tone in ((66, '기본 설정', '지도 200', 'good'), (142, 'MAP_ENABLED=false', '지도 503', 'bad')):
        f.box(24, y, 150, 54, '같은 이미지', tone='main', size=14); f.text(190, y + 33, '+', 18, 'plain', True); f.box(212, y, 190, 54, a, tone='rest', size=14)
        f.arrow(402, y + 27, 440, y + 27); f.box(440, y, 116, 54, '준비 200', tone='good', size=14); f.box(570, y, 126, 54, b, tone=tone, size=14)
    f.note('위는 앱의 CI가 본 것, 아래는 이용자가 받을 것이에요.', 212); return f

# ---- 38장 ----
@figure('if-38-1_신분증을_권한으로')
def f():
    return flow('저장한 키 없이 그때그때 빌려요', [('job', '신분증을 청해요', 'rest'), ('GitHub', '서명해 줘요', 'main'), ('AWS STS', '조건을 견줘요', 'now'), ('ECR', '15분 동안 올려요', 'good')],
        'job이 GitHub에서 서명한 신분증을 받아 AWS STS에 보여 주고 조건이 맞으면 15분짜리 권한으로 ECR에 올리는 그림', note='노란 곳의 조건이 헐거우면 남의 신분증도 통과해요.')

@figure('if-38-2_조건마다_빌리는_사람')
def f():
    R = rows('models/trust', 2, 7); t = lambda c: G('빌려요') if c == '빌려줌' else N('못 빌려요')
    out = []
    for r in R:
        stranger = r[0].startswith('남의'); weak = r[0] in ('기능 브랜치', 'PR')
        out.append((r[0].replace(', 환경 production', ' + 환경').replace('에 올림', ''), tuple(X('빌려요') if c == '빌려줌' and (stranger or weak) else t(c) for c in r[1:])))
    return matrix('조건이 좁을수록 빌리는 사람이 줄어요', '누가', ('aud만', '저장소까지', 'main만', '환경까지'), out,
        '빨강은 운영 창고에 올리면 안 되는 이가 빌린 칸이에요.', 'aud만 적으면 남의 저장소까지 빌리고 저장소까지 적어도 PR이 빌리며 환경까지 적으면 그 환경의 job만 빌리는 표', first=180)

@figure('if-38-3_역할_넷은_저마다_다른_일을')
def f():
    f = Figure('이미지와 설정이 만나는 곳은 클러스터뿐이에요', 288, '릴리스 CI는 이미지 창고에 올리고 승격 job은 설정 저장소에 적으며 노드는 이미지를 받고 Argo CD는 설정을 읽어 맞추는 네 역할의 그림')
    f.box(24, 70, 150, 54, '릴리스 CI', tone='main', size=14); f.box(24, 172, 150, 54, '승격하는 job', tone='main', size=14)
    f.box(276, 70, 160, 54, '이미지 창고', tone='shared', size=14); f.box(276, 172, 160, 54, '설정 저장소', tone='shared', size=14)
    f.box(546, 70, 150, 54, '노드', tone='good', size=14); f.box(546, 172, 150, 54, 'Argo CD', tone='good', size=14)
    f.arrow(174, 97, 276, 97, '올려요', tone='main'); f.arrow(174, 199, 276, 199, '적어요', tone='main')
    f.arrow(546, 97, 436, 97, '받아요', tone='good'); f.arrow(546, 199, 436, 199, '읽어요', tone='good')
    f.note('CI에서 클러스터로 바로 가는 화살표가 없어요. 일부러 없앤 거예요.', 240); return f

# ---- 39장 ----
@figure('if-39-1_두_세계_사이의_벽')
def f():
    f = Figure('병합이 두 세계를 갈라요', 286, '왼쪽은 권한과 비밀이 없는 PR의 세계이고 오른쪽은 신분증과 올리기 권한이 있는 main의 세계이며 사람의 병합만 둘을 잇는 그림')
    f.box(24, 66, 270, 152, tone='bad'); f.text(40, 90, '모르는 사람의 것', 14, 'bad', True)
    for i, t in enumerate(('PR의 코드, 제목, 브랜치 이름', '읽기만 하는 토큰', '비밀 값 없음')): f.text(40, 122 + i * 30, t, 14)
    f.box(426, 66, 270, 152, tone='good'); f.text(442, 90, '우리가 확인한 것', 14, 'good', True)
    for i, t in enumerate(('main의 커밋', '15분짜리 신분증', '창고와 설정 저장소')): f.text(442, 122 + i * 30, t, 14)
    f.box(326, 118, 68, 48, '병합', tone='now', size=14); f.arrow(294, 142, 326, 142, tone='now'); f.arrow(394, 142, 426, 142, tone='now')
    f.note('왼쪽의 글자나 파일이 병합 없이 오른쪽으로 넘어가면 사고예요.', 236); return f

@figure('if-39-2_늦게_온_옛것을_막아요')
def f():
    f = Figure('커밋 1이 커밋 2보다 늦게 끝나요', 268, '커밋 1의 검사가 길어 커밋 2가 먼저 배포되고 나중에 끝난 커밋 1은 조상 확인에 걸려 멈추는 시간 그림')
    f.text(24, 92, '커밋 1', 14, 'plain', True); f.box(100, 70, 400, 38, 'CI가 오래 걸려요', tone='rest', size=14)
    f.text(24, 152, '커밋 2', 14, 'plain', True); f.box(160, 130, 160, 38, 'CI', tone='rest', size=14); f.box(330, 130, 120, 38, '운영에 적음', tone='good', size=14)
    f.arrow(500, 89, 540, 89, tone='bad'); f.box(540, 66, 156, 46, '"운영이 더 새것"', tone='bad', size=14); f.text(618, 134, '적지 않고 멈춰요', 13, 'bad', anchor='middle')
    f.note('확인이 없으면 이 자리에서 운영이 커밋 1로 돌아가요.', 200); return f
