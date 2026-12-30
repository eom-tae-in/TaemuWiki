"""보통 손님의 주문을 하나씩 넣고, 성공한 수와 걸린 시간을 봐요.  order.py 20"""
import http.client, sys, time

n, took = int(sys.argv[1]), []
for i in range(n):
    t = time.perf_counter()
    try: c = http.client.HTTPConnection("api.example.com", 443, timeout=1); c.request("GET", f"/bikes/{i}"); c.getresponse().read(); took.append(time.perf_counter() - t); c.close()
    except OSError: pass
took.sort()
print(f"주문 {len(took)}/{n} 성공" + (f", 가운데 값 {took[len(took) // 2] * 1000:.2f}ms" if took else ""))
