"""2부(04~07장)의 그림. 값은 _실습/기록/mysql/04-*.txt ~ 07-*.txt에서 옮겼어요."""
from jpa_fig import TONES, Figure, bar, figure, end, mark, obj, pairs, table

# ---------------------------------------------------------------- 04장
@figure('jpa-04-1_키로_찾는_목록')
def f():
    f = Figure('두 번째 find는 DB까지 가지 않아요', 262, '처음 find는 영속성 컨텍스트에 없어서 DB에 SELECT를 보내고, 두 번째 find는 목록에 있는 같은 객체를 돌려받는 그림')
    f.box(24, 92, 150, 44, '처음 find', tone='main'); f.box(24, 164, 150, 44, '다시 find', tone='good')
    f.panel(214, 60, 270, 172, '영속성 컨텍스트', 'plan')
    table(f, 230, 100, [('키', 84), ('객체', 154)], [('A/S1', '가람역 객체')], tones={(0, 1): 'plan'}, h=44)
    f.arrow(174, 114, 228, 114, tone='main'); f.arrow(486, 124, 544, 124, tone='main'); f.text(515, 112, 'SELECT', 13, 'main', True, 'middle')
    f.arrow(174, 186, 300, 186, tone='good'); f.arrow(300, 186, 300, 174, tone='good'); f.text(312, 204, '있으니 여기서 끝', 14, 'good', True)
    table(f, 546, 100, [('station', 150)], [('A/S1 가람역',)], h=44); f.h = 250
    return f

@figure('jpa-04-2_엔티티의_네_가지_상태')
def f():
    f = Figure('관리 상태만 지켜봐요', 282, '비영속은 persist로 관리가 되고, 관리는 detach나 clear나 트랜잭션 끝으로 준영속이 되고, remove로 삭제 상태가 되며, 준영속에서 관리로 되돌아가는 화살표는 없는 그림')
    f.box(24, 80, 150, 60, '비영속', sub='new로 만든 직후', tone='rest'); f.box(284, 80, 150, 60, '관리', sub='지켜보는 중', tone='main'); f.box(546, 80, 150, 60, '준영속', sub='이제 안 지켜봄', tone='rest', dashed=True)
    f.box(284, 200, 150, 54, '삭제', sub='지우기로 표시', tone='bad')
    f.arrow(174, 110, 282, 110); f.text(228, 100, 'persist', 14, 'main', True, 'middle')
    f.arrow(434, 110, 544, 110); f.text(489, 100, 'detach', 14, 'rest', True, 'middle'); f.text(489, 130, '트랜잭션 끝', 13, 'rest', False, 'middle')
    f.arrow(340, 140, 340, 198, tone='bad'); f.text(330, 175, 'remove', 14, 'bad', True, 'end'); f.arrow(380, 198, 380, 142); f.text(390, 175, 'persist', 14, 'main', True)
    f.h = 276
    return f

@figure('jpa-04-3_표는_새_이름_객체는_옛_이름')
def f():
    f = pairs('표에는 이미 새 이름이 있어요', '다른 요청이 표의 이름을 바꾸고 커밋한 뒤, JPQL로 엔티티를 받으면 옛 이름, 이름만 받으면 새 이름, refresh하면 새 이름이 보이는 그림', ('받는 방법', '실제 코드', '보이는 이름'), [
        (1, '엔티티로 받기', '[[select s]] from Station s …', '가람역\n옛 이름', 'bad'), (2, '이름만 받기', '[[select s.nameKo]] from Station s …', '새 이름', 'good'), (3, '다시 채우기', 'em.[[refresh]](first)', '새 이름', 'good')])
    return f

@figure('jpa-04-4_키만_든_대리_객체')
def f():
    f = Figure('값을 읽는 순간에야 SELECT가 나가요', 230, 'getReference 직후에는 번호만 있고 이름은 비어 있으며 SELECT 0번, getId 뒤에도 0번, getNameKo를 부르면 SELECT 1번이 나가고 이름이 채워지는 그림')
    for i, (code, name, n, t) in enumerate((('getReference(…)', ('이름 = 아직 모름', 'rest'), 'SELECT 0번', 'rest'), ('ref.getId()', ('이름 = 아직 모름', 'rest'), 'SELECT 0번', 'rest'), ('ref.getNameKo()', ('이름 = 가람역', 'good'), 'SELECT 1번', 'now'))):
        x = 24 + i * 234
        f.code(x + 2, 76, code, 'main', room=200); obj(f, x, 90, 204, '프록시' if i < 2 else '프록시 (채워짐)', ['번호 = A/S1', name], tone='main' if i == 2 else 'rest', dashed=i < 2)
        f.text(x + 102, 202, n, 15, t, True, 'middle')
        if i: f.arrow(x - 28, 134, x - 2, 134)
    f.h = 222
    return f

# ---------------------------------------------------------------- 05장
@figure('jpa-05-1_save는_갈림길이에요')
def f():
    f = Figure('save 하나에 길이 둘 있어요', 268, 'save는 비어 있으면 persist로 가서 INSERT하고 넘긴 객체를 관리하며, 채워져 있으면 merge로 가서 SELECT부터 하고 다른 객체를 돌려주는 그림')
    f.box(24, 112, 150, 66, 'save(…)', sub='키나 버전이 비었나?', tone='rest')
    f.arrow(174, 132, 252, 102, tone='good'); f.arrow(174, 158, 252, 190, tone='now'); f.text(206, 102, '비었음', 14, 'good', True, 'middle'); f.text(206, 204, '채워짐', 14, 'now', True, 'middle')
    for y, t, s, r, c in ((72, 'persist', 'INSERT', '넘긴 객체를 관리', 'good'), (164, 'merge', 'SELECT부터', '다른 객체를 돌려줌', 'now')):
        f.box(254, y, 130, 56, t, tone=c); f.arrow(384, y + 28, 418, y + 28); f.box(420, y, 116, 56, s, tone='plain', size=15); f.text(552, y + 34, r, 14, c, True)
    f.h = 246
    return f

@figure('jpa-05-2_새것인지_보는_순서')
def f():
    f = Figure('처음 해당하는 규칙 하나만 써요', 288, 'Persistable을 구현했으면 isNew에게 묻고, 아니면 null이 될 수 있는 버전이 비었는지 보고, 그것도 없으면 키가 비었는지 보는 순서')
    for i, (q, a, c) in enumerate((('Persistable을 구현했나', 'isNew()의 대답', 'plan'), ('null이 될 수 있는 버전이 있나', '버전이 null이면 새것', 'main'), ('나머지', '키가 null이면 새것', 'now'))):
        y = 62 + i * 70
        f.box(24, y, 330, 48, q, tone='rest', size=15)
        f.arrow(354, y + 24, 416, y + 24, tone=c); f.text(385, y + 16, '예' if i < 2 else '', 13, c, True, 'middle'); f.box(418, y, 278, 48, a, tone=c, size=15)
        if i < 2: f.arrow(189, y + 48, 189, y + 68); f.text(202, y + 64, '아니요', 13, 'rest')
    f.h = 266
    return f

@figure('jpa-05-3_새로_만들려다_덮어썼어요')
def f():
    f = pairs('이미 있는 번호로 새 대여소를 등록하면', '이미 있는 A/S1을 save하면 가람역이라는 이름이 덮어써지고, 이미 있는 A/S2를 persist하면 기본키 중복 오류가 나고 도서관이 그대로 남는 그림', ('부른 것', '새로 만든 객체', '표의 이름'), [
        (1, 'save', 'new Station(… [["S1"]] …)', '가람역이\n사라졌어요', 'bad'), (2, 'persist', 'new Station(… [["S2"]] …)', '도서관 그대로\n중복 오류', 'good')])
    return f

@figure('jpa-05-4_돌려받은_객체를_버리면')
def f():
    f = Figure('넘긴 객체를 고치면 저장되지 않아요', 262, 'save에 넘긴 input은 관리되지 않아 중앙 시장이라는 이름이 버려지고, 돌려받은 saved의 시장이라는 이름이 표에 저장되는 그림')
    obj(f, 24, 90, 170, 'input', [('이름 = 중앙 시장', 'bad'), '관리하지 않음'], tone='rest', dashed=True); f.arrow(194, 130, 262, 130, '시장', tone='main')
    f.panel(264, 58, 208, 146, '영속성 컨텍스트', 'plan'); obj(f, 278, 92, 180, 'saved', [('이름 = 시장', 'main'), '관리함'])
    f.arrow(472, 130, 526, 130, tone='good'); table(f, 528, 90, [('번호', 58), ('이름', 110)], [('S8', '시장')], tones={(0, 1): 'good'}, h=44); f.h = 226
    return f

# ---------------------------------------------------------------- 06장
@figure('jpa-06-1_UPDATE가_나가는_줄')
def f():
    f = Figure('값을 바꾼 줄에는 SQL이 없어요', 288, 'rename을 부른 줄에는 SQL이 없고, 다른 대여소를 find하면 SELECT만 나가며, 같은 표를 읽는 조회 직전에 UPDATE가 나간 뒤 SELECT가 나가는 그림')
    f.text(24, 72, '코드', 14, 'rest', True); f.text(450, 72, '그때 나간 SQL', 14, 'rest', True)
    for i, (c, s, t) in enumerate((('….[[rename]]("새 이름");', ('없음',), 'rest'), ('em.find(…)', ('SELECT',), 'rest'), ('em.createQuery("… from Station s …")', ('UPDATE', 'SELECT'), 'now'), ('', ('commit',), 'rest'))):
        y = 82 + i * 46
        f.box(24, y, 400, 38, '' if c else '트랜잭션 끝', size=14); f.arrow(424, y + 19, 448, y + 19)
        if c: f.code(36, y + 24, c, 'main', room=380)
        for k, v in enumerate(s): f.box(450 + k * 118, y, 110, 38, v, tone=t if v == 'UPDATE' else 'plain', size=14)
    f.h = 280
    return f

@figure('jpa-06-2_처음_값과_비교해요')
def f():
    f = Figure('몇 번 바꿨는지가 아니라 결과를 비교해요', 254, '읽기만 하거나 같은 이름을 다시 넣거나 바꿨다 되돌리면 처음 값과 같아서 UPDATE가 0번이고, 세 번 바꾸면 마지막 값이 달라서 UPDATE가 1번인 표')
    table(f, 24, 60, [('한 일', 210), ('처음 값 (스냅샷)', 170), ('flush할 때 값', 162), ('UPDATE', 130)], [
        ('읽기만 함', '가람역', '가람역', '0번'), ('같은 이름을 다시 넣음', '가람역', '가람역', '0번'), ('바꿨다가 되돌림', '가람역', '가람역', '0번'), ('세 번 바꿈', '가람역', '3차', '1번')],
        tones={(3, 1): 'main', (3, 2): 'main', (3, 3): 'now'}, h=36)
    f.h = 246
    return f

@figure('jpa-06-3_JDBC는_돌아서_가요')
def f():
    f = Figure('JDBC는 영속성 컨텍스트를 지나지 않아요', 262, '영속성 컨텍스트에는 새 이름이 있지만 아직 내보내지 않아서, 표를 바로 읽는 JdbcTemplate은 가람역을 읽는 그림')
    f.box(24, 80, 150, 46, 'JPQL', tone='good'); f.box(24, 178, 150, 46, 'JdbcTemplate', tone='bad')
    f.panel(236, 60, 216, 92, '영속성 컨텍스트', 'plan'); f.text(252, 124, '이름 = 새 이름', 15, 'main', True)
    f.arrow(174, 103, 234, 103, tone='good'); f.arrow(452, 103, 536, 103, 'UPDATE', tone='now'); f.arrow(174, 201, 600, 201, tone='bad'); f.arrow(600, 201, 600, 160, tone='bad')
    table(f, 538, 80, [('표의 이름', 158)], [('가람역',)], h=44); f.text(330, 192, '옛 이름이 읽혀요', 14, 'bad', True, 'middle'); f.h = 244
    return f

@figure('jpa-06-4_flush가_일어나는_세_때')
def f():
    f = Figure('셋 중 하나라도 일어나면 내보내요', 246, 'em.flush를 직접 부를 때, 커밋 직전, 결과에 영향받는 쿼리 직전에 flush가 일어나 비교하고 SQL을 보내지만 아직 확정 전인 그림')
    for i, t in enumerate(('em.flush()를 부를 때', '커밋 직전', '영향받는 쿼리 직전')):
        f.box(24, 62 + i * 54, 216, 42, t, tone='main', size=15); f.arrow(240, 83 + i * 54, 300, 137 - (1 - i) * 14)
    f.box(302, 104, 168, 66, 'flush', sub='비교하고 SQL 보내기', tone='now'); f.arrow(470, 137, 526, 137); f.box(528, 104, 168, 66, 'DB', sub='아직 확정 전', tone='rest'); f.h = 232
    return f

@figure('jpa-06-5_코드_순서와_SQL_순서')
def f():
    f = Figure('지우기를 먼저 썼는데 넣기가 먼저 나갔어요', 246, '코드는 A-1 보관함을 지우고 새로 만드는 순서지만, SQL은 INSERT가 먼저 나가서 A-1 중복 오류가 나는 그림')
    f.text(24, 74, '코드에 쓴 순서', 14, 'rest', True); f.text(400, 74, '실제로 나간 SQL', 14, 'rest', True)
    f.box(24, 86, 296, 46, 'remove(1번, A-1)', tone='bad', size=15); f.box(24, 146, 296, 46, 'persist(2번, A-1)', tone='main', size=15)
    f.box(400, 86, 296, 46, 'INSERT 2번, A-1', sub='중복 오류', tone='main', size=15); f.box(400, 146, 296, 46, 'DELETE 1번', sub='나가지 못함', tone='rest', size=15, dashed=True)
    f.arrow(320, 169, 398, 116, tone='main'); f.arrow(320, 109, 398, 162, tone='bad'); f.h = 216
    return f

# ---------------------------------------------------------------- 07장
@figure('jpa-07-1_비우기와_내보내기의_순서')
def f():
    f = Figure('먼저 비우면 바꾼 이름도 사라져요', 246, 'rename 다음에 clear를 먼저 부르면 UPDATE가 0번이고 표에는 가람역이 남으며, flush를 먼저 부르면 UPDATE가 1번이고 새 이름이 저장되는 그림')
    for i, (a, b, ta, tb, n, r, t) in enumerate((('clear', 'flush', 'bad', 'rest', 'UPDATE 0번', '가람역', 'bad'), ('flush', 'clear', 'now', 'rest', 'UPDATE 1번', '새 이름', 'good'))):
        y = 72 + i * 84
        f.box(24, y, 120, 50, 'rename', tone='main'); f.arrow(144, y + 25, 172, y + 25); f.box(174, y, 110, 50, a, tone=ta); f.arrow(284, y + 25, 312, y + 25); f.box(314, y, 110, 50, b, tone=tb)
        f.text(490, y + 30, n, 15, t, True, 'middle'); f.arrow(546, y + 25, 562, y + 25, tone=t); f.box(564, y, 132, 50, r, sub='표의 이름', tone=t)
    f.h = 230
    return f

@figure('jpa-07-2_무엇을_어디까지_버리나')
def f():
    f = Figure('도구마다 손대는 범위가 달라요', 272, 'detach는 s1 하나만 관리에서 빼고, clear는 둘 다 빼며, refresh는 s3를 관리한 채 표의 값인 시청으로 덮어쓰는 그림')
    for i, (t, a, b) in enumerate((('detach(s1)', ('s1', False), ('s2', True)), ('clear()', ('s1', False), ('s2', False)))):
        x = 24 + i * 228; f.panel(x, 60, 212, 178, t, 'bad')
        for k, (n, on) in enumerate((a, b)):
            f.box(x + 16, 102 + k * 62, 180, 50, n, sub='관리함' if on else '잊음', tone='main' if on else 'rest', dashed=not on)
    f.panel(480, 60, 216, 178, 'refresh(s3)', 'good'); f.box(496, 102, 184, 50, '잘못 입력한 이름', tone='rest', size=15, dashed=True); f.arrow(588, 152, 588, 172, tone='good'); f.box(496, 174, 184, 50, '시청', sub='표의 값, 관리함', tone='good'); f.h = 256
    return f

@figure('jpa-07-3_롤백은_표만_되돌려요')
def f():
    f = Figure('롤백한 뒤', 208, '롤백하면 표의 이름은 가람역으로 돌아가지만 자바 객체에는 취소될 이름이 그대로 남아 있는 그림')
    obj(f, 24, 74, 260, 'Station', [('이름 = 취소될 이름', 'bad'), '관리하지 않음'], tone='rest', dashed=True); f.text(362, 124, '≠', 24, 'bad', True, 'middle')
    table(f, 436, 82, [('번호', 90), ('이름', 170)], [('S1', '가람역')], tones={(0, 1): 'good'}, h=44); f.h = 186
    return f

@figure('jpa-07-4_낡은_값이_되돌아왔어요')
def f():
    f = Figure('민수가 건드리지 않은 전화번호가 되돌아갔어요', 246, '민수가 화면을 연 뒤 지우가 전화번호를 9999로 바꾸고, 민수가 제목만 고쳐 통째로 merge하자 표의 전화번호가 0001로 되돌아가는 시간표')
    table(f, 24, 60, [('일어난 일', 280), ('민수 화면의 전화', 196), ('표의 전화', 196)], [
        ('민수가 수정 화면을 엶', '…0001', '…0001'), ('지우가 전화를 바꾸고 커밋', '…0001 (낡음)', '…9999'), ('민수가 제목만 고쳐 통째로 merge', '…0001 (낡음)', '…0001')],
        tones={(1, 1): 'now', (1, 2): 'good', (2, 1): 'now', (2, 2): 'bad'}, h=42)
    f.h = 230
    return f

@figure('jpa-07-5_저장하는_방법과_남은_전화번호')
def f():
    f = pairs('저장하는 방법에 따라 남은 전화번호', '화면 값을 통째로 merge하면 옛 번호, 전화번호를 빠뜨리고 merge하면 빈 값, 찾아서 제목만 바꾸면 지우가 바꾼 새 번호가 남는 그림', ('한 일', '실제 코드', '표의 전화'), [
        (1, '통째로 merge', 'em.[[merge]](new Guide(…))', '…0001\n옛 번호', 'bad'), (2, '번호 없이 merge', 'em.[[merge]](new Guide(…, [[null]]))', '빈 값', 'bad'), (3, '제목만 바꾸기', 'em.find(…).[[changeTitle]](…)', '…9999\n지켜졌어요', 'good')])
    return f
