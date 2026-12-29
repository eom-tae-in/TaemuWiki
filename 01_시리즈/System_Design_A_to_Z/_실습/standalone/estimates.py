from fractions import Fraction as F

views = 150_000 * 2 * 6
average = F(views, 86_400)
peak = F(18_000, 6)
bytes_per_second = peak * 12_000
db = [peak * (1 - h) for h in (F(95,100), F(80,100), F(0))]
assert (views, average, peak) == (1_800_000, F(125,6), 3_000)
assert bytes_per_second == 36_000_000 and db == [150,600,3000]
print(f"map daily={views} avg={float(average):.2f}/s peak={peak}/s")
print(f"payload={bytes_per_second//1_000_000} MB/s db={list(map(int,db))}/s")

pool_demand = db[0]*F(20,1000) + 30*F(50,1000)
pod_limit = (200 - 32 - 24)//12
steady = pod_limit-2
assert pool_demand == F(9,2) and steady == 10
print(f"mean_busy={float(pool_demand):.1f} total_pods={pod_limit} steady_pods={steady}")

copies = 3
bytes_30d = 90_000 * 800 * 30
assert bytes_30d == 2_160_000_000
print(f"events={bytes_30d} bytes replicated={copies*bytes_30d} bytes")

eligible = 100_000
bad = 40 + 80 - 15
allowed = eligible // 1000
success = F(eligible-bad, eligible)
assert bad == 105 and success == F(99895,100000) and bad > allowed
print(f"good={float(success*100):.3f}% bad={bad} budget={allowed} excess={bad-allowed}")
