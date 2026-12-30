"""hpa.py [처음=2 한도=100 켜짐=40 목표=60 앱하나=870 평소=658 튐=1972 오름=120]
손님이 두 분 만에 세 배가 될 때, HPA가 앱을 언제 몇 개로 늘리는지 1초씩 셈해요. HPA의 나눗셈과 기본 규칙만 옮긴 거예요"""
import math, sys
A = {"처음": 2, "한도": 100, "켜짐": 40, "목표": 60, "앱하나": 870, "평소": 658, "튐": 1972, "오름": 120}
for x in sys.argv[1:]: k, v = x.split("="); A[k] = float(v)
least, cap, start, goal, each, low, high, rise = (A[k] for k in ("처음", "한도", "켜짐", "목표", "앱하나", "평소", "튐", "오름"))
born, use, lost, seen = [-1e9] * int(least), [], 0, None
for t in range(-60, 601):
    want = low + (high - low) * min(max(t, 0) / rise, 1); ready = sum(t - b >= start for b in born); can = ready * each * cap / 100
    use.append(min(want, can) / each * 100); lost += max(0, want - can)                      # CPU 사용률의 합(%). 한도보다 더는 못 써요
    if t >= 0 and t % 15 == 0:                                                               # HPA는 15초마다 셈해요
        old = use[-16] if len(use) > 15 else use[0]                                          # 지표는 15초쯤 옛것이에요
        ratio = old / len(born) / goal                                                       # 켜지는 중인 앱은 0%로 쳐요
        if old / max(ready, 1) / goal > 1.1 and ratio > 1:
            more = min(math.ceil(len(born) * ratio), max(len(born) * 2, len(born) + 4))      # 15초에 두 배나 네 개 가운데 큰 쪽까지
            born += [t] * (more - len(born))
    now = (ready, len(born))
    if now != seen and t >= 0: print(f"{t:4}초  손님 {want:5.0f}/초  켜진 앱 {ready:2}  켜지는 중 {len(born) - ready:2}  받을 수 있는 수 {can:5.0f}/초"); seen = now
print(f"못 받은 요청 {lost:,.0f}개")
