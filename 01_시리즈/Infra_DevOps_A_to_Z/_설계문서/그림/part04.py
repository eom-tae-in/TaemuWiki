"""4부(12~15장)의 그림. 값은 _실습/기록의 scripts/{12-*,13-*,14-*,15-*}에서 옮겼어요."""
import re
from if_fig import *

@figure('if-p4_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 JAR를 상자에 담아 여럿을 함께 켜요', 196, 'JAR를 이미지로 만들고 컨테이너로 켜고 네트워크와 볼륨으로 잇고 Compose로 한꺼번에 켜는 길')
    for i, (t, s, tone) in enumerate((('JAR', '3부', 'rest'), ('이미지', '12·13장', 'main'), ('컨테이너', '12장', 'main'), ('이름과 저장', '14장', 'main'), ('함께 켜기', '15장', 'main'))):
        x = 24 + i * 138; f.box(x, 66, 112, 62, t, sub=s, tone=tone, size=14)
        if i < 4: f.arrow(x + 112, 97, x + 138, 97, tone='main')
    f.text(24, 168, '여기서 만든 이미지를 9부까지 그대로 써요.', 15, 'plain', True); return f

# ---- 12장 ----
@figure('if-12-1_이미지와_컨테이너')
def f():
    f = Figure('이미지 하나에 컨테이너 둘', 300, '읽기만 하는 이미지 층 셋을 두 컨테이너가 함께 쓰고 저마다 얇은 쓰기 층과 프로세스를 따로 갖는 그림')
    for i, (t, s) in enumerate((('JAR', '24.5MB'), ('자바 (JRE)', '166MB'), ('우분투 파일들', '바탕'))): f.box(150, 176 + i * 34, 420, 30, '', tone='rest'); f.text(166, 196 + i * 34, t, 14, 'plain', True); f.text(300, 196 + i * 34, s, 13, 'rest')
    f.text(24, 214, '이미지', 14, 'plain', True); f.text(24, 234, '읽기만 해요', 13, 'rest')
    for x, t, s, tone in ((150, 'a', '/tmp/note: 메모', 'main'), (370, 'b', '/tmp/note: 없음', 'shared')):
        f.box(x, 64, 200, 48, f'프로세스 {t}', 'PID 1 = java', tone, size=14); f.box(x, 120, 200, 48, '쓰기 층', s, tone, size=14, dashed=True)
    f.text(24, 92, '컨테이너', 14, 'plain', True); f.text(24, 112, '돌고 있어요', 13, 'rest'); f.text(590, 150, '지우면', 13, 'rest'); f.text(590, 168, '함께 사라짐', 13, 'rest'); return f

@figure('if-12-2_따로_보이게_하고_한도를_둬요')
def f():
    f = Figure('컨테이너는 가려지고 제한된 프로세스예요', 262, '호스트의 커널 하나 위에서 이름공간이 보이는 것을 나누고 cgroup이 쓰는 양을 제한하는 그림')
    f.panel(24, 58, 322, 118, '이름공간: 무엇이 보이나', 'main'); f.panel(374, 58, 322, 118, 'cgroup: 얼마나 쓰나', 'now')
    for i, t in enumerate(('PID', '네트워크', '파일', '호스트 이름')): f.box(38 + (i % 2) * 150, 92 + (i // 2) * 40, 142, 34, t, tone='main', size=14)
    for i, t in enumerate(('메모리', 'CPU', '프로세스 수')): f.box(388 + (i % 2) * 150, 92 + (i // 2) * 40, 142, 34, t, tone='now', size=14)
    f.box(24, 188, 672, 40, '리눅스 커널 하나를 호스트와 함께 써요', tone='rest', size=14); return f

P = [re.split(r'\s{2,}', r) for r in log('scripts/12-pid1').splitlines()[1:3]]

@figure('if-12-3_신호가_닿는_길')
def f():
    f = Figure('종료 신호는 첫 프로세스에게만 가요', 262, 'ENTRYPOINT를 배열로 적으면 자바가 첫 프로세스라 신호를 받고 143으로 끝나고, 글자로 적으면 셸이 받아 자바는 모르다가 강제로 죽는 비교')
    for i, (n, a, b, tone, end) in enumerate((('배열로', 'java', None, 'good', f'{P[0][5]} 만에 스스로 끝남 ({P[0][4]})'), ('글자로', 'sh', 'java', 'bad', f'{P[1][5]} 뒤 강제로 끝남 ({P[1][4]})'))):
        y = 62 + i * 72; f.text(24, y + 32, n, 14, 'plain', True); f.box(100, y + 6, 78, 42, 'TERM', tone='now', size=14); f.arrow(178, y + 27, 214, y + 27, tone='now'); f.box(214, y + 6, 92, 42, a, 'PID 1', 'good' if not b else 'rest', size=14)
        if b: f.line(306, y + 27, 334, y + 27, 'bad', dashed=True); f.text(320, y + 18, '✕', 14, 'bad', True, 'middle'); f.box(334, y + 6, 92, 42, b, '모름', 'bad', size=14)
        f.text(444, y + 32, end, 14, tone, True)
    f.note('셸은 받은 신호를 자바에게 전해 주지 않아요.', 208); return f

# ---- 13장 ----
C = [re.split(r'\s{2,}', r) for r in log('scripts/13-cache').splitlines()[1:3]]

@figure('if-13-1_자주_바뀌는_것을_아래에')
def f():
    f = Figure('소스 한 줄을 고치면 어디부터 다시 하나', 304, '모두 한꺼번에 복사하면 소스 한 줄에 라이브러리까지 다시 받고, pom.xml을 먼저 복사하면 소스 아래의 층만 다시 하는 비교')
    for x, name, rows, tt in ((24, '모두 복사', (('Maven 이미지', 0), ('COPY . .', 1), ('라이브러리 받기', 1), ('컴파일', 1)), C[0][2]), (374, 'pom.xml 먼저', (('Maven 이미지', 0), ('COPY pom.xml', 0), ('라이브러리 받기', 0), ('COPY src, 컴파일', 1)), C[1][2])):
        f.text(x, 78, name, 14, 'plain', True); f.text(x + 322, 78, f'다시 빌드 {tt}', 14, 'bad' if x == 24 else 'good', True, 'end')
        for i, (t, new) in enumerate(rows): f.box(x, 90 + i * 38, 322, 32, ('새로 함: ' if new else '다시 씀: ') + t, tone='now' if new else 'good', size=14)
    f.note('층 하나가 바뀌면 그 뒤의 층은 모두 다시 해요.', 250); return f

CTX = log('scripts/13-context'); sizes = re.findall(r'^  (\S+)\s+(\d+)MB', CTX[CTX.index('[바탕'):], re.M)

@figure('if-13-2_만드는_방과_내보내는_방')
def f():
    f = Figure('만드는 곳과 내보내는 것을 나눠요', 236, '첫 단계에는 Maven과 JDK와 소스가 있고 거기서 만든 JAR만 둘째 단계의 JRE 이미지로 옮기는 그림')
    f.panel(24, 58, 300, 112, '만드는 단계 (버려요)', 'rest'); f.box(38, 92, 130, 30, 'Maven, JDK', tone='rest', size=14); f.box(180, 92, 130, 30, '소스', tone='rest', size=14); f.box(38, 130, 272, 32, 'ride-api.jar', tone='main', size=14)
    f.arrow(324, 146, 396, 146, 'JAR만', tone='main'); f.panel(396, 58, 300, 112, '내보내는 이미지', 'good'); f.box(410, 92, 272, 30, 'JRE', tone='good', size=14); f.box(410, 130, 272, 32, 'ride-api.jar', tone='main', size=14)
    f.note(f'옮기는 크기가 {C[0][4]}에서 {C[1][4]}로 줄었어요.', 184); return f

@figure('if-13-3_지워도_남는_층')
def f():
    f = Figure('층에서 지우는 것은 덮어 가리는 거예요', 232, '열쇠 파일을 복사한 층 위에 지우는 층을 쌓으면 컨테이너에서는 안 보이지만 이미지를 풀면 아래층에서 그대로 꺼낼 수 있는 그림')
    f.box(24, 64, 330, 36, 'RUN rm /key', tone='rest', size=14); f.box(24, 106, 330, 36, 'COPY key /key', tone='bad', size=14); f.box(24, 148, 330, 30, 'FROM busybox', tone='rest', size=14)
    f.arrow(354, 82, 420, 82, tone='rest'); f.text(430, 87, '켜서 보면: 파일이 없어요', 14, 'plain'); f.arrow(354, 124, 420, 124, tone='bad'); f.text(430, 129, '이미지를 풀면: 그대로 있어요', 14, 'bad', True)
    f.text(24, 210, '이미지를 받을 수 있는 사람은 모두 꺼낼 수 있어요.', 14, 'plain', True); return f

@figure('if-13-4_바탕_이미지의_크기')
def f():
    nm = {'eclipse-temurin:21-jdk': 'JDK', 'eclipse-temurin:21-jre': 'JRE (우분투)', 'eclipse-temurin:21-jre-alpine': 'JRE (알파인)'}
    return hbars('자바 21 바탕 이미지, 옮기는 크기', [(nm.get(n, 'JRE (셸 없음)'), int(v), 'now' if n.endswith('jdk') else 'main' if n.endswith('jre') else 'good') for n, v in sizes],
        'JDK 이미지가 가장 크고 우분투 JRE, 알파인 JRE, 셸 없는 JRE의 순서로 작아지는 막대', '작을수록 빨리 받고 고칠 것이 적어요. 대신 안에서 볼 도구도 적어요.', unit='MB', left=150)

# ---- 14장 ----
@figure('if-14-1_안의_포트와_밖의_포트')
def f():
    f = Figure('같은 앱, 부르는 곳마다 다른 주소', 300, '호스트에서는 localhost 18080으로, 같은 네트워크의 옆 컨테이너에서는 이름 ride와 안의 포트 8080으로 부르는 그림')
    f.panel(310, 58, 386, 176, '컨테이너 네트워크', 'main'); f.box(430, 88, 150, 56, 'ride', '0.0.0.0:8080', 'good', size=14); f.box(430, 166, 150, 56, '옆 컨테이너', '', 'shared', size=14)
    f.box(24, 88, 130, 56, '호스트', '브라우저, curl', 'rest', size=14); f.arrow(154, 116, 430, 116, tone='main'); f.text(232, 106, 'localhost:18080', 14, 'main', True, 'middle'); f.arrow(505, 166, 505, 144, tone='good'); f.text(520, 160, 'ride:8080', 14, 'good', True)
    f.note('호스트의 포트는 바깥 문이에요. 옆방끼리는 이름과 안의 포트로 불러요.', 246); return f

F = [re.split(r'\s{2,}', r) for r in log('scripts/14-files').splitlines()[1:5]]

@figure('if-14-2_언제_사라지나')
def f():
    return matrix('파일을 어디에 뒀나에 따라 달라요', '한 일', ['쓰기 층', 'tmpfs', '볼륨', '호스트 폴더'], [(r[0], [G('✓ 있음') if c == '있음' else X('✕ 사라짐') for c in r[1:5]]) for r in F],
        '지우고 다시 만들어도 남아야 하는 것은 볼륨에 둬요.', '쓰기 층은 컨테이너를 지우면, tmpfs는 재시작만 해도, 볼륨은 볼륨을 지울 때 사라지고 호스트 폴더는 계속 남는 표', first=160)

@figure('if-14-3_쓸_곳만_열어요')
def f():
    f = Figure('쓸 수 있는 곳은 /tmp 하나면 돼요', 210, '읽기 전용으로 켠 컨테이너에서 /app은 못 쓰고 메모리에 둔 /tmp만 쓸 수 있는 그림')
    for i, (p, s, tone) in enumerate((('/app', '읽기만. JAR를 못 바꿔요', 'rest'), ('/tmp', 'tmpfs. 써도 돼요', 'good'), ('그 밖의 모든 곳', '읽기만', 'rest'))): f.box(24 + i * 230, 66, 212, 62, p, s, tone, size=14)
    f.note('앱에 뚫고 들어와도 프로그램을 바꿔 놓기 어려워요.', 148); return f

# ---- 15장 ----
Q = [re.split(r'\s{2,}', r) for r in log('scripts/15-ready').splitlines()[1:5]]

@figure('if-15-1_켜짐과_준비됨')
def f():
    return race('DB가 처음 켜질 때, 언제 표를 바꾸러 가나', [
        state('DB', (0, 1, '켜짐', 'now'), (1, 4, '첫 자료를 넣는 중. 네트워크로는 안 받아요', 'bad'), (4, 6, '받을 준비 됨', 'good')),
        lane('순서만 지킴', (1, '연결 거절', '종료 1', 'bad')),
        lane('준비를 물음', (0, '기다림', '', None, '', 4), (4, '표를 바꿈', '종료 0', 'good', '', 2))],
        6, '"켜졌다"와 "받을 수 있다" 사이에 시간이 있어요.', '데이터베이스가 켜진 직후 연결하면 거절되고 준비 검사를 통과한 뒤에 연결하면 성공하는 시간표', times=['', '', '', '', '', ''], left=112)

@figure('if-15-2_무엇이_남나')
def f():
    f = Figure('down과 down -v는 한 글자 차이예요', 236, 'down은 컨테이너와 네트워크만 지우고 볼륨을 남기며 down에 v를 붙이면 볼륨까지 지우는 비교')
    for i, (c, rows) in enumerate((('docker compose down', (('컨테이너', 0), ('네트워크', 0), ('볼륨 (DB)', 1))), ('docker compose down -v', (('컨테이너', 0), ('네트워크', 0), ('볼륨 (DB)', 0))))):
        y = 62 + i * 62; f.text(24, y + 31, c, 13, 'plain', True, code=True)
        for j, (t, keep) in enumerate(rows): f.box(236 + j * 156, y + 5, 146, 44, ('✓ ' if keep else '✕ ') + t, '남아요' if keep else '지워요', 'good' if keep else 'bad' if j == 2 else 'rest', size=14)
    f.note('-v를 습관처럼 붙이면 언젠가 DB를 지워요.', 186); return f
