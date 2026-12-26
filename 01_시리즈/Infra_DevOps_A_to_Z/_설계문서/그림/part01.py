"""1부(00~03장)의 그림. 값은 _실습/기록의 scripts/{00-first,00-counter,01-identity,02-find,03-systemd}에서 옮겼어요."""
import re
from if_fig import *

@figure('if-p1_이번_부에서_다룰_곳')
def f():
    f = Figure('이번 부는 가장 안쪽, 프로그램 하나예요', 236, '이용자에서 앞문, 노드, Pod, 컨테이너를 지나 프로세스에 닿는 길에서 이번 부가 맨 끝의 프로세스와 그것을 실행하는 운영체제를 다룬다는 그림')
    for i, (t, s, tone) in enumerate((('이용자', '앱', 'rest'), ('앞문', '2부', 'rest'), ('클러스터', '7~9부', 'rest'), ('컨테이너', '4부', 'rest'), ('프로세스', '1부', 'main'))):
        x = 24 + i * 138; f.box(x, 66, 112, 62, t, sub=s, tone=tone)
        if i < 4: f.arrow(x + 112, 97, x + 138, 97)
    f.box(576, 152, 112, 44, '운영체제', tone='main', size=14); f.line(632, 128, 632, 152, 'main'); f.text(24, 180, '위의 층은 모두 이 프로세스를 어디서, 어떻게 켤지 정하는 도구예요.', 15, 'plain', True); return f

@figure('if-00-1_어디까지_물었나')
def f():
    return matrix('검사 네 개와 이용자가 본 것', '물어본 것', ['r1 (지도 켬)', 'r2 (지도 끔)'], [
        (('테스트', '코드의 두 갈래'), [G('✓ 통과'), G('✓ 통과')]),
        (('/livez', '살아 있나'), [G('✓ 200'), G('✓ 200')]),
        (('/readyz', '받을 준비가 됐나'), [G('✓ 200'), G('✓ 200')]),
        (('/api/bikes/B17', '자전거가 보이나'), [G('✓ 200 AVAILABLE'), X('✕ 503 UNAVAILABLE')])],
        '위의 세 줄은 이용자가 하려는 일을 물은 적이 없어요.', '테스트와 생존 검사와 준비 검사는 r1과 r2 모두 통과하지만 실제 지도 주소는 r1만 200이고 r2는 503인 표', first=210, h=46)

@figure('if-00-2_자리마다_다른_증거')
def f():
    return matrix('앞문을 거친 답과 직접 부른 답을 견줘요', '바꾼 것', ['앱에 직접', '앞문을 거쳐', '틀린 곳'], [
        ('지도 기능을 끔', [X('503'), X('503'), ('앱의 설정', 'now')]),
        ('주소 끝에 / 하나 더', [G('200'), X('404'), ('앞문의 주소', 'now')]),
        ('포트를 틀림', [G('200'), X('502'), ('앞문의 주소', 'now')]),
        ('캐시 열쇠에 지역이 없음', [G('200, B지역'), X('200, A지역'), ('앞문의 캐시', 'now')])],
        '마지막 줄은 숫자만 보면 정상이에요. 본문까지 봐야 해요.', '지도 끔은 직접과 앞문 모두 503, 슬래시와 포트 오류는 직접은 200인데 앞문만 404와 502, 캐시 오류는 둘 다 200이지만 앞문의 본문이 다른 지역인 표', first=206, h=42)

@figure('if-00-3_막을_수_있던_곳')
def f():
    return race('같은 고장, 언제 알았나', [
        lane('먼저 바꿈', (0, '검사 통과', '', 'good'), (1, 'r2로 바꿈', '', 'now'), (2, '이용자가 503을 봐요', '되돌릴 때까지', 'bad', '', 2), (4, 'r1로 복귀', '', 'good')),
        lane('먼저 물어봄', (0, '검사 통과', '', 'good'), (1, 'r2의 지도 주소를', '직접 불러 봐요', 'main', '', 2), (3, '503이라 안 바꿈', '이용자는 계속 r1', 'good', '', 2))],
        5, '전환 전의 요청 하나가 이용자의 503을 없애요.', '먼저 전환하면 이용자가 503을 보고 되돌려야 하지만, 전환 전에 후보의 지도 주소를 직접 부르면 바꾸지 않고 막는 두 줄의 시간표', left=112)

PID = re.search(r'pid=(\d+)', log('scripts/02-find'))[1]

def ids():
    rows, on = {}, False
    for l in log('scripts/01-identity').splitlines():
        if l.startswith('한 일'): on = True; continue
        if on and l.strip() and not l.startswith('  '):
            c = l.split('  '); c = [x.strip() for x in c if x.strip()]; rows[c[0]] = c[1:]
    return rows

@figure('if-01-1_상자_안의_상자')
def f():
    f = Figure('"서버 한 대"라고 부르던 것이 다섯 겹이에요', 322, '물리 장비 안에 EC2 인스턴스이자 노드가 있고, 그 안에 Pod 둘, Pod 안에 컨테이너 둘, 컨테이너 안에 프로세스가 있는 겹친 상자')
    f.box(24, 60, 672, 246, '', tone='rest'); f.text(38, 82, '물리 장비: 전기와 선이 꽂힌 진짜 컴퓨터', 14, 'plain', True)
    f.box(40, 94, 516, 200, '', tone='shared'); f.text(54, 116, '노드 = EC2 인스턴스: 빌린 가상 컴퓨터', 14, 'plain', True)
    f.box(56, 128, 340, 154, '', tone='now'); f.text(70, 150, 'Pod: 주소 하나를 함께 쓰는 묶음', 14, 'plain', True)
    f.box(70, 162, 176, 108, '', tone='main'); f.text(82, 184, '컨테이너 app', 14, 'plain', True); f.box(82, 196, 152, 60, '프로세스', 'java, 여기선 1번', tone='good', size=14)
    f.box(258, 162, 126, 108, '', tone='main'); f.text(268, 184, 'helper', 14, 'plain', True); f.box(268, 196, 106, 60, '프로세스', 'sh', tone='good', size=14)
    f.box(410, 128, 132, 154, '다른 Pod', '주소도 달라요', tone='now', size=14); f.box(570, 94, 112, 200, '남의\n인스턴스', '', tone='shared', size=14); return f

@figure('if-01-2_무엇이_남고_무엇이_바뀌나')
def f():
    r = ids(); a, b, c, d = r['처음'], r['컨테이너가 재시작'], r['Pod를 지움'], r['노드가 꺼짐']
    names = [('Pod 이름', 0), ('Pod의 UID', 1), ('Pod IP', 2), ('컨테이너 ID', 3), ('노드', 5), ('/tmp의 파일', 6), ('볼륨의 파일', 7)]
    def cell(now, before, i):
        if i >= 6: return G('남아요') if now[i] == '남음' else X('사라져요')
        return N('그대로') if now[i] == before[i] else ('바뀌어요', 'now')
    return matrix('한 겹씩 망가뜨리며 견줬어요', '', ['컨테이너 재시작', 'Pod 교체', '노드 꺼짐'], [(n, [cell(b, a, i), cell(c, b, i), cell(d, c, i)]) for n, i in names],
        '재시작 횟수가 오르면 같은 Pod, UID가 다르면 새 Pod예요.', '컨테이너가 재시작하면 Pod 이름과 UID와 IP는 그대로이고 컨테이너 ID와 임시 파일만 바뀌며, Pod를 지우면 모두 바뀌고, 노드가 꺼지면 노드까지 바뀌는 표', first=150, h=32)

@figure('if-02-1_주소에서_파일까지')
def f():
    f = Figure('주소 하나로 프로그램의 모든 것을 찾아요', 306, '포트 8080에서 프로세스 번호를 찾고, 그 번호의 폴더에서 이용자, 작업 폴더, 실행 파일, 환경 변수, 로그 파일을 차례로 찾는 그림')
    f.box(24, 72, 150, 58, ':8080', '아는 것은 이것뿐', tone='main'); f.arrow(174, 101, 262, 101, 'ss', tone='main'); f.box(262, 72, 150, 58, 'PID ' + PID, 'java', tone='now')
    f.arrow(412, 101, 508, 101, '/proc/' + PID, tone='main'); f.box(508, 72, 188, 58, '프로세스의 명세', '리눅스가 늘 적어 둬요', tone='plan')
    for i, (t, s) in enumerate((('누가', 'ride'), ('cwd', '/srv/ride'), ('exe', '진짜 java 파일'), ('environ', 'MAP_ENABLED=false'), ('fd/1', 'app.log'))):
        w = (110, 118, 128, 178, 98)[i]; x = 24 + sum((110, 118, 128, 178, 98)[:i]) + i * 10
        f.box(x, 176, w, 58, t, s, tone='good', size=14); f.line(602, 130, x + w / 2, 176, 'rest', width=1.2)
    f.note('로그 파일의 자리도 물어보지 않고 찾았어요.', 252); return f

@figure('if-02-2_출력은_두_갈래')
def f():
    f = Figure('화면에는 하나로 보이지만 나가는 길은 둘이에요', 268, '프로그램의 표준 출력은 파일이나 다음 명령으로 가고 표준 오류는 따로 화면으로 가는 그림. 2>&1을 붙이면 둘이 같은 곳으로 가요')
    f.box(24, 92, 150, 96, 'ls', '있는 것과\n없는 것을 물음', tone='main')
    f.arrow(174, 112, 330, 112, '1 표준 출력', tone='good'); f.arrow(174, 168, 330, 168, '2 표준 오류', tone='bad')
    f.box(330, 88, 160, 44, '> out.txt', tone='good', size=14); f.box(330, 146, 160, 44, '화면에 그대로', tone='bad', size=14)
    f.box(520, 88, 176, 44, '| 다음 명령', '이 갈래만 받아요', tone='rest', size=14); f.box(520, 146, 176, 44, '2>&1이면', '위로 합쳐져요', tone='rest', size=14)
    f.note('"로그가 비었다"면 오류 갈래를 안 잡은 것인지 먼저 봐요.', 210); return f

@figure('if-02-3_권한_세_칸')
def f():
    f = Figure('rwx 아홉 글자는 세 사람 몫이에요', 286, '폴더 권한 rwxr-x---를 주인 ride, 그룹 ops, 그 밖의 셋으로 나누고 각자 할 수 있는 일을 적은 그림')
    for i, (t, who, what, tone) in enumerate((('rwx', '주인: ride', '읽기, 쓰기, 들어가기', 'good'), ('r-x', '그룹: ops', '읽기, 들어가기', 'now'), ('---', '그 밖: 모두', '아무것도 못 해요', 'bad'))):
        x = 24 + i * 228; f.box(x, 66, 216, 56, t, tone=tone, size=22, code=True); f.box(x, 130, 216, 62, who, what, tone=tone, size=14)
    f.text(24, 222, '파일의 x는 "실행하기", 폴더의 x는 "지나가기"예요. 폴더에 x가 없으면 안의 파일도 못 열어요.', 14, 'plain', True); f.note('맞는 칸 하나만 봐요. 주인이면 그룹 칸은 안 봐요.', 236); return f

@figure('if-03-1_끝난_까닭이_남긴_글')
def f():
    return matrix('죽는 방법마다 남기는 말이 달라요', '한 일', ['남은 기록', 'on-failure의 행동'], [
        ('스스로 오류로 끝남', [N('status=78'), ('되살려요. 5번까지', 'now')]),
        ('kill -9', [N('killed, 9/KILL'), G('되살려요')]),
        ('메모리 한도를 넘김', [N('killed, 9/KILL'), G('되살려요')]),
        ('kill (TERM)', [N('Deactivated'), ('안 살려요', 'rest')]),
        ('systemctl stop', [N('Deactivated'), ('안 살려요', 'rest')])],
        '두 줄의 기록이 똑같아요. 사람인지 커널인지는 따로 봐요.', '오류로 끝나거나 KILL 신호로 죽거나 메모리 한도를 넘기면 되살리고, TERM 신호나 stop 명령으로 끝나면 되살리지 않는 표', first=200, h=40)

@figure('if-03-2_컴퓨터가_아니라_몫')
def f():
    f = Figure('컴퓨터는 13GB가 남았는데 이 서비스는 죽어요', 214, '전체 메모리 15GB 가운데 13GB가 남아 있지만 서비스의 몫은 100MB라서 90MB를 잡고 다음 10MB에서 죽는 막대')
    f.text(24, 78, '컴퓨터', 14, 'plain', True); f.box(110, 58, 78, 30, '2GB', tone='rest', size=14); f.box(188, 58, 508, 30, '남은 13GB', tone='good', size=14)
    f.text(24, 122, '서비스의 몫', 14, 'plain', True); f.box(110, 102, 300, 30, '잡은 90MB', tone='now', size=14); f.box(410, 102, 34, 30, '', tone='bad'); f.line(444, 94, 444, 140, 'bad', width=3); f.text(454, 122, '한도 100MB', 14, 'bad', True)
    f.note('아래 막대는 크게 늘려 그렸어요. 실제로는 점 하나예요.', 158); return f

@figure('if-03-3_지웠는데_안_비어요')
def f():
    return race('4MB짜리 디스크에서 큰 로그를 rm으로 지웠어요', [
        lane('사람', (0, '로그가 디스크를', '가득 채움', 'rest'), (1, 'rm old.log', '이름만 지워요', 'main', 'w'), (3, '확인', '', 'rest')),
        state('디스크', (0, 1, '100%', 'bad'), (1, 3, '100% 그대로', 'bad'), (3, 4, '0%', 'good')),
        lane('로그를 연 앱', (0, '파일을 열어 둔 채 살아 있어요', '', 'shared', '', 3), (3, '끝남', '', 'good'))],
        4, '연 프로세스가 놓아야 자리가 돌아와요.', '가득 찬 디스크에서 파일을 지워도 그 파일을 연 프로세스가 끝날 때까지 사용량이 100퍼센트이고 끝난 뒤에야 0퍼센트가 되는 시간표', left=112)
