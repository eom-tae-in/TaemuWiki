"""3부(08~11장)의 그림. 값은 _실습/기록의 scripts/{08-build,08-merge,09-ci,09-repo,10-config,11-*}에서 옮겼어요."""
import re
from if_fig import *

@figure('if-p3_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 소스에서 실행 파일까지의 길이에요', 196, '커밋을 빌드해 JAR를 만들고 설정과 시험을 거쳐 4부의 이미지로 넘기는 길')
    for i, (t, s, tone) in enumerate((('커밋', '08장', 'main'), ('빌드', '09장', 'main'), ('JAR + 설정', '10장', 'main'), ('시험과 종료', '11장', 'main'), ('이미지', '4부', 'rest'))):
        x = 24 + i * 138; f.box(x, 66, 112, 62, t, sub=s, tone=tone, size=14)
        if i < 4: f.arrow(x + 112, 97, x + 138, 97, tone='main')
    f.text(24, 168, '이 길의 끝에서 "무엇을 배포했나"를 한 줄로 답해요.', 15, 'plain', True); return f

B = log('scripts/08-build'); H = dict(re.findall(r'(?m)^([abcd]) .* ([0-9a-f]{12})$', B)); CM = re.search(r'커밋 ([0-9a-f]{7}) 하나', B)[1]

# ---- 08장 ----
@figure('if-08-1_커밋에서_실행본까지')
def f():
    f = Figure('번호 셋이 이어져야 무엇을 배포했는지 알아요', 260, '커밋 번호가 빌드를 거쳐 JAR의 해시가 되고, JAR에 설정을 더하면 실행본 r1과 r2가 되는 사슬')
    f.box(24, 84, 130, 62, '커밋', CM, 'main'); f.arrow(154, 115, 226, 115, '빌드', tone='main'); f.box(226, 84, 170, 62, 'JAR의 해시', H['a'][:8] + '…', 'shared')
    f.arrow(396, 101, 500, 81, '지도 켬', tone='good'); f.arrow(396, 129, 500, 153, tone='bad'); f.text(436, 166, '지도 끔', 14, 'bad')
    f.box(500, 56, 196, 50, '실행본 r1', '200', 'good', size=14); f.box(500, 128, 196, 50, '실행본 r2', '503', 'bad', size=14)
    f.text(89, 168, '소스의 이름', 13, 'rest', anchor='middle'); f.text(311, 168, '파일의 이름', 13, 'rest', anchor='middle')
    f.note('커밋이 같아도 파일이 다를 수 있고, 파일이 같아도 답이 다를 수 있어요.', 202); return f

@figure('if-08-2_같은_커밋_네_번')
def f():
    f = Figure('커밋 하나를 네 번 빌드했어요', 292, '시각을 그대로 두면 3초 차이로 해시가 다르고, 시각을 커밋 시각으로 고정하면 해시가 같은 비교')
    for i, (name, a, b, ok, why) in enumerate((('그냥 빌드', 'a', 'b', False, '3초 차이로 달라졌어요'), ('시각을 고정', 'c', 'd', True, '언제 빌드해도 같아요'))):
        y = 62 + i * 84; f.text(24, y + 36, name, 14, 'plain', True)
        f.box(140, y, 176, 60, H[a], '첫 번째', 'good' if ok else 'main', size=14); f.text(334, y + 36, '=' if ok else '≠', 20, 'good' if ok else 'bad', True, 'middle'); f.box(352, y, 176, 60, H[b], '3초 뒤', 'good' if ok else 'now', size=14)
        f.text(542, y + 36, why, 13, 'good' if ok else 'bad', True)
    f.note('안에 든 파일은 모두 같았어요. 적힌 시각만 달랐어요.', 234); return f

T = re.findall(r': ([0-9a-f]{7})$', B[B.index('[이름표는'):], re.M)

@figure('if-08-3_이름표는_옮겨_붙어요')
def f():
    f = Figure('v1.0.0은 어느 커밋인가요?', 262, '태그 v1.0.0이 처음에는 첫 커밋을 가리키다가 다른 커밋으로 옮겨지고, 먼저 받아 간 컴퓨터는 옛 커밋을 계속 가리키는 그림')
    f.text(24, 92, '원본 저장소', 14, 'plain', True); f.box(170, 64, 150, 48, T[0], '첫 커밋', 'main', size=14); f.arrow(320, 88, 392, 88, tone='rest'); f.box(392, 64, 150, 48, T[1], '고친 커밋', 'now', size=14); f.text(556, 93, '← v1.0.0 (옮김)', 14, 'now', True)
    f.text(24, 172, '먼저 받은 컴퓨터', 14, 'plain', True); f.box(170, 144, 150, 48, T[2], '첫 커밋', 'main', size=14); f.text(334, 173, '← v1.0.0 (그대로)', 14, 'main', True)
    f.note('두 사람이 같은 이름으로 다른 코드를 말하고 있어요.', 208); return f

# ---- 09장 ----
@figure('if-09-1_소스_말고_들어가는_것')
def f():
    f = Figure('빌드에는 소스 말고도 다섯 가지가 들어가요', 286, '소스 외에 자바의 종류와 버전, 빌드 도구, 라이브러리 저장소, 믿는 인증 기관, 로캘과 시간대가 빌드에 들어가 결과를 바꾸는 그림')
    for i, (t, s) in enumerate((('자바', 'JDK인가, 몇 버전인가'), ('빌드 도구', 'Maven, Gradle의 버전'), ('라이브러리', '저장소와 캐시'), ('믿는 인증 기관', '사내 저장소, 프록시'), ('로캘과 시간대', '한글, 날짜'))):
        y = 58 + i * 34; f.box(24, y, 330, 28, '', tone='shared'); f.text(36, y + 19, t, 14, 'shared', True); f.text(150, y + 19, s, 13, 'rest'); f.line(354, y + 14, 420, 140, 'rest', width=1.5)
    f.box(420, 106, 110, 68, '빌드', '소스는 같아요', 'main'); f.arrow(530, 140, 570, 140, tone='main'); f.box(570, 106, 126, 68, '결과', '다를 수 있어요', 'now')
    f.note('"내 컴퓨터에서는 돼요"는 이 다섯이 다르다는 뜻이에요.', 236); return f

@figure('if-09-2_JDK와_JRE')
def f():
    f = Figure('실행만 하는 곳에는 컴파일러가 없어요', 222, 'JDK 안에 컴파일러 javac와 도구들과 실행기 java가 있고 JRE에는 실행기 java만 있어서 JRE에서는 빌드가 실패하는 그림')
    f.panel(24, 58, 400, 88, 'JDK: 만들고 돌려요', 'main'); f.box(38, 96, 112, 40, 'javac', tone='main', size=14); f.box(160, 96, 112, 40, 'jcmd, jar …', tone='main', size=14); f.box(282, 96, 128, 40, 'java', tone='good', size=14)
    f.panel(456, 58, 240, 88, 'JRE: 돌리기만 해요', 'good'); f.box(512, 96, 128, 40, 'java', tone='good', size=14)
    f.note('빌드는 JDK에서, 실행은 JRE에서 하면 이미지가 작아져요.', 166); return f

R = log('scripts/09-repo'); n1, mb = re.search(r'빈 캐시로 빌드: .*받은 파일 (\d+)개, (\d+)MB', R).groups(); s1 = int(re.search(r'빈 캐시로 빌드: .*?(\d+)초', R)[1]); s2 = int(re.search(r'채워진 캐시로 빌드: .*?(\d+)초', R)[1])

@figure('if-09-3_캐시는_속도만')
def f():
    return hbars('같은 빌드, 캐시가 비었을 때와 찼을 때', [('빈 캐시', s1, 'now', f'{s1}초, 파일 {n1}개를 받아요'), ('채워진 캐시', s2, 'good', f'{s2}초, 0개를 받아요'), ('빈 캐시, 저장소 막힘', 0, 'bad', '실패')],
        '캐시가 비면 파일을 수백 개 받아 오래 걸리고, 차 있으면 받지 않아 빠르며, 캐시가 비고 저장소도 막히면 실패하는 막대', '캐시가 있어야만 되는 빌드는 고장 난 빌드예요.', left=190, right=230)

@figure('if-09-4_범위로_적은_버전')
def f():
    return race('pom.xml에 버전을 [1.0,2.0)으로 적었어요', [
        state('저장소', (0, 2, 'fee 1.0', 'main'), (2, 4, 'fee 1.0, fee 1.1', 'now')),
        lane('우리 빌드', (0, '월요일', '1.0 → 2000원', 'good', 'r', 2), (2, '화요일, 같은 커밋', '1.1 → 2200원', 'bad', 'r', 2))],
        4, '우리 소스는 한 글자도 안 바뀌었어요.', '라이브러리 버전을 범위로 적으면 남이 새 버전을 올린 날 같은 커밋의 빌드 결과와 요금이 달라지는 시간표', times=['', '', '', ''], left=112)

# ---- 10장 ----
@figure('if-10-1_위에_덮는_종이')
def f():
    f = Figure('나중에 덮은 종이의 글자가 보여요', 330, '아래에서부터 JAR 안의 파일, JAR 밖의 파일, 환경 변수, 자바 속성, 명령줄 인자의 순서로 덮여 맨 위의 값이 쓰이는 층 그림')
    for i, (t, s, tone) in enumerate((('명령줄 인자', '--lab.release=…', 'now'), ('자바 속성', '-Dlab.release=…', 'shared'), ('환경 변수', 'LAB_RELEASE=…', 'shared'), ('JAR 밖의 파일', 'config/application.properties', 'main'), ('JAR 안의 파일', 'application.properties', 'rest'))):
        y = 58 + i * 42; x = 24 + (4 - i) * 0; f.box(150, y, 546, 36, '', tone=tone); f.text(166, y + 23, t, 14, tone if tone != 'rest' else 'plain', True); f.text(330, y + 23, s, 13, 'plain', code=True)
    f.text(24, 81, '이겨요', 14, 'now', True); f.arrow(60, 252, 60, 96, tone='now'); f.text(24, 274, '기본값', 14, 'rest', True)
    f.note('같은 이름을 여러 곳에 적으면 맨 위의 것 하나만 쓰여요.', 278); return f

@figure('if-10-2_틀린_값과_틀린_이름')
def f():
    f = Figure('지도를 끄려다 세 가지로 틀렸어요', 270, '값을 틀리면 앱이 안 켜지고, 이름을 틀리면 조용히 기본값으로 켜지며, 기본값을 없애면 빠뜨렸을 때 안 켜지는 비교')
    for i, (a, b, c, tone) in enumerate((('MAP_ENABLED=flase', '값의 오타', '안 켜져요. 바로 알아요', 'good'), ('MAP_ENABLE=false', '이름의 오타', '켜져요. 지도도 켜져 있어요', 'bad'), ('안 줌, 기본값도 없음', '빠뜨림', '안 켜져요. 바로 알아요', 'good'))):
        y = 62 + i * 50; f.box(24, y, 226, 40, a, tone='plain', size=14); f.text(266, y + 26, b, 14, 'rest'); f.arrow(352, y + 20, 400, y + 20, tone=tone); f.box(400, y, 296, 40, ('✓ ' if tone == 'good' else '✕ ') + c, tone=tone, size=14)
    f.note('가장 무서운 실수는 조용히 켜지는 실수예요.', 218); return f

@figure('if-10-3_이름을_바꾸는_규칙')
def f():
    f = Figure('환경 변수의 이름은 이렇게 바꿔 적어요', 226, '설정 이름 lab.map-enabled의 점은 밑줄로, 붙임표는 지우고, 모두 대문자로 바꿔 LAB_MAPENABLED가 되는 단계')
    for i, (t, s, tone) in enumerate((('lab.map-enabled', '설정의 이름', 'main'), ('lab_map-enabled', '점은 밑줄로', 'rest'), ('lab_mapenabled', '붙임표는 지워요', 'rest'), ('LAB_MAPENABLED', '모두 대문자로', 'good'))):
        x = 24 + i * 174; f.box(x, 70, 150, 60, t, sub=s, tone=tone, size=14)
        if i < 3: f.arrow(x + 150, 100, x + 174, 100, tone='main')
    f.note('MAP_ENABLED는 앱이 ${MAP_ENABLED:true}로 따로 정한 이름이에요.', 168); return f

# ---- 11장 ----
L = [re.split(r'\s{2,}', r) for r in log('scripts/11-layers').splitlines()[2:]]

@figure('if-11-1_고장마다_잡는_시험')
def f():
    short = {'고장 없음': ('고장 없음', ''), '조건을 거꾸로 썼다': ('조건을 거꾸로', '코드'), '설정 이름의 오타': ('설정 이름 오타', '조립'), '응답 모양을 바꾸고 우리 시험도 고쳤다': ('응답 모양 바꿈', '남과의 약속'), '배포 설정이 틀렸다': ('배포 설정 틀림', '환경'), '한 번에 하나만 처리한다': ('한 번에 하나만', '여럿이 올 때')}
    cell = lambda v: N('통과') if v == '통과' else G('✓ 잡음') if v.startswith('잡음') else G('✓ 잡음')
    return matrix('고장 다섯을 넣고 시험 다섯을 돌렸어요', '넣은 고장', ['단위', '통합', '계약', '스모크', '부하'], [(short[r[0]], [cell(c) for c in r[1:6]]) for r in L],
        '모든 줄에 ✓가 생기려면 시험 하나로는 모자라요.', '조건 오류는 단위 시험이, 설정 이름 오타는 통합이, 응답 모양 변경은 계약이, 배포 설정 오류는 스모크가, 동시 처리 문제는 부하 시험만 잡는 표', first=170, h=42)

M = log('scripts/11-memory'); mv = lambda n: int(re.search(re.escape(n) + r': (\d+)MB', M)[1]); tot, rss = map(int, re.search(r'합계 (\d+)MB.*RSS\) (\d+)MB', M).groups())

@figure('if-11-2_힙은_일부예요')
def f():
    f = Figure('-Xmx는 이 가운데 한 칸만 정해요', 256, f'힙은 {mv("힙")}MB이고 메타스페이스, 코드, 스레드 스택 같은 힙 밖의 메모리가 더 있어 프로세스가 {rss}MB를 쓰는 막대')
    parts = [('힙', mv('힙'), 'main'), ('클래스', mv('메타스페이스(클래스 정보)') + mv('클래스') + mv('공유 클래스') + mv('심벌'), 'shared'), ('코드', mv('기계어로 바꾼 코드'), 'plan')]
    parts.append(('스레드 등', tot - sum(p[1] for p in parts), 'now')); parts.append(('JVM 밖', rss - tot, 'rest')); x = 24; k = 672 / rss
    for t, v, tone in parts: f.box(x, 76, v * k - 3, 62, t, f'{v}MB', tone, size=14); x += v * k
    f.text(24, 166, f'운영체제가 보는 이 프로세스의 메모리: {rss}MB. 힙의 한도는 256MB였어요.', 14, 'plain', True); f.note('컨테이너의 한도는 이 막대 전체에 걸려요.', 192); return f

@figure('if-11-3_두_가지_메모리_부족')
def f():
    f = Figure('둘 다 "메모리가 모자라요", 끝은 달라요', 262, '힙 한도가 컨테이너 한도보다 작으면 자바가 오류를 내고 앱은 살아 있고, 힙 한도가 더 크면 커널이 프로세스를 통째로 죽이는 비교')
    for i, (h, w, a, b, c, tone) in enumerate((('-Xmx256m', 256, '자바가 먼저 막아요', '그 요청만 500, 앱은 살아 있어요', '로그: Java heap space', 'now'), ('-Xmx1g', 512, '커널이 먼저 막아요', '앱이 통째로 사라져요 (137)', '로그: 아무것도 없어요', 'bad'))):
        y = 60 + i * 72; f.text(24, y + 34, h, 14, 'plain', True, code=True); f.box(120, y + 6, 256, 46, '', tone='plain'); f.box(120, y + 6, w / 2, 46, '힙 한도' if i == 0 else '힙 한도가 한도를 넘어요', tone=tone, size=14)
        f.text(392, y + 16, a, 14, tone, True); f.text(392, y + 36, b, 14, 'plain'); f.text(392, y + 56, c, 13, 'rest')
    f.note('흰 칸이 컨테이너의 한도 512MB예요.', 210); return f

S = log('scripts/11-shutdown')

@figure('if-11-4_신호를_받은_뒤')
def f():
    return race('3초짜리 요청을 처리하다가 종료 신호를 받았어요', [
        lane('기다리는 앱', (0, '요청을 처리 중', '', 'main', '', 2), (2, '하던 것만 끝까지', '새 연결은 거절', 'good', '', 3), (5, '종료 143', '200을 보냄', 'good')),
        lane('안 기다림', (0, '요청을 처리 중', '', 'main', '', 2), (2, '바로 끊음', '이용자는 오류', 'bad', '', 1), (3, '종료 143', '', 'rest')),
        lane('KILL', (0, '요청을 처리 중', '', 'main', '', 2), (2, '사라짐 137', '정리도 못 해요', 'bad'))],
        6, '셋 가운데 이용자가 200을 받은 것은 첫 줄뿐이에요.', '종료 신호를 받은 뒤 하던 요청을 끝내고 나가는 앱과 바로 끊는 앱과 KILL로 사라진 앱을 견준 시간표', times=['', '', 'TERM', '', '', ''], now=2, left=112)
