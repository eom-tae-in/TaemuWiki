"""시계 없이 순서를 매겨요. 서버 셋이 주고받은 일에 번호를 붙이고, 진짜로 앞뒤가 있는 짝과 견줘요."""
# #region rule
def tick(mine, heard=0):                 # 내 일이면 +1, 편지를 받으면 더 큰 쪽에서 +1
    return max(mine, heard) + 1
# #endregion


def merge(mine, heard, me):              # 벡터 시계: 서버마다 센 수를 모두 들고 다녀요
    out = [max(a, b) for a, b in zip(mine, heard or mine)]
    out[me] += 1
    return tuple(out)


# (이름, 서버, 어떤 일에서 온 편지인가)
STORY = [("확보", 0, None), ("명령", 0, None), ("장치 확인", 1, "명령"), ("지도 새로 셈", 2, None),
         ("이용 시작", 0, "장치 확인"), ("알림", 2, "이용 시작")]
lamport, vector, cause = {}, {}, {}
last = {}
for name, server, letter in STORY:
    before = last.get(server)
    lamport[name] = tick(lamport.get(before, 0), lamport.get(letter, 0))
    vector[name] = merge(vector.get(before, (0, 0, 0)), vector.get(letter), server)
    cause[name] = {c for p in (before, letter) if p for c in cause[p] | {p}}
    last[server] = name
for name, server, letter in STORY:
    print(f"서버 {server + 1}  {name:8s} 램포트 {lamport[name]}   벡터 {vector[name]}")
less = lambda a, b: all(x <= y for x, y in zip(a, b)) and a != b
names = [s[0] for s in STORY]
broken = sum(lamport[c] >= lamport[n] for n in names for c in cause[n])
unrelated = [(a, b) for i, a in enumerate(names) for b in names[i + 1:] if a not in cause[b] and b not in cause[a]]
guessed = sum(lamport[a] != lamport[b] for a, b in unrelated)
told = sum(not less(vector[a], vector[b]) and not less(vector[b], vector[a]) for a, b in unrelated)
print(f"앞뒤가 있는 짝 {sum(len(cause[n]) for n in names)}개 가운데 램포트가 뒤집은 것 {broken}개")
print(f"서로 모르는 짝 {len(unrelated)}개: 램포트는 {guessed}개에 앞뒤를 매기고, 벡터는 {told}개를 '모름'이라고 말함")
