"""1초에 100건을 처리하는 곳에 10초 동안 150건씩, 그 뒤로 50건씩 와요. 이용자는 2초만 기다려요. 줄의 길이에 한도를 두면 무엇이 달라지는지 계산해요."""
from collections import deque

#region queue
def run(limit, seconds=30, wait=2.0, speed=100):
    line, useful, wasted, refused = deque(), [0] * seconds, 0, 0
    for tick in range(seconds * speed):          # 한 칸에 한 건을 처리해요
        now = tick / speed
        busy = now < 10
        for _ in range((tick % 2) + 1 if busy else tick % 2):
            if len(line) < limit: line.append(now)
            else: refused += 1                   # 바로 "잠시 뒤에"라고 답해요
        if line:
            if now - line.popleft() <= wait: useful[int(now)] += 1
            else: wasted += 1                    # 떠난 사람의 일을 했어요
    return useful, wasted, refused
#endregion

def w(s, n): return s + ' ' * (n - sum(2 if ord(c) > 0x1100 else 1 for c in s))
if __name__ == '__main__':
    print(w('줄의 한도', 14) + w('제때 답함', 12) + w('떠난 뒤에 함', 14) + '바로 거절')
    for name, limit in (('없음', 10**9), ('150건', 150), ('50건', 50)):
        u, late, no = run(limit); print(w(name, 14) + w(f'{sum(u):,}건', 12) + w(f'{late:,}건', 14) + f'{no:,}건')
    u, _, _ = run(10**9); v, _, _ = run(150)
    print('\n1초마다 제때 답한 수'); print(w('초', 14) + ' '.join(f'{s:>3}' for s in range(1, 26, 3)))
    print(w('한도 없음', 14) + ' '.join(f'{u[s - 1]:>3}' for s in range(1, 26, 3))); print(w('한도 150건', 14) + ' '.join(f'{v[s - 1]:>3}' for s in range(1, 26, 3)))
