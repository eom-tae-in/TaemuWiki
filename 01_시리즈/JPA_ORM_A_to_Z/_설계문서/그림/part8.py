"""8부(28~31장)의 그림. 값은 _실습/기록/mysql/28-*.txt ~ 31-*.txt에서 옮겼어요."""
from jpa_fig import Figure, bar, figure, mark, table

# ---------------------------------------------------------------- 28장
@figure('jpa-28-1_크기가_다른_세_묶음')
def f():
    f = Figure('묶음은 세 가지예요', 262, '트랜잭션 1,000건 안에 컨텍스트 500건이 둘 있고, 컨텍스트마다 JDBC 배치 100건이 다섯 개 있는 그림. 트랜잭션은 복구, 컨텍스트는 메모리, 배치는 속도를 정해요')
    f.panel(24, 58, 672, 184, '트랜잭션 1,000건: 복구', 'good')
    for k in range(2):
        x = 42 + k * 322
        f.panel(x, 100, 314, 124, '컨텍스트 500건: 메모리', 'main')
        f.text(x + 14, 152, 'JDBC 배치: 속도', 14, 'now', True)
        for i in range(5): f.box(x + 14 + i * 58, 164, 52, 42, '100', tone='now', size=15)
    f.h = 256
    return f

@figure('jpa-28-2_비우면_줄어드는_것')
def f():
    f = Figure('INSERT는 같고, 붙잡은 객체가 달라요', 236, '10만 건을 저장할 때 비우지 않으면 관리 중인 객체가 100,000개이고 메모리가 약 66MB 늘고, 1,000건마다 flush와 clear를 하면 0개, 약 0MB인 표')
    table(f, 24, 62, [('', 212), ('보낸 INSERT', 140), ('관리 중인 객체', 170), ('늘어난 메모리', 150)], [
        ('비우지 않음', '100,000행', '100,000개', '약 66MB'), ('1,000건마다 비움', '100,000행', '0개', '약 0MB')], tones={(0, 2): 'bad', (0, 3): 'bad', (1, 2): 'good', (1, 3): 'good'}, h=48)
    f.h = 206
    return f

@figure('jpa-28-3_몇_번_보냈을까')
def f():
    f = Figure('300건을 저장할 때 DB를 부른 횟수', 330, '배치 없음은 INSERT 300번, 배치 100은 3번, IDENTITY는 배치를 켜도 300번, SEQUENCE는 번호 받기 7번과 INSERT 3번, saveAll은 SELECT 300번과 INSERT 3번인 표')
    table(f, 24, 62, [('저장 방법', 312), ('SELECT', 180), ('INSERT', 180)], [
        ('배치 없음', '0', '300'), ('배치 100', '0', '3'), ('배치 100, IDENTITY', '0', '300'), ('배치 100, SEQUENCE', '7', '3'), ('배치 100, saveAll', '300', '3')],
        tones={(0, 2): 'bad', (1, 2): 'good', (2, 2): 'bad', (3, 1): 'now', (3, 2): 'good', (4, 1): 'bad', (4, 2): 'good'}, h=42)
    f.h = 308
    return f

@figure('jpa-28-4_드라이버가_다시_풀어요')
def f():
    f = Figure('묶음이 드라이버에서 풀릴 수 있어요', 240, 'MySQL에서 Hibernate가 100건씩 묶어 넘겨도 드라이버 기본 설정은 한 건씩 100번 보내 1,428ms가 걸리고, 합치기 옵션을 켜면 한 번에 보내 252ms가 걸리는 그림')
    for y, opt, n, ms, tone in ((60, '기본', '한 건씩 100번', '1,428ms', 'bad'), (146, '합치기 켬', '100건을 한 번', '252ms', 'good')):
        f.box(24, y, 136, 66, 'Hibernate', sub='100건 묶음', tone='main', size=15); f.arrow(160, y + 33, 198, y + 33)
        f.box(200, y, 170, 66, 'MySQL 드라이버', sub=opt, tone='plan', size=15); f.arrow(370, y + 33, 526, y + 33, n, tone=tone)
        f.box(528, y, 168, 66, ms, sub='10,000건', tone=tone, size=18)
    f.h = 230
    return f

@figure('jpa-28-5_실패한_묶음만_되돌아가요')
def f():
    f = Figure('650번에서 실패했어요', 262, '첫 실행은 1번부터 600번까지 여섯 묶음을 커밋하고 601~700번 묶음은 되돌아가며 진행 위치는 600이고, 두 번째 실행은 601번부터 이어서 1,000건을 채우는 그림')
    f.text(24, 92, '첫 실행', 15, 'plain', True); f.text(24, 178, '다시 실행', 15, 'plain', True)
    X = lambda n: 116 + n * 0.44
    bar(f, X(0), X(600), 66, '1~600 commit', 'good', h=44); bar(f, X(600) + 2, X(700), 66, '✕', 'bad', h=44)
    bar(f, X(0), X(600), 152, '그대로', 'rest', h=44); bar(f, X(600) + 2, X(1000), 152, '601~1000 commit', 'good', h=44)
    f.box(570, 60, 126, 56, '진행 600', sub='600건', tone='now', size=15); f.box(570, 146, 126, 56, '진행 1000', sub='1000건', tone='now', size=15)
    f.h = 222
    return f

@figure('jpa-28-6_첫_행을_받은_순간')
def f():
    f = Figure('10만 건을 읽기 시작할 때의 메모리', 226, '10만 건을 읽을 때 목록은 약 62MB, 힌트 없는 스트림은 첫 행에 약 43MB, fetchSize를 준 스트림은 약 0MB인 막대그림')
    for i, (t, v, tone) in enumerate((('목록, 다 받음', 62, 'bad'), ('스트림, 첫 행', 43, 'bad'), ('+ fetchSize, 첫 행', 0, 'good'))):
        y = 62 + i * 50; f.text(24, y + 24, t, 15, 'plain', True)
        if v: bar(f, 196, 196 + v * 6, y, '', tone, h=36)
        f.text(206 + v * 6, y + 24, f'약 {v}MB', 15, tone, True)
    f.h = 212
    return f

# ---------------------------------------------------------------- 29장
@figure('jpa-29-1_게터를_전부_불러요')
def f():
    f = Figure('JSON을 만들며 게터를 전부 불러요', 290, 'Rental을 그대로 JSON으로 바꾸면 getRiderId는 감출 값을 내보내고, getStation은 SELECT를 더 내보내고, getAttempts는 서로 가리켜 끝없이 이어지는 그림. 서비스 안에서 DTO로 바꾸면 고른 값만 나가요')
    f.box(24, 62, 140, 132, 'Rental', sub='엔티티 그대로', tone='main', size=17)
    for i, (g, r) in enumerate((('getRiderId()', '감출 값이 나가요'), ('getStation()', 'SELECT가 더 나가요'), ('getAttempts()', '끝없이 이어져요'))):
        y = 62 + i * 46; f.arrow(164, y + 20, 228, y + 20); f.box(230, y, 180, 40, g, size=15); f.arrow(410, y + 20, 474, y + 20, tone='bad'); f.box(476, y, 220, 40, r, tone='bad', size=15)
    f.box(24, 218, 140, 50, 'Rental', tone='main', size=17); f.arrow(164, 243, 228, 243); f.box(230, 218, 180, 50, 'DTO', sub='트랜잭션 안에서', tone='good', size=16); f.arrow(410, 243, 474, 243, tone='good'); f.box(476, 218, 220, 50, '고른 값만', tone='good', size=16)
    f.h = 286
    return f

@figure('jpa-29-2_컨텍스트가_열린_구간')
def f():
    f = Figure('OSIV는 컨텍스트를 응답이 끝날 때까지 열어 둬요', 220, '요청이 컨트롤러, 서비스, JSON 만들기 순서로 지나갈 때 OSIV를 켜면 처음부터 끝까지 컨텍스트가 열려 있고, 끄면 서비스 구간에서만 열려 있는 그림')
    X = [150, 290, 490, 696]
    for i, (t, tone) in enumerate((('컨트롤러', 'plain'), ('서비스', 'main'), ('JSON 만들기', 'plain'))): f.box(X[i] + 2, 60, X[i + 1] - X[i] - 4, 42, t, tone=tone, size=15)
    f.text(24, 87, '요청', 15, 'plain', True)
    f.text(24, 141, 'OSIV 켬', 15, 'now', True); bar(f, X[0], X[3], 120, '컨텍스트 열림', 'now', h=34)
    f.text(24, 187, 'OSIV 끔', 15, 'good', True); bar(f, X[1], X[2], 166, '컨텍스트 열림', 'good', h=34)
    f.h = 212
    return f

@figure('jpa-29-3_서비스_밖의_SELECT')
def f():
    f = Figure('SELECT가 서비스 뒤에 숨어요', 262, 'OSIV를 끄고 컨트롤러에서 변환하면 서비스 안 SELECT 1번 뒤 예외, 켜고 컨트롤러에서 변환하면 1번 뒤에 4번 더, 켜고 서비스에서 변환하면 5번 뒤 없음이지만 연결은 응답 뒤에 반납, 끄고 서비스에서 변환하면 5번 뒤 없음이고 연결은 서비스 끝에 반납하는 표')
    table(f, 24, 62, [('OSIV', 76), ('DTO를 만든 곳', 146), ('서비스 안', 130), ('서비스 뒤', 170), ('연결 반납', 150)], [
        ('끔', '컨트롤러', 'SELECT 1', '예외', '서비스 끝'), ('켬', '컨트롤러', 'SELECT 1', 'SELECT 4', '응답 뒤'), ('켬', '서비스', 'SELECT 5', '없음', '응답 뒤'), ('끔', '서비스', 'SELECT 5', '없음', '서비스 끝')],
        tones={(0, 3): 'now', (1, 3): 'bad', (1, 4): 'bad', (2, 4): 'bad', (3, 3): 'good', (3, 4): 'good'}, h=42)
    f.h = 266
    return f

@figure('jpa-29-4_서로를_가리켜요')
def f():
    f = Figure('서로를 가리키면 끝이 없어요', 210, 'Rental R03이 attempts로 결제를, 결제가 다시 rental로 R03을 가리켜서 500단계에서 예외가 나지만 상태 코드는 이미 200으로 나간 그림')
    f.box(24, 66, 180, 76, 'Rental R03', tone='main', size=16); f.box(330, 66, 180, 76, '결제 P04', tone='plan', size=16)
    f.arrow(204, 88, 328, 88, 'attempts'); f.arrow(330, 124, 206, 124, 'rental')
    f.arrow(510, 104, 548, 104, tone='bad'); f.box(550, 66, 146, 76, '500단계', sub='예외', tone='bad', size=16)
    f.text(24, 180, '상태 코드', 15, 'plain', True); f.box(116, 158, 88, 34, '200', tone='bad', size=16); f.text(216, 180, '이미 보냈어요', 14, 'bad', True)
    f.h = 206
    return f

@figure('jpa-29-5_캐시가_사는_곳')
def f():
    f = Figure('캐시마다 사는 곳이 달라요', 296, '앱 안에 영속성 컨텍스트가 둘 있고 각각 1차 캐시가 있으며, 두 컨텍스트가 함께 쓰는 2차 캐시와 쿼리 캐시, 서비스 앞의 애플리케이션 캐시가 있고, 앱 밖에 DB가 있는 그림')
    f.panel(24, 58, 500, 222, '앱', 'rest')
    f.box(42, 98, 464, 40, '애플리케이션 캐시: DTO', tone='good', size=15)
    for i in range(2): f.box(42 + i * 236, 148, 228, 54, '컨텍스트', sub='1차 캐시: 객체', tone='main', size=15)
    f.box(42, 212, 228, 54, '2차 캐시', sub='엔티티의 값', tone='now', size=15); f.box(278, 212, 228, 54, '쿼리 캐시', sub='조건과 결과', tone='plan', size=15)
    f.arrow(524, 170, 566, 170); f.box(568, 128, 128, 84, 'DB', size=20)
    f.h = 294
    return f

@figure('jpa-29-6_캐시가_모르는_변경')
def f():
    f = Figure('Hibernate를 거치지 않으면 캐시는 몰라요', 236, 'JDBC로 도심을 하나 더 만들면 DB에는 2곳인데, 쿼리 캐시를 켠 조회는 SELECT 없이 기억해 둔 1곳을 돌려주는 그림')
    f.box(24, 62, 170, 60, 'JDBC UPDATE', size=15); f.arrow(194, 92, 268, 92, tone='rest'); f.box(270, 62, 180, 60, 'DB', sub='도심 2곳', tone='good', size=16)
    f.box(24, 154, 170, 60, '같은 조건 조회', sub='SELECT 0번', size=15); f.arrow(194, 184, 268, 184); f.box(270, 154, 180, 60, '쿼리 캐시', sub='도심 1곳', tone='now', size=16); f.arrow(450, 184, 524, 184, tone='bad'); f.box(526, 154, 170, 60, '1곳', sub='틀린 답', tone='bad', size=18)
    f.h = 232
    return f

# ---------------------------------------------------------------- 30장
@figure('jpa-30-1_두_앱이_함께_쓰는_표')
def f():
    f = Figure('배포 중에는 두 앱이 같은 표를 써요', 300, '필수 열 category를 한 번에 더하면 옛 앱의 저장이 실패하고, 비어도 되는 열로 더하면 옛 앱과 새 앱이 모두 저장하는 그림')
    f.panel(24, 58, 286, 224, '필수 열을 한 번에', 'bad'); f.panel(326, 58, 370, 224, '비어도 되는 열로', 'good')
    f.box(42, 102, 100, 48, '옛 앱', size=15); f.arrow(92, 150, 92, 196, tone='bad', dashed=True); mark(f, 104, 180, False, '저장 실패', 15)
    f.box(42, 200, 250, 62, 'category 필수', sub='옛 앱은 이 칸을 몰라요', tone='rest', size=15)
    f.box(344, 102, 100, 48, '옛 앱', size=15); f.box(578, 102, 100, 48, '새 앱', tone='main', size=15)
    table(f, 344, 180, [('글', 190), ('category', 144)], [('옛 앱의 글', None), ('새 앱의 글', '행사')], tones={(1, 1): 'main'}, h=32)
    f.arrow(394, 150, 394, 178, tone='good'); f.arrow(628, 150, 628, 178, tone='good'); f.h = 296
    return f

@figure('jpa-30-2_늘리고_채우고_조이기')
def f():
    f = Figure('늘리고, 채우고, 마지막에 조여요', 268, '열을 비어도 되게 추가하고 채운 뒤 새 앱을 배포하면 옛 앱과 새 앱이 함께 도는 동안 빈 칸이 또 생기고, 옛 앱을 내린 뒤 다시 채우고 필수로 조이는 시간표')
    X = [118, 226, 334, 460, 568, 696]
    f.shapes.append(f'<rect x="{X[2]}" y="54" width="{X[3]-X[2]}" height="196" fill="#FFF3BF" opacity=".6"/>')
    f.text((X[2] + X[3]) / 2, 74, '둘이 함께', 14, 'now', True, 'middle')
    for y, name in ((88, '옛 앱'), (134, '새 앱'), (194, 'category')): f.text(24, y + 22, name, 15, 'plain', True)
    bar(f, X[0], X[3], 88, '저장', 'rest', h=34); bar(f, X[2], X[5], 134, '저장', 'main', h=34)
    for i, (t, s, tone) in enumerate((('추가', '비어도 됨', 'plan'), ('채우기', '', 'plan'), ('빈 칸이 또', '', 'bad'), ('또 채우기', '', 'plan'), ('조이기', 'NOT NULL', 'good'))): f.box(X[i] + 2, 188, X[i + 1] - X[i] - 4, 50, t, sub=s, tone=tone, size=15)
    f.h = 262
    return f

@figure('jpa-30-3_파일의_지문')
def f():
    f = Figure('실행한 뒤에 고친 파일은 막혀요', 246, 'V1 파일을 실행한 뒤 내용을 고치면 이력에 적힌 체크섬과 달라서 다음 실행이 멈추고, 새 V2 파일을 더하면 실행되는 그림')
    f.box(24, 62, 236, 66, 'V1__notice.sql', sub='VARCHAR(40)을 80으로 고침', tone='bad', size=15); f.arrow(260, 95, 352, 95, '지문', tone='bad')
    f.box(354, 62, 206, 66, '이력의 V1', sub='-1842234120', tone='plan', size=15); f.arrow(560, 95, 594, 95, tone='bad'); f.box(596, 62, 100, 66, '멈춤', tone='bad', size=16)
    f.box(24, 158, 236, 66, 'V2__widen_title.sql', sub='새 파일', tone='good', size=15); f.arrow(260, 191, 352, 191, tone='good'); f.box(354, 158, 206, 66, '이력에 V2 추가', tone='plan', size=15); f.arrow(560, 191, 594, 191, tone='good'); f.box(596, 158, 100, 66, '실행', tone='good', size=16)
    f.h = 242
    return f

@figure('jpa-30-4_중간에_실패한_이관')
def f():
    f = Figure('두 문장 중 둘째가 실패하면', 236, '같은 이관 파일의 둘째 문장이 실패했을 때 MySQL에는 첫 문장이 만든 memo 열과 V2 실패 이력이 남고, PostgreSQL은 처음 상태로 돌아간 표')
    table(f, 24, 62, [('DB', 150), ('표에 남은 열', 210), ('이력', 170), ('', 142)], [
        ('MySQL 8.4', 'id, title, memo', 'V2 실패', '반만 바뀜'), ('PostgreSQL 17', 'id, title', 'V1까지', '처음 그대로')],
        tones={(0, 1): 'bad', (0, 2): 'bad', (0, 3): 'bad', (1, 3): 'good'}, h=50)
    f.h = 208
    return f

@figure('jpa-30-5_감사_칸이_바뀌는_순간')
def f():
    f = Figure('벌크로 바꾸면 고친 사람이 그대로예요', 280, 'U1이 만들면 만든 사람과 고친 사람이 U1, U2가 고치면 고친 사람이 U2, U3이 같은 글을 넣으면 그대로, U3이 벌크로 바꾸면 글만 바뀌고 고친 사람은 U2로 남은 표')
    table(f, 24, 62, [('한 일', 232), ('글', 140), ('만든 사람', 100), ('고친 사람', 120), ('버전', 80)], [
        ('U1이 만듦', '헬멧을 쓰세요', 'U1', 'U1', '0'), ('U2가 고침', '헬멧을 꼭 쓰세요', 'U1', 'U2', '1'), ('U3이 같은 글을 넣음', '헬멧을 꼭 쓰세요', 'U1', 'U2', '1'), ('U3이 벌크로 바꿈', '벌크', 'U1', 'U2', '1')],
        tones={(0, 2): 'good', (0, 3): 'good', (0, 4): 'good', (1, 3): 'good', (1, 4): 'good', (3, 1): 'now', (3, 3): 'bad', (3, 4): 'bad'}, h=42)
    f.h = 268
    return f

@figure('jpa-30-6_지운_척한_행')
def f():
    f = Figure('조회에는 없는데 표에는 있어요', 274, '쿠폰을 지우면 앱의 조회는 0개지만 표에는 WELCOME 행이 deleted true로 남아 같은 코드로 새 쿠폰을 만들지 못하고, 살아 있는 행끼리만 겹치지 않게 바꾸면 새 쿠폰을 만들 수 있는 그림')
    f.panel(24, 58, 312, 200, '지운 직후', 'bad'); f.panel(352, 58, 344, 200, '제약을 바꾼 뒤', 'good')
    f.box(40, 98, 280, 36, '앱의 조회: 0개', tone='main', size=15)
    table(f, 40, 146, [('code', 160), ('deleted', 120)], [('WELCOME', 'true')], tones={0: 'rest'}, h=32); mark(f, 40, 238, False, '새 WELCOME: 유일 제약', 15)
    f.box(368, 98, 312, 36, '앱의 조회: 1개', tone='main', size=15)
    table(f, 368, 146, [('code', 180), ('deleted', 132)], [('WELCOME', 'true'), ('WELCOME', 'false')], tones={0: 'rest', 1: 'good'}, h=32); f.h = 270
    return f

@figure('jpa-30-7_지역_조건이_붙는_곳')
def f():
    f = Figure('B로 접속했는데 A의 행이 보여요', 270, 'B로 접속했을 때 find와 JPQL은 지역 조건이 붙어 B의 행만 보고, 네이티브 SQL은 조건이 없어 A의 가람역과 B의 강변을 모두 읽는 그림')
    for y, how, cond, res, tone in ((62, 'find(A의 1번)', 'tenantId = B', '없음', 'good'), (128, 'JPQL', 'tenantId = B', '강변', 'good'), (194, '네이티브 SQL', '조건 없음', '가람역(A), 강변', 'bad')):
        f.box(24, y, 190, 52, how, tone='main', size=15); f.arrow(214, y + 26, 262, y + 26); f.box(264, y, 170, 52, cond, tone='plain' if tone == 'good' else 'bad', size=15); f.arrow(434, y + 26, 482, y + 26, tone=tone); f.box(484, y, 212, 52, res, tone=tone, size=15)
    f.h = 262
    return f

@figure('jpa-30-8_나눠_지우기')
def f():
    f = Figure('2,500행을 1,000행씩 지워요', 232, '3,000행 가운데 오래된 2,500행을 1,000행, 1,000행, 500행으로 나눠 커밋하고 0행이 나오면 끝내는 비례 막대')
    W = 672 / 3000; X = [24, 24 + 1000 * W, 24 + 2000 * W, 24 + 2500 * W, 696]
    f.box(X[0], 62, X[3] - X[0] - 4, 44, '지울 2,500행', tone='bad', size=15); f.box(X[3], 62, X[4] - X[3], 44, '남길 500행', tone='good', size=15)
    for i, t in enumerate(('1,000행', '1,000행', '500행')): f.box(X[i], 144, X[i + 1] - X[i] - 4, 56, t, sub='커밋', tone='main', size=15); f.arrow((X[i] + X[i + 1]) / 2, 108, (X[i] + X[i + 1]) / 2, 142)
    f.box(X[3], 144, X[4] - X[3], 56, '0행', sub='끝', tone='rest', size=15); f.h = 218
    return f

@figure('jpa-30-9_코틀린_플러그인')
def f():
    f = Figure('플러그인이 없을 때와 있을 때', 236, '코틀린 엔티티에 플러그인이 없으면 인자 없는 생성자가 없고 클래스가 final이라 LAZY가 듣지 않아 SELECT가 2번, plugin.jpa가 있으면 생성자가 생기고 클래스가 열려 SELECT가 1번인 표')
    table(f, 24, 62, [('', 172), ('인자 없는 생성자', 180), ('클래스', 140), ('LAZY 연관', 180)], [
        ('플러그인 없음', '없음', 'final', 'SELECT 2번'), ('plugin.jpa', '있음', 'open', 'SELECT 1번')], tones={(0, 1): 'bad', (0, 2): 'bad', (0, 3): 'bad', (1, 1): 'good', (1, 2): 'good', (1, 3): 'good'}, h=48)
    f.h = 206
    return f

@figure('jpa-30-10_집합에서_사라진_엔티티')
def f():
    f = Figure('저장하고 나니 집합에서 못 찾아요', 262, 'data class는 저장하며 id가 생기면 해시 값이 바뀌어 집합에서 못 찾고, 해시 값을 고정한 일반 클래스는 그대로 찾는 그림')
    for y, kind, hash_, ok in ((62, 'data class', '해시가 바뀜', False), (156, '일반 클래스', '해시가 그대로', True)):
        t = 'good' if ok else 'bad'
        f.box(24, y, 170, 70, kind, sub='집합에 담음', tone='main', size=16); f.arrow(194, y + 35, 262, y + 35, '저장'); f.box(264, y, 210, 70, 'id가 생김', sub=hash_, tone=t, size=16); f.arrow(474, y + 35, 528, y + 35, tone=t); f.box(530, y, 166, 70, '찾음' if ok else '못 찾음', tone=t, size=17)
    f.h = 246
    return f

# ---------------------------------------------------------------- 31장
@figure('jpa-31-1_초록_불이_본_것')
def f():
    f = Figure('초록 불은 객체를 봤고, 표는 보지 않았어요', 312, '이름을 바꾸고 find로 확인할 때 객체와 영속성 컨텍스트는 중앙역이지만 표의 행은 가람역이고, UPDATE는 0번인 그림')
    for x, t in ((190, '객체'), (364, '컨텍스트'), (560, '표의 행')): f.text(x, 78, t, 15, 'plain', True)
    for y, what, a, b, c, ta, tc in ((92, '이름 바꾸기', '중앙역', '중앙역', '가람역', 'main', 'plain'), (154, 'find로 확인', '중앙역', '중앙역', '가람역', 'good', 'plain'), (216, '시험이 끝남', '버려짐', '비워짐', '가람역', 'rest', 'bad')):
        f.text(24, y + 31, what, 15, 'plain', True)
        f.box(190, y, 136, 48, a, tone=ta, size=15); f.box(364, y, 136, 48, b, tone=ta, size=15); f.box(560, y, 136, 48, c, tone=tc, size=15)
    f.arrow(364, 178, 328, 178, tone='good'); f.line(530, 88, 530, 268, 'bad', True); f.text(530, 288, 'UPDATE 0번', 14, 'bad', True, 'middle')
    f.h = 300
    return f

@figure('jpa-31-2_시험마다_잡는_실수')
def f():
    f = Figure('틀린 구현을 어떤 시험이 잡을까요?', 302, '바른 구현은 다섯 시험이 모두 초록이고, 트랜잭션 빠뜨림은 진짜 커밋부터, 길이 초과는 되돌림에 비우기를 더한 시험부터, 다른 지역까지 바꾼 것은 다른 행도 보는 시험만 잡은 표')
    X = [206, 304, 402, 500, 598]; W = 94
    for x, t in zip(X, ('가짜 저장소', '되돌림', '+ 비우기', '진짜 커밋', '+ 다른 행')): f.text(x + W / 2, 76, t, 14, 'plain', True, 'middle')
    for i, (name, cs) in enumerate((('바른 구현', 'GGGGG'), ('트랜잭션 빠뜨림', 'GGGRR'), ('40글자를 넘김', 'GGRRR'), ('다른 지역도 바꿈', 'GGGGR'))):
        y = 90 + i * 48; f.text(24, y + 26, name, 15, 'plain', True)
        for x, c in zip(X, cs):
            if c == 'G': f.box(x, y, W, 40, '초록' if i == 0 else '놓침', tone='good' if i == 0 else 'rest', size=14, bold=i == 0)
            else: f.box(x, y, W, 40, '잡음', tone='bad', size=14)
    f.h = 292
    return f

@figure('jpa-31-3_어디에서_읽었나')
def f():
    f = Figure('같은 중앙역이라도 읽은 자리가 달라요', 262, '메모리의 객체는 flush로 내 트랜잭션 안의 DB가 되고 커밋으로 확정된 표가 되며, 자리마다 가짜 저장소와 되돌림, 비우기, 진짜 커밋 시험이 읽는 그림')
    for x, t, sub, who, tone in ((24, '메모리', '계산이 맞는지', '가짜 저장소, 되돌림', 'rest'), (272, '내 트랜잭션', 'SQL과 제약까지', '되돌림 + 비우기', 'main'), (520, '확정된 표', '저장됐는지', '진짜 커밋', 'good')):
        f.box(x, 62, 176, 80, t, sub=sub, tone=tone, size=17); f.box(x, 176, 176, 54, who, tone='plain', size=14); f.arrow(x + 88, 176, x + 88, 144, tone='now')
    f.arrow(200, 102, 270, 102, 'flush', 'main'); f.arrow(448, 102, 518, 102, '커밋', 'good'); f.h = 246
    return f

@figure('jpa-31-4_시험이_대신_열어_준_트랜잭션')
def f():
    f = Figure('시험의 트랜잭션이 빠뜨린 것을 가려요', 242, '운영에서는 조회만 트랜잭션 안이고 이름 바꾸기는 밖이라 가람역 그대로지만, 시험에서는 바깥 트랜잭션이 조회와 이름 바꾸기를 모두 감싸 초록이 되는 시간표')
    for y, t in ((62, '운영'), (148, '시험')): f.text(24, y + 40, t, 16, 'plain', True)
    f.box(96, 72, 130, 50, '조회', sub='트랜잭션', tone='main', size=15); f.empty(240, 72, 160, 50, '이름 바꾸기'); f.arrow(400, 97, 468, 97, tone='bad'); f.box(470, 72, 226, 50, '가람역 그대로', tone='bad', size=16)
    f.panel(86, 142, 326, 86, '시험이 연 트랜잭션', 'now'); f.box(96, 176, 130, 42, '조회', tone='main', size=15); f.box(240, 176, 160, 42, '이름 바꾸기', tone='main', size=15); f.arrow(412, 191, 468, 191, tone='now'); f.box(470, 166, 226, 50, '시험 통과', tone='now', size=16); f.h = 240
    return f

@figure('jpa-31-5_나가지_않은_INSERT')
def f():
    f = Figure('41글자를 저장했는데 통과했어요', 236, 'save만 부르면 SELECT만 나가고 INSERT 없이 되돌려서 초록이고, saveAndFlush를 부르면 INSERT가 나가 DB가 거절하는 그림')
    for y, a, b, tb, c, tc in ((62, 'save', 'INSERT 없음', None, '통과', 'now'), (148, 'saveAndFlush', 'INSERT', 'main', 'DB가 거절', 'good')):
        f.box(24, y, 170, 60, a, size=16); f.arrow(194, y + 30, 236, y + 30); f.box(238, y, 110, 60, 'SELECT', tone='main', size=15); f.arrow(348, y + 30, 390, y + 30)
        if tb: f.box(392, y, 140, 60, b, tone=tb, size=15)
        else: f.empty(392, y, 140, 60, b)
        f.arrow(532, y + 30, 564, y + 30, tone=tc if tb else 'bad'); f.box(566, y, 130, 60, c, tone=tc if tb else 'bad', size=16)
    f.h = 226
    return f

@figure('jpa-31-6_비슷한_DB와_같은_DB')
def f():
    f = Figure('WELCOME이 있는데 welcome을 더 넣으면', 236, 'MySQL 호환 모드의 H2는 두 건을 모두 저장하지만 실제 MySQL 8.4는 두 번째를 겹친다고 거절하는 그림')
    for y, db, r, t in ((62, 'H2', '두 건 모두 저장', 'bad'), (148, 'MySQL 8.4', 'Duplicate entry', 'good')):
        f.box(24, y, 210, 60, db, sub='MySQL 호환 모드' if db == 'H2' else '', tone='main', size=16); f.arrow(234, y + 30, 298, y + 30, tone=t); f.box(300, y, 200, 60, r, tone=t, size=15); f.arrow(500, y + 30, 544, y + 30, tone=t); f.box(546, y, 150, 60, '시험 통과' if t == 'bad' else '시험 실패', sub='운영에서 실패' if t == 'bad' else '미리 앎', tone=t, size=15)
    f.h = 226
    return f
