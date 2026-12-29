"""9부(32~35장)의 그림. 값은 _실습/기록/mysql/32-*.txt ~ 34-*.txt에서 옮겼어요."""
from jpa_fig import TONES, Figure, bar, figure, end, mark, obj, pairs, table

@figure('jpa-32-1_대여마다_한_줄로_줄여요')
def f():
    f = Figure('붙이기 전에 줄이면 요금을 한 번만 더해요', 424, '대여에 결제를 바로 붙이면 다섯 줄이 되어 청구가 3,500원, 결제를 대여마다 한 줄로 줄인 다음 붙이면 네 줄이고 청구가 2,500원인 그림')
    f.panel(24, 58, 324, 272, '결제를 바로 붙임: 5줄', 'bad'); f.panel(372, 58, 324, 272, '결제를 먼저 더하고 붙임: 4줄', 'good')
    table(f, 40, 98, [('대여', 60), ('요금', 86), ('낸 돈', 146)], [('R02', '1,000', '600'), ('R02', '1,000', '400'), ('R03', '1,000', '1,000'), ('R04', '500', '200'), ('R05', '0', None)], tones={(0, 1): 'bad', (1, 1): 'bad'})
    f.text(40, 312, '청구 3,500원', 16, 'bad', True)
    table(f, 388, 98, [('대여', 60), ('요금', 86), ('낸 돈', 146)], [('R02', '1,000', '1,000'), ('R03', '1,000', '1,000'), ('R04', '500', '200'), ('R05', '0', '0')], tones={0: 'good'})
    f.text(388, 312, '청구 2,500원', 16, 'good', True)
    f.h = 350
    return f

@figure('jpa-32-2_조회_셋이_받은_줄')
def f():
    return pairs('자바에서 합치기: 한 줄의 뜻이 분명한 조회 셋', '대여소 조회는 4줄, 반납한 대여 조회는 4줄, 대여별 결제 합 조회는 3줄을 받은 그림', ('묻는 것', '실제로 나간 SQL', '받은 줄'), [
        ('', '대여소', 'from station s1_0\nwhere [[s1_0.tenant_id=?]]', '4줄\n한 줄 = 대여소', 'main'),
        ('', '반납한 대여', "from rental r1_0\nwhere … and [[r1_0.ride_state='CLOSED']] …", '4줄\n한 줄 = 대여', 'main'),
        ('', '낸 돈의 합', 'select …,[[sum(pa1_0.amount_krw)]]\nfrom payment_attempt pa1_0\n…\n[[group by r1_0.rental_id,r1_0.tenant_id]]', '3줄\n한 줄 = 낸 적 있는\n대여', 'main'),
    ])

@figure('jpa-32-3_두_방법은_더하는_자리가_달라요')
def f():
    f = Figure('두 방법은 더하는 자리가 달라요', 408, '자바에서 합치는 방법은 조회 세 번으로 11줄을 받아 자바가 합치고, DB에서 합치는 방법은 SQL 하나로 합쳐 5줄만 받는 그림')
    for x, t, tone in ((24, '자바에서 합치기', 'main'), (372, 'DB에서 합치기', 'shared')): f.panel(x, 58, 324, 276, t, tone)
    for i, (n, w) in enumerate((('대여소', 4), ('반납한 대여', 4), ('대여별 결제 합', 3))):
        y = 98 + i * 42; f.text(40, y + 21, n, 14, 'plain'); f.box(168, y, w * 40, 32, f'{w}줄', tone='main', size=14)
    f.box(40, 230, 292, 40, '대여소마다 더하기', tone='main'); f.text(40, 296, 'SQL 3번, 받은 줄 11', 15, 'main', True); f.text(40, 320, '대여가 늘면 받는 줄도 늘어요', 14)
    f.box(388, 98, 292, 74, '결제를 줄이고, 붙이고, 더하기', sub='WITH target, paid …', tone='shared', size=14)
    f.text(388, 209, '결과', 14, 'plain'); f.box(450, 188, 200, 32, '5줄', tone='shared', size=14); f.text(388, 250, '대여소 4줄 + 합계 1줄', 14, 'rest'); f.text(388, 296, 'SQL 1번, 받은 줄 5', 15, 'shared', True); f.text(388, 320, '대여가 늘어도 받는 줄은 그대로예요', 14)
    f.h = 354
    return f

@figure('jpa-32-4_이용자_수는_더하면_안_돼요')
def f():
    f = Figure('대여소별 이용자 2명과 2명을 더하면 4명이 아니라 3명', 330, '가람역의 이용자 U1, U2와 도서관의 이용자 U1, U3에서 U1이 겹쳐 지역 전체는 세 명인 그림')
    f.box(60, 72, 330, 150, '', tone='main'); f.box(250, 86, 410, 122, '', tone='shared')
    f.text(76, 98, 'S1 가람역: 2명', 14, 'main', True); f.text(644, 110, 'S2 도서관: 2명', 14, 'shared', True, 'end')
    f.box(110, 130, 90, 48, 'U2', tone='main', size=16); f.box(275, 130, 90, 48, 'U1', tone='now', size=16); f.box(470, 130, 90, 48, 'U3', tone='shared', size=16)
    f.text(320, 200, '두 곳에서 탔어요', 13, 'now', True, 'middle')
    f.text(360, 250, 'A 지역 전체: U1, U2, U3 = 3명', 16, 'good', True, 'middle')
    f.h = 276
    return f

@figure('jpa-32-5_조회_사이에_끼어든_커밋')
def f():
    f = Figure('조회 세 번 사이에 다른 요청이 커밋하면', 340, '보고서가 대여를 읽은 뒤 다른 요청이 반납과 결제를 커밋하면, READ COMMITTED에서는 결제만 바뀐 뒤의 값이라 미수가 0원이 되고 REPEATABLE READ에서는 300원인 시간표')
    f.text(24, 100, '보고서', 15, 'plain', True); bar(f, 110, 210, 76, '대여소', 'main', 38); bar(f, 218, 318, 76, '대여', 'main', 38); bar(f, 560, 696, 76, '결제', 'main', 38)
    f.text(24, 154, '다른 요청', 15, 'plain', True); f.box(338, 128, 190, 44, '반납하고 결제', tone='shared', size=14)
    f.line(540, 64, 540, 184, 'shared', True); f.text(546, 180, '커밋', 13, 'shared', True)
    f.text(24, 226, 'READ COMMITTED', 14, 'plain', True); f.box(190, 206, 236, 32, '대여는 바뀌기 전', tone='rest', size=14); f.box(434, 206, 140, 32, '결제는 바뀐 뒤', tone='shared', size=14); f.text(590, 228, '미수 0원', 15, 'bad', True)
    f.text(24, 272, 'REPEATABLE READ', 14, 'plain', True); f.box(190, 252, 384, 32, '둘 다 바뀌기 전', tone='rest', size=14); f.text(590, 274, '미수 300원', 15, 'good', True)
    f.h = 306
    return f

def hbars(f, y, rows, x=190, full=330, h=30, gap=10, unit='ms', name=24):
    """값에 비례하는 가로 막대. rows: (이름, 값, 막대 끝에 쓸 말, 색). 맨 아래 y를 돌려줘요."""
    top = max(r[1] for r in rows)
    for label, value, text, tone in rows:
        f.text(name, y + h / 2 + 5, label, 14, 'plain', True, room=x - name - 8)
        w = max(3, full * value / top)
        line, fill, _ = TONES[tone]
        f.shapes.append(f'<rect x="{x:g}" y="{y:g}" width="{w:g}" height="{h:g}" rx="4" fill="{fill}" stroke="{line}" stroke-width="1.5"/>')
        f.text(x + w + 10, y + h / 2 + 5, text, 14, tone, True)
        y += h + gap
    return y

@figure('jpa-32-6_세_길로_구한_답')
def f():
    f = Figure('다른 길로 구해도 답이 같아야 해요', 246, '자바에서 합친 결과, DB에서 합친 결과, 손으로 정한 답과 검산용 SQL의 결과를 모든 줄과 칸에서 비교하는 그림')
    for i, (t, sub, tone) in enumerate((('자바에서 합치기', '조회 셋', 'main'), ('DB에서 합치기', 'SQL 하나', 'main'), ('정답', '손 계산, 검산용 SQL', 'good'))):
        y = 58 + i * 58; f.box(24, y, 250, 48, t, sub=sub, tone=tone, size=15); f.arrow(276, y + 24, 428, 140 + (i - 1) * 16)
    f.box(432, 104, 264, 72, '모든 줄과 칸이 같은가요?', tone='now', size=16)
    f.h = 236
    return f

@figure('jpa-33-1_같은_500건을_만드는_네_방법')
def f():
    f = Figure('같은 500건을 네 방법으로 만들었어요', 2000, '정답과 같은 것을 확인한 네 방법으로 500건을 만드는 데 지연 로딩 189.3ms, 배치 로딩 24.5ms, 번호 먼저 21.8ms, 전용 DTO 8.9ms가 걸린 막대그래프')
    f.box(24, 56, 672, 36, '✓ 네 방법의 결과가 모두 정답과 같은지 먼저 확인했어요', tone='good', size=14)
    f.text(24, 116, '방법', 13, 'rest'); f.text(190, 116, '걸린 시간 (MySQL 8.4, 중앙값)', 13, 'rest')
    y = hbars(f, 126, [('지연 로딩', 189.3, '189.3ms · SQL 502번', 'bad'), ('배치 로딩', 24.5, '24.5ms · SQL 6번', 'main'), ('번호 먼저', 21.8, '21.8ms · SQL 2번', 'main'), ('전용 DTO', 8.9, '8.9ms · SQL 1번', 'good')], full=310)
    return end(f, y + 4)

@figure('jpa-33-2_네_방법이_보낸_SQL')
def f():
    return pairs('첫 20건을 만들려고 보낸 SQL', '지연 로딩은 22번, 배치 로딩과 번호 먼저는 2번, 전용 DTO는 1번 SQL을 보낸 그림', ('조회 방법', '결제를 읽는 SQL', '모두 몇 번'), [
        ('', '지연 로딩', 'from payment_attempt a1_0\nwhere … in [[((?,?))]]', '22번\n목록 1, 대여소 1,\n결제 20', 'bad'),
        ('', '배치 로딩', 'from payment_attempt a1_0\nwhere … in [[((?,?),(?,?),(?,?)]],…', '2번\n목록 1, 결제 1', 'main'),
        ('', '번호 먼저', 'left join payment_attempt a1_0 …\nwhere … in [[((?,?),(?,?),(?,?)]],…', '2번\n번호 1, 상세 1', 'main'),
        ('', '전용 DTO', 'select … [[(select sum(pa1_0.amount_krw)]]\nfrom payment_attempt pa1_0', '1번\n화면에 쓸 값만', 'good'),
    ])

@figure('jpa-33-3_같은_시각이_쪽의_끝에_걸리면')
def f():
    f = Figure('첫 쪽이 12:32에 시작한 두 건 사이에서 끝났어요', 330, '첫 쪽의 마지막 R037753과 다음 건 R037752의 시각이 같아서, 시각만 넘기면 R037752를 건너뛰고 시각과 번호를 함께 넘기면 이어지는 그림')
    cols = [('시작', 84), ('번호', 106)]
    table(f, 24, 104, cols, [('12:34', 'R037754'), ('12:32', 'R037753')], '첫 쪽의 끝', tones={1: 'main'})
    f.panel(252, 60, 212, 214, '시각만 넘기면', 'bad'); f.panel(484, 60, 212, 214, '번호까지 넘기면', 'good')
    table(f, 262, 104, cols, [('12:30', 'R037751'), ('12:28', 'R037749')]); f.text(262, 222, '✕ R037752가 빠짐', 14, 'bad', True); f.text(262, 250, '전체에서 84건', 14, 'bad')
    table(f, 494, 104, cols, [('12:32', 'R037752'), ('12:30', 'R037751')], tones={0: 'good'}); f.text(494, 222, '✓ 그대로 이어짐', 14, 'good', True); f.text(494, 250, '전체 3,024건', 14, 'good')
    f.h = 296
    return f

@figure('jpa-33-4_필요한_20건을_위해_읽은_줄')
def f():
    f = Figure('첫 20건을 찾으려고 DB가 읽은 줄', 404, 'PostgreSQL은 처음에 대여 10만 줄과 결제 200만 줄을 읽어 141.0ms였고 결제 인덱스 뒤 11.1ms, 목록 인덱스 뒤 1.7ms였으며 MySQL은 8만 줄에서 20줄로 줄어 27.7ms에서 2.5ms가 된 표')
    cols = [('인덱스', 212), ('대여', 142), ('결제', 160), ('시간', 158)]
    table(f, 24, 80, cols, [('외래 키용(자동)', '80,000', '22', '27.7ms'), ('+ 대여 목록용', '20', '22', '2.5ms')], 'MySQL 8.4', tones={(0, 1): 'bad', 1: 'good'}, h=32)
    table(f, 24, 206, cols, [('기본 키뿐', '100,000', '2,000,000', '141.0ms'), ('+ 결제 찾기용', '100,000', '22', '11.1ms'), ('+ 대여 목록용', '20', '22', '1.7ms')], 'PostgreSQL 17', tones={(0, 1): 'bad', (0, 2): 'bad', (1, 1): 'bad', (1, 2): 'good', 2: 'good'}, h=32)
    f.h = 346
    return f

@figure('jpa-33-5_건너뛴_줄도_모두_읽어요')
def f():
    f = Figure('3,000건 뒤의 20건을 가져오는 두 방법', 300, 'offset은 3,020줄을 읽어 10.8ms, 이어 읽기는 20줄만 읽어 1.6ms가 걸린 그림')
    f.text(24, 84, '앞에서 3,000건을 세고 버리기 (offset)', 14, 'bad', True)
    f.box(24, 96, 560, 36, '읽고 버린 3,000줄', tone='bad', size=14); f.box(586, 96, 12, 36, '', tone='good'); f.text(610, 119, '10.8ms', 15, 'bad', True)
    f.text(24, 172, '마지막 줄 다음부터 이어 읽기', 14, 'good', True)
    f.box(24, 184, 560, 36, '읽지 않고, 인덱스에서 그 자리로 바로 가요', tone='rest', size=14); f.box(586, 184, 12, 36, '', tone='good'); f.text(610, 207, '1.6ms', 15, 'good', True)
    f.text(592, 158, '돌려줄 20줄', 13, 'good', False, 'middle')
    f.h = 240
    return f

@figure('jpa-33-6_시간은_비슷하고_메모리만_줄어요')
def f():
    f = Figure('100일 치 통계: 대여 7만 2천 건', 2000, 'DTO 조합은 136,002줄을 받아 622.5ms와 107,754KB, SQL 집계는 3줄을 받아 1,007.4ms와 38KB를 쓴 막대그래프')
    f.text(24, 78, '걸린 시간 (MySQL 8.4, 중앙값)', 14, 'rest', True)
    y = hbars(f, 90, [('자바에서 합치기', 622.5, '622.5ms', 'good'), ('DB에서 합치기', 1007.4, '1,007.4ms', 'bad')])
    f.text(24, y + 24, '앱이 할당한 메모리', 14, 'rest', True)
    y = hbars(f, y + 36, [('자바에서 합치기', 107754, '107,754KB', 'bad'), ('DB에서 합치기', 38, '38KB', 'good')])
    return end(f, y + 6)

@figure('jpa-33-7_하나씩_바꿔_본_저장')
def f():
    f = Figure('2만 건 저장: 한 번에 하나씩만 바꿨어요', 2000, '기준 430ms, 묶지 않음 3,749ms, IDENTITY 4,428ms, 100건마다 커밋 732ms, 배치 1,000 270ms, 비우기 간격은 차이가 거의 없는 막대그래프')
    f.text(24, 76, '기준: 100건씩 묶기, 1,000건마다 비우기, 커밋 한 번, 번호는 직접 정함', 13, 'rest')
    y = hbars(f, 90, [('기준', 430, '430ms', 'main'), ('묶지 않음', 3749, '3,749ms', 'bad'), ('IDENTITY 번호', 4428, '4,428ms', 'bad'), ('100건마다 커밋', 732, '732ms', 'now'), ('1,000건마다 커밋', 441, '441ms', 'main'), ('1,000건씩 묶기', 270, '270ms', 'good'), ('100건마다 비우기', 421, '421ms', 'main'), ('안 비우기', 451, '451ms', 'main')], h=26, gap=9)
    return end(f, y + 2)

@figure('jpa-34-1_경쟁과_재전송')
def f():
    f = Figure('두 요청이 왔는데, 하나는 경쟁이고 하나는 재전송이에요', 396, '왼쪽은 U1과 U2가 B17을 두고 겨뤄 한 명만 승인되고, 오른쪽은 U1이 같은 키로 두 번 보내 둘 다 같은 승인 R1을 받는 그림')
    f.panel(24, 58, 324, 262, '다른 사람의 경쟁', 'shared'); f.panel(372, 58, 324, 262, '같은 사람의 재전송', 'main')
    for x, a, b, ra, rb, ta, tb in ((40, 'U1, 키 k1', 'U2, 키 k2', '201 승인 R1', '409 이미 확보됨', 'good', 'bad'), (388, 'U1, 키 k1', 'U1, 키 k1', '201 승인 R1', '201 승인 R1', 'good', 'good')):
        f.box(x, 98, 116, 46, a, tone='plain', size=14); f.box(x, 160, 116, 46, b, tone='plain', size=14)
        f.arrow(x + 116, 121, x + 148, 121); f.arrow(x + 116, 183, x + 148, 183)
        f.box(x + 150, 98, 142, 46, ra, tone=ta, size=14); f.box(x + 150, 160, 142, 46, rb, tone=tb, size=14)
    for x, t in ((40, '커밋된 것'), (388, '커밋된 것')):
        f.text(x, 236, t, 13, 'rest'); f.box(x, 246, 292, 52, 'B17 = HELD · 8', sub='승인 기록 1건', tone='now', size=15)
    f.h = 340
    return f

@figure('jpa-34-2_승인_하나가_보내는_SQL')
def f():
    return pairs('승인 하나는 네 걸음이 한 트랜잭션이에요', '키 조회 0행, 자전거 조회 버전 7, 자전거 변경 1행, 승인 기록 1행을 차례로 보내고 함께 커밋하는 그림', ('하는 일', '실제로 나간 SQL', '돌아온 것'), [
        ('①', '이미 성공했나?', 'from approval a1_0\nwhere … and [[a1_0.idem_key=?]]', '0행\n처음 온 요청', 'main'),
        ('②', '자전거 읽기', 'from bike b1_0\nwhere (b1_0.bike_id,b1_0.tenant_id) …', '1행\nAVAILABLE · 7', 'main'),
        ('③', '자전거 확보', 'update bike\nset bike_state=?,version_no=?\nwhere … and [[version_no=?]]', '1행\nHELD · 8', 'good'),
        ('④', '승인 기록', 'insert into approval (…,[[idem_key]],…', '1행\nR1, U1, k1, B17', 'good'),
    ])

@figure('jpa-34-3_같은_버전을_읽은_두_사람')
def f():
    f = Figure('둘 다 버전 7을 읽었지만, 한 명만 바꿔요', 404, 'U1과 U2가 모두 버전 7을 읽고 U1이 먼저 바꿔 커밋하자 기다리던 U2의 변경은 0행이 되고 새 트랜잭션에서 이미 확보된 것을 확인해 409를 돌려주는 시간표')
    f.text(24, 92, 'U1', 15, 'main', True); f.text(24, 172, 'U2', 15, 'shared', True)
    bar(f, 64, 154, 72, '읽기: 7', 'main', 34); bar(f, 164, 292, 72, '7이면 8로: 1행', 'main', 34); bar(f, 300, 386, 72, '기록, 커밋', 'good', 34, 13)
    bar(f, 64, 154, 152, '읽기: 7', 'shared', 34); bar(f, 172, 386, 152, '7이면 8로: 줄이 잠겨 기다림', None, 34); bar(f, 390, 462, 152, '0행', 'bad', 34); bar(f, 482, 696, 152, '새 트랜잭션: 이미 HELD', 'shared', 34)
    f.line(386, 60, 386, 200, 'good', True)
    f.text(390, 214, '되돌려요', 13, 'bad', True); f.text(482, 214, '409 BIKE_UNAVAILABLE', 14, 'shared', True)
    f.text(24, 252, '커밋된 bike의 A/B17', 14, 'rest', True)
    f.box(24, 264, 180, 44, 'AVAILABLE · 7', tone='rest'); f.arrow(204, 286, 246, 286, tone='good'); f.box(248, 264, 180, 44, 'HELD · 8', tone='good'); f.text(446, 291, '한 번만 바뀌었어요', 14, 'good', True)
    f.h = 330
    return f

@figure('jpa-34-5_커밋_앞의_실패와_뒤의_실패')
def f():
    f = Figure('똑같이 "실패"로 보이지만, 커밋의 앞과 뒤는 달라요', 400, '커밋 전에 실패하면 자전거와 승인이 모두 되돌아가 재시도가 새로 승인하고, 커밋 뒤 응답만 잃으면 재전송이 처음 승인 R1을 돌려받는 시간표')
    for y, name, tone in ((62, '커밋 전에 실패', 'bad'), (198, '커밋한 뒤 응답만 잃음', 'good')): f.text(24, y + 16, name, 15, tone, True)
    bar(f, 24, 190, 88, '확보, 기록 SQL', 'main', 36); f.box(196, 88, 84, 36, '✕ 장애', tone='bad', size=14); f.text(296, 111, '되돌림', 14, 'bad', True)
    f.arrow(352, 106, 400, 106); f.box(404, 88, 292, 36, '다시 보내면 새로 승인해요', tone='main', size=14)
    f.text(24, 150, '표에 남은 것: AVAILABLE · 7, 승인 0건', 14, 'bad')
    bar(f, 24, 190, 224, '확보, 기록 SQL', 'main', 36); f.box(196, 224, 84, 36, '✓ 커밋', tone='good', size=14); f.text(290, 247, '✕ 응답', 14, 'bad', True)
    f.arrow(352, 242, 400, 242); f.box(404, 224, 292, 36, '다시 보내면 처음의 R1을 받아요', tone='good', size=14)
    f.text(24, 286, '표에 남은 것: HELD · 8, 승인 R1', 14, 'good')
    f.h = 306
    return f

@figure('jpa-34-6_같은_키가_다시_왔을_때')
def f():
    f = Figure('U1의 키 k1이 다시 왔어요', 366, '같은 키와 같은 자전거면 처음 승인을, 같은 키와 다른 자전거면 409를 받고, 동시에 겹쳐서 이미 B18을 바꿨더라도 승인 기록에서 걸려 B18이 되돌아가는 표')
    table(f, 24, 60, [('무엇이 왔나', 226), ('어디서 알았나', 236), ('답', 210)], [
        ('같은 자전거, 나중에', '키 조회 1행', '201 R1'), ('같은 자전거, 동시에', '자전거 변경 0행', '201 R1'),
        ('다른 자전거, 나중에', '키 조회 1행', '409 KEY_REUSED'), ('다른 자전거, 동시에', '제약 위반', '409 KEY_REUSED')],
        tones={(0, 2): 'good', (1, 2): 'good', (2, 2): 'bad', (3, 2): 'bad', (3, 1): 'now'}, h=36)
    f.text(24, 258, '동시에 온 B18', 14, 'rest', True)
    f.box(24, 268, 150, 40, 'AVAILABLE · 7', tone='rest', size=14); f.arrow(174, 288, 210, 288); f.box(212, 268, 200, 40, 'HELD · 8, 커밋 전', tone='now', size=14); f.arrow(412, 288, 448, 288, tone='good'); f.box(450, 268, 246, 40, 'AVAILABLE · 7', tone='good', size=14)
    f.h = 328
    return f

@figure('jpa-34-8_진_사람이_알게_되는_때')
def f():
    f = Figure('두 번째 사람은 언제 졌다는 것을 알까요?', 326, '버전 검사와 조건부 변경은 읽은 다음 바꿀 때 기다렸다가 0행을 받아 다시 확인하고, 먼저 잠그기는 읽을 때 기다렸다가 바로 확보된 것을 보는 시간표')
    for i, (n, sub) in enumerate((('버전 검사', '엔티티 + @Version'), ('조건부 변경', 'UPDATE 한 문장'), ('먼저 잠그기', 'for update'))):
        y = 64 + i * 66; f.text(24, y + 16, n, 14, 'plain', True); f.text(24, y + 36, sub, 13, 'rest')
        if i < 2: bar(f, 170, 240, y, '읽기', 'main', 40); bar(f, 246, 426, y, '바꾸려고 기다림', None, 40); bar(f, 432, 490, y, '0행', 'bad', 40); bar(f, 496, 696, y, '새 트랜잭션에서 확인', 'shared', 40, 14)
        else: bar(f, 170, 426, y, '읽으려고 기다림', None, 40); bar(f, 432, 696, y, 'HELD를 보고 바로 거절', 'shared', 40)
    f.line(429, 58, 429, 246, 'good', True); f.text(429, 262, '첫 사람이 커밋', 13, 'good', True, 'middle')
    f.h = 282
    return f

@figure('jpa-34-4_0행의_네_가지_이유')
def f():
    f = Figure('0행이 나오면 다시 물어봐야 이유를 알아요', 330, '자전거 변경이 0행이면 새 트랜잭션에서 승인 기록과 자전거를 다시 읽어 내 요청의 재전송, 다른 사람의 선점, 오래된 버전, 없는 자전거를 나누는 표')
    table(f, 24, 60, [('새 트랜잭션에서 본 것', 262), ('0행이었던 이유', 226), ('답', 184)], [
        ('내 키의 승인 기록이 있음', '내 첫 요청이 이겼어요', '201 R1'), ('기록 없음, 자전거는 HELD · 8', '다른 사람이 가져갔어요', '409'),
        ('기록 없음, AVAILABLE · 9', '빌렸다가 돌려줬어요', '다시 해서 201'), ('기록 없음, 자전거도 없음', '없는 자전거예요', '404')],
        tones={(0, 2): 'good', (1, 2): 'bad', (2, 2): 'good', (3, 2): 'rest'}, h=38)
    f.h = 258
    return f

@figure('jpa-34-7_처리_중인_키를_예약하는_표')
def f():
    f = Figure('일이 길면 "처리 중"이라는 줄을 먼저 커밋해요', 330, '키가 없으면 처리 중 줄을 기한과 함께 커밋하고, 일이 끝나면 완료와 결과를 적고, 기한이 지난 처리 중 줄은 외부에 결과를 물어본 다음 이어받는 상태도')
    f.box(24, 86, 130, 56, '줄이 없음', tone='rest'); f.arrow(154, 114, 222, 114); f.text(188, 104, '첫 요청', 13, 'plain', False, 'middle')
    f.box(224, 80, 200, 68, '처리 중', sub='기한 12:00:30', tone='now'); f.arrow(424, 114, 494, 114, tone='good'); f.text(459, 104, '끝남', 13, 'good', False, 'middle')
    f.box(496, 80, 200, 68, '완료', sub='승인 R1', tone='good')
    f.text(324, 172, '같은 키가 또 오면: 기다려 달라고 답해요', 13, 'rest', False, 'middle'); f.text(596, 172, '또 오면: R1을 돌려줘요', 13, 'good', False, 'middle')
    f.arrow(324, 184, 324, 212, tone='bad'); f.box(150, 214, 348, 56, '기한이 지난 처리 중', sub='서버가 죽었을 수도, 아직 하는 중일 수도 있어요', tone='bad')
    f.text(514, 237, '결과를 확인한 다음', 13, 'bad'); f.text(514, 257, '이어받아요', 13, 'bad')
    end(f, 288, '기한만 보고 다시 하면 두 번 할 수 있어요. 먼저 결과를 물어봐요.')
    return f

@figure('jpa-35-1_다섯_가지_일과_도구')
def f():
    f = Figure('돌멩이 서비스의 다섯 가지 일', 330, '대여소 이름 바꾸기와 자전거 확보는 엔티티, 대여 목록은 DTO 조회, 하루 매출과 9만 건 옮기기는 SQL을 쓴다는 표')
    table(f, 24, 60, [('하는 일', 226), ('손대는 줄', 200), ('고른 도구', 246)], [
        ('대여소 이름 바꾸기', '한 줄', '엔티티'), ('마지막 자전거 잡기', '두 사람이 한 줄', '엔티티 + 버전, 키'), ('대여 목록 보여 주기', '스무 줄, 읽기만', 'DTO 조회'),
        ('하루 매출 더하기', '여러 줄을 다섯 줄로', 'SQL'), ('지난 대여 옮기기', '9만 줄', 'SQL, 구간을 나눠')],
        tones={(0, 2): 'main', (1, 2): 'main', (2, 2): 'plan', (3, 2): 'shared', (4, 2): 'shared'}, h=38)
    f.h = 296
    return f

@figure('jpa-35-2_신고_세_건의_증거')
def f():
    f = Figure('같은 날 온 신고 세 건, 먼저 볼 증거가 달라요', 340, '이름이 그대로라는 신고는 UPDATE 0번을 보고 트랜잭션 밖이라는 원인을, 목록이 느리다는 신고는 SQL 22번을 보고 대여마다 조회라는 원인을, 두 대가 빌려졌다는 신고는 키 두 개를 보고 화면이 새 키를 만들었다는 원인을 찾는 그림')
    for x, t in ((24, '신고'), (276, '증거'), (504, '이번의 원인')): f.text(x, 72, t, 13, 'rest')
    for i, (a, b, bs, c) in enumerate((('이름이 그대로예요', 'UPDATE 0번', '끝은 commit', '트랜잭션 밖에서 바꿈'), ('목록이 느려요', 'SQL 22번', '화면은 20줄', '대여마다 결제 조회'), ('두 대가 빌려졌어요', '승인 2건', '키는 k1과 k2', '화면이 새 키를 만듦'))):
        y = 82 + i * 72
        f.box(24, y, 210, 58, a, tone='plain'); f.arrow(234, y + 29, 274, y + 29); f.box(276, y, 186, 58, b, sub=bs, tone='now'); f.arrow(462, y + 29, 502, y + 29, tone='bad'); f.box(504, y, 192, 58, c, tone='bad', size=14)
    f.h = 306
    return f

@figure('jpa-35-3_9만_건을_옮기는_세_방법')
def f():
    f = Figure('반납한 대여 9만 건을 보관 표로 옮겼어요', 2000, 'MySQL에서 엔티티로 읽고 저장하면 3,739ms와 1,351,117KB, 값만 읽고 JDBC로 묶어 저장하면 1,939ms와 462,697KB, INSERT SELECT는 1,044ms와 2,912KB인 막대그래프')
    f.text(24, 78, '걸린 시간 (MySQL 8.4, 중앙값)', 14, 'rest', True)
    y = hbars(f, 90, [('엔티티로', 3739, '3,739ms', 'bad'), ('JDBC로 묶어서', 1939, '1,939ms', 'main'), ('INSERT … SELECT', 1044, '1,044ms', 'good')])
    f.text(24, y + 24, '앱이 할당한 메모리', 14, 'rest', True)
    y = hbars(f, y + 36, [('엔티티로', 1319, '약 1,319MB', 'bad'), ('JDBC로 묶어서', 452, '약 452MB', 'main'), ('INSERT … SELECT', 3, '약 3MB', 'good')])
    return end(f, y + 6)

@figure('jpa-35-4_짝이_없는_줄만_찾아요')
def f():
    f = Figure('확보된 자전거에는 같은 버전의 승인이 있어야 해요', 300, '자전거 표의 B17은 버전 8 승인과 짝이 맞고, B18은 HELD 버전 8이지만 승인 표에 짝이 없어서 검사가 B18만 돌려주는 그림')
    row = table(f, 24, 92, [('자전거', 80), ('상태', 100), ('버전', 70)], [('B17', 'HELD', '8'), ('B18', 'HELD', '8')], 'bike', tones={0: 'good', 1: 'bad'}, h=40)
    ap = table(f, 446, 92, [('자전거', 90), ('버전', 80), ('이용자', 80)], [('B17', '8', 'U1'), ('없음', '', '')], 'approval', tones={0: 'good', 1: 'rest'}, h=40)
    f.arrow(274, row(0), 444, ap(0), tone='good'); f.arrow(274, row(1), 444, ap(1), tone='bad', dashed=True)
    f.text(359, row(0) - 8, '짝이 있음', 13, 'good', False, 'middle'); f.text(359, row(1) - 8, '짝이 없음', 13, 'bad', False, 'middle')
    f.box(24, 216, 672, 42, '검사가 돌려준 것: B18 한 줄', tone='now'); f.h = 278
    return f

@figure('jpa-35-5_도구를_정하는_네_질문')
def f():
    f = Figure('위에서부터 물어서 "네"가 나오면 멈춰요', 370, '여러 줄을 더하면 SQL, 보여 주기만 하면 DTO 조회, 자바의 규칙을 거치면 엔티티, 아주 많은 줄이면 구간을 나눈 SQL, 모두 아니면 엔티티를 고르는 그림')
    rows = [('여러 줄을 더하나요?', 'SQL', 'shared'), ('보여 주기만 하나요?', 'DTO 조회', 'plan'), ('자바의 규칙을 거치나요?', '엔티티', 'main'), ('아주 많은 줄인가요?', 'SQL, 구간을 나눠', 'shared')]
    for i, (q, a, t) in enumerate(rows):
        y = 60 + i * 66
        f.box(24, y, 280, 44, q); f.arrow(304, y + 22, 398, y + 22, '네', tone='good'); f.box(400, y, 296, 44, a, tone=t)
        f.arrow(164, y + 44, 164, y + 64)
    f.box(24, 324, 280, 44, '모두 아니요'); f.arrow(304, 346, 398, 346); f.box(400, 324, 296, 44, '엔티티', tone='main'); f.h = 390
    return f

@figure('jpa-35-6_처음_질문의_세_증거')
def f():
    f = Figure('이름을 바꾼 세 번의 결과', 262, '커밋한 실행만 저장됐고, UPDATE가 나갔지만 롤백한 실행과 떼어 낸 뒤 바꾼 실행은 자바 객체만 바뀌고 저장된 이름은 가람역인 표')
    table(f, 24, 60, [('한 일', 176), ('자바 객체', 126), ('UPDATE', 108), ('끝', 108), ('저장된 이름', 154)], [
        ('바꾸고 커밋', '2번 출구', '1번', 'commit', '2번 출구'), ('보내고 롤백', '2번 출구', '1번', 'rollback', '가람역'), ('떼어 내고 바꿈', '2번 출구', '0번', 'commit', '가람역')],
        tones={(0, 4): 'good', (1, 3): 'bad', (1, 4): 'bad', (2, 2): 'bad', (2, 4): 'bad'}, h=40)
    f.h = 228
    return f

@figure('jpa-35-7_넘어갈_때_할_일')
def f():
    f = Figure('도구를 바꿀 때마다 한 번씩 맞춰요', 170, '엔티티로 바꾼 뒤 flush하고 SQL로 읽고 바꾸며, clear한 뒤 엔티티로 다시 읽는 그림')
    for i, (t, s, tone) in enumerate((('엔티티로', '바꾸기', 'main'), ('SQL로', '읽고 바꾸기', 'now'), ('엔티티로', '다시 읽기', 'main'))):
        x = 24 + i * 254; f.box(x, 64, 164, 76, t, sub=s, tone=tone, size=17)
        if i: f.arrow(x - 88, 102, x - 2, 102, ('flush', 'clear')[i - 1], tone='good')
    f.h = 158
    return f
