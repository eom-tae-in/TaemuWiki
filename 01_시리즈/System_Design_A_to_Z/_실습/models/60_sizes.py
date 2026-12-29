"""용량 계산표예요. 값을 바꿔서 다시 계산해요.  예: python3 models/60_sizes.py users=300000 hit=0.8
이름=값을 여러 개 적을 수 있어요. 적지 않은 것은 교재의 가정을 써요. 계산일 뿐, 잰 값이 아니에요."""
import sys, unicodedata as u
from math import ceil, factorial, floor
pad = lambda s, n: s + " " * max(1, n - sum(2 if u.east_asian_width(c) in "WF" else 1 for c in s))
# #region inputs
BASE = dict(
    users=150_000, opens=2, views=6,         # 하루 이용자, 앱을 연 횟수, 지도 조회
    online=18_000, every=6,                  # 혼잡할 때 지도를 켠 사람, 새로고침 간격(초)
    body=12_000, hit=0.95,                   # 지도 응답(바이트), 캐시 적중률
    rides_day=90_000, rides_rush=30,         # 하루 대여, 혼잡할 때 초당 대여
    hold_map=0.020, hold_ride=0.050,         # DB 연결을 쥐는 시간(초)
    conns=200, keep=56, pool=12,             # DB 연결 한도, 남겨 둘 것(32 + 24), 풀
    server=500, busy=0.7,                    # 한 대가 버티는 초당 요청(가정), 채울 비율
    event=800, days=30, copies=3,            # 사건 한 건(바이트), 보관 날짜, 복제본
    ride=1_980)                              # 대여 하나가 DB에 남기는 바이트(잰 값)
# #endregion

def erlang_c(a, c):
    if a >= c: return 1.0
    term, total = 1.0, 1.0
    for k in range(1, c): term *= a / k; total += term
    top = term * a / c * c / (c - a); return top / (total + top)

# #region formulas
def sizes(users, opens, views, online, every, body, hit, rides_day, rides_rush,
          hold_map, hold_ride, conns, keep, pool, server, busy, event, days, copies, ride):
    maps_day = users * opens * views
    rush = online / every
    origin = rush * (1 - hit)
    held = origin * hold_map + rides_rush * hold_ride
    seats = next(c for c in range(1, 100_000) if erlang_c(held, c) <= 0.01)
    need = ceil((rush + rides_rush) / (server * busy))
    most = floor((conns - keep) / pool)
    return [("하루 지도 조회", maps_day, "건"),
            ("하루 평균", maps_day / 86_400, "건/초"),
            ("혼잡", rush, "건/초"),
            ("지도로 나가는 양", rush * body * 8 / 1e6, "Mb/초"),
            ("원본으로 가는 지도", origin, "건/초"),
            ("쓰는 중인 DB 연결, 평균", held, "개"),
            ("백에 하나만 기다릴 자리", seats, "개"),
            ("혼잡을 받을 앱 서버", need, "대"),
            ("DB가 허락하는 앱 서버", most, "대"),
            ("배포 두 대를 뺀 것", most - 2, "대"),
            (f"반납 사건 {days}일", rides_day * event * days / 1e9, "GB"),
            (f"사건을 {copies}벌로", rides_day * event * days * copies / 1e9, "GB"),
            ("DB의 1년 자료", rides_day * 365 * ride / 1e9, "GB")]
# #endregion

change = {}
for a in sys.argv[1:]:
    k, _, v = a.partition("=")
    if k not in BASE: sys.exit(f"모르는 이름이에요: {k}. 쓸 수 있는 것: {', '.join(BASE)}")
    change[k] = float(v) if "." in v else int(v)
old, new = sizes(**BASE), sizes(**{**BASE, **change})
show = lambda v: f"{v:,.0f}" if v == int(v) or v >= 1000 else f"{v:,.1f}"
if change: print("바꾼 것: " + ", ".join(f"{k} {BASE[k]:,} -> {v:,}" for k, v in change.items()))
print(pad("", 30) + f"{'교재':>10}" + (f"{'바꾼 값':>12}" if change else ""))
for (name, a, unit), (_, b, _) in zip(old, new):
    print(pad(name, 30) + f"{show(a):>12}" + (f"{show(b):>16}" if change else "") + " " + unit)
got = {n: v for n, v, _ in new}
if got["혼잡을 받을 앱 서버"] > got["배포 두 대를 뺀 것"]:
    print(f"\n모자라요. 서버 {got['혼잡을 받을 앱 서버']}대가 필요한데, 배포까지 생각하면 DB는 {got['배포 두 대를 뺀 것']}대만 받아 줘요")
