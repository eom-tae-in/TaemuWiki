"""소속이 끝난 뒤에도 옛 답으로 허락하는 시간. 1초마다 물어보는 서버를 흉내 내요. 숫자는 모두 지어냈어요."""


def wide(c): return ord(c) >= 0x1100
def pad(s, w): return str(s) + ' ' * max(0, w - sum(2 if wide(c) else 1 for c in str(s)))
def row(ws, *cells): print(''.join(pad(c, w) for c, w in zip(cells, ws)).rstrip())


ENDED = 10                       # 캐시를 채운 지 10초 뒤에 소속이 끝나요
truth = lambda now: now < ENDED  # 원천(소속을 적은 DB)이 지금 하는 말


# #region cache
class Cache:
    """답을 ttl초 동안 들고 있어요. 없으면 source에 물어요."""
    def __init__(self, source, ttl, sliding=False, keep_when_down=False):
        self.source, self.ttl = source, ttl
        self.sliding, self.keep = sliding, keep_when_down
        self.value, self.until = None, 0

    def ask(self, now):
        if now < self.until:
            if self.sliding:                  # 읽을 때마다 수명이 늘어요
                self.until = now + self.ttl
            return self.value
        try:
            self.value = self.source(now)
        except ConnectionError:
            if not (self.keep and self.value is not None):
                return False                  # 모르면 막아요
            return self.value                 # 모르면 옛 답을 써요
        self.until = now + self.ttl
        return self.value

    def forget(self): self.until = 0          # 무효화 이벤트가 왔을 때
# #endregion


# #region window
def window(ask, forget=None, event_at=None, end=600):
    """끝난 시각부터, 마지막으로 허락한 시각의 다음 초까지."""
    last = ENDED
    for now in range(end):
        if now == event_at:
            forget()
        if ask(now) and now >= ENDED:
            last = now + 1
    return last - ENDED if last < end else None      # None은 끝이 없음
# #endregion


def down(begin, finish):
    """그 사이에는 원천이 답을 못 해요."""
    def source(now):
        if begin <= now < finish: raise ConnectionError
        return truth(now)
    return source


W = (46, 10)
say = lambda what, s: row(W, what, '끝이 없음' if s is None else f'{s}초')
row(W, '캐시 60초, 채운 지 10초 뒤에 소속이 끝남', '옛 허락')
one = Cache(truth, 60); say('이벤트가 2초 뒤에 도착', window(one.ask, one.forget, ENDED + 2))
one = Cache(truth, 60); base = window(one.ask); say('이벤트가 사라짐', base)
one = Cache(truth, 60); token = lambda now: now < 300
say('사라짐 + 토큰은 290초 더 유효', window(lambda now: token(now) and one.ask(now)))
print()
row(W, '50초가 상한이 아니게 되는 때', '옛 허락')
one = Cache(truth, 60, sliding=True); say('읽을 때마다 수명이 늘어남', window(one.ask))
one = Cache(down(55, 235), 60, keep_when_down=True); say('원천이 3분 멈추고, 그동안 옛 답을 씀', window(one.ask))
one = Cache(down(55, 235), 60); say('원천이 3분 멈추고, 모르면 막음', window(one.ask))


def two(offset):
    """서버 안 캐시 뒤에 공용 캐시가 하나 더 있어요. 서버 안 캐시는 offset초에 처음 채워요."""
    shared = Cache(truth, 60); shared.ask(0); near = Cache(shared.ask, 60)
    return window(lambda now: near.ask(now) if now >= offset else False)


worst = max(range(60), key=two); say(f'공용 캐시가 한 겹 더(서버 안은 {worst}초에 채움)', two(worst))
only = lambda now: token(now)
say('캐시 없이 소속을 토큰에 적음(5분)', window(only))
assert base == 50
