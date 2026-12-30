"""서울이 멈췄을 때 손님이 다시 답을 받기까지.   python3 switch.py dns | ga
0.5초마다 새 연결로 물어요. dns는 이름의 답을 TTL 동안 기억하고, ga는 늘 같은 주소로 가요."""
import json, socket, ssl, subprocess, sys, time, urllib.request

way, known, until = sys.argv[1], "192.0.2.20", 0
free = ssl._create_unverified_context(); start, line = time.time(), []
while time.time() - start < 14:
    t = time.time()
    if way == "dns" and t > until:
        out = subprocess.run(["dig", "+noall", "+answer", "@192.0.2.53", "api.example.com"], capture_output=True, text=True).stdout.split()
        known, until = out[4], t + int(out[1])
    try: who = json.load(urllib.request.urlopen(f"https://{known}/", timeout=1, context=free))["answered_by"]
    except OSError: who = "-"
    line.append((t - start, who))
    time.sleep(max(0, 0.5 - time.time() + t))
bad = [t for t, w in line if w == "-"]
print(way, " ".join({"seoul": "서", "tokyo": "도", "-": "."}[w] for _, w in line))
back = next((t for t, w in line if bad and t > bad[0] and w != "-"), 0)
print(f"{way} 답이 없던 시간: {back - bad[0]:.1f}초" if bad else f"{way} 끊기지 않음")
