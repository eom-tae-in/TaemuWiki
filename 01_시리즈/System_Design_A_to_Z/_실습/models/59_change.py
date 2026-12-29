"""조건을 하나씩 바꾸면 무엇이 먼저 모자라나요? '한계 ÷ 필요'를 여유로 세요. 1보다 작으면 모자라요. 계산이에요."""
import unicodedata as u
pad = lambda s, n: s + " " * (n - sum(2 if u.east_asian_width(c) in "WF" else 1 for c in s))
# #region room
BASE = dict(maps=3000, rides=30, hit=0.95,           # 혼잡 때의 가정
            body=12_000, conns=144, device=0.0054)

def room(maps, rides, hit, body, conns, device):
    """부품마다 한계 ÷ 필요. 연결과 회선은 한계의 70%까지만 써요."""
    held = maps * (1 - hit) * 0.020 + rides * 0.050  # 도착률 × 점유 시간
    return {"DB 연결": 0.7 * conns / held,
            "명령 줄": 20 / max(0.2, 20 * device) / rides,  # 58장. 한 지역에 몰릴 때
            "내보내기": 0.7 * 1e9 / (maps * body * 8),    # 1Gbps 회선
            "보상": 413 / rides}                         # 58장에서 잰 속도
# #endregion
CHANGES = [("지금 그대로", {}), ("조회가 10배", dict(maps=30_000)), ("조회 10배에 캐시도 사라짐", dict(maps=30_000, hit=0)), ("캐시만 사라짐", dict(hit=0)),
           ("대여가 10배", dict(rides=300)), ("장치 하나에 5ms -> 100ms", dict(device=0.1)), ("DB 연결 한도가 절반", dict(conns=72))]
names = list(room(**BASE))
print("  " + pad("바뀐 조건", 28) + "".join(pad(n, 10) for n in names) + "먼저 막히는 곳")
for title, change in CHANGES:
    r = room(**{**BASE, **change}); worst = min(r, key=r.get)
    print("  " + pad(title, 28) + "".join(pad(f"{r[n]:.1f}배", 10) for n in names) + (worst if r[worst] < 1 else "없음"))
