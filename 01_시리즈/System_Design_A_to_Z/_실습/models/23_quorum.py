"""과반이면 왜 두 리더가 함께 뽑히지 못하나요? 서버 수마다 모든 모임을 다 만들어 봐요."""
from itertools import combinations


# #region meet
def apart(n, q):                         # q대씩 모인 두 모임이 하나도 안 겹치는 짝의 수
    groups = [set(g) for g in combinations(range(n), q)]
    return sum(not (a & b) for a, b in combinations(groups, 2))
# #endregion


print("서버  정족수  꺼져도 되는 수  겹치지 않는 두 모임")
for n, q in ((3, 2), (4, 2), (4, 3), (5, 3)):
    print(f"{n}대   {q}대     {n - q}대            {apart(n, q)}짝" + ("   ← 리더가 둘 뽑힐 수 있어요" if apart(n, q) else ""))
print()
print("3대에 저장하고 읽을 때, 방금 쓴 값을 못 보는 경우")
for w, r in ((1, 1), (2, 1), (2, 2), (3, 1)):
    cases = [(set(a), set(b)) for a in combinations(range(3), w) for b in combinations(range(3), r)]
    print(f"  쓰기 {w}대, 읽기 {r}대: {sum(not (a & b) for a, b in cases)}/{len(cases)}")
