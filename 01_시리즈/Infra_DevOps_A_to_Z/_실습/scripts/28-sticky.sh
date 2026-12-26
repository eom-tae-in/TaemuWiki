# 28장: 연결을 새로 맺을 때와 하나를 계속 쓸 때, 요청이 Pod에 어떻게 나뉘나
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=stick-$$; new_ns $ns; "$LAB/cluster" load python:3.12-alpine
image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev
k apply -f - > /dev/null <<'EOF'
apiVersion: apps/v1
kind: Deployment
metadata: { name: who }
spec:
  replicas: 2
  selector: { matchLabels: { app: who } }
  template:
    metadata: { labels: { app: who } }
    spec: { containers: [ { name: app, image: "lab/labapp:dev", readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 } } ] }
EOF
k expose deploy who --port=80 --target-port=8080 > /dev/null
k run client --image=python:3.12-alpine -- sleep 3600 > /dev/null; k rollout status deploy/who --timeout=120s > /dev/null; k wait pod/client --for=condition=Ready > /dev/null
cat > "$TMP/ask.py" <<'P'
import collections, http.client, sys, time
#region ask
def ask(n, keep):
    seen = collections.Counter(); c = http.client.HTTPConnection('who', timeout=5)
    for _ in range(n):
        if not keep: c = http.client.HTTPConnection('who', timeout=5)      # 연결을 새로
        c.request('GET', '/who'); seen[c.getresponse().read()] += 1
    return seen
#endregion ask
def row(name, s): print(name, len(s), ' + '.join(str(v) for _, v in sorted(s.items(), key=lambda x: -x[1])), sep='\t', flush=True)
if sys.argv[1] == 'both': row('요청마다 새 연결', ask(90, False)); row('연결 하나로 계속', ask(90, True))
else:
    c = http.client.HTTPConnection('who', timeout=5); s = collections.Counter(); print('ready', flush=True)
    end = time.time() + 40; late = collections.Counter()
    while time.time() < end:
        c.request('GET', '/who'); w = c.getresponse().read(); (late if time.time() > end - 10 else s)[w] += 1; time.sleep(0.45)
    row('늘리기 전에 맺은 연결', late); row('늘린 뒤에 맺은 연결', ask(100, False))
P
k cp "$TMP/ask.py" client:/ask.py > /dev/null
{ printf '부른 방법\t답한 Pod\tPod마다 받은 요청\n'; k exec client -- python /ask.py both; } | table
head_ "2개에서 6개로 늘리면"
k exec client -- python /ask.py grow > "$TMP/grow" & until_ok 50 "grep -q ready $TMP/grow"; k scale deploy who --replicas=6 > /dev/null; k rollout status deploy/who --timeout=120s > /dev/null; wait
{ printf '연결\t답한 Pod\tPod마다 받은 요청\n'; grep -v ready "$TMP/grow"; } | table
