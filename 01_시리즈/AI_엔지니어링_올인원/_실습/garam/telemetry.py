"""23장: 추적 한 건을 읽는 계산이에요. 시간 단위는 모두 밀리초예요."""
from dataclasses import dataclass


@dataclass(frozen=True)
class Span:
    id: str
    parent: str
    name: str
    start: float
    end: float
    ok: bool = True

    @property
    def ms(self):
        return self.end - self.start


def union_ms(spans):
    """겹치는 시간은 한 번만 세요. 동시에 한 일을 더하면 실제보다 길어져요."""
    total, reach = 0.0, float("-inf")
    for s in sorted(spans, key=lambda s: s.start):
        total += max(0.0, s.end - max(s.start, reach))
        reach = max(reach, s.end)
    return total


def self_ms(span, spans):
    """자식에게 맡기지 않고 직접 쓴 시간이에요."""
    return span.ms - union_ms([s for s in spans if s.parent == span.id])


def critical_path(spans):
    """끝에서 거꾸로 올라가며 전체 시간을 결정한 구간을 찾아요: (이름, 밀리초) 목록이에요."""
    root = next(s for s in spans if not s.parent)
    path = []

    def walk(span, until):
        """span이 until까지 차지한 시간을 자식과 자기 몫으로 나눠요."""
        now = until
        kids = [s for s in spans if s.parent == span.id]
        while True:
            done = [k for k in kids if k.start < now]
            if not done:
                break
            last = max(done, key=lambda k: min(k.end, now))
            stop = min(last.end, now)
            if now > stop:
                path.append((span.name, now - stop))
            walk(last, stop)
            now = last.start
            kids.remove(last)
        if now > span.start:
            path.append((span.name, now - span.start))

    walk(root, root.end)
    return path[::-1]


def cost_per_success(runs, won_per_1k_in, won_per_1k_out):
    """실패한 요청에 쓴 돈도 분자에 넣고, 성공한 과업 수로 나눠요."""
    spent = sum(r["in"] * won_per_1k_in + r["out"] * won_per_1k_out for r in runs) / 1000
    ok = sum(r["success"] for r in runs)
    return spent, ok, spent / ok if ok else float("inf")


def burn_rate(bad, total, target):
    """허용한 실패보다 몇 배 빠르게 실패하고 있나요? 1이면 기간이 끝날 때 예산을 딱 다 써요."""
    return (bad / total) / (1 - target)
