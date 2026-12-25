from dataclasses import dataclass
from itertools import permutations


@dataclass(frozen=True)
class Credit:
    tenant: str
    user: str
    version: int
    change: int
    balance_after: int


class WalletView:
    def __init__(self):
        self.version = 0
        self.balance = 1000
        self.seen = {}

    def apply(self, event):
        n = event.version
        if n < 1:
            raise ValueError("invalid version")
        if n in self.seen:
            if self.seen[n] != event:
                raise ValueError("conflicting history")
            return
        self.seen[n] = event
        while self.version + 1 in self.seen:
            item = self.seen[self.version + 1]
            value = self.balance + item.change
            if value != item.balance_after:
                raise ValueError("incorrect amount")
            self.balance = value
            self.version += 1

    def missing(self):
        return sorted(set(range(1, max(self.seen, default=0) + 1)) - self.seen.keys())


def project(events):
    views = {}
    for e in events:
        key = (e.tenant, e.user)
        views.setdefault(key, WalletView()).apply(e)
    return views


def check(value):
    if not value:
        raise AssertionError("wrong projection")


a1 = Credit("A","U1",1,200,1200)
a2 = Credit("A","U1",2,300,1500)
b1 = Credit("B","U1",1,200,1200)
a, b = ("A","U1"), ("B","U1")
early = project([a2])[a]
check((early.balance, early.missing()) == (1000, [1]))
print("v2 first: balance=1000 missing=[1]")

naive, last = 1000, 0
for event in [a2, a1]:
    if event.version > last:
        naive += event.change
        last = event.version
snapshot = max([a2, a1], key=lambda e: e.version).balance_after
check((naive, snapshot) == (1300, 1500))
print("newest delta only=1300 newest full snapshot=1500")

orders = set(permutations([a1, a2, a2, b1]))
for events in orders:
    state = project(events)
    check((state[a].balance, state[b].balance) == (1500, 1200))
    check(state[a].missing() == state[b].missing() == [])
check(len(orders) == 12)
print("12 distinct orders: A=1500 B=1200")

try:
    project([a1, Credit("A","U1",1,900,1900)])
except ValueError as error:
    check(str(error) == "conflicting history")
    print("same version with different data: rejected")
else:
    raise AssertionError("conflicting history accepted")
