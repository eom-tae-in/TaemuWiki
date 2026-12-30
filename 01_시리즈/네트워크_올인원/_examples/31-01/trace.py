"""trace.py 추적번호    Jaeger에 모인 구간을 시작한 차례로 적어요"""
import json, sys, time, urllib.request
for _ in range(20):
    try: d = json.load(urllib.request.urlopen(f"http://jaeger:16686/api/traces/{sys.argv[1]}"))["data"][0]; break
    except Exception: time.sleep(0.5)                       # 앱이 몇 초마다 모아 보내서 조금 기다려요
else: sys.exit("그 번호의 추적이 없어요")
who, kids = {k: v["serviceName"] for k, v in d["processes"].items()}, {}
ids = {s["spanID"] for s in d["spans"]}
for s in d["spans"]: kids.setdefault(next((r["spanID"] for r in s["references"] if r["spanID"] in ids), None), []).append(s)
t0 = min(s["startTime"] for s in d["spans"])


def show(parent, depth):
    for s in sorted(kids.get(parent, []), key=lambda s: s["startTime"]):
        a = (s["startTime"] - t0) / 1000
        print(f"{a:6.0f} ~ {a + s['duration'] / 1000:6.0f}ms  {'  ' * depth}{who[s['processID']]:7} {s['operationName']}"); show(s["spanID"], depth + 1)


show(None, 0)
