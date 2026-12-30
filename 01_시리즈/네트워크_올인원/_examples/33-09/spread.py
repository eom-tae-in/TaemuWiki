"""흐름과 같은 수의 길이 있을 때, 해시로 아무 길이나 고르면 얼마나 겹치나.   1.0이면 모두 제 속도예요"""
import math, random
random.seed(33)
def slowest(links, pieces, times=10_000):                 # 흐름마다 pieces 조각으로 나눠 조각마다 길을 골라요
    total = 0
    for _ in range(times):
        load = [0] * links
        for _ in range(links * pieces): load[random.randrange(links)] += 1
        total += pieces / max(max(load), pieces)
    return total / times
for links in (8, 16): print(f"길 {links}개: 하나도 안 겹칠 확률 {math.factorial(links) / links ** links:.4%}, 가장 느린 흐름의 속도  통째 {slowest(links, 1):.0%}  16조각 {slowest(links, 16, 2_000):.0%}")
