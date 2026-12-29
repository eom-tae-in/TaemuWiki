"""5초 멈췄다 돌아온 서버가 다시 제 몫을 하기까지. 계산으로만 흘린 모델이에요.
서버는 초당 100건을 차례로 처리하고, 새 요청은 초당 80건이에요. 앱은 1초만 기다리고, 서버는 앱이 떠난 줄 몰라요."""
import heapq, random
from collections import deque

NEW, CAP, WAIT = 80, 100, 1.0            # 초당 새 요청, 초당 처리, 앱이 기다리는 시간
DOWN, UP, END = 10.0, 15.0, 315.0        # 멈춘 때, 돌아온 때, 그만 볼 때

def run(policy, tries=3, limit=None):
    rnd = random.Random(37); events, seq = [], 0
    def at(t, kind, *data):
        nonlocal seq; seq += 1; heapq.heappush(events, (t, seq, kind, data))
    for i in range(int(END * NEW)): at(i / NEW, 'send', i, 1)
    queue, done, busy = deque(), {}, 0.0
    tokens, blocked, recent, trial, sent = 10.0, 0.0, deque(), False, 0
    born = lambda i: i / NEW
    while events:
        t, _, kind, data = heapq.heappop(events)
        if t > END: break
        while queue and busy <= t:                              # 서버가 그사이 한 일
            when, i, n = queue[0]; start = max(busy, when)
            if DOWN <= start < UP: start = UP
            if start > t: break
            queue.popleft()
            busy = start + 1 / CAP
            if busy <= when + WAIT: done.setdefault(i, busy)
        if kind == 'send':
            i, n = data
            if policy == 'breaker':
                if t < blocked: continue                        # 끊겨 있어요. 바로 포기
                if trial and rnd.random() > 0.05: continue      # 시험 중에는 조금만 보내요
            if n == 1: tokens = min(10, tokens + 0.1)
            if limit and len(queue) >= limit: at(t, 'give_up', i, n); continue      # 바로 거절. 서버는 일하지 않아요
            queue.append((t, i, n)); sent += 1; at(t + WAIT, 'give_up', i, n)
        else:
            i, n = data; ok = i in done
            if policy == 'breaker':
                recent.append((t, ok))
                while recent and recent[0][0] < t - 1: recent.popleft()
                if trial: trial = not ok; blocked = blocked if ok else t + 1; recent.clear()
                elif len(recent) >= 20 and sum(not o for _, o in recent) * 2 > len(recent): blocked = t + 1; trial = True; recent.clear()
            if ok or n >= tries: continue
            if policy == 'none': continue
            if policy == 'budget':
                if tokens < 1: continue
                tokens -= 1
            pause = 0 if policy == 'now' else rnd.uniform(0, 0.5 * 2 ** n)
            at(t + pause, 'send', i, n + 1)
    ok = [0] * int(END)
    for i in done: ok[int(born(i))] += 1
    back = next((s for s in range(int(UP), int(END) - 5) if all(ok[s + k] >= NEW * 0.95 for k in range(3))), None)
    failed = sum(NEW - ok[s] for s in range(int(DOWN) - 1, int(END) - 5))
    return back, failed, ok

if __name__ == '__main__':
    print('서버가 돌아온 뒤 다시 95%가 성공하기까지')
    for name, kw in [('재시도 없음', dict(policy='none')), ('바로 다시, 세 번까지', dict(policy='now')), ('늘려 가며 흩어서, 세 번까지', dict(policy='jitter')),
                     ('재시도를 새 요청의 10%까지', dict(policy='budget')), ('회로 차단기', dict(policy='breaker')), ('흩어서 세 번, 대기열은 50건까지', dict(policy='jitter', limit=50))]:
        back, failed, _ = run(**kw); w = sum(2 if ord(c) > 0x10ff else 1 for c in name)
        print(name + ' ' * (34 - w) + (f'{back - UP:4.0f}초' if back else '5분이 지나도 안 돌아옴') + f'   실패 {failed:,}건')
    # 1,000명이 같은 순간에 실패했어요. 다음 시도가 10ms 칸마다 몇 건 몰리나요?
    rnd = random.Random(1); print('\n[1,000명이 한꺼번에 실패한 뒤 첫 재시도. 10ms 동안 가장 몰린 수]')
    for name, pick in [('모두 1초 뒤', lambda: 1.0), ('0초에서 1초 사이 아무 때나', lambda: rnd.uniform(0, 1))]:
        slots = {}
        for _ in range(1000): k = int(pick() * 100); slots[k] = slots.get(k, 0) + 1
        print(name + ' ' * (34 - sum(2 if ord(c) > 0x10ff else 1 for c in name)) + f'{max(slots.values()):,}건')
