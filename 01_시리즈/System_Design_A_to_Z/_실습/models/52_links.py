"""짧은 URL 서비스의 크기. 하루 수는 가정이고 나머지는 그 가정에서 나온 계산이에요."""
import math

# #region size
DAY = 86_400
NEW, CLICKS = 1_000_000, 100_000_000          # 가정: 하루 새 링크, 하루 클릭
PEAK = 10                                     # 가정: 혼잡은 평균의 10배
ROW = 500                                     # 가정: 링크 한 줄 500바이트
links = NEW * 365 * 5                         # 5년 동안 쌓이는 링크
make, visit = NEW / DAY, CLICKS / DAY         # 초당 평균
# #endregion
print(f"새 링크     평균 {make:8,.1f}/s   혼잡 {make * PEAK:8,.0f}/s")
print(f"클릭        평균 {visit:8,.1f}/s   혼잡 {visit * PEAK:8,.0f}/s")
print(f"5년 링크    {links / 1e8:.2f}억 개, {links * ROW / 1e12:.2f}TB")

# #region space
print("\n자리  만들 수 있는 이름  5년 뒤 찬 비율  무작위 하나가 부딪힐 확률  평균 뽑는 횟수")
for n in (5, 6, 7, 8):
    space = 62 ** n                           # 0~9, a~z, A~Z
    full = links / space
    tries = f"{1 / (1 - full):.4f}번" if full < 1 else "모자라요"
    print(f"{n}    {space / 1e8:13,.1f}억  {full:12.3%}  {min(full, 1):18.3%}  {tries:>18}")
# #endregion

# #region edge
print("\n[클릭 하나가 닿는 곳. 혼잡 때]")
peak = CLICKS / DAY * PEAK
for name, hit in (("엣지에서 90% 끝남", 0.9), ("엣지에서 99% 끝남", 0.99), ("엣지가 비었음", 0.0)):
    print(f"  {name:<14} 원본 {peak * (1 - hit):8,.0f}/s")
servers = math.ceil(peak * 0.1 / 2_000 / 0.6)
print(f"  원본 서버: {peak * 0.1:,.0f}/s ÷ 한 대 2,000/s(가정) ÷ 60%까지만 = {servers}대, 하나 여유 {servers + 1}대")
# #endregion
