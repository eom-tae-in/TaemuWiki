"""이론으로 본 대기. 도착과 처리 시간이 모두 들쭉날쭉하다고(M/M/c) 가정한 얼랑 C 공식이에요. 실제 측정이 아니에요."""
from math import factorial

# #region erlang
def erlang_c(a, c):
    """평균 a개가 바쁜 곳에 자리 c개. 도착한 요청이 '기다려야 할' 확률이에요. a < c일 때만 뜻이 있어요."""
    top = a**c / factorial(c) * c / (c - a)
    return top / (sum(a**k / factorial(k) for k in range(c)) + top)

RATE, BUSY = 180, 4.5                         # 초당 180건, 평균 4.5개 점유
HOLD = BUSY / RATE                            # 한 건이 점유하는 평균 시간 0.025초
def wait_ms(c): return erlang_c(BUSY, c) * HOLD / (c - BUSY) * 1000
# #endregion
assert abs(HOLD - 0.025) < 1e-12
print("자리  이용률  기다릴 확률  평균 대기")
for c in (5, 6, 7, 8, 10, 12):
    print(f"{c:>3}   {BUSY / c:>5.0%}   {erlang_c(BUSY, c):>8.1%}   {wait_ms(c):>7.2f}ms")
