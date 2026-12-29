"""1부(00~03장)의 그림. 값은 _실습/기록/mysql/00-*.txt ~ 03-*.txt에서 옮겼어요."""
from jpa_fig import TONES, Figure, bar, figure, end, mark, obj, pairs, table

@figure('jpa-00-1_저장을_확인하는_세_곳')
def f():
    f = Figure('UPDATE는 똑같이 나갔는데 결과는 둘이에요', 286, '자바 객체의 이름이 바뀌고 UPDATE가 한 번 나간 다음, 커밋하면 표에 2번 출구가 남고 롤백하면 가람역이 남는 그림')
    for x, w, t in ((24, 170, '자바 객체'), (246, 170, '나간 SQL'), (500, 196, '끝난 뒤의 표')): f.text(x, 76, t, 14, 'rest', True)
    f.box(24, 130, 170, 58, '2번 출구', sub='이름을 바꿨어요', tone='main'); f.arrow(194, 159, 244, 159)
    f.box(246, 130, 170, 58, 'UPDATE', sub='1행이 바뀜', tone='now')
    f.arrow(416, 148, 498, 116, tone='good'); f.arrow(416, 170, 498, 208, tone='bad')
    f.text(446, 118, '커밋', 14, 'good', True, 'middle'); f.text(446, 218, '롤백', 14, 'bad', True, 'middle')
    f.box(500, 88, 196, 56, '2번 출구', tone='good'); f.box(500, 182, 196, 56, '가람역', sub='그대로예요', tone='bad'); f.h = 262
    return f

@figure('jpa-00-2_이름이_표에_닿기까지')
def f():
    f = Figure('이름이 바뀌는 때가 서로 달라요', 262, '찾은 직후에는 객체와 처음 값과 표가 모두 가람역이고, rename 직후에는 객체만 2번 출구이며, 커밋한 뒤에는 표도 2번 출구가 되는 표')
    table(f, 24, 60, [('언제', 150), ('자바 객체', 150), ('처음 값의 사본', 172), ('표의 이름', 200)], [
        ('찾은 뒤', '가람역', '가람역', '가람역'), ('이름을 바꾼 뒤', '2번 출구', '가람역', '가람역'), ('커밋한 뒤', '2번 출구', '비웠어요', '2번 출구')],
        tones={(1, 1): 'main', (1, 2): 'now', (2, 1): 'main', (2, 3): 'good'}, h=42)
    f.h = 232
    return f

@figure('jpa-00-3_마지막_한_줄만_달라요')
def f():
    f = Figure('두 실행은 마지막 한 줄만 달라요', 330, '두 실행 모두 같은 UPDATE로 1행을 바꿨지만, 하나는 commit으로 끝나 2번 출구가 남고 하나는 rollback으로 끝나 가람역이 남으며 자바 객체는 둘 다 2번 출구인 그림')
    for x, t, tone, last, name in ((24, '커밋한 실행', 'good', 'commit', '2번 출구'), (372, '롤백한 실행', 'bad', 'rollback', '가람역')):
        f.panel(x, 58, 324, 226, t, tone)
        f.box(x + 16, 96, 292, 40, ''); f.code(x + 28, 121, 'update station set name_ko=? …', room=270)
        f.box(x + 16, 144, 292, 40, ''); f.code(x + 28, 169, f'[[[{last}]]]', tone, room=270)
        f.text(x + 16, 214, '자바 객체', 14); f.text(x + 130, 214, '2번 출구', 14, 'main', True)
        f.text(x + 16, 244, '표의 이름', 14); f.text(x + 130, 244, name, 15, tone, True)
    f.h = 306
    return f

@figure('jpa-00-4_작업대_밖의_객체')
def f():
    f = Figure('떼어 낸 객체는 바뀌어도 아무도 몰라요', 250, '영속성 컨텍스트는 비어 있고 떼어 낸 Station 객체의 이름만 2번 출구로 바뀌었으며 표의 이름은 가람역인 그림')
    obj(f, 24, 82, 200, 'Station', [('이름 = 2번 출구', 'main')])
    f.panel(262, 82, 200, 64, '영속성 컨텍스트', 'plan'); f.text(276, 133, '비어 있음', 14, 'rest')
    table(f, 500, 82, [('번호', 70), ('이름', 126)], [('S1', '가람역')], tones={}, h=38)
    f.line(224, 114, 262, 114, 'bad', True); f.text(243, 104, '×', 16, 'bad', True, 'middle'); f.line(462, 114, 500, 114, 'rest', True)
    f.text(24, 178, 'em.contains(station) = false', 14, 'bad', True); f.text(500, 178, 'UPDATE 0번', 14, 'bad', True)
    f.h = 204
    return f

@figure('jpa-00-5_merge는_복사해요')
def f():
    f = Figure('merge는 값을 복사한 다른 객체를 돌려줘요', 282, 'merge에 넘긴 원본은 변경 1을 복사해 준 뒤 변경 2가 됐지만 관리되지 않고, 돌려받은 객체는 변경 1로 관리되어 표에 변경 1이 저장되는 그림')
    obj(f, 24, 96, 176, 'original', [('이름 = 변경 2', 'bad'), '관리하지 않음'], tone='rest', dashed=True)
    f.arrow(200, 136, 268, 136, '변경 1', tone='main')
    f.panel(270, 60, 208, 156, '영속성 컨텍스트', 'plan'); obj(f, 284, 98, 180, 'managed', [('이름 = 변경 1', 'main'), '관리함'])
    f.arrow(478, 136, 530, 136, tone='good')
    table(f, 532, 96, [('번호', 58), ('이름', 106)], [('S1', '변경 1')], tones={(0, 1): 'good'}, h=44)
    f.text(24, 244, '복사한 뒤 원본에 넣은 "변경 2"는 저장되지 않았어요', 14, 'bad'); f.h = 264
    return f

# ---------------------------------------------------------------- 01장
@figure('jpa-01-1_줄어든_것은_우리_코드예요')
def f():
    f = Figure('줄어든 것은 DB의 일이 아니라 우리 코드예요', 330, 'JDBC는 우리가 여섯 가지 일을 하고 JPA는 찾기와 바꾸기 두 가지만 하지만, DB가 받은 일은 둘 다 SELECT 1번 UPDATE 1번 커밋 1번인 그림')
    f.text(24, 74, '우리가 쓰는 일', 14, 'rest', True); f.text(520, 74, 'DB가 받은 일', 14, 'rest', True)
    f.text(24, 112, 'JDBC', 15, 'main', True); f.text(24, 230, 'JPA', 15, 'main', True)
    w = 126
    for i, t in enumerate(('물음표 채우기', '행이 있나', '열 → 필드', 'UPDATE 부르기', '바뀐 행 확인', '커밋')):
        f.box(90 + (i % 3) * (w + 8), 88 + (i // 3) * 42, w, 36, t, tone='main', size=14)
    for i, t in enumerate(('찾기', '바꾸기')): f.box(90 + i * (w + 8), 206, w, 36, t, tone='main', size=14)
    for y in (108, 202):
        f.arrow(484, y + 22, 516, y + 22)
        for i, t in enumerate(('SELECT 1', 'UPDATE 1', '커밋 1')): f.box(520 + (0 if i < 2 else 0) + (i % 2) * 90, y - 20 + (i // 2) * 42, 84, 36, t, tone='rest', size=14)
    f.h = 284
    return f

@figure('jpa-01-2_열과_필드를_짝지어요')
def f():
    f = Figure('열을 필드로 옮기는 일을 누가 하나요', 268, 'name_ko 열의 가람역을 JDBC는 rs.getString으로 우리가 옮기고, JPA는 @Column에 적은 짝을 보고 Hibernate가 옮기는 그림')
    row = table(f, 24, 104, [('name_ko', 110)], [('가람역',)], h=40)
    f.box(214, 64, 280, 50, ''); f.code(226, 95, '[[rs.getString]]("name_ko")', 'now', room=260)
    f.box(214, 158, 280, 50, ''); f.code(224, 189, '[[@Column]](name = "name_ko", …)', 'main', room=260)
    f.arrow(134, 140, 212, 92, tone='now'); f.arrow(134, 158, 212, 182, tone='main')
    f.arrow(494, 89, 556, 89, tone='now'); f.arrow(494, 183, 556, 183, tone='main')
    obj(f, 558, 56, 138, 'StationRow', ['가람역'], tone='rest'); obj(f, 558, 150, 138, 'Station', ['가람역'])
    f.text(214, 134, '조회할 때마다 우리가', 14, 'now', True); f.text(214, 228, '한 번 적으면 Hibernate가', 14, 'main', True); f.h = 246
    return f

@figure('jpa-01-3_행_하나에_객체가_몇_개')
def f():
    f = Figure('같은 행을 두 번 읽으면', 300, 'JDBC로 두 번 읽으면 SELECT 2번에 객체가 둘이라 한쪽만 바꾼 이름이 되고, JPA는 SELECT 1번에 객체가 하나여서 두 변수가 같은 객체를 가리키는 그림')
    for x, t, n in ((24, 'JDBC', 'SELECT 2번'), (372, 'JPA', 'SELECT 1번')):
        f.panel(x, 58, 324, 206, t, 'main'); f.text(x + 310, 80, n, 14, 'now', True, 'end')
    obj(f, 40, 104, 134, 'first', [('바꾼 이름', 'bad')], tone='bad'); obj(f, 198, 104, 134, 'second', ['가람역'], tone='rest')
    f.box(110, 206, 150, 38, 'A/S1 가람역', tone='rest', size=14); f.arrow(160, 206, 108, 170); f.arrow(210, 206, 264, 170)
    obj(f, 452, 104, 164, 'first = second', [('객체 하나', 'good')], tone='good')
    f.box(459, 206, 150, 38, 'A/S1 가람역', tone='rest', size=14); f.arrow(534, 206, 534, 170, tone='good'); f.h = 286
    return f

@figure('jpa-01-4_여섯_도구가_놓인_자리')
def f():
    f = Figure('이름이 비슷한 도구가 놓인 자리', 368, '우리 코드가 Spring Data JPA나 Querydsl을 부르고, 그 아래 JPA 약속을 Hibernate가 지키고, Hibernate는 JDBC로 DB에 SQL을 보내는 층 그림')
    f.box(24, 56, 520, 38, '우리 코드', tone='rest')
    f.box(24, 112, 252, 44, 'Spring Data JPA', tone='good'); f.box(292, 112, 252, 44, 'Querydsl', tone='good')
    f.box(24, 174, 520, 44, 'Jakarta Persistence (JPA)', tone='plan', dashed=True)
    f.box(24, 218, 520, 44, 'Hibernate ORM', tone='main'); f.box(24, 280, 520, 38, 'JDBC', tone='rest'); 
    for y in (94, 156, 262): f.arrow(284, y, 284, y + 18)
    for y, t, c in ((139, '편하게 쓰기', 'good'), (201, '약속', 'plan'), (245, '약속을 지키는 구현', 'main'), (304, 'SQL을 보내기', 'rest')): f.text(560, y, t, 14, c, True)
    f.h = 336
    return f

# ---------------------------------------------------------------- 02장
@figure('jpa-02-1_findById가_내려가는_길')
def f():
    f = Figure('findById 한 번이 내려가는 길', 300, '서비스가 저장소 프록시를 부르면 트랜잭션 관리자가 연결을 빌리고, Hibernate가 SELECT를 만들어 JDBC로 DB에 보내고, 끝나면 커밋하고 연결을 돌려주는 그림')
    y = 62
    for i, (t, s, c) in enumerate((('서비스 코드', '', 'rest'), ('저장소 프록시', '', 'good'), ('트랜잭션', '', 'now'), ('Hibernate', '', 'main'), ('JDBC, DB', '', 'rest'))):
        f.box(24 + i * 138, y, 120, 46, t, tone=c, size=15)
        if i: f.arrow(24 + i * 138 - 18, y + 23, 24 + i * 138 - 1, y + 23)
    f.text(360, 132, '시작', 14, 'now', True, 'middle'); f.text(498, 132, 'SELECT 만들기', 14, 'main', True, 'middle'); f.text(636, 132, '행 1개', 14, 'rest', True, 'middle')
    f.text(24, 176, '빌려 간 연결', 14, 'rest', True)
    bar(f, 24, 296, 186, '0개', 'rest', 34); bar(f, 300, 576, 186, '1개', 'now', 34); bar(f, 580, 696, 186, '0개', 'rest', 34)
    f.text(300, 246, '트랜잭션 시작', 14, 'now', True); f.text(580, 246, '커밋한 뒤', 14, 'rest', True); f.h = 266
    return f

@figure('jpa-02-2_대리_객체가_맡은_일')
def f():
    f = Figure('우리는 인터페이스만 만들었어요', 250, 'StationRepository 인터페이스 자리에 Spring이 만든 프록시가 들어가고, 프록시는 트랜잭션을 연 다음 SimpleJpaRepository를 부르고, 거기서 em을 부르는 그림')
    f.box(24, 84, 150, 62, 'stations', sub='주입받은 필드', tone='rest'); f.arrow(174, 115, 206, 115)
    f.panel(208, 62, 250, 124, '프록시 (Spring이 만듦)', 'good')
    f.box(224, 98, 218, 34, '트랜잭션 열기', tone='now', size=14); f.box(224, 138, 218, 34, '진짜 구현 부르기', tone='plain', size=14)
    f.arrow(458, 115, 490, 115); f.box(492, 84, 204, 62, 'SimpleJpaRepository', sub='em.find(…)', tone='main', size=15)
    f.h = 208
    return f

@figure('jpa-02-3_연결을_빌리는_때')
def f():
    f = Figure('빌려 간 연결의 수', 250, '기본 설정은 트랜잭션을 시작하자마자 연결 1개를 빌리고, lazy 설정은 첫 조회 때 빌리며, 끝나면 둘 다 0개인 표')
    table(f, 24, 60, [('언제', 272), ('기본 설정', 200), ('connection-fetch: lazy', 200)], [
        ('트랜잭션을 시작한 직후', '1개', '0개'), ('new Station(…) 직후', '1개', '0개'), ('첫 조회 직후', '1개', '1개'), ('트랜잭션이 끝난 직후', '0개', '0개')],
        tones={(0, 1): 'now', (1, 1): 'now', (2, 1): 'now', (2, 2): 'now', (0, 2): 'good', (1, 2): 'good'}, h=34)
    f.h = 242
    return f

@figure('jpa-02-4_따로_열린_두_트랜잭션')
def f():
    f = Figure('바깥에 트랜잭션이 없으면 부를 때마다 따로예요', 270, 'findById를 두 번 부르면 트랜잭션과 영속성 컨텍스트가 두 번 따로 생기고, 돌려받은 두 객체는 서로 다르며 관리되지 않는 그림')
    for x, n in ((24, 'first'), (372, 'second')):
        f.panel(x, 58, 324, 92, '트랜잭션 하나', 'now')
        for i, t in enumerate(('연결 빌림', 'SELECT', '커밋')): f.box(x + 14 + i * 100, 94, 94, 38, t, tone='plain', size=14)
        obj(f, x + 87, 176, 150, n, [('관리하지 않음', 'bad')], tone='rest', dashed=True); f.arrow(x + 162, 150, x + 162, 174)
    f.text(360, 213, '≠', 22, 'bad', True, 'middle'); f.h = 260
    return f

# ---------------------------------------------------------------- 03장
@figure('jpa-02-5_findById가_오가는_차례')
def f():
    f = Figure('findById 한 번이 오가는 차례', 420, '서비스가 저장소 프록시를 부르면 트랜잭션 관리자가 트랜잭션을 시작하며 연결을 빌리고, Hibernate가 SELECT를 보내 받은 행으로 Station을 만들어 돌려주고, 트랜잭션 관리자가 커밋하고 연결을 반납한 뒤 서비스가 Optional을 받는 시간 순서 그림')
    names = [('서비스', 'plain'), ('저장소 프록시', 'main'), ('트랜잭션 관리자', 'good'), ('Hibernate', 'main'), ('DB', 'plain')]
    xs = [84, 222, 360, 498, 636]
    for x, (n, tone) in zip(xs, names):
        f.line(x, 92, x, 400, dashed=True, width=1); f.box(x - 60, 58, 120, 36, n, tone=tone, size=14)
    steps = [(0, 1, 'findById'), (1, 2, '시작'), (2, 4, '연결 빌리기'), (1, 3, 'em.find'), (3, 4, 'SELECT'), (4, 3, '행 1개'), (3, 1, 'Station'), (1, 2, '끝'), (2, 4, '커밋, 연결 반납'), (1, 0, 'Optional')]
    for i, (a, b, t) in enumerate(steps):
        y = 122 + i * 30; back = b < a
        f.arrow(xs[a] + (-3 if back else 3), y, xs[b] + (3 if back else -3), y, tone='good' if back else 'main', dashed=back)
        f.text(xs[a] + (-69 if back else 69), y - 8, t, 14, 'good' if back else 'main', anchor='middle')   # 세로줄에 겹치지 않게 첫 칸에 적어요
    f.h = 416
    return f

@figure('jpa-03-1_로그_한_줄이_말하는_것')
def f():
    f = Figure('UPDATE 로그 한 줄이 말하는 것', 250, 'UPDATE 로그로 SQL의 모양과 바인딩 값은 알 수 있지만 바뀐 행 수, 커밋 여부, 전송 횟수는 알 수 없는 그림')
    f.box(24, 62, 672, 42, ''); f.code(40, 89, 'update station set name_ko=? where station_id=? and tenant_id=?', room=640)
    f.panel(24, 122, 326, 96, '알 수 있어요', 'good'); mark(f, 42, 172, True, '어떤 SQL을 보내려 했나'); mark(f, 42, 198, True, '? 자리의 값 (설정을 켜면)')
    f.panel(370, 122, 326, 96, '알 수 없어요', 'bad'); mark(f, 388, 172, False, '몇 행이 바뀌었나'); mark(f, 388, 198, False, '커밋됐나'); f.h = 238
    return f

@figure('jpa-03-2_자리마다_다른_숫자')
def f():
    f = Figure('대여소 3개를 저장하고 자리마다 센 숫자', 330, 'Hibernate는 엔티티 3개와 준비한 문장 1개, JDBC는 실행 1번, 드라이버를 지나 MySQL 서버는 INSERT 3개를 센 그림')
    for i, (t, s, n, c) in enumerate((('Hibernate', '저장한 엔티티', '3', 'main'), ('Hibernate', '준비한 문장', '1', 'main'), ('JDBC', '실행 횟수', '1', 'plan'), ('MySQL 서버', '받은 INSERT', '3', 'now'))):
        y = 60 + i * 58
        f.box(24, y, 170, 46, t, tone=c, size=15); f.text(222, y + 29, s, 15); 
        for k in range(int(n)): f.box(380 + k * 76, y + 6, 70, 34, 'INSERT' if i > 1 else ('객체' if i == 0 else 'SQL'), tone=c, size=13)
        f.text(660, y + 30, n, 20, c, True, 'end')
        if i: f.arrow(109, y - 12, 109, y - 1)
    f.h = 304
    return f

@figure('jpa-03-3_확인용_SQL이_섞이면')
def f():
    f = pairs('확인하려고 던진 SQL도 함께 세어져요', '업무 조회 1번 뒤에 확인용 조회를 그냥 던지면 2번으로 세어지고, SqlTrace.verify로 감싸면 1번으로 세어지는 그림', ('한 일', '확인용 SQL', '센 횟수'), [
        (1, '그냥 던짐', 'jdbc.queryForObject(…)', '2번', 'bad'), (2, '표시하고 던짐', '[[SqlTrace.verify]](() -> …)', '1번', 'good')])
    return f
