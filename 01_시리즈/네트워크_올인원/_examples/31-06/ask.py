"""ask.py GET|POST 주소 [찾을 말 …]    상태 코드와 본문을 보여요. 찾을 말이 있으면 그 말이 든 줄만, 없으면 앞 300자"""
import sys, urllib.error, urllib.request
method, url, words = sys.argv[1], "http://" + sys.argv[2], sys.argv[3:]
try:
    with urllib.request.urlopen(urllib.request.Request(url, method=method), timeout=20) as r: code, body = r.status, r.read().decode()
except urllib.error.HTTPError as e: code, body = e.code, e.read().decode()
except OSError as e: sys.exit(f"연결 못 함: {e}")
print(code, "" if words else body[:300])
for line in body.splitlines():
    if words and any(w in line for w in words) and not line.startswith("#"): print(line[:300])
