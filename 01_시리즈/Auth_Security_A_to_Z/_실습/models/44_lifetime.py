"""토큰의 수명을 바꾸면 무엇이 늘고 줄까요. 이용 기록은 모두 지어냈어요."""
from datetime import datetime, timedelta


def wide(c): return ord(c) >= 0x1100
def pad(s, w): return str(s) + ' ' * max(0, w - sum(2 if wide(c) else 1 for c in str(s)))
def row(ws, *cells): print(''.join(pad(c, w) for c, w in zip(cells, ws)).rstrip())
def say(m): return (f'{int(m)}분' + (' 30초' if m % 1 else '')) if m < 60 else f'{int(m // 60)}시간' if m < 1440 else f'{int(m // 1440)}일'


USERS, ACTIVE = 10_000, 4 * 60                    # 이용자, 하루에 켜 두는 분
W = (12, 22, 22, 22)
row(W, '수명', '훔친 뒤 쓸 수 있는', '갱신 요청', '인가 서버가 멈추면')
row(W, '', '가장 긴 시간', '하루(1만 명)', '반이 막히기까지')
for ttl in (5, 15, 60, 1440, 43_200):
    daily = USERS * (ACTIVE / ttl if ttl <= ACTIVE else 1440 / max(ttl, 1440))      # 켤 때마다 한 번은 새로 받아요
    row(W, say(ttl), say(ttl), f'{daily:,.0f}번', say(ttl / 2))

# #region idle
def logins(uses, idle, absolute):
    """쓴 시각들을 보고, 몇 번 로그인해야 했는지 세요."""
    count, began, last = 0, None, None
    for t in uses:
        if began is None or t - last > idle or t - began > absolute:
            count, began = count + 1, t
        last = t
    return count
# #endregion


DAY = datetime(2026, 12, 1)
hours = lambda *hm: [timedelta(hours=h, minutes=m) for h, m in hm]
call = [DAY + timedelta(days=d) + t for d in range(30) if (DAY + timedelta(days=d)).weekday() < 5
        for t in hours(*[(h, m) for h in range(9, 18) if h != 12 for m in range(0, 60, 10)])]
rider = [DAY + timedelta(days=d) + t for d in range(0, 30, 3) for t in hours((8, 0), (8, 25), (19, 0), (19, 20))]
kiosk = [DAY + timedelta(days=d) + t for d in range(30) for t in hours(*[(h, 0) for h in range(7, 23)])]
POLICY = {'30분, 12시간': (timedelta(minutes=30), timedelta(hours=12)),
          '8시간, 1일': (timedelta(hours=8), timedelta(days=1)),
          '14일, 90일': (timedelta(days=14), timedelta(days=90))}
print()
V = (26, 16, 16, 16)
row(V, '한 달 동안 다시 로그인', *POLICY)
for name, uses in (('콜센터 상담원', call), ('자전거 이용자', rider), ('대여소 화면', kiosk)):
    row(V, name, *[f'{logins(uses, *p)}번' for p in POLICY.values()])
