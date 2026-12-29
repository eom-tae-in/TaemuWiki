"""30장의 그림. 값은 _실습/results/approval_*.{mysql,pg}.txt 에서 읽어요"""
import re
from 공통 import Fig, ROOT, 값

def 읽기(n): return (ROOT / '_실습/results' / n).read_text()
def 표(n, 건너뛰기): return [re.split(r'\s{2,}', L.strip()) for L in 읽기(n).splitlines()[건너뛰기:]]

# ── 대표 그림 ────────────────────────────────────────────────
흔적 = {m[1]: m.groups() for m in re.finditer(r'^(\S.*?) · (\w+) .*\n  응답  (.*)\n  기록  A/B17=(\S+) .*승인 A (\d+)건.*\n  판정  (.*)', 읽기('approval_traces.pg.txt'), re.M)}
f = Fig('두 사람이 같은 자전거를 동시에 눌렀어요', 900, '올바른 프로그램은 응답이 201과 409, 승인 한 건, 버전 8로 시험을 통과하고, 조건 없이 UPDATE하는 프로그램은 둘 다 201, 승인 두 건, 버전 9로 떨어지는 비교')
for x, n in ((168, '두 사람이 받은 응답'), (364, 'DB에 남은 기록'), (560, '같은 시험의 판정')): f.text(x, 76, n, 13, 'rest')
y = 86
for 구현, 이름, sub, 결과, tone in (('올바른 구현', '올바른 구현', '', '통과', 'good'), ('조건 없이 UPDATE', '틀린 구현', '조건 없이 바꿈', '떨어짐', 'bad')):
    _, _, 응답, 자전거, 건, 판정 = 흔적[구현]; assert (판정 == '통과') == (결과 == '통과')
    f.box(24, y, 124, 76, 이름, sub=sub)
    for i, a in enumerate(응답.split(' | ')): f.box(168, y + i * 40, 176, 36, '201 승인' if a.startswith('201') else '409 이미 대여됨', tone='main' if a.startswith('201') else 'rest', size=14)
    f.box(364, y, 176, 76, f'승인 {건}건', sub=f'B17의 버전 {자전거[-1]}', tone=tone); f.box(560, y, 136, 76, 결과, tone=tone); y += 92
f.end(y - 8)
f.save('DB-30_응답과_기록과_시험')

# ── 30.1 네 사건 ─────────────────────────────────────────────
S = 읽기('approval_show_T3_T7_T2_T6_X2.mysql.txt')
def 사건(t): return S.split(f'\n{t}. ')[1].split('\n\n')[0]
def 짧게(a): return a[:7] + '…'
같은, 다시 = re.search(r'키 조회 → (AP-\w+)', 사건('T7'))[1], re.search(r'키 조회 → (AP-\w+)', 사건('T2'))[1]
for t in ('T3', 'T7', 'T2', 'T6'): assert 'A/B17=HELD·8' in 사건(t) and '승인 1건\n' in 사건(t)
f = Fig('남은 기록은 넷 다 같아요', 900, '두 사람의 경쟁, 같은 요청의 겹침, 응답 유실 뒤 재전송, 실패 뒤 재시도 네 사건이 모두 승인 1건과 HELD·8로 끝나고, 보낸 키와 응답만 다른 표')
for x, n in ((214, '보낸 키'), (314, '받은 응답'), (560, '남은 기록')): f.text(x, 76, n, 13, 'rest')
y = 86
for 이름, 키, 응답, tone in (('두 사람이 경쟁', 'k1, k2', '201 / 409', 'shared'), ('같은 요청이 겹침', 'k1, k1', f'201 / 201, 같은 {짧게(같은)}', 'main'), ('응답을 잃고 다시 보냄', 'k1, k1', f'못 받음 / 201 {짧게(다시)}', 'main'), ('실패하고 다시 보냄', 'k1, k1', '500 / 201', 'main')):
    f.text(24, y + 25, 이름, 15, 'plain', True); f.box(214, y, 84, 38, 키, tone=tone, size=14); f.box(314, y, 230, 38, 응답, size=14, bold=False); f.box(560, y, 136, 38, '1건, HELD·8', tone='good', size=14); y += 46
f.end(y - 6)
f.save('DB-30_남은_기록은_같아요')

# ── 30.2 DB의 말 ─────────────────────────────────────────────
X2 = 읽기('approval_show_T3_T7_T2_T6_X2.pg.txt').split('\nX2. ')[1]; assert 'DB 오류 23505' in X2 and '응답 409 KEY_REUSED' in X2
f = Fig('DB의 말을 그대로 전하지 않고, 다시 읽고 답해요', 900, 'UPDATE 0행은 키를 다시 찾아 409 또는 처음 승인 번호로, 유니크 위반은 409 KEY_REUSED로 바뀌는 흐름')
for x, n in ((24, 'DB가 한 말'), (212, '다시 읽어 본 것'), (460, '손님이 받은 답')): f.text(x + 2, 76, n, 13, 'rest')
y = 86
for a, s, b, c, s2, t in (('0행', '확보 UPDATE', '키 없음, 자전거 HELD', '409', '이미 대여됨', 'rest'), ('0행', '확보 UPDATE', '키 있음, 자전거 같음', '201', '처음 승인 번호', 'good'), ('오류 23505', '승인 INSERT', '키 있음, 자전거 다름', '409', '키를 잘못 다시 씀', 'bad')):
    f.box(24, y, 140, 54, a, sub=s, tone='shared'); f.box(212, y, 200, 54, b, size=14); f.box(460, y, 236, 54, c, sub=s2, tone=t); f.arrow(164, y + 27, 210, y + 27); f.arrow(412, y + 27, 458, y + 27); y += 64
f.end(y - 6)
f.save('DB-30_DB의_말과_서버의_답')

# ── 30.3 틀린 구현 ───────────────────────────────────────────
f = Fig('한 줄만 틀려도 다른 사고가 나요', 900, '조건 없이 바꾸면 둘 다 승인되고, 0행을 바로 품절로 답하면 내 승인을 못 받고, 자동 커밋이면 주인 없는 대여가 남는 코드와 결과')
f.cols(74, '틀린 곳', '바뀐 코드', '손님이 겪은 일', widths=(136, 364, 132))
W = (136, 364, 132)
y = f.duo(84, '조건을 뺐어요', "UPDATE bike SET bike_state = 'HELD', …\n[[WHERE tenant_id = ? AND bike_id = ?]]", '둘 다 승인\n자전거는 한 대', 'bad', miss='상태와 버전 조건이 없어요', widths=W)
y = f.duo(y, '다시 안 읽어요', 'return x == null ? Response.fail(409, …', '내 승인인데\n409를 받음', 'bad', miss='새 트랜잭션에서 다시 읽지 않아요', widths=W)
y = f.duo(y, '묶지 않았어요', 'con.[[setAutoCommit(true)]];', '주인 없는 대여\nHELD, 승인 0건', 'bad', widths=W)
f.end(y)
f.save('DB-30_틀린_구현')

# ── 30.4 응답만, 기록만 ──────────────────────────────────────
f = Fig('기록이 멀쩡해도 손님은 틀린 답을 들어요', 900, '틀린 구현 여덟 개를 응답만 보면 모두, 기록만 보면 세 개, 사후 쿼리로는 두 개 찾은 표')
X = (330, 456, 582); 수 = [0, 0, 0]
for x, n in zip(X, ('응답만', '기록만', '사후 쿼리')): f.text(x + 57, 76, n, 14, 'plain', True, 'middle')
y = 86
for r in 표('approval_views.pg.txt', 3):
    f.text(24, y + 20, r[0], 15, 'plain')
    for i, (x, c) in enumerate(zip(X, r[1:])): ok = c == '들킴'; 수[i] += ok; f.box(x, y + 1, 114, 28, '찾음' if ok else '·', tone='good' if ok else 'rest', size=14, dashed=not ok)
    y += 32
for x, n, t in zip(X, 수, ('good', 'bad', 'bad')): f.text(x + 57, y + 22, f'{n} / 8', 16, t, True, 'middle')
f.end(y + 26)
f.save('DB-30_응답만_기록만')

# ── 30.5 겹쳐야 ──────────────────────────────────────────────
L = {r[0]: [int(v) for v in r[1:]] for r in 표('approval_luck.pg.txt', 3)}
f = Fig('틀린 구현을 200번씩 시험하면 몇 번 들킬까요?', 900, 'PostgreSQL에서 키를 먼저 읽는 구현은 차례로 보내면 0번, 그냥 동시에 보내면 7번, 겹치게 만들면 200번 들키고, 조건 없는 UPDATE는 0번, 200번, 200번 들키는 막대')
y = 62
for k, 이름 in (('조건 없이 UPDATE', '조건 없이 UPDATE'), ('키를 먼저, 자전거를 나중에 읽음', '키를 먼저 읽음')):
    f.text(24, y + 16, 이름, 15, 'plain', True); y += 26
    for n, v, t in zip(('차례로 두 번', '그냥 동시에', '겹치게 만듦'), L[k], ('rest', 'shared', 'good')):
        f.text(24, y + 19, n, 14, 'rest'); f.bar(140, y + 3, max(v / 200 * 440, 3), 24, '', t); f.text(140 + max(v / 200 * 440, 3) + 10, y + 20, f'{v}번', 15, 'bad' if v < 100 else 'good', True); y += 31
    y += 12
f.end(y - 8)
f.save('DB-30_겹쳐야_드러나요')

# ── 30.7 죽은 자리 ───────────────────────────────────────────
C = 표('approval_crash.pg.txt', 2); assert C == 표('approval_crash.mysql.txt', 2)
f = Fig('서버가 죽은 자리마다 남는 것이 달라요', 900, '확보하기 전, 확보한 뒤, 승인을 적은 뒤, 커밋한 뒤에 서버를 죽였을 때, 트랜잭션으로 묶으면 전부 없거나 전부 있고, 묶지 않으면 확보한 뒤에 HELD와 승인 0건이 남는 비교')
자리 = ('확보하기 전', '확보한 뒤', '승인을 적은 뒤', '커밋한 뒤'); X = [128 + i * 144 for i in range(4)]
for x, n in zip(X, 자리): f.text(x + 68, 78, n, 14, 'plain', True, 'middle')
y = 90
for 구현, 이름 in (('올바른 구현', '묶었을 때'), ('트랜잭션으로 안 묶음', '안 묶었을 때')):
    f.text(24, y + 36, 이름, 15, 'plain', True)
    for x, n in zip(X, 자리):
        남음 = next(r for r in C if r[0] == 구현 and r[1] == n)[2]; 상태, 승인 = 남음.split(', '); 깨짐 = 'HELD' in 상태 and 승인 == '승인 0건'
        f.box(x, y, 136, 60, 상태, sub=승인, tone='bad' if 깨짐 else 'good' if 'HELD' in 상태 else 'rest', size=14)
    y += 72
f.end(y - 6)
f.save('DB-30_죽은_자리마다')
