"""05장의 그림. 값은 _실습/results/05.mysql.json 에서 읽어요 (02-08의 요금도)"""
from 공통 import Fig, 결과

요금 = {r[1]: r[6] for r in 결과('00-01') if r[0] == 'A'}
all_, is5, not5, unk = map(int, 결과('05-01')[0])

# ── 대표: 어디에도 안 든 한 건 ────────────────────────────────
f = Fig('모르는 요금은 어느 쪽에도 못 들어가요', 900, '대여 일곱 건을 500원인지 물으면 R04는 참, R01 R02 R03 R05 R07은 거짓, 요금을 모르는 R06은 모름이 되어 두 질문 모두에서 빠지는 그림')
for y, n, q, t, ks in ((70, is5, '500원이다', 'good', [k for k, v in 요금.items() if v and int(v) == 500]), (130, not5, '500원이 아니다', 'main', [k for k, v in 요금.items() if v is not None and int(v) != 500]), (190, unk, '모름', 'bad', [k for k, v in 요금.items() if v is None])):
    assert len(ks) == n; f.box(24, y, 146, 48, q, tone=t)
    for i, k in enumerate(ks): f.box(186 + i * 84, y, 76, 48, k, sub='NULL' if 요금[k] is None else f'{int(요금[k]):,}원', tone=t, size=14)
    f.text(624, y + 31, f'{n}건', 19, t, True)
f.end(248)
f.save('DB-05_어디에도_안_든_한_건')

# ── 5.2 모르는 쪽을 바꿔 보기 ─────────────────────────────────
f = Fig('모르는 쪽을 참과 거짓으로 바꿔 봐요', 900, 'NULL AND FALSE는 모르는 쪽이 무엇이든 거짓, NULL AND TRUE는 달라지므로 모름, NULL OR TRUE는 참, NULL OR FALSE는 모름이 되는 표')
말 = {'0': '거짓', '1': '참', None: '모름'}; r = 결과('05-02')[0]
for x, h in ((262, '참이라면'), (394, '거짓이라면'), (580, '답')): f.text(x + 58, 82, h, 14, 'rest', anchor='middle')
for i, (e, a, b) in enumerate((('NULL AND FALSE', '거짓', '거짓'), ('NULL AND TRUE', '참', '거짓'), ('NULL OR TRUE', '참', '참'), ('NULL OR FALSE', '참', '거짓'))):
    y = 94 + i * 46; v = 말[None if r[i] is None else str(r[i])]; t = 'bad' if v == '모름' else 'good'; assert v == (a if a == b else '모름')
    f.box(24, y, 210, 38, e, code=True, size=14); f.box(262, y, 116, 38, a); f.box(394, y, 116, 38, b); f.arrow(510, y + 19, 576, y + 19, tone=t); f.box(580, y, 116, 38, v, tone=t)
f.end(280)
f.save('DB-05_모르는_쪽을_바꿔_봐요')

# ── 5.3 번짐 ──────────────────────────────────────────────────
f = Fig('모르는 값에 더하면 모르는 값이에요', 900, 'R05의 0원에 100을 더하면 100이지만 R06의 NULL에 100을 더하면 NULL이고, COALESCE로 0으로 바꾸면 근거 없는 100이 되는 비교')
f.text(28, 82, '요금', 14, 'rest'); f.text(264, 82, '+ 100', 14, 'rest'); f.text(480, 82, 'COALESCE(요금, 0) + 100', 14, 'rest')
for i, (k, v, p, z) in enumerate(결과('05-04')):
    y = 94 + i * 58; n = v is None; s = lambda q: 'NULL' if q is None else str(q)
    f.box(24, y, 170, 46, s(v), sub=k, tone='shared' if n else 'plain'); f.arrow(194, y + 23, 258, y + 23); f.box(260, y, 150, 46, s(p), tone='shared' if n else 'good', size=16); f.box(476, y, 150, 46, s(z), tone='bad' if n else 'good', size=16)
f.text(640, 180, '근거 없음', 14, 'bad', True)
f.end(204)
f.save('DB-05_모름은_번져요')

# ── 5.4 평균의 분모 ───────────────────────────────────────────
n, k, s, a1, a0 = 결과('05-05')[0]
f = Fig('평균은 요금이 있는 줄로만 나눠요', 900, f'요금 합계 {int(s):,}원을 요금이 있는 {k}줄로 나누면 {a1}원, 모르는 줄까지 0으로 쳐서 {n}줄로 나누면 {a0}원인 비교')
for y, h, m, v, t, last in ((84, 'AVG(요금)', k, a1, 'good', False), (164, 'NULL을 0으로', n, a0, 'bad', True)):
    f.text(24, y + 25, h, 15, t, True)
    for i, (r_, w) in enumerate(요금.items()):
        x = 160 + i * 50; on = w is not None or last
        (f.box if on else f.empty)(x, y, 44, 38, ('' if w is None and not last else '0' if w is None else str(int(w))), **({'tone': 'bad' if w is None else 'plain', 'size': 13} if on else {}))
    f.text(524, y + 25, f'÷ {m}', 16, 'plain', True); f.box(578, y, 118, 38, f'{v}원', tone=t)
for i, r_ in enumerate(요금): f.text(182 + i * 50, 76, r_, 13, 'rest', anchor='middle')
f.end(212)
f.save('DB-05_평균의_분모')

# ── 5.5 NOT IN ────────────────────────────────────────────────
f = Fig('모르는 값 하나가 답을 모두 모름으로 만들어요', 900, 'R01이 목록에 없는지 물으면 R02와 다르고 R04와 다르지만 NULL과는 같은지 몰라서 전체가 모름이 되어 버려지는 그림')
f.box(24, 122, 110, 48, 'R01', sub='없나요?', tone='main')
for i, (v, a, t) in enumerate((('R02', '다름', 'good'), ('R04', '다름', 'good'), ('NULL', '모름', 'bad'))):
    y = 70 + i * 52; f.arrow(134, 146, 198, y + 20); f.box(200, y, 110, 40, v, tone='shared' if v == 'NULL' else 'plain'); f.arrow(310, y + 20, 358, y + 20, tone=t); f.box(360, y, 110, 40, a, tone=t); f.arrow(470, y + 20, 528, 146, tone=t)
f.box(530, 122, 166, 48, '모름', sub='WHERE가 버림', tone='bad')
f.end(226)
f.save('DB-05_NOT_IN이_비는_까닭')
