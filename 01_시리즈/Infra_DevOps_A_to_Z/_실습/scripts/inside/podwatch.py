"""Pod를 0.2초마다 세어 가장 많을 때와 가장 적을 때를 적어요: podwatch.py 라벨 끝낼-파일 → 있는 것(최대) 끝나는 중까지(최대) 준비된 것(최소)"""
import json, os, subprocess, sys, time
top = every = 0; low = 99
while not os.path.exists(sys.argv[2]):
    P = json.loads(subprocess.run(["kubectl", "get", "pod", "-l", sys.argv[1], "-o", "json"], capture_output=True, text=True).stdout or '{"items": []}')["items"]
    live = [p for p in P if "deletionTimestamp" not in p["metadata"]]; ready = sum(any(c["type"] == "Ready" and c["status"] == "True" for c in p["status"].get("conditions", [])) for p in live)
    top, every, low = max(top, len(live)), max(every, len(P)), min(low, ready); time.sleep(0.2)
print(top, every, low)
