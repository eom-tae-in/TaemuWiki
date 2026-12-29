prints = []
for bike in ["B17", "B18", "B19"]:
    prints.append(lambda: bike)                 # 값이 아니라 변수 bike를 기억해요
print(*[p() for p in prints])
prints = [lambda bike=bike: bike for bike in ["B17", "B18", "B19"]]   # 만들 때의 값을 붙잡아요
print(*[p() for p in prints])
