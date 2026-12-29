"""27장의 그림. 값은 본문의 27-01~27-23 결과와 _실습/results/tenant_*.txt 에서 읽어요"""
import re
from 공통 import Fig, ROOT, 결과, 글
읽기 = lambda n: (ROOT / '_실습/results' / n).read_text()

# ── 대표 그림 ────────────────────────────────────────────────
r1, r2 = 결과('27-01', 'mysql', 0), 결과('27-01', 'mysql', 1); assert [(x[0], x[3]) for x in r1] == [('A', '1000'), ('B', '8000')] and [(x[0], x[3]) for x in r2] == [('A', '1000')]
f = Fig('지역까지 물어야 한 건이 정해져요', 900, 'A의 직원이 R02를 지역 없이 물으면 A의 1,000원과 B의 8,000원이 함께 나오고, A의 R02라고 물으면 A의 1,000원만 나오는 비교')
for y, q, b, tone in ((74, 'R02', 1, 'bad'), (130, 'A의 R02', 0, 'good')):
    f.box(24, y, 150, 44, q, tone=tone, size=15.5); f.arrow(178, y + 22, 244, y + 22, '', tone); f.box(248, y, 214, 44, 'A: 1,000원', tone='main', size=15.5)
    f.box(474, y, 222, 44, 'B: 8,000원', tone='bad', size=15.5) if b else f.empty(474, y, 222, 44, '안 보임')
f.end(190)
f.save('DB-27_같은_번호_두_지역')

# ── 27.1 조인 ────────────────────────────────────────────────
j1, j2 = 결과('27-02', 'mysql', 0), 결과('27-02', 'mysql', 1); assert j1[0] == ['R02', '9000'] and j2[0] == ['R02', '1000']
f = Fig('번호만으로 조인하면 B의 결제까지 더해요', 900, 'A의 R02 대여에 A의 결제 600원과 400원만 붙으면 1,000원이고, 번호만 맞추면 B의 결제 8,000원까지 붙어 9,000원이 되는 그림')
for y, t, b, s, tone in ((74, '지역과 번호', 0, '1,000원', 'good'), (128, '번호만', 1, '9,000원', 'bad')):
    f.text(24, y + 27, t, 15, tone, True); f.box(130, y, 94, 42, 'A 600', tone='main', size=15); f.box(232, y, 94, 42, 'A 400', tone='main', size=15)
    f.box(334, y, 188, 42, 'B 8,000', tone='bad', size=15) if b else f.empty(334, y, 188, 42)
    f.arrow(528, y + 21, 572, y + 21, '', tone); f.box(576, y, 120, 42, s, tone=tone, size=16)
f.end(188)
f.save('DB-27_조인에서_새요')

# ── 27.2 키 ──────────────────────────────────────────────────
assert 결과('27-04', 'mysql')[0] == ['101', 'B', 'A'] and '1452' in 글('27-03', 'mysql')
f = Fig('외래키가 지역까지 물어야 막아요', 900, '외래키가 번호만 확인하면 B의 대여가 A의 대여소 1번을 가리켜도 저장되고, 지역과 번호를 함께 확인하면 B에 없는 S3이라 거절되는 비교')
f.text(355, 82, '가리킨 대여소', 14, 'rest', True, 'middle')
for i, (t, s, a, tone) in enumerate((('번호만', '1번 (A의 것)', '저장됨', 'bad'), ('지역과 번호', 'S3 (A에만 있음)', '거절', 'good'))):
    y = 94 + i * 52; f.text(24, y + 27, t, 15, tone, True); f.box(130, y, 100, 42, 'B의 대여', tone='shared', size=14.5); f.arrow(234, y + 21, 262, y + 21); f.box(266, y, 178, 42, s, tone='main', size=15); f.arrow(448, y + 21, 512, y + 21, '', tone); f.box(516, y, 180, 42, a, tone=tone, size=15.5)
f.end(204)
f.save('DB-27_키가_막아요')

# ── 27.3 로그인 ──────────────────────────────────────────────
f = Fig('주소에 적힌 지역을 믿으면 남의 것이 나가요', 900, 'A 직원이 주소를 고쳐 B의 R02를 요청할 때, 주소의 B를 조건에 넣는 서버는 B의 8,000원을 주고, 로그인의 A와 견주는 서버는 없음으로 답하는 비교')
f.box(24, 72, 330, 42, '/regions/B/rentals/R02', tone='bad', size=15, code=True); f.text(368, 98, 'A의 직원 kim@a가 고친 주소', 14.5, 'rest')
for y, t, c, a, tone in ((134, '주소를 믿음', "tenant_id = 'B'", 'B: 8,000원', 'bad'), (186, '로그인을 믿음', 'B ≠ A', '없음', 'good')):
    f.text(24, y + 27, t, 15, tone, True); f.box(150, y, 252, 42, c, tone=tone, size=15, code=True); f.arrow(406, y + 21, 482, y + 21, '', tone); f.box(486, y, 210, 42, a, tone=tone, size=15.5)
f.end(246)
f.save('DB-27_지역은_로그인에서')

# ── 27.4 SQL 삽입 ────────────────────────────────────────────
at = 읽기('tenant_attack.mysql.txt'); assert '이어 붙이기  10줄, A가 아닌 줄 3' in at
f = Fig('입력한 글자가 조건이 되어 버려요', 900, "R02' OR '1'='1 이라는 입력을 이어 붙이면 항상 참인 조건이 더해져 10줄이 모두 나오고, 물음표로 따로 보내면 그런 번호가 없어 0줄인 비교")
f.text(24, 95, '입력', 15, 'plain', True); f.box(130, 70, 250, 38, "R02' OR '1'='1", tone='shared', code=True, size=15)
f.text(24, 151, '이어 붙임', 15, 'bad', True); f.box(130, 126, 200, 38, "rental_id = 'R02'", tone='plain', code=True, size=15); f.text(351, 151, 'OR', 15, 'bad', True, 'middle'); f.box(372, 126, 130, 38, "'1'='1'", tone='bad', code=True, size=15); f.arrow(506, 145, 562, 145, '', 'bad'); f.box(566, 126, 130, 38, '10줄 모두', tone='bad', size=15.5)
f.text(24, 201, '따로 보냄', 15, 'good', True); f.box(130, 176, 160, 38, 'rental_id = ?', tone='plain', code=True, size=15); f.box(302, 176, 200, 38, '입력 전체가 값', tone='good', size=15); f.arrow(506, 195, 562, 195, '', 'good'); f.box(566, 176, 130, 38, '0줄', tone='good', size=15.5)
f.end(234)
f.save('DB-27_이어_붙이면')

# ── 27.5 계정 ────────────────────────────────────────────────
f = Fig('계정마다 할 수 있는 일을 다르게 줘요', 900, '앱 계정은 대여를 읽고 바꾸기까지, 이관 계정은 줄과 표를 지우기까지, 통계 계정은 일부 열을 읽기만 할 수 있는 권한 표')
C = [128 + i * 142 for i in range(4)]
for x, h in zip(C, ('읽기', '바꾸기', '줄 지우기', '표 지우기')): f.text(x + 67, 82, h, 14, 'rest', True, 'middle')
for j, (n, cs) in enumerate((('앱', '1100'), ('이관', '1111'), ('통계', '2000'))):
    y = 94 + j * 46; f.text(24, y + 25, n + ' 계정', 15, 'plain', True)
    for x, c in zip(C, cs): f.box(x, y, 134, 38, {'1': '됨', '0': '안 됨', '2': '일부 열만'}[c], tone={'1': 'good', '0': 'rest', '2': 'shared'}[c], size=14.5, dashed=c == '0')
f.end(240)
f.save('DB-27_계정마다_할_수_있는_일')

# ── 27.6 정책 ────────────────────────────────────────────────
assert 결과('27-10', 'pg', 0) == [['0']] and 결과('27-10', 'pg', 2) == [['A', 'R02', '1000']]
f = Fig('빠뜨린 지역 조건을 DB가 붙여요', 900, "앱이 rental_id = 'R02' 조건만 보내도 PostgreSQL의 정책이 tenant_id = 'A'를 더해 A의 1,000원만 돌려주는 그림")
f.text(127, 82, '앱이 보낸 조건', 14, 'rest', True, 'middle'); f.text(384, 82, '정책이 붙인 조건', 14, 'good', True, 'middle'); f.text(616, 82, '나온 줄', 14, 'rest', True, 'middle')
f.box(24, 94, 206, 44, "rental_id = 'R02'", tone='plain', code=True, size=15); f.text(252, 122, '+', 20, 'plain', True, 'middle'); f.box(274, 94, 220, 44, "tenant_id = 'A'", tone='good', code=True, size=15); f.arrow(498, 116, 532, 116, '', 'good'); f.box(536, 94, 160, 44, 'A: 1,000원', tone='main', size=15.5)
f.end(158)
f.save('DB-27_정책이_붙여요')

# ── 27.6 정책이 안 붙는 곳 ───────────────────────────────────
own, frc, vw, inv = 결과('27-11', 'pg', 0)[0][0], 결과('27-11', 'pg', 1)[0][0], 결과('27-13', 'pg'), 결과('27-15', 'pg'); assert own == '8' and frc == '0' and vw == [['A', '7'], ['B', '1']] and inv == [['A', '7']]
f = Fig('소유자와 뷰에는 정책이 안 붙어요', 900, '정책을 켜도 표의 소유자는 8줄을 모두 보고 FORCE를 켜면 0줄이 되며, 뷰로 보면 A와 B가 모두 나오고 security_invoker를 켜면 A만 나오는 비교')
f.text(290, 82, '켜기만 했을 때', 14, 'bad', True, 'middle'); f.text(570, 82, '한 가지 더 켜면', 14, 'good', True, 'middle')
for i, (n, a, c, b) in enumerate((('소유자', '8줄 모두', 'FORCE', '0줄'), ('뷰', 'A 7줄, B 1줄', 'security_invoker', 'A 7줄'))):
    y = 94 + i * 52; f.text(24, y + 27, n, 15, 'plain', True); f.box(190, y, 200, 42, a, tone='bad', size=15); f.arrow(394, y + 21, 446, y + 21); f.box(450, y, 246, 42, b, c, tone='good', size=15)
f.end(204)
f.save('DB-27_정책이_안_붙는_곳')

# ── 27.7 커넥션 ──────────────────────────────────────────────
p = 읽기('tenant_pool.pg.txt'); assert p.count('A 7줄') == 3 and p.count('없음 0줄') == 1
f = Fig('돌려준 커넥션에 앞 손님의 지역이 남아요', 900, '지역을 커넥션에 정하면 정하는 걸 빠뜨린 다음 요청도 A의 7줄을 보고, 트랜잭션에만 정하면 0줄을 보는 시간표')
f.text(265, 82, '요청 1: A로 정함', 14.5, 'main', True, 'middle'); f.text(565, 82, '요청 2: 정하는 걸 빠뜨림', 14.5, 'rest', True, 'middle')
f.text(24, 121, '커넥션에', 15, 'bad', True); f.bar(134, 96, 562, 38, '', 'main'); f.text(265, 121, 'A', 15.5, 'main', True, 'middle'); f.text(565, 121, '아직 A: 7줄이 보임', 15.5, 'bad', True, 'middle')
f.text(24, 169, '트랜잭션에만', 14.5, 'good', True); f.bar(134, 144, 262, 38, 'A', 'main', 15.5); f.bar(434, 144, 262, 38, '비어 있음: 0줄', 'good', 15.5)
f.end(200)
f.save('DB-27_커넥션에_남은_지역')

# ── 27.8 뷰 ──────────────────────────────────────────────────
assert 결과('27-17', 'mysql', 0) == [['A', '7']]
f = Fig('표 대신 자기 지역만 보이는 뷰를 줘요', 900, 'A 지역 계정 office_a가 my_rental 뷰로는 A의 7줄을 보고, rental 표를 직접 보려 하면 권한이 없어 거절되는 그림')
f.box(24, 96, 130, 52, 'office_a', tone='main', size=15.5)
for y, t, a, tone in ((72, 'my_rental 뷰', 'A의 7줄', 'good'), (128, 'rental 표', '권한 없음', 'bad')): f.arrow(158, 122, 236, y + 21, '', tone); f.box(240, y, 200, 42, t, tone='plain', size=15); f.arrow(444, y + 21, 506, y + 21, '', tone); f.box(510, y, 186, 42, a, tone=tone, size=15.5)
f.end(190)
f.save('DB-27_계정별_뷰')

# ── 27.9 시험 ────────────────────────────────────────────────
M = [re.split(r'\s{2,}', l.strip()) for l in 읽기('tenant_mutants.mysql.txt').split('\n') if re.search(r'못 찾음|찾음 G', l)]
R = {re.split(r'\s{2,}', l)[0]: re.split(r'\s{2,}', l)[1:] for l in 읽기('tenant_rls.pg.txt').split('\n') if '샘' in l}
짧게 = {'상세에 지역 조건이 없음': '상세 조회', '목록에 지역 조건이 없음': '목록 조회', 'OR에 괄호가 없음': 'OR의 괄호', '조인 조건에 지역이 없음': '조인 조건', 'UPDATE에 지역 조건이 없음': 'UPDATE', '캐시 열쇠에 지역이 없음': '캐시 열쇠', '요청에 적힌 지역을 믿음': '요청의 지역'}
f = Fig('같은 번호를 심어야 일곱 개를 다 찾아요', 900, '지역 조건을 한 곳씩 빠뜨린 틀린 구현 일곱 개를, 같은 번호를 심은 시험은 모두 찾고 다른 번호를 심은 시험은 둘만 찾으며, PostgreSQL의 정책은 다섯을 막는 표')
X = (170, 350, 530); BW = 166; s = [0, 0, 0]
for x, t in zip(X, ('같은 번호 시험', '다른 번호 시험', 'PostgreSQL 정책')): f.text(x + BW / 2, 82, t, 14, 'rest', True, 'middle')
for i, (n, a, b) in enumerate(M):
    y = 92 + i * 34; f.text(24, y + 20, 짧게[n], 14.5, 'plain', True)
    for k, (x, ok) in enumerate(zip(X, (a.startswith('찾음'), b.startswith('찾음'), R[n][1] == '안 샘'))): s[k] += ok; f.box(x, y, BW, 28, ('찾음' if k < 2 else '막음') if ok else '놓침', tone='good' if ok else 'bad', size=14)
assert s == [7, 2, 5]
for x, n in zip(X, s): f.text(x + BW / 2, 352, f'{n} / 7', 16, 'good' if n == 7 else 'bad', True, 'middle')
f.end(368)
f.save('DB-27_시험이_잡아낸_것')

# ── 27.10 마스킹 ─────────────────────────────────────────────
mk = 결과('27-21', 'mysql', -1)[0]; assert mk == ['A', 'U1', '010-****-0001'], mk
f = Fig('일에 필요한 만큼만 보여 줘요', 900, '표에 있는 U1의 전화번호가 통계 담당자에게는 가운데가 가려져 보이고, 대여는 누가 탔는지 없이 A의 7건이라는 수만 보이는 그림')
f.text(24, 101, '전화번호', 15, 'plain', True); f.box(130, 74, 200, 42, '010-0000-0001', tone='plain', size=15); f.arrow(334, 95, 412, 95, '가림', 'shared'); f.box(416, 74, 280, 42, '010-****-0001', tone='shared', size=15)
f.text(24, 153, '대여', 15, 'plain', True); f.box(130, 126, 200, 42, 'U1이 R02를 빌림', tone='plain', size=15); f.arrow(334, 147, 412, 147, '셈', 'shared'); f.box(416, 126, 280, 42, 'A의 대여 7건', tone='shared', size=15)
f.end(188)
f.save('DB-27_필요한_만큼만')

# ── 27.11 감사 ───────────────────────────────────────────────
assert 결과('27-22', 'mysql', -1)[0][:3] == ['kim@a', 'CLOSE_RENTAL', 'R06']
f = Fig('DB는 계정만 알고, 사람은 앱만 알아요', 900, '직원 kim@a와 park@a가 모두 앱의 bike_app 계정으로 접속하므로, 앱이 반납과 같은 트랜잭션으로 kim@a가 R06을 반납했다는 기록을 남기는 그림')
f.box(24, 74, 100, 40, 'kim@a', tone='main', size=15); f.box(24, 124, 100, 40, 'park@a', tone='main', size=15); f.arrow(128, 94, 186, 114); f.arrow(128, 144, 186, 124); f.box(190, 92, 90, 54, '앱', tone='plain', size=16); f.arrow(284, 119, 396, 119, 'bike_app')
f.box(400, 74, 296, 40, 'R06 반납, 1,500원', tone='plain', size=15); f.box(400, 124, 296, 40, 'kim@a, CLOSE_RENTAL, R06', tone='good', size=15); f.text(548, 188, '한 트랜잭션으로', 14.5, 'good', True, 'middle')
f.end(204)
f.save('DB-27_누가_했는지')

# ── 27.12 지우는 순서 ────────────────────────────────────────
assert 결과('27-23', 'mysql') == [['A', '16']] and '1451' in 글('27-23', 'mysql')
f = Fig('가리키는 쪽부터 지워요', 900, 'B의 결제 1줄, 대여 1줄, 대여소 1줄을 차례로 지우면 A의 16줄은 그대로 남고, 대여부터 지우면 결제가 가리키고 있어 거절되는 그림')
for i, t in enumerate(('B의 결제', 'B의 대여', 'B의 대여소')):
    x = 24 + i * 176; f.box(x, 74, 136, 50, '1줄', t, tone='shared', size=15.5); f.arrow(x + 140, 99, x + 172, 99)
f.box(552, 74, 144, 50, '16줄 그대로', 'A', tone='good', size=15.5)
f.arrow(268, 162, 268, 128, '', 'bad'); f.text(268, 182, '여기부터 지우면 거절', 14.5, 'bad', True, 'middle')
f.end(198)
f.save('DB-27_지우는_순서')

# ── 27.13 나누는 세 단계 ─────────────────────────────────────
f = Fig('많이 나눌수록 덜 섞이고, 손이 더 가요', 900, 'A와 B의 대여를 한 표에 함께 담는 방법, 스키마마다 표를 따로 두는 방법, 데이터베이스를 따로 두는 방법을 포개진 상자로 견준 그림')
for i, t in enumerate(('표를 함께', '스키마를 따로', 'DB를 따로')): f.text(24 + i * 232, 84, t, 15, 'plain', True)
f.box(24, 96, 208, 112, '', tone='rest'); f.box(40, 110, 176, 38, 'A의 줄', tone='main', size=14.5); f.box(40, 156, 176, 38, 'B의 줄', tone='shared', size=14.5)
f.box(256, 96, 208, 112, '', tone='rest'); f.box(268, 110, 88, 84, 'A의 표', tone='main', size=14.5); f.box(364, 110, 88, 84, 'B의 표', tone='shared', size=14.5)
f.box(488, 96, 98, 112, 'A의 DB', tone='main', size=14.5); f.box(598, 96, 98, 112, 'B의 DB', tone='shared', size=14.5)
f.end(226)
f.save('DB-27_나누는_세_단계')
