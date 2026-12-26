# 31장: Pod 하나를 지운 뒤 0.1초마다 명단을 보고, 앱의 로그와 견줘요. 무엇이 몇 초에 일어나나
. "$(dirname "$0")/../common.sh"; use_cluster lab; ns=order-$$; new_ns $ns; image labapp > /dev/null; "$LAB/cluster" load lab/labapp:dev
k apply -f - > /dev/null <<'EOF'
apiVersion: v1
kind: Pod
metadata: { name: old, labels: { app: ride } }
spec:
  terminationGracePeriodSeconds: 30
  containers:
    - name: app
      image: lab/labapp:dev
      env: [ { name: DRAIN, value: 20s } ]
      readinessProbe: { httpGet: { path: /readyz, port: 8080 }, periodSeconds: 1 }
      lifecycle: { preStop: { sleep: { seconds: 5 } } }
EOF
k create service clusterip ride --tcp=80:8080 > /dev/null; k run client --image=busybox:1.37 -- sleep 3600 > /dev/null; k wait pod/old pod/client --for=condition=Ready --timeout=60s > /dev/null; sleep 2
$PY - <<'P' | table
import json, os, subprocess as sp, threading, time
from datetime import datetime
def k(*a): return sp.run(['kubectl', *a], capture_output=True, text=True).stdout
ip = k('get', 'pod', 'old', '-o', 'jsonpath={.status.podIP}'); rows = []; out = {}
log = sp.Popen(['kubectl', 'logs', '-f', '--timestamps', '--tail=0', 'old'], stdout=sp.PIPE, text=True); lines = []
threading.Thread(target=lambda: [lines.append(l) for l in log.stdout], daemon=True).start()
def call(name, path): r = k('exec', 'client', '--', 'wget', '-qO-', '-T', '20', f'http://{ip}:8080{path}'); out[name] = (time.time(), '끝까지 받았어요' if r else '끊겼어요')
time.sleep(1); long = threading.Thread(target=call, args=('long', '/work?ms=9000')); long.start(); time.sleep(1)
t0 = time.time(); k('delete', 'pod', 'old', '--wait=false'); rows.append((0, '삭제를 적었어요 (유예 30초 시작)'))
seen = None; late = None; end = None
while time.time() - t0 < 30:
    e = [x for s in json.loads(k('get', 'endpointslice', '-l', 'kubernetes.io/service-name=ride', '-o', 'json'))['items'] for x in s.get('endpoints') or []]
    now = (e[0]['conditions'].get('ready'), e[0]['conditions'].get('terminating')) if e else None
    if now != seen: rows.append((time.time() - t0, f'명단: {"없음" if not now else "ready " + str(now[0]).lower() + ", terminating " + str(now[1]).lower()}')) if seen is not None or now != (True, False) else None; seen = now
    if late is None and time.time() - t0 > 2: call('in-pause', '/who'); late = 1; rows.append((time.time() - t0, 'Pod로 곧장 새 요청: ' + ('받아 줘요' if out['in-pause'][1] != '끊겼어요' else '거절')))
    if late == 1 and time.time() - t0 > 6: call('after', '/who'); late = 2; rows.append((time.time() - t0, 'Pod로 곧장 새 요청: ' + ('받아 줘요' if out['after'][1] != '끊겼어요' else '거절')))
    if not k('get', 'pod', 'old', '--ignore-not-found', '-o', 'name'): rows.append((time.time() - t0, 'Pod가 사라졌어요')); break
    time.sleep(0.1)
long.join(); rows.append((out['long'][0] - t0, '9초짜리 요청: ' + out['long'][1]))
for l in lines:
    at = datetime.fromisoformat(l.split()[0][:26] + '+00:00').timestamp() - t0
    if 'Commencing graceful' in l: rows.append((at, '앱이 SIGTERM을 받고 새 연결을 닫았어요'))
    if 'Graceful shutdown complete' in l: rows.append((at, '앱이 하던 요청을 다 마쳤어요'))
print('지운 뒤\t일어난 일'); [print(f'{t:.1f}초\t{w}') for t, w in sorted(rows)]
P
