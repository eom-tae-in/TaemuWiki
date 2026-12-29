"""자전거 10만 대를 서버 여러 대에 나눠 담아요. 서버를 한 대 더하면 몇 대가 이사해야 하나요? 쏠림은요?"""
import bisect
import hashlib

KEYS = [f"A:B{i}" for i in range(100_000)]


def number(text):                              # 늘 같은 큰 수. 파이썬의 hash()는 켤 때마다 달라져요
    return int.from_bytes(hashlib.sha256(text.encode()).digest()[:8], "big")


# #region ways
def by_rest(key, n):                           # 나머지로 고르기
    return number(key) % n


def ring(n, points):                           # 서버마다 원 위에 점을 여러 개 찍어요
    return sorted((number(f"s{s}#{p}"), s) for s in range(n) for p in range(points))


def by_ring(key, spots):                       # 내 자리에서 시계 방향으로 처음 만나는 점
    i = bisect.bisect(spots, (number(key),)) % len(spots)
    return spots[i][1]
# #endregion


def spread(where, n):
    count = [0] * n
    for s in where:
        count[s] += 1
    return max(count) / (len(where) / n)


def report(name, before, after):
    moved = sum(a != b for a, b in zip(before, after)) / len(KEYS)
    print(f"{name:14s} 이사 {moved:5.1%}   가장 많이 가진 서버는 평균의 {spread(before, 8):.2f}배")


print("[서버 8대 → 9대]")
report("나머지", [by_rest(k, 8) for k in KEYS], [by_rest(k, 9) for k in KEYS])
for points in (1, 200):
    a, b = ring(8, points), ring(9, points)
    report(f"원, 점 {points}개", [by_ring(k, a) for k in KEYS], [by_ring(k, b) for k in KEYS])
# #region slots
SLOTS = 1024                                   # 조각은 처음부터 넉넉히
table = [slot % 8 for slot in range(SLOTS)]    # 조각 → 서버를 적어 둔 표
grown = list(table)
for slot in range(0, SLOTS, 9):                # 아홉 가운데 한 조각만 새 서버로
    grown[slot] = 8
# #endregion
report("조각표 1,024칸", [table[number(k) % SLOTS] for k in KEYS], [grown[number(k) % SLOTS] for k in KEYS])
print("[지역마다 서버 하나]  요청이 A 60%, B 25%, C 10%, D 5%라면")
print("  평균의 " + ", ".join(f"{name} {share * 4:.1f}배" for name, share in (("A", 0.60), ("B", 0.25), ("C", 0.10), ("D", 0.05))))
