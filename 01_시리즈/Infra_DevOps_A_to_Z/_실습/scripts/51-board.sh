# 51장: 코드로 만든 대시보드의 칸마다 자료가 정말 오나. Grafana에게 칸의 질의를 그대로 시켜 봐요
. "$(dirname "$0")/../common.sh"; . "$LAB/scripts/inside/observe.sh"
to r2; until_ok 40 'map_ | grep -q MAP_UNAVAILABLE'; to r1; until_ok 60 "$PY $LAB/scripts/inside/tel.py logs '{service_name=\"api\"} | severity_text=\"WARN\"' | grep -q refused"      # 기록 칸이 비지 않게 경고를 한 줄 남겨요
$PY - <<'EOF'
import http.client, time      # 이용자 흉내. 15초 동안
end = time.time() + 15
while time.time() < end: c = http.client.HTTPConnection('127.0.0.1', 18090, timeout=3); c.request('GET', '/api/bikes/B17'); c.getresponse().read(); time.sleep(.1)
EOF
$PY - <<'EOF' | table
import json, os, time, urllib.request
G = os.environ['GRAFANA']; op = urllib.request.build_opener(urllib.request.ProxyHandler({}))
def call(p, body=None): return json.loads(op.open(urllib.request.Request(G + p, body and json.dumps(body).encode(), {'Content-Type': 'application/json'})).read())
board = call('/api/dashboards/uid/moduta')['dashboard']; now = int(time.time() * 1000); print('줄\t칸\t돌아온 선\t값이 있나')
row = ''
for p in board['panels']:
    if p['type'] == 'row': row = p['title']; continue
    q = [{**t, 'range': True, 'intervalMs': 5000, 'maxDataPoints': 100, 'queryType': 'range'} for t in p['targets']]
    R = call('/api/ds/query', {'queries': q, 'from': str(now - 600_000), 'to': str(now)})['results']; F = [f for r in R.values() for f in r.get('frames', [])]
    n = sum(len(f['data']['values'][0]) if f['data']['values'] else 0 for f in F); print(row, p['title'], f'{len(F)}개', '있어요' if n else '비었어요', sep='\t')
EOF
