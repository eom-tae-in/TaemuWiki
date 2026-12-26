# 50장: 진짜 Alertmanager가 경보를 묶고, 되풀이를 막고, 다시 보내고, 풀렸다고 알리는 때를 재요 (I06). 밖으로는 안 보내요
. "$(dirname "$0")/../common.sh"; N=if-alert-$$; undo "docker network rm $N"; docker network create $N > /dev/null
docker run -d --name $N-in --network $N --network-alias inbox -p 127.0.0.1::8080 -v "$LAB/observe/inbox.py:/inbox.py:ro" python:3.12-alpine python -u /inbox.py > /dev/null; undo "docker rm -fv $N-in"
docker run -d --name $N-am --network $N -p 127.0.0.1::9093 -v "$LAB/observe/alertmanager.yml:/etc/alertmanager.yml:ro" prom/alertmanager:v0.28.1 --config.file=/etc/alertmanager.yml --storage.path=/tmp/am --cluster.listen-address= > /dev/null; undo "docker rm -fv $N-am"
export IN=http://127.0.0.1:$(docker port $N-in 8080 | cut -d: -f2) AM=http://127.0.0.1:$(docker port $N-am 9093 | cut -d: -f2); until_ok 60 "curl -sf $AM/-/ready"; until_ok 60 "curl -sf $IN/"
cat > "$TMP/play.py" <<'EOF'
import datetime as d, json, os, time, urllib.request
IN, AM = os.environ['IN'], os.environ['AM']; op = urllib.request.build_opener(urllib.request.ProxyHandler({}))
def call(u, body=None): return json.loads(op.open(urllib.request.Request(u, None if body is None else json.dumps(body).encode(), {'Content-Type': 'application/json'})).read() or 'null')
iso = lambda t: d.datetime.fromtimestamp(t, d.timezone.utc).isoformat()
def alert(name, svc, sev='warning', end=None, **more): return {'labels': {'alertname': name, 'service': svc, 'severity': sev, **more}, 'startsAt': iso(T), 'endsAt': iso(end or time.time() + 300)}
def send(*a): call(AM + '/api/v2/alerts', list(a))
def got(): return [f"{m['at'] - T:.0f}초 {'도착' if m['took'] else '거절됨'}: {'풀림' if m['status'] == 'resolved' else '울림'} " + ', '.join(sorted({x['name'] for x in m['alerts']})) + f" {len(m['alerts'])}건" for m in call(IN + '/')]
def start():
    global T; op.open(urllib.request.Request(IN + '/clear', b'')); T = time.time()
def tell(title):
    print(title, *(got() or ['아무것도 안 옴']), sep='\n  ', flush=True)
start(); three = lambda end=None: [alert('MapFailureRatioHigh', 'map', end=end, pod=p) for p in 'abc']
send(*three()); time.sleep(6); send(*three()); time.sleep(6); tell('[같은 경보 셋을 보내고, 6초 뒤 다른 Prometheus가 똑같이 또 보냄]')
time.sleep(25); tell('[아무도 안 고치고 37초가 지나면]')
send(*three(end=time.time())); time.sleep(8); tell('[37초쯤 셋 다 풀리면]')
start(); send(alert('GatewayDown', 'pay', 'critical'), alert('PayFailureRatioHigh', 'pay')); time.sleep(8); tell('[문이 통째로 죽어 경보 둘이 함께 나면]')
start(); call(AM + '/api/v2/silences', {'matchers': [{'name': 'service', 'value': 'ai', 'isRegex': False, 'isEqual': True}], 'startsAt': iso(T), 'endsAt': iso(T + 600), 'createdBy': 'lab', 'comment': '점검 중'}); send(alert('AiSlow', 'ai')); time.sleep(8); tell('[점검 중이라 조용히 하라고 적어 두면]')
start(); op.open(urllib.request.Request(IN + '/down?s=9', b'')); send(alert('RideFailureRatioHigh', 'ride')); time.sleep(25); L = got(); print('[받는 쪽이 9초 동안 고장 나 있으면]', f"  거절된 것 {sum('거절됨' in l for l in L)}번, 그 뒤 " + next((l for l in L if '도착' in l), '끝내 못 받음'), sep='\n')
EOF
$PY "$TMP/play.py"
