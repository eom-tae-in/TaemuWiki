"""지도 조회 10만 건을 지어내, 나쁜 요청을 세는 법과 p99를 합치는 법을 확인해요."""
import random
from math import ceil

random.seed(11)
def p(values, q): v = sorted(values); return v[ceil(q / 100 * len(v)) - 1]      # 가장 가까운 순위

# #region log
kinds = ["실패"] * 25 + ["느림"] * 65 + ["실패+느림"] * 15 + ["좋음"] * 99_895       # 모두 10만 건
random.shuffle(kinds)
log = [{"ok": "실패" not in k, "ms": random.uniform(501, 900) if "느림" in k else random.uniform(20, 480)}
       for k in kinds]
# #endregion
# #region count
failed = sum(not r["ok"] for r in log)
slow   = sum(r["ms"] > 500 for r in log)
bad    = sum(not r["ok"] or r["ms"] > 500 for r in log)       # 요청마다 한 번만
# #endregion
assert (failed, slow, bad) == (40, 80, 105)
print("[나쁜 요청 세기]")
print(f"실패 {failed}건, 느림 {slow}건, 그냥 더하면 {failed + slow}건")
print(f"요청마다 한 번만 세면 {bad}건")
print(f"좋은 비율 {(len(log) - bad) / len(log):.3%}, 소수 첫째 자리로 줄이면 {(len(log) - bad) / len(log):.1%}")

# #region merge
quiet = [random.gauss(50, 8) for _ in range(9_900)]            # 한가한 서버 9,900건
busy  = [random.gauss(900, 90) for _ in range(100)]            # 고장 난 서버 100건
# #endregion
print("[서버마다 구한 p99]")
print(f"서버 1  p99 {p(quiet, 99):6.0f}ms   (9,900건)")
print(f"서버 2  p99 {p(busy, 99):6.0f}ms   (100건)")
print(f"둘을 평균 {(p(quiet, 99) + p(busy, 99)) / 2:6.0f}ms, 모두 모아 다시 구함 {p(quiet + busy, 99):6.0f}ms")

# #region buckets
edges = [50, 100, 250, 500, 1000]                              # 칸의 위쪽 끝(ms)
def count(values): return [sum(v <= e for v in values) for e in edges]
merged = [a + b for a, b in zip(count(quiet), count(busy))]    # 칸끼리는 더해도 돼요
# #endregion
print("[칸으로 세면 합칠 수 있어요]")
print("  이하(ms) " + "".join(f"{e:>8}" for e in edges))
for name, row in (("서버 1", count(quiet)), ("서버 2", count(busy)), ("합계  ", merged)):
    print(f"  {name}   " + "".join(f"{n:>8,}" for n in row))
assert merged == count(quiet + busy)
print(f"500ms 안에 끝난 비율 {merged[3] / 10_000:.2%}")
