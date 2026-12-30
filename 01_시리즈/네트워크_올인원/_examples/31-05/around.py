"""최근 44초 동안 결제 앱의 누적된 수, 1초에 늘어난 수, up을 4초마다 적어요."""
import json, time, urllib.parse, urllib.request

def ask(query, start):
    form = urllib.parse.urlencode({"query": query, "start": start, "end": start + 44, "step": 4})
    rows = json.load(urllib.request.urlopen("http://prom:9090/api/v1/query_range?" + form))["data"]["result"]
    return {round(float(t) - start): float(v) for t, v in rows[0]["values"]} if rows else {}

paid = 'http_server_requests_seconds_count{application="pay",uri=~"/payments.*"}'
start = time.time() - 46
total, speed, up = (ask(q, start) for q in (f"sum({paid})", f"sum(rate({paid}[8s]))", 'up{instance="pay:8080"}'))
print("시각    누적된 수   1초에 늘어난 수   up")
for t in range(0, 45, 4):
    print(f"{t:3}초   {total.get(t, float('nan')):8.0f}   {speed.get(t, float('nan')):12.1f}   {up.get(t, float('nan')):4.0f}")
