"""20장의 그림. 값은 실행 결과(_실습/results)에서 읽어요"""
from 공통 import Fig, 결과

따로 = 결과('20-01')[0]; 되돌림 = 결과('20-02', n=-2)[0]; 확정 = 결과('20-03')[0]     # bike_id, bike_state, version_no, …
assert 따로[1:] == ['HELD', '8', '0'] and 되돌림[1:] == ['AVAILABLE', '7'] and 확정[1:4] == ['HELD', '8', 'AP001'], (따로, 되돌림, 확정)

# ── 대표 ──────────────────────────────────────────────────────
f = Fig('승인 기록을 남기다가 실패하면', 900, '자전거 확보는 성공하고 승인 기록이 실패했을 때, 따로 보내면 HELD에 기록 0건이 남고 묶어 보내면 AVAILABLE에 기록 0건으로 돌아가는 비교')
f.text(250, 80, '자전거 B17', 14, 'rest', True, 'middle'); f.text(430, 80, '승인 기록', 14, 'rest', True, 'middle')
for i, (t, st, tone, 말) in enumerate((('처음', 'AVAILABLE', 'plain', ''), ('따로 보냄', 따로[1], 'bad', '아무도 못 빌려요'), ('묶어 보냄', 되돌림[1], 'good', '다시 빌릴 수 있어요'))):
    y = 92 + i * 52; f.text(24, y + 27, t, 15.5, tone, True); f.box(170, y, 160, 42, st, tone=tone, size=15.5); f.box(350, y, 160, 42, '0건', tone='plain', size=15.5)
    if 말: f.text(528, y + 27, 말, 15, tone, True)
f.end(256)
f.save('DB-20_반만_된_승인')

# ── 20.1 앞 문장은 이미 저장 ──────────────────────────────────
f = Fig('두 번째가 거절돼도 첫 번째는 남아요', 900, f'UPDATE가 성공해 B17이 {따로[1]}, 버전 {따로[2]}로 저장된 뒤, B99를 가리키는 INSERT가 거절된 차례')
f.box(24, 82, 130, 54, 'AVAILABLE', '버전 7', size=14.5); f.arrow(158, 109, 226, 109, 'UPDATE', 'good'); f.box(230, 82, 130, 54, 따로[1], f'버전 {따로[2]}', tone='bad', size=14.5)
f.arrow(364, 109, 432, 109, 'INSERT', 'bad'); f.empty(436, 82, 120, 54, '기록 거절'); f.text(570, 114, 'B99는 없어요', 14.5, 'bad', True); f.text(295, 160, '그대로 저장됨', 14.5, 'bad', True, 'middle')
f.end(180)
f.save('DB-20_앞_문장은_남아요')

# ── 20.2 묶음의 두 끝 ─────────────────────────────────────────
f = Fig('묶음은 두 가지로만 끝나요', 900, f'묶음 안에서 INSERT가 실패하면 ROLLBACK으로 {되돌림[1]} 버전 {되돌림[2]}, 기록 0건으로 돌아가고, 둘 다 성공하면 COMMIT으로 {확정[1]} 버전 {확정[2]}, 기록 {확정[3]}이 함께 저장되는 비교')
for i, (ins, end, st, v, rec, tone) in enumerate((('기록 거절', 'ROLLBACK', 되돌림[1], 되돌림[2], '기록 없음', 'bad'), (f'기록 {확정[3]}', 'COMMIT', 확정[1], 확정[2], f'기록 {확정[3]}', 'good'))):
    y = 78 + i * 84; f.box(24, y, 300, 66, '', tone='shared', dashed=True); f.box(38, y + 12, 130, 42, 'HELD, 8', tone='plain', size=14.5)
    f.empty(180, y + 12, 130, 42, ins) if i == 0 else f.box(180, y + 12, 130, 42, ins, tone='plain', size=14.5)
    f.arrow(330, y + 33, 446, y + 33, end, tone); f.box(452, y + 6, 128, 54, st, f'버전 {v}', tone='main', size=14.5); f.box(588, y + 6, 108, 54, rec, tone='main', size=14)
f.end(250)
f.save('DB-20_묶음의_두_끝')

# ── 20.3 커밋 전에는 나에게만 ─────────────────────────────────
f = Fig('COMMIT을 지나야 남에게 보여요', 900, 'A가 B17을 HELD, 8로 바꾸면 A에게는 바로 보이고 B에게는 COMMIT 전까지 AVAILABLE, 7로, COMMIT 뒤에는 HELD, 8로 보이는 시간표')
f.text(24, 105, '세션 A', 15, 'main', True); f.text(24, 169, '세션 B', 15, 'shared', True)
f.bar(110, 82, 300, 38, 'HELD, 8 (나에게만)', tone='main', size=14.5); f.bar(414, 82, 282, 38, 'HELD, 8 (저장됨)', tone='good', size=14.5)
f.line(412, 72, 412, 196, 'plain', width=2); f.text(420, 214, 'COMMIT', 14.5, 'plain', True, 'middle')
f.box(200, 146, 150, 38, 'AVAILABLE, 7', tone='shared', size=14.5); f.box(480, 146, 150, 38, 'HELD, 8', tone='shared', size=14.5); f.text(110, 170, '읽으면', 14, 'rest', True)
f.end(230)
f.save('DB-20_커밋_전과_후')

# ── 20.5 문장이 실패하면 ──────────────────────────────────────
m4 = [r[0] for r in 결과('20-04')]; p4 = [r[0] for r in 결과('20-04', 'pg')]
assert m4 == ['1', '2'] and p4 == [], (m4, p4)
f = Fig('가운데 문장이 실패한 뒤', 900, '1번을 넣고, 겹친 1번이 실패하고, 2번을 넣고 COMMIT하면 MySQL에는 1번과 2번이 남고 PostgreSQL은 모두 거절해 아무것도 남지 않는 비교')
for x, t in ((172, '1번'), (276, '또 1번'), (380, '2번'), (496, 'COMMIT'), (640, '남은 줄')): f.text(x + 0, 80, t, 14.5, 'rest', True, 'middle')
for i, (t, second, third, com, left, tone) in enumerate((('MySQL', '실패', '들어감', '저장', '1번, 2번', 'main'), ('PostgreSQL', '실패', '거절', 'ROLLBACK', '없음', 'main'))):
    y = 92 + i * 54; f.text(24, y + 27, t, 15, 'plain', True); f.box(124, y, 96, 42, '들어감', tone='good', size=14.5); f.box(228, y, 96, 42, second, tone='bad', size=14.5)
    f.box(332, y, 96, 42, third, tone='good' if i == 0 else 'bad', size=14.5); f.box(438, y, 116, 42, com, tone='plain', size=14.5); f.arrow(558, y + 21, 580, y + 21); f.box(584, y, 112, 42, left, tone='main', size=14.5) if i == 0 else f.empty(584, y, 112, 42, left)
f.end(208)
f.save('DB-20_문장이_실패하면')

# ── 20.6 세이브포인트 ─────────────────────────────────────────
s5 = [r[0] for r in 결과('20-05')]; assert s5 == ['1', '3'] == [r[0] for r in 결과('20-05', 'pg')]
f = Fig('표시해 둔 자리까지만 돌아가요', 900, '1번을 넣고 세이브포인트를 표시한 뒤, 겹친 번호가 실패하면 표시로 돌아가 3번을 넣고 COMMIT해 1번과 3번이 남는 흐름')
f.box(24, 104, 90, 44, '1번', tone='good', size=15); f.arrow(118, 126, 152, 126); f.box(156, 104, 120, 44, '표시', tone='shared', size=15); f.arrow(280, 126, 314, 126); f.box(318, 104, 100, 44, '또 1번', tone='bad', size=15)
f.line(368, 104, 368, 84, 'bad'); f.line(368, 84, 216, 84, 'bad'); f.arrow(216, 84, 216, 102, '', 'bad'); f.text(292, 78, '되돌아가기', 14, 'bad', True, 'middle')
f.line(216, 148, 216, 184, 'good'); f.arrow(216, 184, 314, 184, '', 'good'); f.box(318, 162, 100, 44, '3번', tone='good', size=15); f.arrow(422, 184, 520, 184, 'COMMIT', 'good'); f.box(524, 162, 172, 44, '1번, 3번', tone='main', size=15.5)
f.end(224)
f.save('DB-20_세이브포인트')

# ── 20.7 몰래 커밋 ────────────────────────────────────────────
assert 결과('20-06', n=-2)[0][0] == '10' and 결과('20-06')[0][0] == '1' and 결과('20-07', 'pg')[0][0] == '0'
f = Fig('MySQL은 CREATE TABLE 앞에서 저장해 버려요', 900, 'MySQL은 INSERT와 CREATE TABLE 사이에서 몰래 커밋해 ROLLBACK 뒤에도 줄과 테이블이 남고, PostgreSQL은 둘 다 되돌아가는 비교')
for i, t in enumerate(('MySQL', 'PostgreSQL')):
    y = 104 + i * 60; f.text(24, y + 27, t, 15, 'plain', True); f.box(120, y, 86, 42, 'INSERT', size=14.5); f.box(258, y, 134, 42, 'CREATE TABLE', size=14.5)
    if i == 0: f.line(232, 90, 232, 150, 'bad', width=4); f.text(232, 80, '몰래 COMMIT', 14, 'bad', True, 'middle')
    f.arrow(396, y + 21, 500, y + 21, 'ROLLBACK'); f.box(504, y, 192, 42, *(('줄도 테이블도 남음',) if i == 0 else ('둘 다 사라짐',)), tone='bad' if i == 0 else 'good', size=14.5)
f.end(226)
f.save('DB-20_몰래_커밋')

# ── 20.8 삼킨 오류 ────────────────────────────────────────────
m8, p8 = 결과('20-08')[0], 결과('20-08', 'pg')[0]; assert m8 == ['HELD', '8', '0'] and p8 == ['AVAILABLE', '7', '0'], (m8, p8)
f = Fig('화면은 성공, 데이터는 실패', 900, f'화면에는 승인되었습니다라고 나오지만 B18은 MySQL에서 {m8[0]}에 기록 0건, PostgreSQL에서 {p8[0]}에 기록 0건인 비교')
f.text(200, 80, '화면', 14, 'rest', True, 'middle'); f.text(410, 80, '자전거 B18', 14, 'rest', True, 'middle'); f.text(582, 80, '승인 기록', 14, 'rest', True, 'middle')
for i, (t, r) in enumerate((('MySQL', m8), ('PostgreSQL', p8))):
    y = 92 + i * 52; f.text(24, y + 27, t, 15, 'plain', True); f.box(120, y, 160, 42, '승인되었습니다', tone='shared', size=14.5); f.box(330, y, 160, 42, r[0], tone='bad' if r[0] == 'HELD' else 'plain', size=15); f.empty(510, y, 144, 42, '0건')
f.end(204)
f.save('DB-20_삼킨_오류')
