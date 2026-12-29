"""지도를 열어 둔 18,000명이 6초마다 새로고침할 때, 1초마다 몇 건이 도착하는지 세요. 계산 모델이에요."""
import random
from itertools import chain, repeat

USERS, EVERY, SECONDS = 18_000, 6.0, 30
random.seed(7)
some = random.uniform
def shaky():
    while True: yield some(4.8, 7.2)

# #region arrive
def arrive(gaps):
    """gaps()는 한 사람의 '다음 조회까지 기다릴 시간'들이에요. 1초 칸마다 도착한 건수를 돌려줘요."""
    box = [0] * SECONDS
    for _ in range(USERS):
        t = 0.0
        for gap in gaps():
            t += gap
            if t >= SECONDS: break
            box[int(t)] += 1
    return box
# #endregion

# #region ways
ways = {
    "저마다 다른 때 열었음":       lambda: chain([some(0, 6)], repeat(6.0)),
    "8시 정각에 다 같이":         lambda: chain([0.0], repeat(6.0)),
    "다 같이, 간격을 4.8~7.2초로": lambda: chain([0.0], shaky()),
    "다 같이, 두 번째만 0~6초로":  lambda: chain([0.0, some(0, 6)], repeat(6.0)),
}
# #endregion
print("1초마다 도착한 조회. 왼쪽 끝이 8시 정각")
for name, gaps in ways.items():
    box = arrive(gaps); later = box[6:]
    print(f"[{name}]")
    print(" " + "".join(f"{n:>7,}" for n in box[:10]))
    print(f"  6초 뒤부터: 1초 평균 {sum(later) / len(later):,.0f}, 가장 붐빈 1초 {max(later):,}")
