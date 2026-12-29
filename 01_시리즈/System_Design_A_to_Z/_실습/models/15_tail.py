"""뒤에서 부르는 곳이 많을수록 느린 하나를 만날 확률. 계산하고, 주사위를 굴려서도 확인해요."""
import random

random.seed(15)
SLOW = 0.01                                    # 저마다 100번에 한 번 느려요


# #region ask
def slow_page(n):                              # n곳에 함께 물었을 때 하나라도 느리면 화면도 느려요
    return any(random.random() < SLOW for _ in range(n))
# #endregion


print("부르는 곳   계산     10만 번 굴림")
for n in (1, 3, 10, 100):
    seen = sum(slow_page(n) for _ in range(100_000)) / 1000
    print(f"{n:4d}곳    {(1 - (1 - SLOW) ** n) * 100:5.1f}%    {seen:5.1f}%")
