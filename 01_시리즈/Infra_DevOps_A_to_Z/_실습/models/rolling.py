"""44장: 새 버전으로 바꾸는 동안 Pod가 몇 개까지 늘고, 몇 개까지 줄고, DB 연결은 몇 개가 필요한가."""
import math, pathlib, sys
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent.parent))
from table import flush

#region bounds
def count(value, replicas, up):          # "25%"는 추가할 때 올림, 빠질 때 내림이에요
    if isinstance(value, int): return value
    n = replicas * int(value.rstrip('%')) / 100
    return math.ceil(n) if up else math.floor(n)

def bounds(replicas, surge, unavailable):
    s, u = count(surge, replicas, True), count(unavailable, replicas, False)
    if s == u == 0: u = 1                # 둘 다 0이면 한 걸음도 못 가요. 그래서 하나는 빠지게 해요
    return replicas + s, replicas - u    # 가장 많을 때(종료 중은 빼고), 요청을 받는 가장 적은 수
#endregion bounds

def show(rows):
    flush([[str(c) for c in r] for r in rows])

if __name__ == '__main__':
    rows = [('원하는 수', 'maxSurge', 'maxUnavailable', '켜진 Pod 최대', '받는 Pod 최소', '최소일 때 한 개가 맡는 몫')]
    for r, s, u in ((2, 1, 0), (4, 1, 0), (4, '25%', '25%'), (4, 0, 1), (3, '25%', '25%'), (2, '25%', '25%'), (10, '25%', '25%'), (10, 1, 0)):
        most, least = bounds(r, s, u); rows.append((f'{r}개', s, u, f'{most}개', f'{least}개', f'{r / least * 100:.0f}%'))
    show(rows); print()
    print('[DB 연결: Pod마다 12개, 쓸 수 있는 것은 144개]')
    rows = [('평시', '추가', '종료 중', '필요한 연결', '144개 안에')]
    for n, s, t in ((10, 1, 1), (11, 1, 1), (10, 3, 1), (8, 1, 3)):
        need = (n + s + t) * 12; rows.append((f'{n}개', f'{s}개', f'{t}개', f'{need}개', '들어가요' if need <= 144 else f'{need - 144}개 모자라요'))
    show(rows)
