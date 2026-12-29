"""7부(24~27장)의 그림. 값은 _실습/기록/mysql/24-*.txt ~ 27-*.txt에서 옮겼어요."""
from jpa_fig import TONES, Figure, bar, figure, end, mark, obj, pairs, table

# ---------------------------------------------------------------- 24장
@figure('jpa-24-1_문지기가_보는_것')
def f():
    f = Figure('프록시는 밖으로 나온 예외만 봐요', 240, '부르는 쪽의 호출은 프록시를 지나 진짜 객체로 가고, 정상이거나 검사 예외면 commit, RuntimeException이나 Error면 rollback이 되는 그림')
    f.box(24, 62, 130, 60, '부르는 쪽', size=15); f.arrow(154, 92, 212, 92); f.box(214, 62, 220, 60, '프록시', sub='트랜잭션 시작', tone='main', size=16); f.arrow(434, 92, 492, 92); f.box(494, 62, 202, 60, '진짜 객체', sub='rename(…)', size=16)
    for x, a, b, t in ((24, '정상, 검사 예외', 'commit', 'now'), (370, 'RuntimeException, Error', 'rollback', 'good')):
        f.box(x, 156, 206, 60, a, size=14); f.arrow(x + 206, 186, x + 228, 186, tone=t); f.box(x + 230, 156, 96, 60, b, tone=t, size=15)
    f.h = 232
    return f

@figure('jpa-24-2_다섯_칸의_답')
def f():
    f = Figure('가람역을 중앙역으로 바꾸려고 했어요', 296, 'RuntimeException은 rollback으로 가람역, 검사 예외는 commit으로 중앙역, rollbackFor를 쓰면 가람역, 안에서 잡으면 commit으로 중앙역, 바깥 서비스가 잡으면 rollback으로 가람역인 표')
    table(f, 24, 60, [('일어난 일', 332), ('끝', 150), ('DB의 이름', 190)], [
        ('RuntimeException', 'rollback', '가람역'), ('IOException', 'commit', '중앙역'), ('IOException + rollbackFor', 'rollback', '가람역'), ('메서드 안에서 잡음', 'commit', '중앙역'), ('바깥 서비스가 잡음', 'rollback', '가람역')],
        tones={(1, 1): 'bad', (1, 2): 'bad', (3, 1): 'bad', (3, 2): 'bad', (4, 1): 'now', (4, 2): 'now'}, h=40)
    f.h = 294
    return f

@figure('jpa-24-3_되돌리기로_한_표시')
def f():
    f = Figure('트랜잭션은 하나, 표시도 하나', 190, '안쪽 서비스의 예외가 나갈 때 안쪽 프록시가 rollback-only 표시를 하고, 바깥이 예외를 잡아 정상으로 끝내도 커밋하려는 순간 표시 때문에 되돌리고 UnexpectedRollbackException이 나는 그림')
    for i, (t, s, tone) in enumerate((('안쪽 예외', '', 'plain'), ('rollback-only', '표시', 'now'), ('바깥이 잡음', '정상 종료', 'plain'), ('rollback', '커밋하려다', 'bad'))):
        x = 24 + i * 175; f.box(x, 64, 147, 68, t, sub=s, tone=tone, size=15)
        if i: f.arrow(x - 28, 98, x - 2, 98)
    f.text(696, 160, 'UnexpectedRollbackException', 14, 'bad', True, 'end'); f.h = 178
    return f

@figure('jpa-24-4_문지기를_건너뛴_호출')
def f():
    f = Figure('this는 프록시가 아니라 진짜 객체예요', 232, '밖에서 rename을 부르면 프록시를 지나 트랜잭션이 있고, 같은 객체 안에서 this.rename을 부르면 프록시를 지나지 않아 트랜잭션이 없는 그림')
    f.box(224, 60, 110, 156, '프록시', tone='main', size=16); f.panel(390, 60, 306, 156, '진짜 객체', 'rest')
    f.box(24, 66, 140, 50, '밖에서 rename', tone='good', size=14); f.arrow(164, 91, 222, 91, tone='good'); f.arrow(334, 91, 536, 91, tone='good'); f.box(538, 74, 144, 40, 'rename', size=15)
    f.box(24, 158, 140, 50, 'fromInside', tone='bad', size=14); f.arrow(164, 183, 222, 183); f.arrow(334, 183, 404, 183); f.box(406, 162, 118, 42, 'fromInside', size=14); f.arrow(524, 183, 610, 116, tone='bad'); f.text(620, 158, 'this', 14, 'bad', True); f.text(604, 190, '트랜잭션 없음', 13, 'bad', True); f.h = 226
    return f

@figure('jpa-24-5_try가_끝난_뒤의_예외')
def f():
    f = Figure('UPDATE는 try가 끝난 뒤에 나가요', 180, 'try 블록 안의 rename은 예외 없이 끝나고, 메서드가 끝난 뒤 커밋 직전 flush에서 UPDATE가 실패해 예외가 부른 쪽으로 가는 그림')
    for i, (x, w, t, s, tone) in enumerate(((24, 200, 'try { rename() }', '예외 없음', 'plain'), (252, 116, 'return', '', 'plain'), (396, 136, 'flush', 'UPDATE 실패', 'bad'), (560, 136, '부른 쪽', '예외를 받아요', 'now'))):
        f.box(x, 66, w, 76, t, sub=s, tone=tone, size=15)
        if i: f.arrow(x - 28, 104, x - 2, 104, tone='bad' if i > 1 else 'rest')
    f.h = 162
    return f

@figure('jpa-24-6_저장소마다_따로')
def f():
    f = Figure('저장소 호출마다 트랜잭션 하나', 196, '서비스에 트랜잭션이 없으면 S1 조회, S2 조회, S1 저장, S2 저장이 각각의 트랜잭션이라 앞의 셋은 commit되고 마지막 S2 저장만 rollback되는 그림')
    for i, (t, e, c) in enumerate((('S1 조회', 'commit', 'plain'), ('S2 조회', 'commit', 'plain'), ('S1 저장', 'commit', 'now'), ('S2 저장', 'rollback', 'bad'))):
        x = 24 + i * 171; f.panel(x, 58, 159, 122, '트랜잭션', 'rest'); f.box(x + 12, 88, 135, 38, t, size=15); f.box(x + 12, 132, 135, 38, e, tone=c, size=15)
    f.h = 192
    return f

# ---------------------------------------------------------------- 25장
@figure('jpa-25-1_연결_하나와_둘')
def f():
    f = Figure('바깥이 실패하면 안쪽은 어떻게 될까요?', 308, 'REQUIRED는 연결 하나를 함께 써서 바깥과 안쪽이 모두 rollback되고, REQUIRES_NEW는 바깥이 기다리는 동안 안쪽이 두 번째 연결에서 commit하는 그림')
    f.text(24, 74, 'REQUIRED', 15, 'main', True); f.text(24, 106, '연결 1', 14); bar(f, 100, 268, 84, '바깥'); bar(f, 268, 460, 84, '안쪽', 'now'); bar(f, 460, 540, 84, '바깥'); f.box(550, 80, 146, 38, '둘 다 rollback', tone='bad', size=14)
    f.text(24, 160, 'REQUIRES_NEW', 15, 'main', True); f.text(24, 192, '연결 1', 14); bar(f, 100, 268, 170, '바깥'); bar(f, 268, 460, 170, '기다림', None); bar(f, 460, 540, 170, '바깥'); f.box(550, 166, 146, 38, 'rollback', tone='bad', size=14)
    f.text(24, 246, '연결 2', 14); bar(f, 268, 460, 224, '안쪽', 'now'); f.box(550, 220, 146, 38, '안쪽은 commit', tone='good', size=14); f.arrow(460, 239, 548, 239, tone='good'); f.h = 274
    return f

@figure('jpa-25-2_저장점까지만')
def f():
    f = Figure('연결 하나에서 안쪽만 되돌려요', 170, '바깥의 UPDATE 뒤에 저장점을 찍고, 안쪽 UPDATE가 실패하면 저장점까지만 되돌린 뒤 바깥은 commit하는 그림')
    for i, (t, s, tone) in enumerate((('S1 바꿈', '바깥', 'main'), ('저장점', '', 'now'), ('S2 바꿈', '안쪽', 'bad'), ('저장점으로', '되돌리기', 'now'), ('commit', 'S1만', 'good'))):
        x = 24 + i * 139; f.box(x, 64, 116, 72, t, sub=s, tone=tone, size=15)
        if i: f.arrow(x - 23, 100, x - 2, 100)
    f.h = 154
    return f

@figure('jpa-25-3_자기를_기다려요')
def f():
    f = Figure('풀에 연결이 하나뿐이면', 190, '바깥은 하나뿐인 연결을 쥐고 안쪽이 끝나기를 기다리고, 안쪽은 그 연결이 돌아오기를 기다리는 그림')
    f.box(24, 66, 210, 96, '바깥', sub='연결을 쥐고 있어요', tone='main', size=18); f.box(486, 66, 210, 96, '안쪽', sub='연결이 필요해요', tone='bad', size=18)
    f.arrow(234, 92, 484, 92, '안쪽이 끝나기를', tone='main'); f.arrow(486, 140, 236, 140, '연결이 돌아오기를', tone='bad'); f.h = 180
    return f

@figure('jpa-25-4_연결을_쥐고_기다리면')
def f():
    f = Figure('요청 8개, 연결 2개, API 0.3초', 280, '트랜잭션 안에서 API를 기다리면 연결 두 개가 0.3초씩 네 번 이어서 잡혀 1.2초가 걸리고, 밖에서 기다리면 여덟 요청이 동시에 0.3초를 기다리는 그림')
    f.text(24, 74, '트랜잭션 안에서', 15, 'bad', True); f.text(696, 74, '약 1.2초', 16, 'bad', True, 'end')
    for r in range(2):
        f.text(24, 105 + r * 38, f'연결 {r + 1}', 14)
        for c in range(4): bar(f, 100 + c * 149, 243 + c * 149, 84 + r * 38, 'API 대기', 'bad', size=13)
    f.text(24, 186, '트랜잭션 밖에서', 15, 'good', True); f.text(696, 186, '약 0.3초', 16, 'good', True, 'end')
    f.text(24, 221, '연결', 14); bar(f, 100, 112, 200, '', 'now'); f.text(122, 220, '금방 돌려줘요', 13); f.text(24, 255, '요청 8개', 14); bar(f, 100, 243, 236, 'API 대기', 'good', size=13); f.h = 276
    return f

@figure('jpa-25-5_짧게_둘로_나눠요')
def f():
    f = Figure('API는 두 트랜잭션 사이에서 불러요', 170, '짧은 트랜잭션으로 결제 요청을 저장하고 commit한 뒤, 트랜잭션 없이 외부 API를 부르고, 다시 짧은 트랜잭션으로 결과를 저장하는 그림')
    for i, (t, s, tone) in enumerate((('요청 저장', 'commit', 'main'), ('외부 API', '연결 0개', 'now'), ('결과 저장', 'commit', 'main'))):
        x = 24 + i * 238; f.box(x, 64, 196, 76, t, sub=s, tone=tone, size=17)
        if i: f.arrow(x - 42, 102, x - 2, 102)
    f.h = 158
    return f

@figure('jpa-25-6_남의_커밋이_보이는_때')
def f():
    f = Figure('두 조회 사이에 중앙역이 커밋됐어요', 196, 'READ COMMITTED는 두 번째 조회가 중앙역, REPEATABLE READ는 가람역이고, find로 받은 객체는 둘 다 가람역인 표')
    table(f, 24, 60, [('격리 수준', 212), ('첫 조회', 130), ('두 번째 조회', 160), ('find로 받은 객체', 170)], [
        ('READ COMMITTED', '가람역', '중앙역', '가람역'), ('REPEATABLE READ', '가람역', '가람역', '가람역')], tones={(0, 2): 'now'}, h=48)
    f.h = 192
    return f

# ---------------------------------------------------------------- 26장
@figure('jpa-26-1_버전이라는_도장')
def f():
    f = Figure('둘 다 버전 7을 읽었어요', 236, '두 사람이 모두 버전 7을 읽고, 먼저 온 UPDATE는 버전 7 조건에 맞아 1행을 바꾸고 버전 8로 만들고, 늦은 UPDATE는 버전 7이 없어 0행이라 실패하는 그림')
    for y, n, r, t, tone in ((62, '먼저', '1행', '성공', 'good'), (148, '나중', '0행', '예외', 'bad')):
        f.box(24, y, 100, 66, n, tone=tone, size=16); f.arrow(124, y + 33, 158, y + 33, tone=tone); f.box(160, y, 230, 66, 'UPDATE …', sub='where version_no = 7', size=15); f.arrow(390, y + 33, 424, y + 33, tone=tone); f.box(426, y, 84, 66, r, tone=tone, size=17)
        f.box(544, y, 152, 66, ('HELD·8' if y < 100 else '예외'), sub=('DB의 B17' if y < 100 else 'DB는 그대로'), tone=tone, size=17); f.arrow(510, y + 33, 542, y + 33, tone=tone)
    f.h = 228
    return f

@figure('jpa-26-2_내_객체와_DB')
def f():
    f = Figure('롤백은 자바 객체를 되돌리지 않아요', 196, '내 객체는 읽었을 때 AVAILABLE 7, hold 뒤 HELD 7, 실패 뒤에도 HELD 7이고, DB는 AVAILABLE 7에서 다른 사람이 바꾼 HELD 8이 된 표')
    table(f, 24, 60, [('', 132), ('읽은 때', 180), ('hold() 뒤', 180), ('실패한 뒤', 180)], [
        ('내 객체', 'AVAILABLE·7', 'HELD·7', 'HELD·7'), ('DB', 'AVAILABLE·7', 'HELD·8', 'HELD·8')], tones={(0, 3): 'bad', (1, 1): 'plain', (1, 2): 'now', (1, 3): 'now'}, h=48)
    f.h = 192
    return f

@figure('jpa-26-3_조용히_사라진_수정')
def f():
    f = Figure('둘 다 "가람역"에 덧붙였어요', 226, '다른 사람이 가람역에 3번 출구를 덧붙여 저장하고, 나는 옛 가람역에 공사 중을 덧붙여 저장해서 최종 이름에 3번 출구가 없는 그림')
    f.box(24, 106, 120, 56, '가람역', sub='둘 다 읽음', size=16)
    for y, t, s, tone in ((62, '가람역 3번 출구', '다른 사람', 'now'), (146, '가람역(공사 중)', '나', 'main')): f.arrow(144, 134, 214, y + 30); f.box(216, y, 206, 60, t, sub=s, tone=tone, size=15)
    f.arrow(422, 92, 486, 92, '1행'); f.arrow(422, 176, 486, 176, '1행'); f.empty(488, 62, 208, 60, '덮어써서 사라짐'); f.box(488, 146, 208, 60, '가람역(공사 중)', sub='최종 이름', tone='bad', size=15); f.h = 220
    return f

@figure('jpa-26-4_화면이_열려_있는_동안')
def f():
    f = Figure('읽은 요청과 저장하는 요청은 달라요', 180, '화면을 열 때 버전 7을 받고, 그사이 DB가 8이 되고, 저장 요청은 화면의 7과 지금의 8을 직접 비교해 거절하는 그림')
    for i, (t, s, tone) in enumerate((('화면 열기', '버전 7', 'main'), ('누군가 저장', '버전 8', 'now'), ('내 저장 요청', '7 ≠ 8', 'bad'), ('거절', '다시 읽어요', 'plain'))):
        x = 24 + i * 175; f.box(x, 66, 147, 74, t, sub=s, tone=tone, size=16)
        if i: f.arrow(x - 28, 103, x - 2, 103)
    f.h = 160
    return f

@figure('jpa-26-5_줄을_서서_최신_값')
def f():
    f = Figure('늦은 쪽은 기다렸다가 최신 값을 읽어요', 190, '먼저 온 트랜잭션이 행을 잠그고 HELD로 바꿔 commit할 때까지 늦은 트랜잭션은 기다렸다가 HELD 8을 읽는 그림')
    f.text(24, 88, '먼저', 15, 'main', True); bar(f, 90, 430, 64, '잠금, HELD로 바꿈', h=40, size=15); f.box(436, 64, 100, 40, 'commit', tone='good', size=15)
    f.text(24, 146, '나중', 15, 'now', True); bar(f, 130, 536, 122, '기다림', None, h=40); f.box(542, 122, 154, 40, 'HELD·8 읽음', tone='now', size=15); f.h = 180
    return f

@figure('jpa-26-6_조건을_단_한_문장')
def f():
    f = Figure('AVAILABLE이고 버전이 7이면 HELD로', 216, '같은 조건부 UPDATE 두 번 가운데 첫 번째는 1행을 바꾸고 두 번째는 0행이며 예외는 없는 그림')
    for y, t, r, s, tone in ((62, '첫 번째', '1행', '확보했어요', 'good'), (138, '두 번째', '0행', '예외는 없어요', 'bad')):
        f.box(24, y, 130, 58, t, size=16); f.arrow(154, y + 29, 202, y + 29); f.box(204, y, 260, 58, 'UPDATE … where …', size=15); f.arrow(464, y + 29, 512, y + 29, tone=tone); f.box(514, y, 182, 58, r, sub=s, tone=tone, size=17)
    f.h = 210
    return f

@figure('jpa-26-7_서로를_기다려요')
def f():
    f = Figure('반대 순서로 잠그면', 226, '한 트랜잭션은 B17을 쥐고 B18을 기다리고, 다른 트랜잭션은 B18을 쥐고 B17을 기다려 원이 생기는 그림')
    f.box(24, 62, 170, 60, '내 트랜잭션', tone='main', size=16); f.box(24, 150, 170, 60, '상대 트랜잭션', tone='now', size=16); f.box(546, 62, 150, 60, 'B17', size=17); f.box(546, 150, 150, 60, 'B18', size=17)
    f.arrow(194, 84, 544, 84, '쥐고 있음', tone='main'); f.arrow(194, 188, 544, 188, '쥐고 있음', tone='now'); f.arrow(194, 106, 544, 164, tone='bad'); f.arrow(194, 166, 544, 108, tone='bad'); f.text(370, 126, '기다림', 14, 'bad', True, 'middle'); f.h = 222
    return f

@figure('jpa-26-8_자식을_먼저_넣으면')
def f():
    f = Figure('승인을 넣으면 자전거에도 잠금이 걸려요', 236, '두 트랜잭션이 승인 행을 먼저 넣으면 MySQL은 부모 자전거에 공유 잠금을 둘 다 걸고, 둘 다 UPDATE에 필요한 배타 잠금을 기다려 교착이 나고, 자전거를 먼저 바꾸면 차례로 실행되는 그림')
    for y, a, b, c, d, tone in ((62, '승인 INSERT', '공유 잠금 둘', '자전거 UPDATE', '교착', 'bad'), (148, '자전거 UPDATE', '배타 잠금 하나', '승인 INSERT', '차례로', 'good')):
        for i, (t, w, x, k) in enumerate(((a, 160, 24, 'plain'), (b, 150, 208, 'now'), (c, 160, 382, 'plain'), (d, 130, 566, tone))):
            f.box(x, y, w, 62, t, tone=k, size=15)
            if i: f.arrow(x - 24, y + 31, x - 2, y + 31)
    f.h = 226
    return f

@figure('jpa-26-9_어디서_다시_하나')
def f():
    f = Figure('첫 시도가 진 뒤 다시 해요', 226, '같은 트랜잭션 안에서 다시 하면 1차 캐시의 HELD 객체를 받아 이미 확보됐다는 거짓 답이 나오고, 새 트랜잭션에서 다시 하면 DB의 AVAILABLE을 읽어 확보에 성공하는 그림')
    for y, t, s, v, r, tone in ((62, '같은 트랜잭션', '1차 캐시', 'HELD', '이미 확보됐어요?', 'bad'), (144, '새 트랜잭션', 'DB', 'AVAILABLE', '확보 성공', 'good')):
        f.box(24, y, 170, 62, t, tone=tone, size=16); f.arrow(194, y + 31, 256, y + 31); f.box(258, y, 190, 62, v, sub=s, size=16); f.arrow(448, y + 31, 510, y + 31, tone=tone); f.box(512, y, 184, 62, r, tone=tone, size=15)
    f.h = 220
    return f

# ---------------------------------------------------------------- 27장
@figure('jpa-27-1_컨텍스트를_지나쳐요')
def f():
    f = Figure('UPDATE 한 문장이 DB만 바꿔요', 210, '벌크 UPDATE는 영속성 컨텍스트를 지나쳐 DB의 요금을 900원으로 바꾸고, 영속성 컨텍스트의 R03 객체는 1000원 그대로인 그림')
    f.box(24, 122, 176, 64, '벌크 UPDATE', sub='요금 - 100', tone='main', size=16); f.panel(262, 58, 196, 92, '영속성 컨텍스트', 'rest'); f.box(276, 88, 168, 50, 'R03: 1,000원', tone='bad', size=16)
    f.arrow(200, 170, 516, 170, tone='main'); f.box(518, 96, 178, 90, 'R03: 900원', sub='DB', tone='good', size=17); f.h = 204
    return f

@figure('jpa-27-2_세_번_물었어요')
def f():
    f = Figure('DB는 900원이에요', 256, 'find는 SELECT 없이 1000원, JPQL 엔티티 조회는 SELECT가 나가고도 1000원, 값만 조회하면 900원, refresh하면 900원인 표')
    table(f, 24, 60, [('물은 방법', 332), ('SELECT', 160), ('답', 180)], [
        ('find', '안 나감', '1,000원'), ('JPQL로 엔티티 조회', '나감', '1,000원'), ('JPQL로 요금만 조회', '나감', '900원'), ('refresh', '나감', '900원')],
        tones={(0, 2): 'bad', (1, 2): 'bad', (2, 2): 'good', (3, 2): 'good'}, h=40)
    f.h = 254
    return f

@figure('jpa-27-3_되돌아간_요금')
def f():
    f = Figure('대여소만 바꿨는데 요금이 돌아갔어요', 236, '객체의 요금은 계속 1000원이고, DB의 요금은 벌크로 900원이 됐다가 대여소를 바꾼 객체의 UPDATE가 모든 열을 담아 다시 1000원이 되는 표')
    table(f, 24, 60, [('R03의 요금', 162), ('읽은 때', 150), ('벌크 뒤', 150), ('대여소를 바꾸고 커밋', 210)], [
        ('객체', '1,000', '1,000', '1,000'), ('DB', '1,000', '900', '1,000')], tones={(0, 2): 'now', (1, 2): 'good', (1, 3): 'bad'}, h=52)
    f.h = 202
    return f

@figure('jpa-27-4_비우기_전에_내보내요')
def f():
    f = Figure('아직 안 나간 "중앙역"이 있어요', 226, 'clear만 하면 바뀐 대여소 객체가 버려져 DB는 가람역이고, flush를 먼저 하면 중앙역이 저장된 뒤 벌크와 clear가 실행되는 그림')
    for y, ps, r, tone in ((62, (('벌크', 'main'), ('clear', 'bad')), '가람역', 'bad'), (144, (('flush', 'good'), ('벌크', 'main'), ('clear', 'rest')), '중앙역', 'good')):
        f.box(24, y, 130, 60, '중앙역', sub='객체', tone='now', size=16); x = 184
        for t, c in ps: f.arrow(x - 30, y + 30, x - 2, y + 30); f.box(x, y, 96, 60, t, tone=c, size=16); x += 126
        f.arrow(x - 30, y + 30, 560, y + 30); f.box(562, y, 134, 60, r, sub='DB', tone=tone, size=17)
    f.h = 220
    return f

@figure('jpa-27-5_버전이_그대로면')
def f():
    f = Figure('나는 버전 7을 읽어 뒀어요', 226, '벌크가 버전을 올리지 않으면 내 UPDATE의 버전 7 조건이 통과해 중간의 변경을 모르고, 버전을 8로 올리면 0행이라 예외가 나는 그림')
    for y, a, v, r, tone in ((62, 'update', '7 그대로', '통과, 모르고 덮어씀', 'bad'), (144, 'update versioned', '8로 올림', '예외로 알게 됨', 'good')):
        f.box(24, y, 178, 60, a, sub='벌크', tone='main', size=15); f.arrow(202, y + 30, 254, y + 30); f.box(256, y, 168, 60, v, sub='DB의 버전', size=16); f.arrow(424, y + 30, 476, y + 30, tone=tone); f.box(478, y, 218, 60, r, sub='내 UPDATE', tone=tone, size=15)
    f.h = 220
    return f
